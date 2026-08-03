package com.example.demo.agent.graph;

import com.example.demo.agent.graph.node.*;
import com.example.demo.agent.state.AgentState;
import org.springframework.stereotype.Component;

@Component
public class NpuDeploymentAgentGraph {

    private final SimpleStateGraph graph;

    public NpuDeploymentAgentGraph(IntentRouterNode intentRouterNode,
                                   SlotExtractNode slotExtractNode,
                                   ToolSelectNode toolSelectNode,
                                   ToolCallNode toolCallNode,
                                   AnswerNode answerNode,
                                   TraceNode traceNode) {
        this.graph = new SimpleStateGraph()
                .addNode(intentRouterNode)
                .addNode(slotExtractNode)
                .addNode(toolSelectNode)
                .addNode(toolCallNode)
                .addNode(answerNode)
                .addNode(traceNode);
    }

    public AgentState invoke(AgentState initialState) {
        return graph.invoke(initialState);
    }
}
