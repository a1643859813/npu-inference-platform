package com.example.demo.agent.graph.node;

import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.state.AgentState;
import com.example.demo.agent.trace.AgentV1TraceService;
import org.springframework.stereotype.Component;

@Component
public class TraceNode implements AgentGraphNode {

    private final AgentV1TraceService agentV1TraceService;

    public TraceNode(AgentV1TraceService agentV1TraceService) {
        this.agentV1TraceService = agentV1TraceService;
    }

    @Override
    public String name() {
        return "TraceNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        long now = System.currentTimeMillis();
        if (state.getStartTimeMillis() != null) {
            state.setLatencyMs(now - state.getStartTimeMillis());
        }
        Long traceId = agentV1TraceService.save(state);
        state.setTraceId(traceId);
        return state;
    }
}
