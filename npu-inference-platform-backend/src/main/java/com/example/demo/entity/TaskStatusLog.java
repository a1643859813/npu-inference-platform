package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("task_status_log")
public class TaskStatusLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String taskType;
    private Long taskId;
    private String fromStatus;
    private String toStatus;
    private String message;
    private LocalDateTime createdTime;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTaskType() { return taskType; }
    public Long getTaskId() { return taskId; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedTime() { return createdTime; }

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public void setMessage(String message) { this.message = message; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
