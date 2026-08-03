package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class CreateCompressionExperimentRequest {

    @NotBlank(message = "experimentName cannot be blank")
    private String experimentName;
    private String description;
    @NotNull(message = "baseModelVersionId cannot be null")
    private Long baseModelVersionId;
    private Long compressedModelVersionId;
    private Long beforeBatchTaskId;
    private Long afterBatchTaskId;
    @NotBlank(message = "method cannot be blank")
    private String method;
    private BigDecimal pruneRatio;
    private String quantType;
    private String status;
    private String resultSummary;

    public String getExperimentName() { return experimentName; }
    public String getDescription() { return description; }
    public Long getBaseModelVersionId() { return baseModelVersionId; }
    public Long getCompressedModelVersionId() { return compressedModelVersionId; }
    public Long getBeforeBatchTaskId() { return beforeBatchTaskId; }
    public Long getAfterBatchTaskId() { return afterBatchTaskId; }
    public String getMethod() { return method; }
    public BigDecimal getPruneRatio() { return pruneRatio; }
    public String getQuantType() { return quantType; }
    public String getStatus() { return status; }
    public String getResultSummary() { return resultSummary; }

    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setDescription(String description) { this.description = description; }
    public void setBaseModelVersionId(Long baseModelVersionId) { this.baseModelVersionId = baseModelVersionId; }
    public void setCompressedModelVersionId(Long compressedModelVersionId) { this.compressedModelVersionId = compressedModelVersionId; }
    public void setBeforeBatchTaskId(Long beforeBatchTaskId) { this.beforeBatchTaskId = beforeBatchTaskId; }
    public void setAfterBatchTaskId(Long afterBatchTaskId) { this.afterBatchTaskId = afterBatchTaskId; }
    public void setMethod(String method) { this.method = method; }
    public void setPruneRatio(BigDecimal pruneRatio) { this.pruneRatio = pruneRatio; }
    public void setQuantType(String quantType) { this.quantType = quantType; }
    public void setStatus(String status) { this.status = status; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
}
