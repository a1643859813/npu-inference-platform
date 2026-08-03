package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CreateModelConversionTaskRequest {

    @NotNull(message = "sourceModelVersionId cannot be null")
    private Long sourceModelVersionId;

    @NotBlank(message = "conversionType cannot be blank")
    private String conversionType;

    @NotBlank(message = "targetVersionName cannot be blank")
    private String targetVersionName;

    @NotBlank(message = "outputFilename cannot be blank")
    private String outputFilename;

    private String taskName;

    public Long getSourceModelVersionId() {
        return sourceModelVersionId;
    }

    public String getConversionType() {
        return conversionType;
    }

    public String getTargetVersionName() {
        return targetVersionName;
    }

    public String getOutputFilename() {
        return outputFilename;
    }

    public String getTaskName() {
        return taskName;
    }

    public void setSourceModelVersionId(Long sourceModelVersionId) {
        this.sourceModelVersionId = sourceModelVersionId;
    }

    public void setConversionType(String conversionType) {
        this.conversionType = conversionType;
    }

    public void setTargetVersionName(String targetVersionName) {
        this.targetVersionName = targetVersionName;
    }

    public void setOutputFilename(String outputFilename) {
        this.outputFilename = outputFilename;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }
}
