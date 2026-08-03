package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("compression_experiment")
public class CompressionExperiment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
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
    private String errorMessage;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
    private LocalDateTime finishedTime;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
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
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getUpdatedTime() { return updatedTime; }
    public LocalDateTime getFinishedTime() { return finishedTime; }

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setDescription(String description) { this.description = description; }
    public void setBaseModelVersionId(Long baseModelVersionId) { this.baseModelVersionId = baseModelVersionId; }
    public void setCompressedModelVersionId(Long compressedModelVersionId) { this.compressedModelVersionId = compressedModelVersionId; }
    public void setBeforeBatchTaskId(Long beforeBatchTaskId) { this.beforeBatchTaskId = beforeBatchTaskId; }
    public void setAfterBatchTaskId(Long afterBatchTaskId) { this.afterBatchTaskId = afterBatchTaskId; }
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
    public void setStatus(String status) { this.status = status; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setUpdatedTime(LocalDateTime updatedTime) { this.updatedTime = updatedTime; }
    public void setFinishedTime(LocalDateTime finishedTime) { this.finishedTime = finishedTime; }
}
