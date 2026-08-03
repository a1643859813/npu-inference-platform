package com.example.demo.agent.graph;

import com.example.demo.agent.state.AgentState;

public interface AgentGraphNode {
    String name();

    AgentState apply(AgentState state);
}
