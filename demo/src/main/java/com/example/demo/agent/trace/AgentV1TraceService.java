package com.example.demo.agent.trace;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.state.AgentState;
import com.example.demo.agent.vo.AgentTraceVO;
import com.example.demo.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AgentV1TraceService {

    private final AgentV1TraceMapper agentV1TraceMapper;
    private final ObjectMapper objectMapper;
    private final AgentProperties agentProperties;

    public AgentV1TraceService(AgentV1TraceMapper agentV1TraceMapper,
                               ObjectMapper objectMapper,
                               AgentProperties agentProperties) {
        this.agentV1TraceMapper = agentV1TraceMapper;
        this.objectMapper = objectMapper;
        this.agentProperties = agentProperties;
    }

    public Long save(AgentState state) {
        if (!agentProperties.isTraceEnabled()) {
            return null;
        }

        AgentV1Trace trace = new AgentV1Trace();
        trace.setUserId(state.getUserId());
        trace.setConversationId(state.getConversationId());
        trace.setUserMessage(truncate(state.getUserMessage()));
        trace.setIntent(state.getIntent());
        trace.setSlots(toJson(state.getSlots()));
        trace.setToolName(state.getSelectedTool());
        trace.setToolArgs(toJson(state.getSlots()));
        trace.setToolResult(truncate(state.getToolResultSummary()));
        trace.setFinalAnswer(truncate(state.getFinalAnswer()));
        trace.setStatus(state.getStatus());
        trace.setErrorMessage(truncate(state.getErrorMessage()));
        trace.setLatencyMs(state.getLatencyMs());
        trace.setCreatedTime(state.getCreatedTime() == null ? LocalDateTime.now() : state.getCreatedTime());
        agentV1TraceMapper.insert(trace);
        return trace.getId();
    }

    public List<AgentTraceVO> list(Long userId) {
        checkUser(userId);
        LambdaQueryWrapper<AgentV1Trace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AgentV1Trace::getUserId, userId)
                .orderByDesc(AgentV1Trace::getCreatedTime)
                .last("LIMIT 50");
        return agentV1TraceMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    public AgentTraceVO detail(Long userId, Long id) {
        checkUser(userId);
        AgentV1Trace trace = agentV1TraceMapper.selectById(id);
        if (trace == null || !userId.equals(trace.getUserId())) {
            throw new BusinessException("Agent Trace 不存在");
        }
        return toVO(trace);
    }

    private AgentTraceVO toVO(AgentV1Trace trace) {
        return new AgentTraceVO(
                trace.getId(),
                trace.getConversationId(),
                trace.getUserMessage(),
                trace.getIntent(),
                trace.getSlots(),
                trace.getToolName(),
                trace.getToolArgs(),
                trace.getToolResult(),
                trace.getFinalAnswer(),
                trace.getStatus(),
                trace.getErrorMessage(),
                trace.getLatencyMs(),
                trace.getCreatedTime()
        );
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return truncate(objectMapper.writeValueAsString(value));
        } catch (Exception e) {
            return truncate(String.valueOf(value));
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        int max = Math.max(1000, agentProperties.getMaxToolResultLength());
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
