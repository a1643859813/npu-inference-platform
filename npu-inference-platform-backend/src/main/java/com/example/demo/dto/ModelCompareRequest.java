package com.example.demo.dto;

public class ModelCompareRequest {

    private Long baseVersionId;
    private Long compareVersionId;

    public Long getBaseVersionId() {
        return baseVersionId;
    }

    public Long getCompareVersionId() {
        return compareVersionId;
    }

    public void setBaseVersionId(Long baseVersionId) {
        this.baseVersionId = baseVersionId;
    }

    public void setCompareVersionId(Long compareVersionId) {
        this.compareVersionId = compareVersionId;
    }
}
