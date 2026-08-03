package com.example.demo.dto;

import java.math.BigDecimal;

public class UpdateCompressionExperimentRequest {

    private String experimentName;
    private String description;
    private Long compressedModelVersionId;
    private Long beforeBatchTaskId;
    private Long afterBatchTaskId;
    private String method;
    private BigDecimal pruneRatio;
    private String quantType;
    private String status;
    private String resultSummary;
    private String errorMessage;

    public String getExperimentName() { return experimentName; }
    public String getDescription() { return description; }
    public Long getCompressedModelVersionId() { return compressedModelVersionId; }
    public Long getBeforeBatchTaskId() { return beforeBatchTaskId; }
    public Long getAfterBatchTaskId() { return afterBatchTaskId; }
    public String getMethod() { return method; }
    public BigDecimal getPruneRatio() { return pruneRatio; }
    public String getQuantType() { return quantType; }
    public String getStatus() { return status; }
    public String getResultSummary() { return resultSummary; }
    public String getErrorMessage() { return errorMessage; }

    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setDescription(String description) { this.description = description; }
    public void setCompressedModelVersionId(Long compressedModelVersionId) { this.compressedModelVersionId = compressedModelVersionId; }
    public void setBeforeBatchTaskId(Long beforeBatchTaskId) { this.beforeBatchTaskId = beforeBatchTaskId; }
    public void setAfterBatchTaskId(Long afterBatchTaskId) { this.afterBatchTaskId = afterBatchTaskId; }
    public void setMethod(String method) { this.method = method; }
    public void setPruneRatio(BigDecimal pruneRatio) { this.pruneRatio = pruneRatio; }
    public void setQuantType(String quantType) { this.quantType = quantType; }
    public void setStatus(String status) { this.status = status; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
