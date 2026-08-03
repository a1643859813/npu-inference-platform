package com.example.demo.agent.graph;

import com.example.demo.agent.state.AgentState;

import java.util.ArrayList;
import java.util.List;

/**
 * LangGraph-style fallback executor.
 * It keeps node/state/edge semantics simple and can be replaced by LangGraph4j later.
 */
public class SimpleStateGraph {

    private final List<AgentGraphNode> nodes = new ArrayList<>();

    public SimpleStateGraph addNode(AgentGraphNode node) {
        nodes.add(node);
        return this;
    }

    public AgentState invoke(AgentState initialState) {
        AgentState current = initialState;
        for (AgentGraphNode node : nodes) {
            current = node.apply(current);
        }
        return current;
    }
}
