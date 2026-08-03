package com.example.demo.assessment.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ModelVersionEvidenceVO {

    private Long modelVersionId;
    private String versionName;
    private String format;
    private Long fileSize;
    private BigDecimal accuracy;
    private String status;
    private LocalDateTime createdTime;

    public Long getModelVersionId() { return modelVersionId; }
    public String getVersionName() { return versionName; }
    public String getFormat() { return format; }
    public Long getFileSize() { return fileSize; }
    public BigDecimal getAccuracy() { return accuracy; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedTime() { return createdTime; }

    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setVersionName(String versionName) { this.versionName = versionName; }
    public void setFormat(String format) { this.format = format; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public void setAccuracy(BigDecimal accuracy) { this.accuracy = accuracy; }
    public void setStatus(String status) { this.status = status; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
