package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("batch_inference_task")
public class BatchInferenceTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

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

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getModelId() {
        return modelId;
    }

    public Long getModelVersionId() {
        return modelVersionId;
    }

    public String getTaskName() {
        return taskName;
    }

    public Integer getTotalCount() {
        return totalCount;
    }

    public Integer getSuccessCount() {
        return successCount;
    }

    public Integer getFailedCount() {
        return failedCount;
    }

    public BigDecimal getAvgLatencyMs() {
        return avgLatencyMs;
    }

    public String getRemoteModelPath() {
        return remoteModelPath;
    }

    public String getRemoteInputDir() {
        return remoteInputDir;
    }

    public String getRemoteOutputPath() {
        return remoteOutputPath;
    }

    public String getInferCommand() {
        return inferCommand;
    }

    public String getResultJson() {
        return resultJson;
    }

    public String getStdout() {
        return stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public String getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getStartedTime() {
        return startedTime;
    }

    public LocalDateTime getFinishedTime() {
        return finishedTime;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setModelId(Long modelId) {
        this.modelId = modelId;
    }

    public void setModelVersionId(Long modelVersionId) {
        this.modelVersionId = modelVersionId;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public void setTotalCount(Integer totalCount) {
        this.totalCount = totalCount;
    }

    public void setSuccessCount(Integer successCount) {
        this.successCount = successCount;
    }

    public void setFailedCount(Integer failedCount) {
        this.failedCount = failedCount;
    }

    public void setAvgLatencyMs(BigDecimal avgLatencyMs) {
        this.avgLatencyMs = avgLatencyMs;
    }

    public void setRemoteModelPath(String remoteModelPath) {
        this.remoteModelPath = remoteModelPath;
    }

    public void setRemoteInputDir(String remoteInputDir) {
        this.remoteInputDir = remoteInputDir;
    }

    public void setRemoteOutputPath(String remoteOutputPath) {
        this.remoteOutputPath = remoteOutputPath;
    }

    public void setInferCommand(String inferCommand) {
        this.inferCommand = inferCommand;
    }

    public void setResultJson(String resultJson) {
        this.resultJson = resultJson;
    }

    public void setStdout(String stdout) {
        this.stdout = stdout;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void setCreatedTime(LocalDateTime createdTime) {
        this.createdTime = createdTime;
    }

    public void setStartedTime(LocalDateTime startedTime) {
        this.startedTime = startedTime;
    }

    public void setFinishedTime(LocalDateTime finishedTime) {
        this.finishedTime = finishedTime;
    }
}
