package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("agent_trace")
public class AgentTrace {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long userId;
    private String userQuestion;
    private String finalAnswer;
    private String status;
    private String errorMessage;
    private Long totalLatencyMs;
    private LocalDateTime createdTime;
    private LocalDateTime finishedTime;

    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getUserId() { return userId; }
    public String getUserQuestion() { return userQuestion; }
    public String getFinalAnswer() { return finalAnswer; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Long getTotalLatencyMs() { return totalLatencyMs; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }

    public void setId(Long id) { this.id = id; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setUserQuestion(String userQuestion) { this.userQuestion = userQuestion; }
    public void setFinalAnswer(String finalAnswer) { this.finalAnswer = finalAnswer; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setTotalLatencyMs(Long totalLatencyMs) { this.totalLatencyMs = totalLatencyMs; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setFinishedTime(LocalDateTime finishedTime) { this.finishedTime = finishedTime; }
}
