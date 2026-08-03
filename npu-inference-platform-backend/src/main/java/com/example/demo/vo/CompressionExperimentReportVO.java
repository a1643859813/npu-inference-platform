package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CompressionExperimentReportVO {

    private Long id;
    private String experimentName;
    private String description;
    private Long baseModelVersionId;
    private Long compressedModelVersionId;
    private Long beforeBatchTaskId;
    private Long afterBatchTaskId;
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
    private String status;
    private String resultSummary;
    private String autoConclusion;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
    private LocalDateTime finishedTime;

    public CompressionExperimentReportVO(Long id, String experimentName, String description,
                                         Long baseModelVersionId, Long compressedModelVersionId,
                                         Long beforeBatchTaskId, Long afterBatchTaskId,
                                         String method, BigDecimal pruneRatio, String quantType,
                                         BigDecimal originalSizeMb, BigDecimal compressedSizeMb,
                                         BigDecimal compressionRate, BigDecimal accuracyBefore,
                                         BigDecimal accuracyAfter, BigDecimal accuracyDrop,
                                         BigDecimal latencyBeforeMs, BigDecimal latencyAfterMs,
                                         BigDecimal latencySpeedup, String status,
                                         String resultSummary, String autoConclusion,
                                         LocalDateTime createdTime, LocalDateTime updatedTime,
                                         LocalDateTime finishedTime) {
        this.id = id;
        this.experimentName = experimentName;
        this.description = description;
        this.baseModelVersionId = baseModelVersionId;
        this.compressedModelVersionId = compressedModelVersionId;
        this.beforeBatchTaskId = beforeBatchTaskId;
        this.afterBatchTaskId = afterBatchTaskId;
        this.method = method;
        this.pruneRatio = pruneRatio;
        this.quantType = quantType;
        this.originalSizeMb = originalSizeMb;
        this.compressedSizeMb = compressedSizeMb;
        this.compressionRate = compressionRate;
        this.accuracyBefore = accuracyBefore;
        this.accuracyAfter = accuracyAfter;
        this.accuracyDrop = accuracyDrop;
        this.latencyBeforeMs = latencyBeforeMs;
        this.latencyAfterMs = latencyAfterMs;
        this.latencySpeedup = latencySpeedup;
        this.status = status;
        this.resultSummary = resultSummary;
        this.autoConclusion = autoConclusion;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
        this.finishedTime = finishedTime;
    }

    public Long getId() { return id; }
    public String getExperimentName() { return experimentName; }
    public String getDescription() { return description; }
    public Long getBaseModelVersionId() { return baseModelVersionId; }
    public Long getCompressedModelVersionId() { return compressedModelVersionId; }
    public Long getBeforeBatchTaskId() { return beforeBatchTaskId; }
    public Long getAfterBatchTaskId() { return afterBatchTaskId; }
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
    public String getStatus() { return status; }
    public String getResultSummary() { return resultSummary; }
    public String getAutoConclusion() { return autoConclusion; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getUpdatedTime() { return updatedTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }
}
