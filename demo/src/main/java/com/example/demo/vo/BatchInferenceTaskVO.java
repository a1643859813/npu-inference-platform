package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BatchInferenceTaskVO {

    private Long id;
    private Long modelId;
    private Long modelVersionId;
    private String taskName;
    private Integer totalCount;
    private Integer successCount;
    private Integer failedCount;
    private BigDecimal avgLatencyMs;
    private String remoteModelPath;
    private String remoteInputDir;
    private String remoteOutputPath;
    private String inferCommand;
    private String resultJson;
    private String stdout;
    private String stderr;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;
    private LocalDateTime startedTime;
    private LocalDateTime finishedTime;

    public BatchInferenceTaskVO(Long id, Long modelId, Long modelVersionId, String taskName,
                                Integer totalCount, Integer successCount, Integer failedCount,
                                BigDecimal avgLatencyMs, String remoteModelPath,
                                String remoteInputDir, String remoteOutputPath,
                                String inferCommand, String resultJson, String stdout,
                                String stderr, String status, String errorMessage,
                                LocalDateTime createdTime, LocalDateTime startedTime,
                                LocalDateTime finishedTime) {
        this.id = id;
        this.modelId = modelId;
        this.modelVersionId = modelVersionId;
        this.taskName = taskName;
        this.totalCount = totalCount;
        this.successCount = successCount;
        this.failedCount = failedCount;
        this.avgLatencyMs = avgLatencyMs;
        this.remoteModelPath = remoteModelPath;
        this.remoteInputDir = remoteInputDir;
        this.remoteOutputPath = remoteOutputPath;
        this.inferCommand = inferCommand;
        this.resultJson = resultJson;
        this.stdout = stdout;
        this.stderr = stderr;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
        this.startedTime = startedTime;
        this.finishedTime = finishedTime;
    }

    public Long getId() { return id; }
    public Long getModelId() { return modelId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getTaskName() { return taskName; }
    public Integer getTotalCount() { return totalCount; }
    public Integer getSuccessCount() { return successCount; }
    public Integer getFailedCount() { return failedCount; }
    public BigDecimal getAvgLatencyMs() { return avgLatencyMs; }
    public String getRemoteModelPath() { return remoteModelPath; }
    public String getRemoteInputDir() { return remoteInputDir; }
    public String getRemoteOutputPath() { return remoteOutputPath; }
    public String getInferCommand() { return inferCommand; }
    public String getResultJson() { return resultJson; }
    public String getStdout() { return stdout; }
    public String getStderr() { return stderr; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getStartedTime() { return startedTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
}
