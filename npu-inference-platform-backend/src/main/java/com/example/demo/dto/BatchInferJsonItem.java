package com.example.demo.dto;

public class BatchInferJsonItem {

    private String imageName;

    private String target;

    private Double confidence;

    private Double latencyMs;

    private Boolean success;

    private String errorMessage;

    public String getImageName() {
        return imageName;
    }

    public String getTarget() {
        return target;
    }

    public Double getConfidence() {
        return confidence;
    }

    public Double getLatencyMs() {
        return latencyMs;
    }

    public Boolean getSuccess() {
        return success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public void setTarget(String target) {
        this.target = target;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public void setLatencyMs(Double latencyMs) {
        this.latencyMs = latencyMs;
    }

    public void setSuccess(Boolean success) {
        this.success = success;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
