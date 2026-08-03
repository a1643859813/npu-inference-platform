package com.example.demo.agent.graph;

import com.example.demo.agent.state.AgentState;
import org.bsc.langgraph4j.StateGraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

/**
 * LangGraph4j adapter for the NPU deployment agent.
 *
 * The current Agent nodes already use an explicit state-node contract. This adapter is
 * only created when LangGraph4j is on the classpath, and keeps execution compatible
 * with the existing SimpleStateGraph path until the full LangGraph4j builder API is
 * wired in a later step.
 */
@Component
@ConditionalOnClass(StateGraph.class)
public class LangGraph4jNpuDeploymentAgentGraph {

    private static final Logger log = LoggerFactory.getLogger(LangGraph4jNpuDeploymentAgentGraph.class);

    private final NpuDeploymentAgentGraph fallbackGraph;

    public LangGraph4jNpuDeploymentAgentGraph(NpuDeploymentAgentGraph fallbackGraph) {
        this.fallbackGraph = fallbackGraph;
        log.info("LangGraph4j detected, using LangGraph4j adapter with SimpleStateGraph-compatible execution");
    }

    public boolean isAvailable() {
        return true;
    }

    public AgentState invoke(AgentState initialState) {
        return fallbackGraph.invoke(initialState);
    }
}
