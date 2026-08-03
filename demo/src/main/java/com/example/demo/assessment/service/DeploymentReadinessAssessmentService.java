package com.example.demo.assessment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.assessment.config.DeploymentReadinessProperties;
import com.example.demo.assessment.entity.DeploymentReadinessAssessment;
import com.example.demo.assessment.mapper.DeploymentReadinessAssessmentMapper;
import com.example.demo.assessment.rule.DeploymentReadinessRuleEngine;
import com.example.demo.assessment.vo.DeploymentReadinessAssessmentVO;
import com.example.demo.assessment.vo.DeploymentReadinessReportVO;
import com.example.demo.assessment.vo.FailedInferenceItemVO;
import com.example.demo.assessment.vo.LowConfidenceItemVO;
import com.example.demo.assessment.vo.ModelVersionEvidenceVO;
import com.example.demo.entity.BatchInferenceItem;
import com.example.demo.entity.BatchInferenceTask;
import com.example.demo.entity.CompressionExperiment;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelAsset;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.BatchInferenceItemMapper;
import com.example.demo.mapper.BatchInferenceTaskMapper;
import com.example.demo.mapper.CompressionExperimentMapper;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class DeploymentReadinessAssessmentService {

    private final DeploymentReadinessProperties properties;
    private final DeploymentReadinessRuleEngine ruleEngine;
    private final DeploymentReadinessAssessmentMapper assessmentMapper;
    private final ModelAssetMapper modelAssetMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final ModelConversionTaskMapper conversionTaskMapper;
    private final DeploymentTaskMapper deploymentTaskMapper;
    private final BatchInferenceTaskMapper batchTaskMapper;
    private final BatchInferenceItemMapper batchItemMapper;
    private final CompressionExperimentMapper compressionExperimentMapper;
    private final ObjectMapper objectMapper;

    public DeploymentReadinessAssessmentService(DeploymentReadinessProperties properties,
                                                DeploymentReadinessRuleEngine ruleEngine,
                                                DeploymentReadinessAssessmentMapper assessmentMapper,
                                                ModelAssetMapper modelAssetMapper,
                                                ModelVersionMapper modelVersionMapper,
                                                ModelConversionTaskMapper conversionTaskMapper,
                                                DeploymentTaskMapper deploymentTaskMapper,
                                                BatchInferenceTaskMapper batchTaskMapper,
                                                BatchInferenceItemMapper batchItemMapper,
                                                CompressionExperimentMapper compressionExperimentMapper,
                                                ObjectMapper objectMapper) {
        this.properties = properties;
        this.ruleEngine = ruleEngine;
        this.assessmentMapper = assessmentMapper;
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.conversionTaskMapper = conversionTaskMapper;
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.batchTaskMapper = batchTaskMapper;
        this.batchItemMapper = batchItemMapper;
        this.compressionExperimentMapper = compressionExperimentMapper;
        this.objectMapper = objectMapper;
    }

    public DeploymentReadinessReportVO assessByModelId(Long userId, Long modelId) {
        checkEnabled();
        checkUser(userId);
        ModelAsset model = getModel(userId, modelId);
        List<ModelVersion> versions = listVersions(userId, model.getId());
        ModelVersion selected = selectVersion(versions);
        DeploymentReadinessReportVO report = buildReport(userId, model, selected, versions);
        return saveReport(userId, report, model.getName());
    }

    public DeploymentReadinessReportVO assessByModelVersionId(Long userId, Long modelVersionId) {
        checkEnabled();
        checkUser(userId);
        ModelVersion version = getVersion(userId, modelVersionId);
        ModelAsset model = getModel(userId, version.getModelId());
        List<ModelVersion> versions = listVersions(userId, model.getId());
        DeploymentReadinessReportVO report = buildReport(userId, model, version, versions);
        return saveReport(userId, report, model.getName());
    }

    public DeploymentReadinessReportVO getAssessmentReport(Long userId, Long assessmentId) {
        checkUser(userId);
        DeploymentReadinessAssessment assessment = getAssessment(userId, assessmentId);
        try {
            DeploymentReadinessReportVO report = objectMapper.readValue(assessment.getEvidenceJson(), DeploymentReadinessReportVO.class);
            report.setAssessmentId(assessment.getId());
            return report;
        } catch (Exception e) {
            throw new BusinessException("Deployment readiness report JSON parse failed");
        }
    }

    public List<DeploymentReadinessAssessmentVO> listAssessments(Long userId, Long modelId) {
        checkUser(userId);
        LambdaQueryWrapper<DeploymentReadinessAssessment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentReadinessAssessment::getUserId, userId);
        if (modelId != null) {
            wrapper.eq(DeploymentReadinessAssessment::getModelId, modelId);
        }
        wrapper.orderByDesc(DeploymentReadinessAssessment::getCreatedTime);
        return assessmentMapper.selectList(wrapper).stream().map(this::toVO).collect(Collectors.toList());
    }

    public DeploymentReadinessReportVO getLatestAssessment(Long userId, Long modelId) {
        checkUser(userId);
        LambdaQueryWrapper<DeploymentReadinessAssessment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentReadinessAssessment::getUserId, userId)
                .eq(DeploymentReadinessAssessment::getModelId, modelId)
                .orderByDesc(DeploymentReadinessAssessment::getCreatedTime)
                .last("LIMIT 1");
        DeploymentReadinessAssessment assessment = assessmentMapper.selectOne(wrapper);
        if (assessment == null) {
            throw new BusinessException("Deployment readiness assessment not found");
        }
        return getAssessmentReport(userId, assessment.getId());
    }

    private DeploymentReadinessReportVO buildReport(Long userId,
                                                    ModelAsset model,
                                                    ModelVersion selected,
                                                    List<ModelVersion> versions) {
        DeploymentReadinessReportVO report = new DeploymentReadinessReportVO();
        report.setModelId(model.getId());
        report.setModelName(model.getName());
        report.setModelVersions(versions.stream().map(this::toVersionEvidence).collect(Collectors.toList()));
        report.setHasHxnnVersion(versions.stream().anyMatch(v -> "HXNN".equalsIgnoreCase(v.getFormat())));

        if (selected != null) {
            report.setSelectedModelVersionId(selected.getId());
            report.setSelectedModelVersion(selected.getVersionName());
            report.setSelectedModelFormat(selected.getFormat());
            report.setSelectedVersionCanDeploy("HXNN".equalsIgnoreCase(selected.getFormat()));
        } else {
            report.setSelectedVersionCanDeploy(false);
        }

        fillConversion(userId, model.getId(), report);
        fillDeployment(userId, model.getId(), selected == null ? null : selected.getId(), report);
        fillBatch(userId, model.getId(), selected == null ? null : selected.getId(), report);
        fillCompression(userId, selected == null ? null : selected.getId(), report);
        return ruleEngine.evaluate(report);
    }

    private void fillConversion(Long userId, Long modelId, DeploymentReadinessReportVO report) {
        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId)
                .eq(ModelConversionTask::getModelId, modelId)
                .orderByDesc(ModelConversionTask::getCreatedTime)
                .last("LIMIT 1");
        ModelConversionTask latest = conversionTaskMapper.selectOne(wrapper);
        if (latest == null) {
            report.setHasSuccessfulConversion(false);
            report.setConversionSummary("No conversion task found.");
            return;
        }
        report.setLatestConversionTaskId(latest.getId());
        report.setLatestConversionStatus(latest.getStatus());
        report.setHasSuccessfulConversion("SUCCESS".equalsIgnoreCase(latest.getStatus()));
        report.setConversionSummary(latest.getConversionType() + ", status=" + latest.getStatus()
                + ", exitCode=" + latest.getExitCode()
                + ", outputModelVersionId=" + latest.getOutputModelVersionId());
    }

    private void fillDeployment(Long userId, Long modelId, Long modelVersionId, DeploymentReadinessReportVO report) {
        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentTask::getUserId, userId)
                .eq(DeploymentTask::getModelId, modelId);
        if (modelVersionId != null) {
            wrapper.eq(DeploymentTask::getModelVersionId, modelVersionId);
        }
        wrapper.orderByDesc(DeploymentTask::getCreatedTime).last("LIMIT 1");
        DeploymentTask latest = deploymentTaskMapper.selectOne(wrapper);
        if (latest == null) {
            report.setHasSuccessfulDeploymentTask(false);
            report.setDeploymentSummary("No deployment task found.");
            return;
        }
        report.setLatestDeploymentTaskId(latest.getId());
        report.setLatestDeploymentStatus(latest.getStatus());
        report.setHasSuccessfulDeploymentTask("SUCCESS".equalsIgnoreCase(latest.getStatus()));
        report.setDeploymentSummary("status=" + latest.getStatus()
                + ", target=" + latest.getTarget()
                + ", confidence=" + latest.getConfidence()
                + ", latencyMs=" + latest.getLatencyMs());
    }

    private void fillBatch(Long userId, Long modelId, Long modelVersionId, DeploymentReadinessReportVO report) {
        BatchInferenceTask latest = latestBatchTask(userId, modelId, modelVersionId);
        if (latest == null) {
            report.setHasBatchInference(false);
            report.setTargetDistribution(Map.of());
            report.setLowConfidenceItems(List.of());
            report.setFailedItems(List.of());
            return;
        }

        List<BatchInferenceItem> items = listBatchItems(userId, latest.getId());
        List<BatchInferenceItem> successItems = items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSuccess()))
                .collect(Collectors.toList());
        List<BigDecimal> latencies = successItems.stream()
                .map(BatchInferenceItem::getLatencyMs)
                .filter(Objects::nonNull)
                .sorted()
                .collect(Collectors.toList());
        List<BigDecimal> confidences = successItems.stream()
                .map(BatchInferenceItem::getConfidence)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        report.setHasBatchInference(true);
        report.setLatestBatchTaskId(latest.getId());
        report.setLatestBatchStatus(latest.getStatus());
        report.setTotalCount(valueOrZero(latest.getTotalCount()));
        report.setSuccessCount(valueOrZero(latest.getSuccessCount()));
        report.setFailedCount(valueOrZero(latest.getFailedCount()));
        report.setSuccessRate(rate(report.getSuccessCount(), report.getTotalCount()));
        report.setAvgLatencyMs(latest.getAvgLatencyMs() == null ? average(latencies) : scale(latest.getAvgLatencyMs()));
        report.setP95LatencyMs(p95(latencies));
        report.setAvgConfidence(average(confidences));
        report.setTargetDistribution(targetDistribution(successItems));
        report.setLowConfidenceItems(lowConfidenceItems(successItems));
        report.setFailedItems(failedItems(items));
    }

    private void fillCompression(Long userId, Long modelVersionId, DeploymentReadinessReportVO report) {
        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId)
                .orderByDesc(CompressionExperiment::getCreatedTime)
                .last("LIMIT 50");
        List<CompressionExperiment> experiments = compressionExperimentMapper.selectList(wrapper);
        CompressionExperiment latest = experiments.stream()
                .filter(e -> modelVersionId == null
                        || modelVersionId.equals(e.getBaseModelVersionId())
                        || modelVersionId.equals(e.getCompressedModelVersionId()))
                .max(Comparator.comparing(CompressionExperiment::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(null);

        if (latest == null) {
            report.setHasCompressionExperiment(false);
            report.setCompressionConclusion("No compression experiment found for this version.");
            return;
        }

        report.setHasCompressionExperiment(true);
        report.setLatestCompressionExperimentId(latest.getId());
        report.setCompressionMethod(latest.getMethod());
        report.setCompressionRate(latest.getCompressionRate());
        report.setAccuracyDrop(latest.getAccuracyDrop());
        report.setLatencySpeedup(latest.getLatencySpeedup());
        report.setCompressionConclusion("status=" + latest.getStatus()
                + ", method=" + latest.getMethod()
                + ", compressionRate=" + latest.getCompressionRate()
                + ", accuracyDrop=" + latest.getAccuracyDrop()
                + ", latencySpeedup=" + latest.getLatencySpeedup());
    }

    private DeploymentReadinessReportVO saveReport(Long userId, DeploymentReadinessReportVO report, String modelName) {
        DeploymentReadinessAssessment assessment = new DeploymentReadinessAssessment();
        assessment.setUserId(userId);
        assessment.setModelId(report.getModelId());
        assessment.setModelVersionId(report.getSelectedModelVersionId());
        assessment.setAssessmentName("Deployment readiness - " + modelName);
        assessment.setStatus(report.getStatus());
        assessment.setScore(report.getScore());
        assessment.setConclusion(report.getConclusion());
        assessment.setRiskSummary(toJson(report.getRisks()));
        assessment.setMissingItems(toJson(report.getMissingItems()));
        assessment.setRecommendations(toJson(report.getRecommendations()));
        assessment.setBatchTaskId(report.getLatestBatchTaskId());
        assessment.setDeploymentTaskId(report.getLatestDeploymentTaskId());
        assessment.setCompressionExperimentId(report.getLatestCompressionExperimentId());
        assessment.setCreatedTime(LocalDateTime.now());
        assessment.setUpdatedTime(assessment.getCreatedTime());
        assessment.setEvidenceJson(toJson(report));
        assessmentMapper.insert(assessment);
        report.setAssessmentId(assessment.getId());
        assessment.setEvidenceJson(toJson(report));
        assessmentMapper.updateById(assessment);
        return report;
    }

    private BatchInferenceTask latestBatchTask(Long userId, Long modelId, Long modelVersionId) {
        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId);
        if (modelVersionId != null) {
            wrapper.eq(BatchInferenceTask::getModelVersionId, modelVersionId);
        } else {
            wrapper.eq(BatchInferenceTask::getModelId, modelId);
        }
        wrapper.orderByDesc(BatchInferenceTask::getCreatedTime).last("LIMIT 1");
        return batchTaskMapper.selectOne(wrapper);
    }

    private List<BatchInferenceItem> listBatchItems(Long userId, Long batchTaskId) {
        LambdaQueryWrapper<BatchInferenceItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceItem::getUserId, userId)
                .eq(BatchInferenceItem::getBatchTaskId, batchTaskId)
                .orderByAsc(BatchInferenceItem::getId);
        return batchItemMapper.selectList(wrapper);
    }

    private List<ModelVersion> listVersions(Long userId, Long modelId) {
        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, modelId)
                .orderByDesc(ModelVersion::getCreatedTime);
        return modelVersionMapper.selectList(wrapper);
    }

    private ModelVersion selectVersion(List<ModelVersion> versions) {
        return versions.stream()
                .filter(v -> "HXNN".equalsIgnoreCase(v.getFormat()))
                .max(Comparator.comparing(ModelVersion::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElseGet(() -> versions.stream()
                        .max(Comparator.comparing(ModelVersion::getCreatedTime, Comparator.nullsLast(Comparator.naturalOrder())))
                        .orElse(null));
    }

    private ModelAsset getModel(Long userId, Long modelId) {
        if (modelId == null || modelId <= 0) {
            throw new BusinessException("Invalid model id");
        }
        ModelAsset model = modelAssetMapper.selectById(modelId);
        if (model == null || !userId.equals(model.getUserId())) {
            throw new BusinessException("Model not found");
        }
        return model;
    }

    private ModelVersion getVersion(Long userId, Long modelVersionId) {
        if (modelVersionId == null || modelVersionId <= 0) {
            throw new BusinessException("Invalid model version id");
        }
        ModelVersion version = modelVersionMapper.selectById(modelVersionId);
        if (version == null || !userId.equals(version.getUserId())) {
            throw new BusinessException("Model version not found");
        }
        return version;
    }

    private DeploymentReadinessAssessment getAssessment(Long userId, Long assessmentId) {
        if (assessmentId == null || assessmentId <= 0) {
            throw new BusinessException("Invalid assessment id");
        }
        DeploymentReadinessAssessment assessment = assessmentMapper.selectById(assessmentId);
        if (assessment == null || !userId.equals(assessment.getUserId())) {
            throw new BusinessException("Deployment readiness assessment not found");
        }
        return assessment;
    }

    private ModelVersionEvidenceVO toVersionEvidence(ModelVersion version) {
        ModelVersionEvidenceVO vo = new ModelVersionEvidenceVO();
        vo.setModelVersionId(version.getId());
        vo.setVersionName(version.getVersionName());
        vo.setFormat(version.getFormat());
        vo.setFileSize(version.getFileSize());
        vo.setAccuracy(version.getAccuracy());
        vo.setStatus(version.getStatus());
        vo.setCreatedTime(version.getCreatedTime());
        return vo;
    }

    private DeploymentReadinessAssessmentVO toVO(DeploymentReadinessAssessment assessment) {
        DeploymentReadinessAssessmentVO vo = new DeploymentReadinessAssessmentVO();
        vo.setId(assessment.getId());
        vo.setModelId(assessment.getModelId());
        vo.setModelVersionId(assessment.getModelVersionId());
        vo.setAssessmentName(assessment.getAssessmentName());
        vo.setStatus(assessment.getStatus());
        vo.setScore(assessment.getScore());
        vo.setConclusion(assessment.getConclusion());
        vo.setBatchTaskId(assessment.getBatchTaskId());
        vo.setDeploymentTaskId(assessment.getDeploymentTaskId());
        vo.setCompressionExperimentId(assessment.getCompressionExperimentId());
        vo.setCreatedTime(assessment.getCreatedTime());
        return vo;
    }

    private Map<String, Integer> targetDistribution(List<BatchInferenceItem> successItems) {
        return successItems.stream()
                .filter(item -> item.getTarget() != null && !item.getTarget().isBlank())
                .collect(Collectors.groupingBy(BatchInferenceItem::getTarget, LinkedHashMap::new, Collectors.collectingAndThen(Collectors.counting(), Long::intValue)));
    }

    private List<LowConfidenceItemVO> lowConfidenceItems(List<BatchInferenceItem> successItems) {
        return successItems.stream()
                .filter(item -> item.getConfidence() != null)
                .filter(item -> item.getConfidence().compareTo(properties.getMinAvgConfidence()) < 0)
                .limit(20)
                .map(item -> {
                    LowConfidenceItemVO vo = new LowConfidenceItemVO();
                    vo.setItemId(item.getId());
                    vo.setInputFilename(item.getInputFilename());
                    vo.setTarget(item.getTarget());
                    vo.setConfidence(item.getConfidence());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private List<FailedInferenceItemVO> failedItems(List<BatchInferenceItem> items) {
        return items.stream()
                .filter(item -> !Boolean.TRUE.equals(item.getSuccess()))
                .limit(20)
                .map(item -> {
                    FailedInferenceItemVO vo = new FailedInferenceItemVO();
                    vo.setItemId(item.getId());
                    vo.setInputFilename(item.getInputFilename());
                    vo.setStatus(item.getStatus());
                    vo.setErrorMessage(item.getErrorMessage());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private BigDecimal rate(Integer success, Integer total) {
        if (total == null || total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(success == null ? 0 : success)
                .divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(values.size()), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal p95(List<BigDecimal> sortedValues) {
        if (sortedValues == null || sortedValues.isEmpty()) {
            return null;
        }
        if (sortedValues.size() < 20) {
            return scale(sortedValues.get(sortedValues.size() - 1));
        }
        int index = BigDecimal.valueOf(sortedValues.size())
                .multiply(new BigDecimal("0.95"))
                .setScale(0, RoundingMode.CEILING)
                .intValue() - 1;
        return scale(sortedValues.get(Math.max(0, Math.min(index, sortedValues.size() - 1))));
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(4, RoundingMode.HALF_UP);
    }

    private Integer valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }

    @SuppressWarnings("unused")
    private <T> T fromJson(String value, TypeReference<T> typeReference) {
        try {
            return objectMapper.readValue(value, typeReference);
        } catch (Exception e) {
            return null;
        }
    }

    private void checkEnabled() {
        if (!properties.isEnabled()) {
            throw new BusinessException("Deployment readiness assessment is disabled");
        }
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("User is not logged in");
        }
    }
}
