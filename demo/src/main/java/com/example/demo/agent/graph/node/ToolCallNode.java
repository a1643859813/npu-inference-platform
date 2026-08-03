package com.example.demo.agent.graph.node;

import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.state.AgentState;
import com.example.demo.agent.tool.*;
import com.example.demo.agent.vo.AgentToolResult;
import org.springframework.stereotype.Component;

@Component
public class ToolCallNode implements AgentGraphNode {

    private final RagAgentTool ragAgentTool;
    private final ModelAgentTool modelAgentTool;
    private final ModelVersionAgentTool modelVersionAgentTool;
    private final ModelConversionAgentTool modelConversionAgentTool;
    private final DeploymentTaskAgentTool deploymentTaskAgentTool;
    private final BatchInferenceAgentTool batchInferenceAgentTool;
    private final CompressionExperimentAgentTool compressionExperimentAgentTool;
    private final DeploymentReadinessAgentTool deploymentReadinessAgentTool;
    private final NpuDiagnosisAgentTool npuDiagnosisAgentTool;

    public ToolCallNode(RagAgentTool ragAgentTool,
                        ModelAgentTool modelAgentTool,
                        ModelVersionAgentTool modelVersionAgentTool,
                        ModelConversionAgentTool modelConversionAgentTool,
                        DeploymentTaskAgentTool deploymentTaskAgentTool,
                        BatchInferenceAgentTool batchInferenceAgentTool,
                        CompressionExperimentAgentTool compressionExperimentAgentTool,
                        DeploymentReadinessAgentTool deploymentReadinessAgentTool,
                        NpuDiagnosisAgentTool npuDiagnosisAgentTool) {
        this.ragAgentTool = ragAgentTool;
        this.modelAgentTool = modelAgentTool;
        this.modelVersionAgentTool = modelVersionAgentTool;
        this.modelConversionAgentTool = modelConversionAgentTool;
        this.deploymentTaskAgentTool = deploymentTaskAgentTool;
        this.batchInferenceAgentTool = batchInferenceAgentTool;
        this.compressionExperimentAgentTool = compressionExperimentAgentTool;
        this.deploymentReadinessAgentTool = deploymentReadinessAgentTool;
        this.npuDiagnosisAgentTool = npuDiagnosisAgentTool;
    }

    @Override
    public String name() {
        return "ToolCallNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        if (state.getSelectedTool() == null || state.getSelectedTool().isBlank()) {
            return state;
        }

        Object result = switch (state.getSelectedTool()) {
            case "RagAgentTool.searchKnowledge" -> ragAgentTool.searchKnowledge(state.getUserId(), state.getUserMessage());
            case "ModelAgentTool.listModels" -> modelAgentTool.listModels(state.getUserId());
            case "ModelAgentTool.getModelDetail" -> modelAgentTool.getModelDetail(state.getUserId(), longSlot(state, "modelId"));
            case "ModelVersionAgentTool.listModelVersions" -> modelVersionAgentTool.listModelVersions(state.getUserId(), longSlot(state, "modelId"));
            case "ModelVersionAgentTool.getModelVersionDetail" -> modelVersionAgentTool.getModelVersionDetail(state.getUserId(), longSlot(state, "modelVersionId"));
            case "ModelVersionAgentTool.checkModelVersionCanDeploy" -> modelVersionAgentTool.checkModelVersionCanDeploy(state.getUserId(), longSlot(state, "modelVersionId"));
            case "ModelConversionAgentTool.listConversionTasks" -> modelConversionAgentTool.listConversionTasks(state.getUserId(), stringSlot(state, "status"), null);
            case "ModelConversionAgentTool.getConversionTaskDetail" -> modelConversionAgentTool.getConversionTaskDetail(state.getUserId(), longSlot(state, "conversionTaskId"));
            case "DeploymentTaskAgentTool.listDeploymentTasks" -> deploymentTaskAgentTool.listDeploymentTasks(state.getUserId(), stringSlot(state, "status"));
            case "DeploymentTaskAgentTool.getDeploymentTaskDetail" -> deploymentTaskAgentTool.getDeploymentTaskDetail(state.getUserId(), longSlot(state, "deploymentTaskId"));
            case "BatchInferenceAgentTool.summarizeBatchInference" -> batchInferenceAgentTool.summarizeBatchInference(state.getUserId(), optionalLongSlot(state, "batchTaskId"));
            case "BatchInferenceAgentTool.getLatestBatchInference" -> batchInferenceAgentTool.getLatestBatchInference(state.getUserId());
            case "CompressionExperimentAgentTool.listCompressionExperiments" -> compressionExperimentAgentTool.listCompressionExperiments(state.getUserId(), stringSlot(state, "status"), null);
            case "CompressionExperimentAgentTool.summarizeCompressionExperiment" -> compressionExperimentAgentTool.summarizeCompressionExperiment(state.getUserId(), longSlot(state, "experimentId"));
            case "DeploymentReadinessAgentTool.assessModelReadiness" -> deploymentReadinessAgentTool.assessModelReadiness(state.getUserId(), longSlot(state, "modelId"));
            case "DeploymentReadinessAgentTool.assessModelVersionReadiness" -> deploymentReadinessAgentTool.assessModelVersionReadiness(state.getUserId(), longSlot(state, "modelVersionId"));
            case "DeploymentReadinessAgentTool.missingRequiredId" -> AgentToolResult.fail("Please specify modelId or modelVersionId, for example: 模型 2 可以部署吗？");
            case "NpuDiagnosisAgentTool.diagnoseByErrorMessage" -> npuDiagnosisAgentTool.diagnoseByErrorMessage(state.getUserId(), stringSlot(state, "errorMessage"));
            case "NpuDiagnosisAgentTool.diagnoseDeploymentTask" -> npuDiagnosisAgentTool.diagnoseDeploymentTask(state.getUserId(), longSlot(state, "deploymentTaskId"));
            case "NpuDiagnosisAgentTool.diagnoseLatestFailedTask" -> npuDiagnosisAgentTool.diagnoseLatestFailedTask(state.getUserId());
            default -> AgentToolResult.fail("未注册的 Agent 工具：" + state.getSelectedTool());
        };

        state.setToolResult(result);
        return state;
    }

    private Long longSlot(AgentState state, String key) {
        Long value = optionalLongSlot(state, key);
        if (value == null) {
            throw new IllegalArgumentException("缺少参数：" + key);
        }
        return value;
    }

    private Long optionalLongSlot(AgentState state, String key) {
        Object value = state.getSlots().get(key);
        if (value == null) {
            return null;
        }
        return Long.valueOf(String.valueOf(value));
    }

    private String stringSlot(AgentState state, String key) {
        Object value = state.getSlots().get(key);
        return value == null ? null : String.valueOf(value);
    }
}
