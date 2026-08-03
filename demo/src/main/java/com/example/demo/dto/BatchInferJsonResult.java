package com.example.demo.dto;

import java.util.List;

public class BatchInferJsonResult {

    private String modelVersion;

    private Integer total;

    private Integer success;

    private Integer failed;

    private Double avgLatencyMs;

    private List<BatchInferJsonItem> items;

    public String getModelVersion() {
        return modelVersion;
    }

    public Integer getTotal() {
        return total;
    }

    public Integer getSuccess() {
        return success;
    }

    public Integer getFailed() {
        return failed;
    }

    public Double getAvgLatencyMs() {
        return avgLatencyMs;
    }

    public List<BatchInferJsonItem> getItems() {
        return items;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public void setSuccess(Integer success) {
        this.success = success;
    }

    public void setFailed(Integer failed) {
        this.failed = failed;
    }

    public void setAvgLatencyMs(Double avgLatencyMs) {
        this.avgLatencyMs = avgLatencyMs;
    }

    public void setItems(List<BatchInferJsonItem> items) {
        this.items = items;
    }
}
