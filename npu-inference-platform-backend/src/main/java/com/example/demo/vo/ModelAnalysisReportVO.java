package com.example.demo.vo;

import java.util.List;
import java.util.Map;

public class ModelAnalysisReportVO {

    private Map<String, Object> modelInfo;
    private List<ModelVersionMetricVO> versions;
    private List<Map<String, Object>> latestConversionTasks;
    private List<Map<String, Object>> latestDeploymentTasks;
    private List<BatchInferenceMetricVO> latestBatchInferenceTasks;
    private List<Map<String, Object>> latestCompressionExperiments;
    private ModelVersionMetricVO bestLatencyVersion;
    private ModelVersionMetricVO bestConfidenceVersion;
    private ModelVersionMetricVO smallestVersion;
    private ModelVersionMetricVO recommendedVersion;
    private String conclusion;

    public Map<String, Object> getModelInfo() { return modelInfo; }
    public List<ModelVersionMetricVO> getVersions() { return versions; }
    public List<Map<String, Object>> getLatestConversionTasks() { return latestConversionTasks; }
    public List<Map<String, Object>> getLatestDeploymentTasks() { return latestDeploymentTasks; }
    public List<BatchInferenceMetricVO> getLatestBatchInferenceTasks() { return latestBatchInferenceTasks; }
    public List<Map<String, Object>> getLatestCompressionExperiments() { return latestCompressionExperiments; }
    public ModelVersionMetricVO getBestLatencyVersion() { return bestLatencyVersion; }
    public ModelVersionMetricVO getBestConfidenceVersion() { return bestConfidenceVersion; }
    public ModelVersionMetricVO getSmallestVersion() { return smallestVersion; }
    public ModelVersionMetricVO getRecommendedVersion() { return recommendedVersion; }
    public String getConclusion() { return conclusion; }

    public void setModelInfo(Map<String, Object> modelInfo) { this.modelInfo = modelInfo; }
    public void setVersions(List<ModelVersionMetricVO> versions) { this.versions = versions; }
    public void setLatestConversionTasks(List<Map<String, Object>> latestConversionTasks) { this.latestConversionTasks = latestConversionTasks; }
    public void setLatestDeploymentTasks(List<Map<String, Object>> latestDeploymentTasks) { this.latestDeploymentTasks = latestDeploymentTasks; }
    public void setLatestBatchInferenceTasks(List<BatchInferenceMetricVO> latestBatchInferenceTasks) { this.latestBatchInferenceTasks = latestBatchInferenceTasks; }
    public void setLatestCompressionExperiments(List<Map<String, Object>> latestCompressionExperiments) { this.latestCompressionExperiments = latestCompressionExperiments; }
    public void setBestLatencyVersion(ModelVersionMetricVO bestLatencyVersion) { this.bestLatencyVersion = bestLatencyVersion; }
    public void setBestConfidenceVersion(ModelVersionMetricVO bestConfidenceVersion) { this.bestConfidenceVersion = bestConfidenceVersion; }
    public void setSmallestVersion(ModelVersionMetricVO smallestVersion) { this.smallestVersion = smallestVersion; }
    public void setRecommendedVersion(ModelVersionMetricVO recommendedVersion) { this.recommendedVersion = recommendedVersion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }
}
