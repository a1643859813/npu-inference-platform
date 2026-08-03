package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * Agent 危险操作确认信息 VO。
 */
public class AgentPendingConfirmationVO {

    private String confirmToken;
    private String toolName;
    private String riskLevel;
    private String status;
    private String userMessage;
    private LocalDateTime createdTime;
    private LocalDateTime expireTime;
    private String executeResult;

    public AgentPendingConfirmationVO() {
    }

    public AgentPendingConfirmationVO(String confirmToken, String toolName, String riskLevel,
                                       String status, String userMessage,
                                       LocalDateTime createdTime, LocalDateTime expireTime,
                                       String executeResult) {
        this.confirmToken = confirmToken;
        this.toolName = toolName;
        this.riskLevel = riskLevel;
        this.status = status;
        this.userMessage = userMessage;
        this.createdTime = createdTime;
        this.expireTime = expireTime;
        this.executeResult = executeResult;
    }

    public String getConfirmToken() { return confirmToken; }
    public String getToolName() { return toolName; }
    public String getRiskLevel() { return riskLevel; }
    public String getStatus() { return status; }
    public String getUserMessage() { return userMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getExpireTime() { return expireTime; }
    public String getExecuteResult() { return executeResult; }

    public void setConfirmToken(String confirmToken) { this.confirmToken = confirmToken; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public void setStatus(String status) { this.status = status; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    public void setExecuteResult(String executeResult) { this.executeResult = executeResult; }
}
