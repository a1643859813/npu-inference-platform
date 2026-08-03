package com.example.demo.agent.vo;

import java.math.BigDecimal;

public class CompressionExperimentSummaryVO {

    private Long experimentId;
    private String experimentName;
    private String method;
    private BigDecimal pruneRatio;
    private String quantType;
    private BigDecimal originalSizeMb;
    private BigDecimal compressedSizeMb;
    private BigDecimal compressionRate;
    private BigDecimal accuracyBefore;
    private BigDecimal accuracyAfter;
    private BigDecimal accuracyDrop;
    private BigDecimal latencyBeforeMs;
    private BigDecimal latencyAfterMs;
    private BigDecimal latencySpeedup;
    private String conclusion;

    public Long getExperimentId() { return experimentId; }
    public String getExperimentName() { return experimentName; }
    public String getMethod() { return method; }
    public BigDecimal getPruneRatio() { return pruneRatio; }
    public String getQuantType() { return quantType; }
    public BigDecimal getOriginalSizeMb() { return originalSizeMb; }
    public BigDecimal getCompressedSizeMb() { return compressedSizeMb; }
    public BigDecimal getCompressionRate() { return compressionRate; }
    public BigDecimal getAccuracyBefore() { return accuracyBefore; }
    public BigDecimal getAccuracyAfter() { return accuracyAfter; }
    public BigDecimal getAccuracyDrop() { return accuracyDrop; }
    public BigDecimal getLatencyBeforeMs() { return latencyBeforeMs; }
    public BigDecimal getLatencyAfterMs() { return latencyAfterMs; }
    public BigDecimal getLatencySpeedup() { return latencySpeedup; }
    public String getConclusion() { return conclusion; }

    public void setExperimentId(Long experimentId) { this.experimentId = experimentId; }
    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setMethod(String method) { this.method = method; }
    public void setPruneRatio(BigDecimal pruneRatio) { this.pruneRatio = pruneRatio; }
    public void setQuantType(String quantType) { this.quantType = quantType; }
    public void setOriginalSizeMb(BigDecimal originalSizeMb) { this.originalSizeMb = originalSizeMb; }
    public void setCompressedSizeMb(BigDecimal compressedSizeMb) { this.compressedSizeMb = compressedSizeMb; }
    public void setCompressionRate(BigDecimal compressionRate) { this.compressionRate = compressionRate; }
    public void setAccuracyBefore(BigDecimal accuracyBefore) { this.accuracyBefore = accuracyBefore; }
    public void setAccuracyAfter(BigDecimal accuracyAfter) { this.accuracyAfter = accuracyAfter; }
    public void setAccuracyDrop(BigDecimal accuracyDrop) { this.accuracyDrop = accuracyDrop; }
    public void setLatencyBeforeMs(BigDecimal latencyBeforeMs) { this.latencyBeforeMs = latencyBeforeMs; }
    public void setLatencyAfterMs(BigDecimal latencyAfterMs) { this.latencyAfterMs = latencyAfterMs; }
    public void setLatencySpeedup(BigDecimal latencySpeedup) { this.latencySpeedup = latencySpeedup; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
}
