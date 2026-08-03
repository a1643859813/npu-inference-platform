package com.example.demo.vo;

import java.time.LocalDateTime;

public class AgentTraceVO {

    private String traceId;
    private String userQuestion;
    private String finalAnswerSummary;
    private String status;
    private String errorMessage;
    private Long totalLatencyMs;
    private LocalDateTime createdTime;
    private LocalDateTime finishedTime;

    public AgentTraceVO(String traceId, String userQuestion, String finalAnswerSummary,
                        String status, String errorMessage, Long totalLatencyMs,
                        LocalDateTime createdTime, LocalDateTime finishedTime) {
        this.traceId = traceId;
        this.userQuestion = userQuestion;
        this.finalAnswerSummary = finalAnswerSummary;
        this.status = status;
        this.errorMessage = errorMessage;
        this.totalLatencyMs = totalLatencyMs;
        this.createdTime = createdTime;
        this.finishedTime = finishedTime;
    }

    public String getTraceId() { return traceId; }
    public String getUserQuestion() { return userQuestion; }
    public String getFinalAnswerSummary() { return finalAnswerSummary; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Long getTotalLatencyMs() { return totalLatencyMs; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
}
