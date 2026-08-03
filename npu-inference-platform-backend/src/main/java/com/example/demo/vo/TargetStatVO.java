package com.example.demo.vo;

import java.math.BigDecimal;

public class TargetStatVO {

    private String target;
    private Integer count;
    private BigDecimal avgConfidence;

    public TargetStatVO(String target, Integer count, BigDecimal avgConfidence) {
        this.target = target;
        this.count = count;
        this.avgConfidence = avgConfidence;
    }

    public String getTarget() { return target; }
    public Integer getCount() { return count; }
    public BigDecimal getAvgConfidence() { return avgConfidence; }
}
