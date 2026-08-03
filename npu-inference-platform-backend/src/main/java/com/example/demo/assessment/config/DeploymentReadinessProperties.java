package com.example.demo.assessment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "deployment-readiness")
public class DeploymentReadinessProperties {

    private boolean enabled = true;
    private BigDecimal minSuccessRate = new BigDecimal("0.95");
    private BigDecimal maxAvgLatencyMs = new BigDecimal("20");
    private BigDecimal minAvgConfidence = new BigDecimal("0.80");
    private BigDecimal maxAccuracyDrop = new BigDecimal("0.03");
    private boolean requireHxnnVersion = true;
    private boolean requireSuccessfulBatchInference = true;
    private boolean requireSuccessfulDeploymentTask = false;

    public boolean isEnabled() { return enabled; }
    public BigDecimal getMinSuccessRate() { return minSuccessRate; }
    public BigDecimal getMaxAvgLatencyMs() { return maxAvgLatencyMs; }
    public BigDecimal getMinAvgConfidence() { return minAvgConfidence; }
    public BigDecimal getMaxAccuracyDrop() { return maxAccuracyDrop; }
    public boolean isRequireHxnnVersion() { return requireHxnnVersion; }
    public boolean isRequireSuccessfulBatchInference() { return requireSuccessfulBatchInference; }
    public boolean isRequireSuccessfulDeploymentTask() { return requireSuccessfulDeploymentTask; }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public void setMinSuccessRate(BigDecimal minSuccessRate) { this.minSuccessRate = minSuccessRate; }
    public void setMaxAvgLatencyMs(BigDecimal maxAvgLatencyMs) { this.maxAvgLatencyMs = maxAvgLatencyMs; }
    public void setMinAvgConfidence(BigDecimal minAvgConfidence) { this.minAvgConfidence = minAvgConfidence; }
    public void setMaxAccuracyDrop(BigDecimal maxAccuracyDrop) { this.maxAccuracyDrop = maxAccuracyDrop; }
    public void setRequireHxnnVersion(boolean requireHxnnVersion) { this.requireHxnnVersion = requireHxnnVersion; }
    public void setRequireSuccessfulBatchInference(boolean requireSuccessfulBatchInference) { this.requireSuccessfulBatchInference = requireSuccessfulBatchInference; }
    public void setRequireSuccessfulDeploymentTask(boolean requireSuccessfulDeploymentTask) { this.requireSuccessfulDeploymentTask = requireSuccessfulDeploymentTask; }
}
