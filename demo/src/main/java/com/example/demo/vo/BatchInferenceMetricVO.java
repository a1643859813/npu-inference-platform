package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class BatchInferenceMetricVO {

    private Long batchTaskId;
    private Long modelId;
    private Long modelVersionId;
    private String taskName;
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
    private String status;
    private LocalDateTime createdTime;
    private LocalDateTime finishedTime;

    public Long getBatchTaskId() { return batchTaskId; }
    public Long getModelId() { return modelId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getTaskName() { return taskName; }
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
    public String getStatus() { return status; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }

    public void setBatchTaskId(Long batchTaskId) { this.batchTaskId = batchTaskId; }
    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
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
    public void setStatus(String status) { this.status = status; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setFinishedTime(LocalDateTime finishedTime) { this.finishedTime = finishedTime; }
}
