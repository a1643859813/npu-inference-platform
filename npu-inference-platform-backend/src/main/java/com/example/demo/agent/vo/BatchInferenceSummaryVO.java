package com.example.demo.agent.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class BatchInferenceSummaryVO {

    private Long taskId;
    private String taskName;
    private Integer totalCount;
    private Integer successCount;
    private Integer failedCount;
    private BigDecimal avgLatencyMs;
    private String status;
    private Map<String, Long> targetDistribution;
    private Object minConfidenceItem;
    private Object maxConfidenceItem;
    private List<?> failedItems;

    public Long getTaskId() { return taskId; }
    public String getTaskName() { return taskName; }
    public Integer getTotalCount() { return totalCount; }
    public Integer getSuccessCount() { return successCount; }
    public Integer getFailedCount() { return failedCount; }
    public BigDecimal getAvgLatencyMs() { return avgLatencyMs; }
    public String getStatus() { return status; }
    public Map<String, Long> getTargetDistribution() { return targetDistribution; }
    public Object getMinConfidenceItem() { return minConfidenceItem; }
    public Object getMaxConfidenceItem() { return maxConfidenceItem; }
    public List<?> getFailedItems() { return failedItems; }

    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public void setFailedCount(Integer failedCount) { this.failedCount = failedCount; }
    public void setAvgLatencyMs(BigDecimal avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public void setStatus(String status) { this.status = status; }
    public void setTargetDistribution(Map<String, Long> targetDistribution) { this.targetDistribution = targetDistribution; }
    public void setMinConfidenceItem(Object minConfidenceItem) { this.minConfidenceItem = minConfidenceItem; }
    public void setMaxConfidenceItem(Object maxConfidenceItem) { this.maxConfidenceItem = maxConfidenceItem; }
    public void setFailedItems(List<?> failedItems) { this.failedItems = failedItems; }
}
