package com.example.demo.assessment.vo;

import java.math.BigDecimal;

public class LowConfidenceItemVO {

    private Long itemId;
    private String inputFilename;
    private String target;
    private BigDecimal confidence;

    public Long getItemId() { return itemId; }
    public String getInputFilename() { return inputFilename; }
    public String getTarget() { return target; }
    public BigDecimal getConfidence() { return confidence; }

    public void setItemId(Long itemId) { this.itemId = itemId; }
    public void setInputFilename(String inputFilename) { this.inputFilename = inputFilename; }
    public void setTarget(String target) { this.target = target; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
}
