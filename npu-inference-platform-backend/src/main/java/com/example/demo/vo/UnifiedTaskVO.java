package com.example.demo.vo;

import java.time.LocalDateTime;

public class UnifiedTaskVO {

    private Long taskId;
    private String taskType;
    private String taskName;
    private String rawStatus;
    private String normalizedStatus;
    private String summary;
    private LocalDateTime createdTime;
    private LocalDateTime startedTime;
    private LocalDateTime finishedTime;
    private String errorMessage;

    public UnifiedTaskVO(Long taskId, String taskType, String taskName, String rawStatus,
                         String normalizedStatus, String summary, LocalDateTime createdTime,
                         LocalDateTime startedTime, LocalDateTime finishedTime, String errorMessage) {
        this.taskId = taskId;
        this.taskType = taskType;
        this.taskName = taskName;
        this.rawStatus = rawStatus;
        this.normalizedStatus = normalizedStatus;
        this.summary = summary;
        this.createdTime = createdTime;
        this.startedTime = startedTime;
        this.finishedTime = finishedTime;
        this.errorMessage = errorMessage;
    }

    public Long getTaskId() { return taskId; }
    public String getTaskType() { return taskType; }
    public String getTaskName() { return taskName; }
    public String getRawStatus() { return rawStatus; }
    public String getNormalizedStatus() { return normalizedStatus; }
    public String getSummary() { return summary; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getStartedTime() { return startedTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
    public String getErrorMessage() { return errorMessage; }
}
