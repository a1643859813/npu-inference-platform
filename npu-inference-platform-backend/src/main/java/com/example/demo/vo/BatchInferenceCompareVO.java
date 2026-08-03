package com.example.demo.vo;

import java.math.BigDecimal;
import java.util.Map;

public class BatchInferenceCompareVO {

    private BatchInferenceMetricVO baseBatchMetrics;
    private BatchInferenceMetricVO compareBatchMetrics;
    private BigDecimal latencyDiff;
    private BigDecimal successRateDiff;
    private BigDecimal avgConfidenceDiff;
    private Map<String, Integer> targetDistributionDiff;
    private String conclusion;

    public BatchInferenceMetricVO getBaseBatchMetrics() { return baseBatchMetrics; }
    public BatchInferenceMetricVO getCompareBatchMetrics() { return compareBatchMetrics; }
    public BigDecimal getLatencyDiff() { return latencyDiff; }
    public BigDecimal getSuccessRateDiff() { return successRateDiff; }
    public BigDecimal getAvgConfidenceDiff() { return avgConfidenceDiff; }
    public Map<String, Integer> getTargetDistributionDiff() { return targetDistributionDiff; }
    public String getConclusion() { return conclusion; }

    public void setBaseBatchMetrics(BatchInferenceMetricVO baseBatchMetrics) { this.baseBatchMetrics = baseBatchMetrics; }
    public void setCompareBatchMetrics(BatchInferenceMetricVO compareBatchMetrics) { this.compareBatchMetrics = compareBatchMetrics; }
    public void setLatencyDiff(BigDecimal latencyDiff) { this.latencyDiff = latencyDiff; }
    public void setSuccessRateDiff(BigDecimal successRateDiff) { this.successRateDiff = successRateDiff; }
    public void setAvgConfidenceDiff(BigDecimal avgConfidenceDiff) { this.avgConfidenceDiff = avgConfidenceDiff; }
    public void setTargetDistributionDiff(Map<String, Integer> targetDistributionDiff) { this.targetDistributionDiff = targetDistributionDiff; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
}
