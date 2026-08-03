package com.example.demo.agent.graph.node;

import com.example.demo.agent.enums.AgentIntent;
import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.state.AgentState;
import org.springframework.stereotype.Component;

@Component
public class ToolSelectNode implements AgentGraphNode {

    @Override
    public String name() {
        return "ToolSelectNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        AgentIntent intent = AgentIntent.valueOf(state.getIntent());
        switch (intent) {
            case RAG_QUERY -> state.setSelectedTool("RagAgentTool.searchKnowledge");
            case MODEL_QUERY -> state.setSelectedTool("ModelAgentTool.listModels");
            case MODEL_VERSION_QUERY -> state.setSelectedTool(selectModelVersionTool(state));
            case CONVERSION_TASK_QUERY -> state.setSelectedTool("ModelConversionAgentTool.listConversionTasks");
            case DEPLOYMENT_TASK_QUERY -> state.setSelectedTool("DeploymentTaskAgentTool.listDeploymentTasks");
            case BATCH_INFERENCE_QUERY -> state.setSelectedTool("BatchInferenceAgentTool.summarizeBatchInference");
            case COMPRESSION_EXPERIMENT_QUERY -> state.setSelectedTool(selectCompressionTool(state));
            case DEPLOYMENT_READINESS_QUERY -> state.setSelectedTool(selectReadinessTool(state));
            case DIAGNOSIS_QUERY -> state.setSelectedTool(selectDiagnosisTool(state));
            case GENERAL_CHAT, UNSUPPORTED_ACTION -> state.setSelectedTool(null);
        }
        return state;
    }

    private String selectModelVersionTool(AgentState state) {
        if (state.getSlots().containsKey("modelVersionId")) {
            String message = state.getUserMessage() == null ? "" : state.getUserMessage();
            if (message.contains("上板") || message.contains("部署")) {
                return "ModelVersionAgentTool.checkModelVersionCanDeploy";
            }
            return "ModelVersionAgentTool.getModelVersionDetail";
        }
        return "ModelVersionAgentTool.listModelVersions";
    }

    private String selectCompressionTool(AgentState state) {
        if (state.getSlots().containsKey("experimentId")) {
            return "CompressionExperimentAgentTool.summarizeCompressionExperiment";
        }
        return "CompressionExperimentAgentTool.listCompressionExperiments";
    }

    private String selectReadinessTool(AgentState state) {
        if (state.getSlots().containsKey("modelVersionId")) {
            return "DeploymentReadinessAgentTool.assessModelVersionReadiness";
        }
        if (state.getSlots().containsKey("modelId")) {
            return "DeploymentReadinessAgentTool.assessModelReadiness";
        }
        return "DeploymentReadinessAgentTool.missingRequiredId";
    }

    private String selectDiagnosisTool(AgentState state) {
        if (state.getSlots().containsKey("deploymentTaskId")) {
            return "NpuDiagnosisAgentTool.diagnoseDeploymentTask";
        }
        if (state.getSlots().containsKey("errorMessage")) {
            return "NpuDiagnosisAgentTool.diagnoseByErrorMessage";
        }
        return "NpuDiagnosisAgentTool.diagnoseLatestFailedTask";
    }
}
