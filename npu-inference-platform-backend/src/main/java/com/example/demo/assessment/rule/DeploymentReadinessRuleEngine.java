package com.example.demo.assessment.rule;

import com.example.demo.assessment.config.DeploymentReadinessProperties;
import com.example.demo.assessment.enums.AssessmentRiskLevel;
import com.example.demo.assessment.enums.DeploymentReadinessStatus;
import com.example.demo.assessment.vo.DeploymentReadinessReportVO;
import com.example.demo.assessment.vo.RiskItemVO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Component
public class DeploymentReadinessRuleEngine {

    private final DeploymentReadinessProperties properties;

    public DeploymentReadinessRuleEngine(DeploymentReadinessProperties properties) {
        this.properties = properties;
    }

    public DeploymentReadinessReportVO evaluate(DeploymentReadinessReportVO report) {
        BigDecimal score = new BigDecimal("100.00");
        List<RiskItemVO> risks = new ArrayList<>();
        List<String> missingItems = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        List<String> evidenceRefs = new ArrayList<>();

        if (report.getModelVersions() == null || report.getModelVersions().isEmpty()) {
            report.setStatus(DeploymentReadinessStatus.UNKNOWN.name());
            report.setScore(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            report.setConclusion("Current model has no version data, so deployment readiness cannot be judged reliably.");
            report.setRisks(List.of(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "No model version data found.", null)));
            report.setMissingItems(List.of("Create or upload at least one model version."));
            report.setRecommendations(List.of("Upload the source model and complete ONNX/HXNN conversion before deployment assessment."));
            report.setEvidenceRefs(List.of());
            return report;
        }

        if (report.getSelectedModelVersionId() != null && !Boolean.TRUE.equals(report.getSelectedVersionCanDeploy())) {
            score = score.subtract(new BigDecimal("25"));
            risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "Selected model version is not HXNN and cannot be directly deployed to the board.", "modelVersionId=" + report.getSelectedModelVersionId()));
            missingItems.add("Convert the selected model version to HXNN, or choose an existing HXNN version.");
            recommendations.add("Use an HXNN model version for NPU board deployment readiness assessment.");
        } else if (Boolean.TRUE.equals(report.getHasHxnnVersion())) {
            evidenceRefs.add("HXNN model version exists and can be used by the board-side NPU runtime.");
        } else if (properties.isRequireHxnnVersion()) {
            score = score.subtract(new BigDecimal("25"));
            risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "No deployable HXNN model version exists.", null));
            missingItems.add("Complete ONNX to HXNN conversion.");
            recommendations.add("Generate an HXNN model version before board-side deployment.");
        }

        if ("FAILED".equalsIgnoreCase(report.getLatestConversionStatus())) {
            score = score.subtract(new BigDecimal("20"));
            risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "Latest model conversion task failed.", "conversionTaskId=" + report.getLatestConversionTaskId()));
            recommendations.add("Check conversion logs, operator compatibility, input shape, and source/target formats.");
        } else if (Boolean.TRUE.equals(report.getHasSuccessfulConversion())) {
            evidenceRefs.add("Latest successful conversion task is available: conversionTaskId=" + report.getLatestConversionTaskId());
        }

        if (Boolean.FALSE.equals(report.getHasBatchInference())) {
            if (properties.isRequireSuccessfulBatchInference()) {
                score = score.subtract(new BigDecimal("25"));
                risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "No batch inference validation exists.", null));
                missingItems.add("Run a batch inference validation task.");
            }
            recommendations.add("Run batch inference before deployment so stability, latency, and confidence can be evaluated.");
        } else {
            evidenceRefs.add("Latest batch inference task: batchTaskId=" + report.getLatestBatchTaskId());
            if (report.getSuccessRate() != null && report.getSuccessRate().compareTo(properties.getMinSuccessRate()) < 0) {
                score = score.subtract(new BigDecimal("20"));
                risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "Batch inference success rate is below threshold.", "successRate=" + report.getSuccessRate()));
            }
            if (report.getAvgLatencyMs() != null && report.getAvgLatencyMs().compareTo(properties.getMaxAvgLatencyMs()) > 0) {
                score = score.subtract(new BigDecimal("10"));
                risks.add(new RiskItemVO(AssessmentRiskLevel.MEDIUM.name(), "Average inference latency is above threshold.", "avgLatencyMs=" + report.getAvgLatencyMs()));
            }
            if (report.getAvgConfidence() != null && report.getAvgConfidence().compareTo(properties.getMinAvgConfidence()) < 0) {
                score = score.subtract(new BigDecimal("10"));
                risks.add(new RiskItemVO(AssessmentRiskLevel.MEDIUM.name(), "Average confidence is below threshold.", "avgConfidence=" + report.getAvgConfidence()));
            }
            if (report.getFailedItems() != null && !report.getFailedItems().isEmpty()) {
                risks.add(new RiskItemVO(AssessmentRiskLevel.MEDIUM.name(), "Some batch inference samples failed.", "failedCount=" + report.getFailedItems().size()));
                recommendations.add("Inspect failed samples, image format, image size, file path, and board-side logs.");
            }
        }

        if ("FAILED".equalsIgnoreCase(report.getLatestDeploymentStatus())) {
            score = score.subtract(new BigDecimal("15"));
            risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "Latest deployment/inference task failed.", "deploymentTaskId=" + report.getLatestDeploymentTaskId()));
            recommendations.add("Check stdout/stderr, LD_LIBRARY_PATH, model path, input path, and ELF permissions.");
        } else if (Boolean.TRUE.equals(report.getHasSuccessfulDeploymentTask())) {
            evidenceRefs.add("Successful board-side deployment/inference task exists: deploymentTaskId=" + report.getLatestDeploymentTaskId());
        } else if (properties.isRequireSuccessfulDeploymentTask()) {
            score = score.subtract(new BigDecimal("15"));
            risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "No successful deployment task exists.", null));
            missingItems.add("Run one successful single-image deployment validation.");
        }

        if (Boolean.TRUE.equals(report.getHasCompressionExperiment())) {
            evidenceRefs.add("Compression experiment exists: experimentId=" + report.getLatestCompressionExperimentId());
            if (report.getAccuracyDrop() != null && report.getAccuracyDrop().compareTo(properties.getMaxAccuracyDrop()) > 0) {
                score = score.subtract(new BigDecimal("15"));
                risks.add(new RiskItemVO(AssessmentRiskLevel.HIGH.name(), "Compression accuracy drop exceeds threshold.", "accuracyDrop=" + report.getAccuracyDrop()));
            } else if (report.getLatencySpeedup() != null && report.getAccuracyDrop() != null) {
                evidenceRefs.add("Compression result has latency speedup and acceptable accuracy drop.");
            }
        } else {
            recommendations.add("If edge-side performance still needs optimization, add pruning or quantization experiments.");
        }

        if (score.compareTo(BigDecimal.ZERO) < 0) {
            score = BigDecimal.ZERO;
        }
        score = score.setScale(2, RoundingMode.HALF_UP);
        boolean hasHighRisk = risks.stream().anyMatch(r -> AssessmentRiskLevel.HIGH.name().equals(r.getLevel()));

        if (score.compareTo(new BigDecimal("80")) >= 0 && !hasHighRisk) {
            report.setStatus(DeploymentReadinessStatus.READY.name());
            report.setConclusion("Current model satisfies deployment readiness conditions. It can enter manual confirmation or the next deployment workflow.");
        } else if (score.compareTo(new BigDecimal("60")) >= 0) {
            report.setStatus(DeploymentReadinessStatus.CAUTION.name());
            report.setConclusion("Current model satisfies part of the deployment conditions, but remaining risks should be checked before deployment.");
        } else {
            report.setStatus(DeploymentReadinessStatus.NOT_READY.name());
            report.setConclusion("Current model is not recommended for deployment until critical missing items or failed tasks are fixed.");
        }

        report.setScore(score);
        report.setRisks(risks);
        report.setMissingItems(missingItems);
        report.setRecommendations(recommendations);
        report.setEvidenceRefs(evidenceRefs);
        return report;
    }
}
