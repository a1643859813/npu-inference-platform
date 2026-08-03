package com.example.demo.vo;

import java.time.LocalDateTime;

public class TaskStatusLogVO {

    private Long id;
    private String taskType;
    private Long taskId;
    private String fromStatus;
    private String toStatus;
    private String message;
    private LocalDateTime createdTime;

    public TaskStatusLogVO(Long id, String taskType, Long taskId, String fromStatus,
                           String toStatus, String message, LocalDateTime createdTime) {
        this.id = id;
        this.taskType = taskType;
        this.taskId = taskId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.message = message;
        this.createdTime = createdTime;
    }

    public Long getId() { return id; }
    public String getTaskType() { return taskType; }
    public Long getTaskId() { return taskId; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedTime() { return createdTime; }
}
