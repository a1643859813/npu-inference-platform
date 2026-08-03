package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("agent_trace_step")
public class AgentTraceStep {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long userId;
    private Integer stepOrder;
    private String stepType;
    private String stepName;
    private String inputJson;
    private String outputJson;
    private Long latencyMs;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;

    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getUserId() { return userId; }
    public Integer getStepOrder() { return stepOrder; }
    public String getStepType() { return stepType; }
    public String getStepName() { return stepName; }
    public String getInputJson() { return inputJson; }
    public String getOutputJson() { return outputJson; }
    public Long getLatencyMs() { return latencyMs; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }

    public void setId(Long id) { this.id = id; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setStepOrder(Integer stepOrder) { this.stepOrder = stepOrder; }
    public void setStepType(String stepType) { this.stepType = stepType; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public void setInputJson(String inputJson) { this.inputJson = inputJson; }
    public void setOutputJson(String outputJson) { this.outputJson = outputJson; }
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
