package com.example.demo.mq;

/**
 * RabbitMQ payload representing an asynchronous inference or model conversion job.
 */
public class AsyncTaskMessage {

    private String taskType;
    private Long taskId;
    private Long userId;
    private Long modelVersionId;
    private String runtimeMode;
    private String objectKey;
    private String originalFilename;
    private String requestId;

    public AsyncTaskMessage() {
    }

    public AsyncTaskMessage(String taskType,
                            Long taskId,
                            Long userId,
                            Long modelVersionId,
                            String runtimeMode,
                            String objectKey,
                            String originalFilename,
                            String requestId) {
        this.taskType = taskType;
        this.taskId = taskId;
        this.userId = userId;
        this.modelVersionId = modelVersionId;
        this.runtimeMode = runtimeMode;
        this.objectKey = objectKey;
        this.originalFilename = originalFilename;
        this.requestId = requestId;
    }

    public String getTaskType() {
        return taskType;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getModelVersionId() {
        return modelVersionId;
    }

    public void setModelVersionId(Long modelVersionId) {
        this.modelVersionId = modelVersionId;
    }

    public String getRuntimeMode() {
        return runtimeMode;
    }

    public void setRuntimeMode(String runtimeMode) {
        this.runtimeMode = runtimeMode;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public void setObjectKey(String objectKey) {
        this.objectKey = objectKey;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }
}
