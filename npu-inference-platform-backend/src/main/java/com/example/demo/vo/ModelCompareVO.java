package com.example.demo.vo;

import java.math.BigDecimal;
import java.util.Map;

public class ModelCompareVO {

    private ModelVersionMetricVO baseVersionMetrics;
    private ModelVersionMetricVO compareVersionMetrics;
    private BigDecimal sizeReductionRate;
    private BigDecimal latencyReductionRate;
    private BigDecimal confidenceDrop;
    private BigDecimal accuracyDrop;
    private BigDecimal successRateDiff;
    private BigDecimal latencyDiff;
    private BigDecimal avgConfidenceDiff;
    private Map<String, Integer> targetDistributionDiff;
    private String conclusion;

    public ModelVersionMetricVO getBaseVersionMetrics() { return baseVersionMetrics; }
    public ModelVersionMetricVO getCompareVersionMetrics() { return compareVersionMetrics; }
    public BigDecimal getSizeReductionRate() { return sizeReductionRate; }
    public BigDecimal getLatencyReductionRate() { return latencyReductionRate; }
    public BigDecimal getConfidenceDrop() { return confidenceDrop; }
    public BigDecimal getAccuracyDrop() { return accuracyDrop; }
    public BigDecimal getSuccessRateDiff() { return successRateDiff; }
    public BigDecimal getLatencyDiff() { return latencyDiff; }
    public BigDecimal getAvgConfidenceDiff() { return avgConfidenceDiff; }
    public Map<String, Integer> getTargetDistributionDiff() { return targetDistributionDiff; }
    public String getConclusion() { return conclusion; }

    public void setBaseVersionMetrics(ModelVersionMetricVO baseVersionMetrics) { this.baseVersionMetrics = baseVersionMetrics; }
    public void setCompareVersionMetrics(ModelVersionMetricVO compareVersionMetrics) { this.compareVersionMetrics = compareVersionMetrics; }
    public void setSizeReductionRate(BigDecimal sizeReductionRate) { this.sizeReductionRate = sizeReductionRate; }
    public void setLatencyReductionRate(BigDecimal latencyReductionRate) { this.latencyReductionRate = latencyReductionRate; }
    public void setConfidenceDrop(BigDecimal confidenceDrop) { this.confidenceDrop = confidenceDrop; }
    public void setAccuracyDrop(BigDecimal accuracyDrop) { this.accuracyDrop = accuracyDrop; }
    public void setSuccessRateDiff(BigDecimal successRateDiff) { this.successRateDiff = successRateDiff; }
    public void setLatencyDiff(BigDecimal latencyDiff) { this.latencyDiff = latencyDiff; }
    public void setAvgConfidenceDiff(BigDecimal avgConfidenceDiff) { this.avgConfidenceDiff = avgConfidenceDiff; }
    public void setTargetDistributionDiff(Map<String, Integer> targetDistributionDiff) { this.targetDistributionDiff = targetDistributionDiff; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
}
