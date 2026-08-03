package com.example.demo.vo;

import java.time.LocalDateTime;

public class AgentTraceStepVO {

    private Integer stepOrder;
    private String stepType;
    private String stepName;
    private String inputJson;
    private String outputJson;
    private Long latencyMs;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;

    public AgentTraceStepVO(Integer stepOrder, String stepType, String stepName,
                            String inputJson, String outputJson, Long latencyMs,
                            String status, String errorMessage, LocalDateTime createdTime) {
        this.stepOrder = stepOrder;
        this.stepType = stepType;
        this.stepName = stepName;
        this.inputJson = inputJson;
        this.outputJson = outputJson;
        this.latencyMs = latencyMs;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
    }

    public Integer getStepOrder() { return stepOrder; }
    public String getStepType() { return stepType; }
    public String getStepName() { return stepName; }
    public String getInputJson() { return inputJson; }
    public String getOutputJson() { return outputJson; }
    public Long getLatencyMs() { return latencyMs; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
}
