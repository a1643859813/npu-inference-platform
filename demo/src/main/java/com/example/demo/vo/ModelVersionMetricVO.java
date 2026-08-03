package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class ModelVersionMetricVO {

    private Long modelId;
    private Long modelVersionId;
    private String versionName;
    private String format;
    private Long fileSize;
    private BigDecimal fileSizeMb;
    private BigDecimal accuracy;
    private String status;
    private LocalDateTime createdTime;
    private Long latestBatchTaskId;
    private Integer totalCount;
    private Integer successCount;
    private Integer failedCount;
    private BigDecimal successRate;
    private BigDecimal avgLatencyMs;
    private BigDecimal p95LatencyMs;
    private BigDecimal avgConfidence;
    private BigDecimal minConfidence;
    private BigDecimal maxConfidence;
    private List<TargetStatVO> targetStats;
    private String metricsMessage;

    public Long getModelId() { return modelId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getVersionName() { return versionName; }
    public String getFormat() { return format; }
    public Long getFileSize() { return fileSize; }
    public BigDecimal getFileSizeMb() { return fileSizeMb; }
    public BigDecimal getAccuracy() { return accuracy; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public Long getLatestBatchTaskId() { return latestBatchTaskId; }
    public Integer getTotalCount() { return totalCount; }
    public Integer getSuccessCount() { return successCount; }
    public Integer getFailedCount() { return failedCount; }
    public BigDecimal getSuccessRate() { return successRate; }
    public BigDecimal getAvgLatencyMs() { return avgLatencyMs; }
    public BigDecimal getP95LatencyMs() { return p95LatencyMs; }
    public BigDecimal getAvgConfidence() { return avgConfidence; }
    public BigDecimal getMinConfidence() { return minConfidence; }
    public BigDecimal getMaxConfidence() { return maxConfidence; }
    public List<TargetStatVO> getTargetStats() { return targetStats; }
    public String getMetricsMessage() { return metricsMessage; }

    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setVersionName(String versionName) { this.versionName = versionName; }
    public void setFormat(String format) { this.format = format; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public void setFileSizeMb(BigDecimal fileSizeMb) { this.fileSizeMb = fileSizeMb; }
    public void setAccuracy(BigDecimal accuracy) { this.accuracy = accuracy; }
    public void setStatus(String status) { this.status = status; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setLatestBatchTaskId(Long latestBatchTaskId) { this.latestBatchTaskId = latestBatchTaskId; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public void setFailedCount(Integer failedCount) { this.failedCount = failedCount; }
    public void setSuccessRate(BigDecimal successRate) { this.successRate = successRate; }
    public void setAvgLatencyMs(BigDecimal avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public void setP95LatencyMs(BigDecimal p95LatencyMs) { this.p95LatencyMs = p95LatencyMs; }
    public void setAvgConfidence(BigDecimal avgConfidence) { this.avgConfidence = avgConfidence; }
    public void setMinConfidence(BigDecimal minConfidence) { this.minConfidence = minConfidence; }
    public void setMaxConfidence(BigDecimal maxConfidence) { this.maxConfidence = maxConfidence; }
    public void setTargetStats(List<TargetStatVO> targetStats) { this.targetStats = targetStats; }
    public void setMetricsMessage(String metricsMessage) { this.metricsMessage = metricsMessage; }
}
