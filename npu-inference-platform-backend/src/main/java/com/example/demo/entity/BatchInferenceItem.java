package com.example.demo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("batch_inference_item")
public class BatchInferenceItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long batchTaskId;

    private Long userId;

    private String inputFilename;

    private String target;

    private BigDecimal confidence;

    private BigDecimal latencyMs;

    private Boolean success;

    private String status;

    private String errorMessage;

    private LocalDateTime createdTime;

    public Long getId() {
        return id;
    }

    public Long getBatchTaskId() {
        return batchTaskId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getInputFilename() {
        return inputFilename;
    }

    public String getTarget() {
        return target;
    }

    public BigDecimal getConfidence() {
        return confidence;
    }

    public BigDecimal getLatencyMs() {
        return latencyMs;
    }

    public Boolean getSuccess() {
        return success;
    }

    public String getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setBatchTaskId(Long batchTaskId) {
        this.batchTaskId = batchTaskId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setInputFilename(String inputFilename) {
        this.inputFilename = inputFilename;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public void setConfidence(BigDecimal confidence) {
        this.confidence = confidence;
    }

    public void setLatencyMs(BigDecimal latencyMs) {
        this.latencyMs = latencyMs;
    }

    public void setSuccess(Boolean success) {
        this.success = success;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void setCreatedTime(LocalDateTime createdTime) {
        this.createdTime = createdTime;
    }
}
