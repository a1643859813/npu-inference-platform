package com.example.demo.assessment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("deployment_readiness_assessment")
public class DeploymentReadinessAssessment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long modelId;
    private Long modelVersionId;
    private String assessmentName;
    private String status;
    private BigDecimal score;
    private String conclusion;
    private String riskSummary;
    private String missingItems;
    private String recommendations;
    private String evidenceJson;
    private Long batchTaskId;
    private Long deploymentTaskId;
    private Long compressionExperimentId;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getModelId() { return modelId; }
    public Long getModelVersionId() { return modelVersionId; }
    public String getAssessmentName() { return assessmentName; }
    public String getStatus() { return status; }
    public BigDecimal getScore() { return score; }
    public String getConclusion() { return conclusion; }
    public String getRiskSummary() { return riskSummary; }
    public String getMissingItems() { return missingItems; }
    public String getRecommendations() { return recommendations; }
    public String getEvidenceJson() { return evidenceJson; }
    public Long getBatchTaskId() { return batchTaskId; }
    public Long getDeploymentTaskId() { return deploymentTaskId; }
    public Long getCompressionExperimentId() { return compressionExperimentId; }
    public LocalDateTime getCreatedTime() { return createdTime; }
    public LocalDateTime getUpdatedTime() { return updatedTime; }

    public void setId(Long id) { this.id = id; }
    public void setUserId(Long userId) { this.userId = userId; }
    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setModelVersionId(Long modelVersionId) { this.modelVersionId = modelVersionId; }
    public void setAssessmentName(String assessmentName) { this.assessmentName = assessmentName; }
    public void setStatus(String status) { this.status = status; }
    public void setScore(BigDecimal score) { this.score = score; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public void setRiskSummary(String riskSummary) { this.riskSummary = riskSummary; }
    public void setMissingItems(String missingItems) { this.missingItems = missingItems; }
    public void setRecommendations(String recommendations) { this.recommendations = recommendations; }
    public void setEvidenceJson(String evidenceJson) { this.evidenceJson = evidenceJson; }
    public void setBatchTaskId(Long batchTaskId) { this.batchTaskId = batchTaskId; }
    public void setDeploymentTaskId(Long deploymentTaskId) { this.deploymentTaskId = deploymentTaskId; }
    public void setCompressionExperimentId(Long compressionExperimentId) { this.compressionExperimentId = compressionExperimentId; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }
    public void setUpdatedTime(LocalDateTime updatedTime) { this.updatedTime = updatedTime; }
}
