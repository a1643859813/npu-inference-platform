package com.example.demo.mq;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("task_dead_letter")
public class TaskDeadLetter {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String taskType;
    private Long taskId;
    private Long modelVersionId;
    private String runtimeMode;
    private String objectKey;
    private String originalFilename;
    private String requestId;
    private String payloadJson;
    private String errorMessage;
    private String status;
    private Integer replayCount;
    private LocalDateTime createdTime;
    private LocalDateTime replayedTime;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTaskType() { return taskType; }
    public Long getTaskId() { return taskId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getRuntimeMode() { return runtimeMode; }
    public String getObjectKey() { return objectKey; }
    public String getOriginalFilename() { return originalFilename; }
    public String getRequestId() { return requestId; }
    public String getPayloadJson() { return payloadJson; }
    public String getErrorMessage() { return errorMessage; }
    public String getStatus() { return status; }
    public Integer getReplayCount() { return replayCount; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getReplayedTime() { return replayedTime; }

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setRuntimeMode(String runtimeMode) { this.runtimeMode = runtimeMode; }
    public void setObjectKey(String objectKey) { this.objectKey = objectKey; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public void setPayloadJson(String payloadJson) { this.payloadJson = payloadJson; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setStatus(String status) { this.status = status; }
    public void setReplayCount(Integer replayCount) { this.replayCount = replayCount; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setReplayedTime(LocalDateTime replayedTime) { this.replayedTime = replayedTime; }
}
