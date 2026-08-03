package com.example.demo.assessment.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class DeploymentReadinessAssessmentVO {

    private Long id;
    private Long modelId;
    private Long modelVersionId;
    private String assessmentName;
    private String status;
    private BigDecimal score;
    private String conclusion;
    private Long batchTaskId;
    private Long deploymentTaskId;
    private Long compressionExperimentId;
    private LocalDateTime createdTime;

    public Long getId() { return id; }
    public Long getModelId() { return modelId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getAssessmentName() { return assessmentName; }
    public String getStatus() { return status; }
    public BigDecimal getScore() { return score; }
    public String getConclusion() { return conclusion; }
    public Long getBatchTaskId() { return batchTaskId; }
    public Long getDeploymentTaskId() { return deploymentTaskId; }
    public Long getCompressionExperimentId() { return compressionExperimentId; }
    public LocalDateTime getCreatedTime() { return createdTime; }

    public void setId(Long id) { this.id = id; }
    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setAssessmentName(String assessmentName) { this.assessmentName = assessmentName; }
    public void setStatus(String status) { this.status = status; }
    public void setScore(BigDecimal score) { this.score = score; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public void setBatchTaskId(Long batchTaskId) { this.batchTaskId = batchTaskId; }
    public void setDeploymentTaskId(Long deploymentTaskId) { this.deploymentTaskId = deploymentTaskId; }
    public void setCompressionExperimentId(Long compressionExperimentId) { this.compressionExperimentId = compressionExperimentId; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
}
