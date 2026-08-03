package com.example.demo.agent.service;

import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.dto.AgentChatRequest;
import com.example.demo.agent.graph.LangGraph4jNpuDeploymentAgentGraph;
import com.example.demo.agent.graph.NpuDeploymentAgentGraph;
import com.example.demo.agent.state.AgentState;
import com.example.demo.agent.vo.AgentChatResponse;
import com.example.demo.exception.BusinessException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class NpuDeploymentAgentService {

    private final NpuDeploymentAgentGraph graph;
    private final ObjectProvider<LangGraph4jNpuDeploymentAgentGraph> langGraph4jGraphProvider;
    private final AgentProperties agentProperties;

    public NpuDeploymentAgentService(NpuDeploymentAgentGraph graph,
                                     ObjectProvider<LangGraph4jNpuDeploymentAgentGraph> langGraph4jGraphProvider,
                                     AgentProperties agentProperties) {
        this.graph = graph;
        this.langGraph4jGraphProvider = langGraph4jGraphProvider;
        this.agentProperties = agentProperties;
    }

    public AgentChatResponse chat(Long userId, AgentChatRequest request) {
        if (!agentProperties.isEnabled()) {
            throw new BusinessException("Agent 未启用");
        }
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        AgentState initialState = new AgentState();
        initialState.setUserId(userId);
        initialState.setConversationId(request.getConversationId());
        initialState.setUserMessage(request.getMessage());
        initialState.setCreatedTime(LocalDateTime.now());
        initialState.setStartTimeMillis(System.currentTimeMillis());

        try {
            AgentState finished = invokeGraph(initialState);
            return new AgentChatResponse(
                    finished.getFinalAnswer(),
                    finished.getIntent(),
                    finished.getSelectedTool(),
                    finished.getTraceId(),
                    finished.getLatencyMs(),
                    finished.getStatus(),
                    finished.getErrorMessage()
            );
        } catch (Exception e) {
            initialState.setStatus("FAILED");
            initialState.setErrorMessage(e.getMessage());
            initialState.setFinalAnswer("Agent 执行失败：" + e.getMessage());
            initialState.setLatencyMs(System.currentTimeMillis() - initialState.getStartTimeMillis());
            throw e;
        }
    }

    private AgentState invokeGraph(AgentState initialState) {
        LangGraph4jNpuDeploymentAgentGraph langGraph4jGraph = langGraph4jGraphProvider.getIfAvailable();
        if (langGraph4jGraph != null && langGraph4jGraph.isAvailable()) {
            return langGraph4jGraph.invoke(initialState);
        }
        return graph.invoke(initialState);
    }
}
