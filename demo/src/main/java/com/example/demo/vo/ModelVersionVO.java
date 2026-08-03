package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型版本返回对象。
 */
public class ModelVersionVO {

    private Long id;

    private Long modelId;

    private String versionName;

    private String format;

    private String originalFilename;

    private String filePath;

    private Long fileSize;

    private BigDecimal accuracy;

    private String status;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    public ModelVersionVO(Long id,
                          Long modelId,
                          String versionName,
                          String format,
                          String originalFilename,
                          String filePath,
                          Long fileSize,
                          BigDecimal accuracy,
                          String status,
                          LocalDateTime createdTime,
                          LocalDateTime updatedTime) {
        this.id = id;
        this.modelId = modelId;
        this.versionName = versionName;
        this.format = format;
        this.originalFilename = originalFilename;
        this.filePath = filePath;
        this.fileSize = fileSize;
        this.accuracy = accuracy;
        this.status = status;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
    }

    public Long getId() {
        return id;
    }

    public Long getModelId() {
        return modelId;
    }

    public String getVersionName() {
        return versionName;
    }

    public String getFormat() {
        return format;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getFilePath() {
        return filePath;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public BigDecimal getAccuracy() {
        return accuracy;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getUpdatedTime() {
        return updatedTime;
    }
}