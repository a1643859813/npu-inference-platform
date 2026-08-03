package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * NPU 部署 / 推理任务实体。
 *
 * 一条记录代表一次板端推理验证。
 */
@TableName("deployment_task")
public class DeploymentTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long modelId;

    private Long modelVersionId;

    private String taskName;

    private String inputFilename;

    private String remoteInputPath;

    private String remoteOutputPath;

    private String inferCommand;

    private String target;

    private BigDecimal confidence;

    private BigDecimal latencyMs;

    private String npuModelVersion;

    private String resultJson;

    private String stdout;

    private String stderr;

    private String status;

    private String errorMessage;

    private LocalDateTime createdTime;

    private LocalDateTime startedTime;

    private LocalDateTime finishedTime;
    private String remoteModelPath;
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

    public String getInputFilename() {
        return inputFilename;
    }

    public String getRemoteInputPath() {
        return remoteInputPath;
    }

    public String getRemoteOutputPath() {
        return remoteOutputPath;
    }

    public String getInferCommand() {
        return inferCommand;
    }

    public String getTarget() {
        return target;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public BigDecimal getLatencyMs() {
        return latencyMs;
    }

    public String getNpuModelVersion() {
        return npuModelVersion;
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
    public String getRemoteModelPath() {
        return remoteModelPath;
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

    public void setInputFilename(String inputFilename) {
        this.inputFilename = inputFilename;
    }

    public void setRemoteInputPath(String remoteInputPath) {
        this.remoteInputPath = remoteInputPath;
    }

    public void setRemoteOutputPath(String remoteOutputPath) {
        this.remoteOutputPath = remoteOutputPath;
    }

    public void setInferCommand(String inferCommand) {
        this.inferCommand = inferCommand;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public void setLatencyMs(BigDecimal latencyMs) {
        this.latencyMs = latencyMs;
    }

    public void setNpuModelVersion(String npuModelVersion) {
        this.npuModelVersion = npuModelVersion;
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
    public void setRemoteModelPath(String remoteModelPath) {
        this.remoteModelPath = remoteModelPath;
    }
}