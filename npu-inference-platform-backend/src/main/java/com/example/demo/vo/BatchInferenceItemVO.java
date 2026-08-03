package com.example.demo.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BatchInferenceItemVO {

    private Long id;
    private Long batchTaskId;
    private String inputFilename;
    private String target;
    private BigDecimal confidence;
    private BigDecimal latencyMs;
    private Boolean success;
    private String status;
    private String errorMessage;
    private LocalDateTime createdTime;

    public BatchInferenceItemVO(Long id, Long batchTaskId, String inputFilename,
                                String target, BigDecimal confidence, BigDecimal latencyMs,
                                Boolean success, String status, String errorMessage,
                                LocalDateTime createdTime) {
        this.id = id;
        this.batchTaskId = batchTaskId;
        this.inputFilename = inputFilename;
        this.target = target;
        this.confidence = confidence;
        this.latencyMs = latencyMs;
        this.success = success;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdTime = createdTime;
    }

    public Long getId() { return id; }
    public Long getBatchTaskId() { return batchTaskId; }
    public String getInputFilename() { return inputFilename; }
    public String getTarget() { return target; }
    public BigDecimal getConfidence() { return confidence; }
    public BigDecimal getLatencyMs() { return latencyMs; }
    public Boolean getSuccess() { return success; }
    public String getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getCreatedTime() { return createdTime; }
}
