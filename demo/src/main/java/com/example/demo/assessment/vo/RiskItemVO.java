package com.example.demo.assessment.vo;

public class RiskItemVO {

    private String level;
    private String message;
    private String evidence;

    public RiskItemVO() {
    }

    public RiskItemVO(String level, String message, String evidence) {
        this.level = level;
        this.message = message;
        this.evidence = evidence;
    }

    public String getLevel() { return level; }
    public String getMessage() { return message; }
    public String getEvidence() { return evidence; }

    public void setLevel(String level) { this.level = level; }
    public void setMessage(String message) { this.message = message; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
}
