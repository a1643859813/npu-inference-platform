package com.example.demo.vo;

/**
 * Agent 对话响应。
 */
public class AgentResponse {

    private String answer;

    /**
     * 本次是否调用了工具。
     */
    private Boolean toolUsed;

    /**
     * 调用的工具名。
     */
    private String toolName;

    /**
     * 本次 Agent 请求的 Trace ID。
     */
    private String traceId;

    /**
     * 是否需要用户二次确认（危险操作）。
     */
    private Boolean needConfirm;

    /**
     * 确认令牌（危险操作时返回）。
     */
    private String confirmToken;

    /**
     * 风险等级：READ_ONLY / ANALYSIS / CREATE_TASK / DEPLOYMENT / DELETE / DANGEROUS
     */
    private String riskLevel;

    public AgentResponse(String answer, Boolean toolUsed, String toolName) {
        this.answer = answer;
        this.toolUsed = toolUsed;
        this.toolName = toolName;
    }

    public AgentResponse(String answer, Boolean toolUsed, String toolName, String traceId) {
        this.answer = answer;
        this.toolUsed = toolUsed;
        this.toolName = toolName;
        this.traceId = traceId;
    }

    // ===== getters / setters =====

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public Boolean getToolUsed() {
        return toolUsed;
    }

    public void setToolUsed(Boolean toolUsed) {
        this.toolUsed = toolUsed;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public Boolean getNeedConfirm() {
        return needConfirm;
    }

    public void setNeedConfirm(Boolean needConfirm) {
        this.needConfirm = needConfirm;
    }

    public String getConfirmToken() {
        return confirmToken;
    }

    public void setConfirmToken(String confirmToken) {
        this.confirmToken = confirmToken;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }
}
