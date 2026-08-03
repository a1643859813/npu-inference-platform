package com.example.demo.assessment.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class DeploymentReadinessReportVO {

    private Long assessmentId;
    private Long modelId;
    private String modelName;
    private Long selectedModelVersionId;
    private String selectedModelVersion;
    private String selectedModelFormat;
    private String status;
    private BigDecimal score;
    private String conclusion;

    private Boolean hasHxnnVersion;
    private Boolean selectedVersionCanDeploy;
    private List<ModelVersionEvidenceVO> modelVersions;

    private Boolean hasSuccessfulConversion;
    private Long latestConversionTaskId;
    private String latestConversionStatus;
    private String conversionSummary;

    private Boolean hasSuccessfulDeploymentTask;
    private Long latestDeploymentTaskId;
    private String latestDeploymentStatus;
    private String deploymentSummary;

    private Boolean hasBatchInference;
    private Long latestBatchTaskId;
    private String latestBatchStatus;
    private Integer totalCount;
    private Integer successCount;
    private Integer failedCount;
    private BigDecimal successRate;
    private BigDecimal avgLatencyMs;
    private BigDecimal p95LatencyMs;
    private BigDecimal avgConfidence;
    private Map<String, Integer> targetDistribution;
    private List<LowConfidenceItemVO> lowConfidenceItems;
    private List<FailedInferenceItemVO> failedItems;

    private Boolean hasCompressionExperiment;
    private Long latestCompressionExperimentId;
    private String compressionMethod;
    private BigDecimal compressionRate;
    private BigDecimal accuracyDrop;
    private BigDecimal latencySpeedup;
    private String compressionConclusion;

    private List<RiskItemVO> risks;
    private List<String> missingItems;
    private List<String> recommendations;
    private List<String> evidenceRefs;

    public Long getAssessmentId() { return assessmentId; }
    public Long getModelId() { return modelId; }
    public String getModelName() { return modelName; }
    public Long getSelectedModelVersionId() { return selectedModelVersionId; }
    public String getSelectedModelVersion() { return selectedModelVersion; }
    public String getSelectedModelFormat() { return selectedModelFormat; }
    public String getStatus() { return status; }
    public BigDecimal getScore() { return score; }
    public String getConclusion() { return conclusion; }
    public Boolean getHasHxnnVersion() { return hasHxnnVersion; }
    public Boolean getSelectedVersionCanDeploy() { return selectedVersionCanDeploy; }
    public List<ModelVersionEvidenceVO> getModelVersions() { return modelVersions; }
    public Boolean getHasSuccessfulConversion() { return hasSuccessfulConversion; }
    public Long getLatestConversionTaskId() { return latestConversionTaskId; }
    public String getLatestConversionStatus() { return latestConversionStatus; }
    public String getConversionSummary() { return conversionSummary; }
    public Boolean getHasSuccessfulDeploymentTask() { return hasSuccessfulDeploymentTask; }
    public Long getLatestDeploymentTaskId() { return latestDeploymentTaskId; }
    public String getLatestDeploymentStatus() { return latestDeploymentStatus; }
    public String getDeploymentSummary() { return deploymentSummary; }
    public Boolean getHasBatchInference() { return hasBatchInference; }
    public Long getLatestBatchTaskId() { return latestBatchTaskId; }
    public String getLatestBatchStatus() { return latestBatchStatus; }
    public Integer getTotalCount() { return totalCount; }
    public Integer getSuccessCount() { return successCount; }
    public Integer getFailedCount() { return failedCount; }
    public BigDecimal getSuccessRate() { return successRate; }
    public BigDecimal getAvgLatencyMs() { return avgLatencyMs; }
    public BigDecimal getP95LatencyMs() { return p95LatencyMs; }
    public BigDecimal getAvgConfidence() { return avgConfidence; }
    public Map<String, Integer> getTargetDistribution() { return targetDistribution; }
    public List<LowConfidenceItemVO> getLowConfidenceItems() { return lowConfidenceItems; }
    public List<FailedInferenceItemVO> getFailedItems() { return failedItems; }
    public Boolean getHasCompressionExperiment() { return hasCompressionExperiment; }
    public Long getLatestCompressionExperimentId() { return latestCompressionExperimentId; }
    public String getCompressionMethod() { return compressionMethod; }
    public BigDecimal getCompressionRate() { return compressionRate; }
    public BigDecimal getAccuracyDrop() { return accuracyDrop; }
    public BigDecimal getLatencySpeedup() { return latencySpeedup; }
    public String getCompressionConclusion() { return compressionConclusion; }
    public List<RiskItemVO> getRisks() { return risks; }
    public List<String> getMissingItems() { return missingItems; }
    public List<String> getRecommendations() { return recommendations; }
    public List<String> getEvidenceRefs() { return evidenceRefs; }

    public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
    public void setModelId(Long modelId) { this.modelId = modelId; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public void setSelectedModelVersionId(Long selectedModelVersionId) { this.selectedModelVersionId = selectedModelVersionId; }
    public void setSelectedModelVersion(String selectedModelVersion) { this.selectedModelVersion = selectedModelVersion; }
    public void setSelectedModelFormat(String selectedModelFormat) { this.selectedModelFormat = selectedModelFormat; }
    public void setStatus(String status) { this.status = status; }
    public void setScore(BigDecimal score) { this.score = score; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
    public void setHasHxnnVersion(Boolean hasHxnnVersion) { this.hasHxnnVersion = hasHxnnVersion; }
    public void setSelectedVersionCanDeploy(Boolean selectedVersionCanDeploy) { this.selectedVersionCanDeploy = selectedVersionCanDeploy; }
    public void setModelVersions(List<ModelVersionEvidenceVO> modelVersions) { this.modelVersions = modelVersions; }
    public void setHasSuccessfulConversion(Boolean hasSuccessfulConversion) { this.hasSuccessfulConversion = hasSuccessfulConversion; }
    public void setLatestConversionTaskId(Long latestConversionTaskId) { this.latestConversionTaskId = latestConversionTaskId; }
    public void setLatestConversionStatus(String latestConversionStatus) { this.latestConversionStatus = latestConversionStatus; }
    public void setConversionSummary(String conversionSummary) { this.conversionSummary = conversionSummary; }
    public void setHasSuccessfulDeploymentTask(Boolean hasSuccessfulDeploymentTask) { this.hasSuccessfulDeploymentTask = hasSuccessfulDeploymentTask; }
    public void setLatestDeploymentTaskId(Long latestDeploymentTaskId) { this.latestDeploymentTaskId = latestDeploymentTaskId; }
    public void setLatestDeploymentStatus(String latestDeploymentStatus) { this.latestDeploymentStatus = latestDeploymentStatus; }
    public void setDeploymentSummary(String deploymentSummary) { this.deploymentSummary = deploymentSummary; }
    public void setHasBatchInference(Boolean hasBatchInference) { this.hasBatchInference = hasBatchInference; }
    public void setLatestBatchTaskId(Long latestBatchTaskId) { this.latestBatchTaskId = latestBatchTaskId; }
    public void setLatestBatchStatus(String latestBatchStatus) { this.latestBatchStatus = latestBatchStatus; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public void setFailedCount(Integer failedCount) { this.failedCount = failedCount; }
    public void setSuccessRate(BigDecimal successRate) { this.successRate = successRate; }
    public void setAvgLatencyMs(BigDecimal avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public void setP95LatencyMs(BigDecimal p95LatencyMs) { this.p95LatencyMs = p95LatencyMs; }
    public void setAvgConfidence(BigDecimal avgConfidence) { this.avgConfidence = avgConfidence; }
    public void setTargetDistribution(Map<String, Integer> targetDistribution) { this.targetDistribution = targetDistribution; }
    public void setLowConfidenceItems(List<LowConfidenceItemVO> lowConfidenceItems) { this.lowConfidenceItems = lowConfidenceItems; }
    public void setFailedItems(List<FailedInferenceItemVO> failedItems) { this.failedItems = failedItems; }
    public void setHasCompressionExperiment(Boolean hasCompressionExperiment) { this.hasCompressionExperiment = hasCompressionExperiment; }
    public void setLatestCompressionExperimentId(Long latestCompressionExperimentId) { this.latestCompressionExperimentId = latestCompressionExperimentId; }
    public void setCompressionMethod(String compressionMethod) { this.compressionMethod = compressionMethod; }
    public void setCompressionRate(BigDecimal compressionRate) { this.compressionRate = compressionRate; }
    public void setAccuracyDrop(BigDecimal accuracyDrop) { this.accuracyDrop = accuracyDrop; }
    public void setLatencySpeedup(BigDecimal latencySpeedup) { this.latencySpeedup = latencySpeedup; }
    public void setCompressionConclusion(String compressionConclusion) { this.compressionConclusion = compressionConclusion; }
    public void setRisks(List<RiskItemVO> risks) { this.risks = risks; }
    public void setMissingItems(List<String> missingItems) { this.missingItems = missingItems; }
    public void setRecommendations(List<String> recommendations) { this.recommendations = recommendations; }
    public void setEvidenceRefs(List<String> evidenceRefs) { this.evidenceRefs = evidenceRefs; }
}
