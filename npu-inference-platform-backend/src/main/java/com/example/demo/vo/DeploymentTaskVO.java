package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 部署/推理任务返回对象。
 */
public class DeploymentTaskVO {

    private Long id;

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
    public DeploymentTaskVO(Long id,
                            Long modelId,
                            Long modelVersionId,
                            String taskName,
                            String inputFilename,
                            String remoteInputPath,
                            String remoteOutputPath,
                            String inferCommand,
                            String target,
                            BigDecimal confidence,
                            BigDecimal latencyMs,
                            String npuModelVersion,
                            String resultJson,
                            String stdout,
                            String stderr,
                            String status,
                            String errorMessage,
                            LocalDateTime createdTime,
                            LocalDateTime startedTime,
                            String remoteModelPath,
                            LocalDateTime finishedTime) {
        this.id = id;
        this.modelId = modelId;
        this.modelVersionId = modelVersionId;
        this.taskName = taskName;
        this.inputFilename = inputFilename;
        this.remoteInputPath = remoteInputPath;
        this.remoteOutputPath = remoteOutputPath;
        this.inferCommand = inferCommand;
        this.target = target;
        this.confidence = confidence;
        this.latencyMs = latencyMs;
        this.npuModelVersion = npuModelVersion;
        this.resultJson = resultJson;
        this.stdout = stdout;
        this.stderr = stderr;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
        this.startedTime = startedTime;
        this.finishedTime = finishedTime;
        this.remoteModelPath = remoteModelPath;
    }

    public Long getId() {
        return id;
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
}