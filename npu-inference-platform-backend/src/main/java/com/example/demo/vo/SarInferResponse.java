package com.example.demo.vo;

/**
 * SAR 图像推理返回对象。
 */
public class SarInferResponse {

    private String imageName;

    private String target;

    private Double confidence;

    private Double latencyMs;

    private String modelVersion;

    private Boolean mock;

    public SarInferResponse() {
    }

    public SarInferResponse(String imageName,
                            String target,
                            Double confidence,
                            Double latencyMs,
                            String modelVersion,
                            Boolean mock) {
        this.imageName = imageName;
        this.target = target;
        this.confidence = confidence;
        this.latencyMs = latencyMs;
        this.modelVersion = modelVersion;
        this.mock = mock;
    }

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

    public String getModelVersion() {
        return modelVersion;
    }

    public Boolean getMock() {
        return mock;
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

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    public void setMock(Boolean mock) {
        this.mock = mock;
    }
}