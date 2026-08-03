package com.example.demo.agent.graph.node;

import com.example.demo.agent.config.AgentProperties;
import com.example.demo.agent.enums.AgentIntent;
import com.example.demo.agent.graph.AgentGraphNode;
import com.example.demo.agent.prompt.AgentPromptFactory;
import com.example.demo.agent.state.AgentState;
import com.example.demo.assessment.vo.DeploymentReadinessReportVO;
import com.example.demo.assessment.vo.RiskItemVO;
import com.example.demo.service.LlmService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class AnswerNode implements AgentGraphNode {

    private final LlmService llmService;
    private final ObjectMapper objectMapper;
    private final AgentProperties agentProperties;

    public AnswerNode(LlmService llmService, ObjectMapper objectMapper, AgentProperties agentProperties) {
        this.llmService = llmService;
        this.objectMapper = objectMapper;
        this.agentProperties = agentProperties;
    }

    @Override
    public String name() {
        return "AnswerNode";
    }

    @Override
    public AgentState apply(AgentState state) {
        if (AgentIntent.UNSUPPORTED_ACTION.name().equals(state.getIntent())) {
            state.setFinalAnswer("当前 Agent v1 只支持查询、分析和诊断，不直接执行转换、部署、推理、删除或 shell 命令。请在管理后台或对应业务接口中手动执行该操作。");
            state.setStatus("SUCCESS");
            return state;
        }

        String toolJson = toJson(state.getToolResult());
        state.setToolResultSummary(toolJson);

        if (state.getToolResult() instanceof DeploymentReadinessReportVO report) {
            state.setFinalAnswer(formatReadinessAnswer(report));
            state.setStatus("SUCCESS");
            return state;
        }

        try {
            String answer = llmService.chat(
                    AgentPromptFactory.systemPrompt(),
                    AgentPromptFactory.answerPrompt(state, truncate(toolJson))
            );
            state.setFinalAnswer(answer);
            state.setStatus("SUCCESS");
        } catch (Exception e) {
            state.setFinalAnswer(fallbackAnswer(state, toolJson));
            state.setStatus("SUCCESS");
        }

        return state;
    }

    private String formatReadinessAnswer(DeploymentReadinessReportVO report) {
        return "根据当前系统记录，模型 " + report.getModelId() + " 的部署准入评估结论为："
                + report.getConclusion()
                + "\n\n状态：" + report.getStatus()
                + "\n评分：" + report.getScore()
                + "\n评估版本：" + value(report.getSelectedModelVersionId()) + " / " + value(report.getSelectedModelVersion()) + " / " + value(report.getSelectedModelFormat())
                + "\n\n关键依据：\n" + lines(report.getEvidenceRefs())
                + "\n\n主要风险：\n" + riskLines(report.getRisks())
                + "\n\n缺失项：\n" + lines(report.getMissingItems())
                + "\n\n下一步建议：\n" + lines(report.getRecommendations());
    }

    private String riskLines(List<RiskItemVO> risks) {
        if (risks == null || risks.isEmpty()) {
            return "- 暂无显著风险";
        }
        return risks.stream()
                .map(risk -> "- [" + risk.getLevel() + "] " + risk.getMessage()
                        + (risk.getEvidence() == null ? "" : " (" + risk.getEvidence() + ")"))
                .collect(Collectors.joining("\n"));
    }

    private String lines(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "- 暂无";
        }
        return values.stream().map(value -> "- " + value).collect(Collectors.joining("\n"));
    }

    private String value(Object value) {
        return value == null ? "N/A" : String.valueOf(value);
    }

    private String fallbackAnswer(AgentState state, String toolJson) {
        if (state.getToolResult() == null) {
            return "没有查到相关数据。";
        }
        return "已根据当前系统数据完成查询/分析。\n\n意图：" + state.getIntent()
                + "\n工具：" + state.getSelectedTool()
                + "\n结果摘要：" + truncate(toolJson);
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        int max = Math.max(1000, agentProperties.getMaxToolResultLength());
        return value.length() <= max ? value : value.substring(0, max);
    }
}
