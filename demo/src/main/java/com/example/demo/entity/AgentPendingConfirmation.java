package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * Agent 危险操作待确认记录。
 *
 * 当 Agent 识别到 CREATE_TASK / DEPLOYMENT / DANGEROUS 等级的工具调用时，
 * 不会直接执行，而是创建一条待确认记录，返回 confirmToken 给前端。
 * 用户确认后，前端携带 confirmToken 调用 /agent/confirm 才真正执行。
 */
@TableName("agent_pending_confirmation")
public class AgentPendingConfirmation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 确认令牌，UUID 无横线 */
    private String confirmToken;

    /** 所属用户 */
    private Long userId;

    /** 关联的 Agent Trace ID */
    private String traceId;

    /** 用户原始问题 */
    private String userMessage;

    /** 待执行的工具名 */
    private String toolName;

    /** 工具参数 JSON */
    private String argumentsJson;

    /** 风险等级 */
    private String riskLevel;

    /** 状态：PENDING / CONFIRMED / CANCELED / EXPIRED */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdTime;

    /** 确认时间 */
    private LocalDateTime confirmedTime;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 执行结果 JSON */
    private String executeResult;

    // ===== getters / setters =====

    public Long getId() { return id; }
    public String getConfirmToken() { return confirmToken; }
    public Long getUserId() { return userId; }
    public String getTraceId() { return traceId; }
    public String getUserMessage() { return userMessage; }
    public String getToolName() { return toolName; }
    public String getArgumentsJson() { return argumentsJson; }
    public String getRiskLevel() { return riskLevel; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getConfirmedTime() { return confirmedTime; }
    public LocalDateTime getExpireTime() { return expireTime; }
    public String getExecuteResult() { return executeResult; }

    public void setId(Long id) { this.id = id; }
    public void setConfirmToken(String confirmToken) { this.confirmToken = confirmToken; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public void setArgumentsJson(String argumentsJson) { this.argumentsJson = argumentsJson; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public void setStatus(String status) { this.status = status; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setConfirmedTime(LocalDateTime confirmedTime) { this.confirmedTime = confirmedTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    public void setExecuteResult(String executeResult) { this.executeResult = executeResult; }
}
