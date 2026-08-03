package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("model_conversion_task")
public class ModelConversionTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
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

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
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

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setSourceModelVersionId(Long sourceModelVersionId) { this.sourceModelVersionId = sourceModelVersionId; }
    public void setOutputModelVersionId(Long outputModelVersionId) { this.outputModelVersionId = outputModelVersionId; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
    public void setConversionType(String conversionType) { this.conversionType = conversionType; }
    public void setSourceFormat(String sourceFormat) { this.sourceFormat = sourceFormat; }
    public void setTargetFormat(String targetFormat) { this.targetFormat = targetFormat; }
    public void setTargetVersionName(String targetVersionName) { this.targetVersionName = targetVersionName; }
    public void setOutputFilename(String outputFilename) { this.outputFilename = outputFilename; }
    public void setOutputRelativePath(String outputRelativePath) { this.outputRelativePath = outputRelativePath; }
    public void setCommandTemplate(String commandTemplate) { this.commandTemplate = commandTemplate; }
    public void setActualCommand(String actualCommand) { this.actualCommand = actualCommand; }
    public void setWorkingDir(String workingDir) { this.workingDir = workingDir; }
    public void setExitCode(Integer exitCode) { this.exitCode = exitCode; }
    public void setStdout(String stdout) { this.stdout = stdout; }
    public void setStderr(String stderr) { this.stderr = stderr; }
    public void setStatus(String status) { this.status = status; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setStartedTime(LocalDateTime startedTime) { this.startedTime = startedTime; }
    public void setFinishedTime(LocalDateTime finishedTime) { this.finishedTime = finishedTime; }
    public void setUpdatedTime(LocalDateTime updatedTime) { this.updatedTime = updatedTime; }
}
