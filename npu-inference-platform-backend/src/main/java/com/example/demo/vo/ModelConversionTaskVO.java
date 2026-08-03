package com.example.demo.vo;

import java.time.LocalDateTime;

public class ModelConversionTaskVO {

    private Long id;
    private Long modelId;
    private Long sourceModelVersionId;
    private Long outputModelVersionId;
    private String taskName;
    private String conversionType;
    private String sourceFormat;
    private String targetFormat;
    private String targetVersionName;
    private String outputFilename;
    private String outputRelativePath;
    private String commandTemplate;
    private String actualCommand;
    private String workingDir;
    private Integer exitCode;
    private String stdout;
    private String stderr;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;
    private LocalDateTime startedTime;
    private LocalDateTime finishedTime;
    private LocalDateTime updatedTime;

    public ModelConversionTaskVO(Long id, Long modelId, Long sourceModelVersionId,
                                 Long outputModelVersionId, String taskName,
                                 String conversionType, String sourceFormat,
                                 String targetFormat, String targetVersionName,
                                 String outputFilename, String outputRelativePath,
                                 String commandTemplate, String actualCommand,
                                 String workingDir, Integer exitCode, String stdout,
                                 String stderr, String status, String errorMessage,
                                 LocalDateTime createdTime, LocalDateTime startedTime,
                                 LocalDateTime finishedTime, LocalDateTime updatedTime) {
        this.id = id;
        this.modelId = modelId;
        this.sourceModelVersionId = sourceModelVersionId;
        this.outputModelVersionId = outputModelVersionId;
        this.taskName = taskName;
        this.conversionType = conversionType;
        this.sourceFormat = sourceFormat;
        this.targetFormat = targetFormat;
        this.targetVersionName = targetVersionName;
        this.outputFilename = outputFilename;
        this.outputRelativePath = outputRelativePath;
        this.commandTemplate = commandTemplate;
        this.actualCommand = actualCommand;
        this.workingDir = workingDir;
        this.exitCode = exitCode;
        this.stdout = stdout;
        this.stderr = stderr;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
        this.startedTime = startedTime;
        this.finishedTime = finishedTime;
        this.updatedTime = updatedTime;
    }

    public Long getId() { return id; }
    public Long getModelId() { return modelId; }
    public Long getSourceModelVersionId() { return sourceModelVersionId; }
    public Long getOutputModelVersionId() { return outputModelVersionId; }
    public String getTaskName() { return taskName; }
    public String getConversionType() { return conversionType; }
    public String getSourceFormat() { return sourceFormat; }
    public String getTargetFormat() { return targetFormat; }
    public String getTargetVersionName() { return targetVersionName; }
    public String getOutputFilename() { return outputFilename; }
    public String getOutputRelativePath() { return outputRelativePath; }
    public String getCommandTemplate() { return commandTemplate; }
    public String getActualCommand() { return actualCommand; }
    public String getWorkingDir() { return workingDir; }
    public Integer getExitCode() { return exitCode; }
    public String getStdout() { return stdout; }
    public String getStderr() { return stderr; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getStartedTime() { return startedTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
    public LocalDateTime getUpdatedTime() { return updatedTime; }
}
