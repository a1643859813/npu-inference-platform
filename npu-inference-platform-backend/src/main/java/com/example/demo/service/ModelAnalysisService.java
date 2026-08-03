package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.example.demo.vo.BatchInferenceCompareVO;
import com.example.demo.vo.BatchInferenceMetricVO;
import com.example.demo.vo.ModelAnalysisReportVO;
import com.example.demo.vo.ModelCompareVO;
import com.example.demo.vo.ModelVersionMetricVO;
import com.example.demo.vo.TargetStatVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ModelAnalysisService {

    private static final BigDecimal BYTES_PER_MB = BigDecimal.valueOf(1024L * 1024L);

    private final ModelAssetMapper modelAssetMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final DeploymentTaskMapper deploymentTaskMapper;
    private final BatchInferenceTaskMapper batchInferenceTaskMapper;
    private final BatchInferenceItemMapper batchInferenceItemMapper;
    private final CompressionExperimentMapper compressionExperimentMapper;

    public ModelAnalysisService(ModelAssetMapper modelAssetMapper,
                                ModelVersionMapper modelVersionMapper,
                                ModelConversionTaskMapper modelConversionTaskMapper,
                                DeploymentTaskMapper deploymentTaskMapper,
                                BatchInferenceTaskMapper batchInferenceTaskMapper,
                                BatchInferenceItemMapper batchInferenceItemMapper,
                                CompressionExperimentMapper compressionExperimentMapper) {
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.batchInferenceTaskMapper = batchInferenceTaskMapper;
        this.batchInferenceItemMapper = batchInferenceItemMapper;
        this.compressionExperimentMapper = compressionExperimentMapper;
    }

    public ModelCompareVO compareModelVersions(Long userId, Long baseVersionId, Long compareVersionId) {
        checkUser(userId);
        ModelVersion baseVersion = getVersionAndCheckOwner(userId, baseVersionId);
        ModelVersion compareVersion = getVersionAndCheckOwner(userId, compareVersionId);

        ModelVersionMetricVO baseMetrics = buildVersionMetrics(userId, baseVersion);
        ModelVersionMetricVO compareMetrics = buildVersionMetrics(userId, compareVersion);

        ModelCompareVO vo = new ModelCompareVO();
        vo.setBaseVersionMetrics(baseMetrics);
        vo.setCompareVersionMetrics(compareMetrics);
        vo.setSizeReductionRate(reductionRate(baseMetrics.getFileSizeMb(), compareMetrics.getFileSizeMb()));
        vo.setLatencyReductionRate(reductionRate(baseMetrics.getAvgLatencyMs(), compareMetrics.getAvgLatencyMs()));
        vo.setConfidenceDrop(diff(baseMetrics.getAvgConfidence(), compareMetrics.getAvgConfidence()));
        vo.setAccuracyDrop(diff(baseMetrics.getAccuracy(), compareMetrics.getAccuracy()));
        vo.setSuccessRateDiff(diff(compareMetrics.getSuccessRate(), baseMetrics.getSuccessRate()));
        vo.setConclusion(buildVersionCompareConclusion(baseMetrics, compareMetrics, vo));
        return vo;
    }

    public ModelAnalysisReportVO analyzeModel(Long userId, Long modelId) {
        checkUser(userId);
        ModelAsset model = getModelAndCheckOwner(userId, modelId);

        List<ModelVersionMetricVO> versions = listVersions(userId, model.getId()).stream()
                .map(version -> buildVersionMetrics(userId, version))
                .collect(Collectors.toList());

        ModelAnalysisReportVO report = new ModelAnalysisReportVO();
        report.setModelInfo(modelMap(model));
        report.setVersions(versions);
        report.setLatestConversionTasks(latestConversionTasks(userId, model.getId()));
        report.setLatestDeploymentTasks(latestDeploymentTasks(userId, model.getId()));
        report.setLatestBatchInferenceTasks(latestBatchTasks(userId, model.getId()).stream()
                .map(task -> buildBatchMetrics(userId, task))
                .collect(Collectors.toList()));
        report.setLatestCompressionExperiments(latestCompressionExperiments(userId));
        report.setBestLatencyVersion(bestLatencyVersion(versions));
        report.setBestConfidenceVersion(bestConfidenceVersion(versions));
        report.setSmallestVersion(smallestVersion(versions));
        report.setRecommendedVersion(recommendedVersion(versions));
        report.setConclusion(buildReportConclusion(model, report));
        return report;
    }

    public BatchInferenceCompareVO compareBatchTasks(Long userId, Long baseBatchTaskId, Long compareBatchTaskId) {
        checkUser(userId);
        BatchInferenceTask baseTask = getBatchTaskAndCheckOwner(userId, baseBatchTaskId);
        BatchInferenceTask compareTask = getBatchTaskAndCheckOwner(userId, compareBatchTaskId);

        BatchInferenceMetricVO baseMetrics = buildBatchMetrics(userId, baseTask);
        BatchInferenceMetricVO compareMetrics = buildBatchMetrics(userId, compareTask);

        BatchInferenceCompareVO vo = new BatchInferenceCompareVO();
        vo.setBaseBatchMetrics(baseMetrics);
        vo.setCompareBatchMetrics(compareMetrics);
        vo.setLatencyDiff(diff(compareMetrics.getAvgLatencyMs(), baseMetrics.getAvgLatencyMs()));
        vo.setSuccessRateDiff(diff(compareMetrics.getSuccessRate(), baseMetrics.getSuccessRate()));
        vo.setAvgConfidenceDiff(diff(compareMetrics.getAvgConfidence(), baseMetrics.getAvgConfidence()));
        vo.setTargetDistributionDiff(targetDistributionDiff(baseMetrics.getTargetStats(), compareMetrics.getTargetStats()));
        vo.setConclusion(buildBatchCompareConclusion(baseMetrics, compareMetrics, vo));
        return vo;
    }

    private ModelVersionMetricVO buildVersionMetrics(Long userId, ModelVersion version) {
        ModelVersionMetricVO vo = new ModelVersionMetricVO();
        vo.setModelId(version.getModelId());
        vo.setModelVersionId(version.getId());
        vo.setVersionName(version.getVersionName());
        vo.setFormat(version.getFormat());
        vo.setFileSize(version.getFileSize());
        vo.setFileSizeMb(toMb(version.getFileSize()));
        vo.setAccuracy(version.getAccuracy());
        vo.setStatus(version.getStatus());
        vo.setCreatedTime(version.getCreatedTime());

        BatchInferenceTask latestBatchTask = latestBatchTaskByVersion(userId, version.getId());
        if (latestBatchTask == null) {
            vo.setMetricsMessage("该模型版本暂无批量推理任务，无法计算部署效果指标");
            vo.setTargetStats(List.of());
            return vo;
        }

        BatchInferenceMetricVO batchMetrics = buildBatchMetrics(userId, latestBatchTask);
        vo.setLatestBatchTaskId(batchMetrics.getBatchTaskId());
        vo.setTotalCount(batchMetrics.getTotalCount());
        vo.setSuccessCount(batchMetrics.getSuccessCount());
        vo.setFailedCount(batchMetrics.getFailedCount());
        vo.setSuccessRate(batchMetrics.getSuccessRate());
        vo.setAvgLatencyMs(batchMetrics.getAvgLatencyMs());
        vo.setP95LatencyMs(batchMetrics.getP95LatencyMs());
        vo.setAvgConfidence(batchMetrics.getAvgConfidence());
        vo.setMinConfidence(batchMetrics.getMinConfidence());
        vo.setMaxConfidence(batchMetrics.getMaxConfidence());
        vo.setTargetStats(batchMetrics.getTargetStats());
        vo.setMetricsMessage("使用最近一次批量推理任务 " + latestBatchTask.getId() + " 计算指标");
        return vo;
    }

    private BatchInferenceMetricVO buildBatchMetrics(Long userId, BatchInferenceTask task) {
        List<BatchInferenceItem> items = listBatchItems(userId, task.getId());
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

        BatchInferenceMetricVO vo = new BatchInferenceMetricVO();
        vo.setBatchTaskId(task.getId());
        vo.setModelId(task.getModelId());
        vo.setModelVersionId(task.getModelVersionId());
        vo.setTaskName(task.getTaskName());
        vo.setTotalCount(valueOrZero(task.getTotalCount()));
        vo.setSuccessCount(valueOrZero(task.getSuccessCount()));
        vo.setFailedCount(valueOrZero(task.getFailedCount()));
        vo.setSuccessRate(rate(vo.getSuccessCount(), vo.getTotalCount()));
        vo.setAvgLatencyMs(task.getAvgLatencyMs() != null ? scale(task.getAvgLatencyMs()) : average(latencies));
        vo.setP95LatencyMs(p95(latencies));
        vo.setAvgConfidence(average(confidences));
        vo.setMinConfidence(min(confidences));
        vo.setMaxConfidence(max(confidences));
        vo.setTargetStats(targetStats(successItems));
        vo.setStatus(task.getStatus());
        vo.setCreatedTime(task.getCreatedTime());
        vo.setFinishedTime(task.getFinishedTime());
        return vo;
    }

    private List<TargetStatVO> targetStats(List<BatchInferenceItem> successItems) {
        Map<String, List<BatchInferenceItem>> grouped = successItems.stream()
                .filter(item -> item.getTarget() != null && !item.getTarget().isBlank())
                .collect(Collectors.groupingBy(BatchInferenceItem::getTarget, LinkedHashMap::new, Collectors.toList()));

        return grouped.entrySet().stream()
                .map(entry -> new TargetStatVO(
                        entry.getKey(),
                        entry.getValue().size(),
                        average(entry.getValue().stream()
                                .map(BatchInferenceItem::getConfidence)
                                .filter(Objects::nonNull)
                                .collect(Collectors.toList()))
                ))
                .collect(Collectors.toList());
    }

    private Map<String, Integer> targetDistributionDiff(List<TargetStatVO> baseStats, List<TargetStatVO> compareStats) {
        Map<String, Integer> baseMap = toTargetCountMap(baseStats);
        Map<String, Integer> compareMap = toTargetCountMap(compareStats);
        Set<String> targets = new LinkedHashSet<>();
        targets.addAll(baseMap.keySet());
        targets.addAll(compareMap.keySet());

        Map<String, Integer> diff = new LinkedHashMap<>();
        for (String target : targets) {
            diff.put(target, compareMap.getOrDefault(target, 0) - baseMap.getOrDefault(target, 0));
        }
        return diff;
    }

    private Map<String, Integer> toTargetCountMap(List<TargetStatVO> stats) {
        if (stats == null) {
            return Map.of();
        }

        return stats.stream().collect(Collectors.toMap(
                TargetStatVO::getTarget,
                TargetStatVO::getCount,
                (a, b) -> a,
                LinkedHashMap::new
        ));
    }

    private String buildVersionCompareConclusion(ModelVersionMetricVO base,
                                                 ModelVersionMetricVO compare,
                                                 ModelCompareVO result) {
        if (base.getLatestBatchTaskId() == null || compare.getLatestBatchTaskId() == null) {
            return "当前数据不足，无法完整比较：至少一个模型版本没有批量推理任务。";
        }

        StringBuilder conclusion = new StringBuilder();
        if (result.getSizeReductionRate() != null) {
            conclusion.append("模型大小变化率为 ")
                    .append(percent(result.getSizeReductionRate()))
                    .append("。");
        }
        if (result.getLatencyReductionRate() != null) {
            conclusion.append("平均推理延迟从 ")
                    .append(decimal(base.getAvgLatencyMs()))
                    .append("ms 变为 ")
                    .append(decimal(compare.getAvgLatencyMs()))
                    .append("ms，延迟变化率为 ")
                    .append(percent(result.getLatencyReductionRate()))
                    .append("。");
        }
        if (result.getConfidenceDrop() != null) {
            conclusion.append("平均置信度变化 ")
                    .append(decimal(result.getConfidenceDrop()))
                    .append("。");
        }
        conclusion.append("综合看，")
                .append(isDeployable(compare) ? "对比版本部署效果可接受。" : "对比版本仍需更多验证。");
        return conclusion.toString();
    }

    private String buildBatchCompareConclusion(BatchInferenceMetricVO base,
                                               BatchInferenceMetricVO compare,
                                               BatchInferenceCompareVO result) {
        if (base.getBatchTaskId() == null || compare.getBatchTaskId() == null) {
            return "当前数据不足，无法完整比较批量推理任务。";
        }

        return "批量推理任务 "
                + base.getBatchTaskId()
                + " 与 "
                + compare.getBatchTaskId()
                + " 对比：平均延迟差值 "
                + decimal(result.getLatencyDiff())
                + "ms，成功率差值 "
                + decimal(result.getSuccessRateDiff())
                + "，平均置信度差值 "
                + decimal(result.getAvgConfidenceDiff())
                + "。";
    }

    private String buildReportConclusion(ModelAsset model, ModelAnalysisReportVO report) {
        if (report.getVersions() == null || report.getVersions().isEmpty()) {
            return "模型 " + model.getName() + " 暂无版本数据，无法进行部署效果分析。";
        }

        if (report.getRecommendedVersion() == null) {
            return "模型 " + model.getName() + " 当前版本缺少批量推理数据，无法给出明确推荐版本。";
        }

        return "模型 "
                + model.getName()
                + " 当前推荐部署版本为 "
                + report.getRecommendedVersion().getVersionName()
                + "，格式 "
                + report.getRecommendedVersion().getFormat()
                + "，平均延迟 "
                + decimal(report.getRecommendedVersion().getAvgLatencyMs())
                + "ms，平均置信度 "
                + decimal(report.getRecommendedVersion().getAvgConfidence())
                + "。";
    }

    private boolean isDeployable(ModelVersionMetricVO metrics) {
        return metrics.getSuccessRate() != null
                && metrics.getSuccessRate().compareTo(new BigDecimal("0.8")) >= 0
                && metrics.getAvgConfidence() != null
                && metrics.getAvgConfidence().compareTo(new BigDecimal("0.5")) >= 0;
    }

    private ModelVersionMetricVO bestLatencyVersion(List<ModelVersionMetricVO> versions) {
        return versions.stream()
                .filter(v -> v.getAvgLatencyMs() != null)
                .min(Comparator.comparing(ModelVersionMetricVO::getAvgLatencyMs))
                .orElse(null);
    }

    private ModelVersionMetricVO bestConfidenceVersion(List<ModelVersionMetricVO> versions) {
        return versions.stream()
                .filter(v -> v.getAvgConfidence() != null)
                .max(Comparator.comparing(ModelVersionMetricVO::getAvgConfidence))
                .orElse(null);
    }

    private ModelVersionMetricVO smallestVersion(List<ModelVersionMetricVO> versions) {
        return versions.stream()
                .filter(v -> v.getFileSizeMb() != null)
                .min(Comparator.comparing(ModelVersionMetricVO::getFileSizeMb))
                .orElse(null);
    }

    private ModelVersionMetricVO recommendedVersion(List<ModelVersionMetricVO> versions) {
        return versions.stream()
                .filter(v -> "HXNN".equalsIgnoreCase(v.getFormat()))
                .filter(v -> v.getSuccessRate() != null)
                .max(Comparator
                        .comparing(ModelVersionMetricVO::getSuccessRate, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(v -> v.getAvgLatencyMs() == null ? BigDecimal.valueOf(-999999) : v.getAvgLatencyMs().negate())
                        .thenComparing(v -> v.getAvgConfidence() == null ? BigDecimal.ZERO : v.getAvgConfidence()))
                .orElseGet(() -> versions.stream()
                        .filter(v -> v.getSuccessRate() != null)
                        .max(Comparator.comparing(ModelVersionMetricVO::getSuccessRate))
                        .orElse(null));
    }

    private Map<String, Object> modelMap(ModelAsset model) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", model.getId());
        map.put("name", model.getName());
        map.put("taskType", model.getTaskType());
        map.put("description", model.getDescription());
        map.put("createdTime", model.getCreatedTime());
        return map;
    }

    private List<Map<String, Object>> latestConversionTasks(Long userId, Long modelId) {
        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId)
                .eq(ModelConversionTask::getModelId, modelId)
                .orderByDesc(ModelConversionTask::getCreatedTime)
                .last("LIMIT 5");

        return modelConversionTaskMapper.selectList(wrapper).stream()
                .map(task -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", task.getId());
                    map.put("conversionType", task.getConversionType());
                    map.put("sourceModelVersionId", task.getSourceModelVersionId());
                    map.put("outputModelVersionId", task.getOutputModelVersionId());
                    map.put("status", task.getStatus());
                    map.put("exitCode", task.getExitCode());
                    map.put("createdTime", task.getCreatedTime());
                    map.put("finishedTime", task.getFinishedTime());
                    return map;
                })
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> latestDeploymentTasks(Long userId, Long modelId) {
        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentTask::getUserId, userId)
                .eq(DeploymentTask::getModelId, modelId)
                .orderByDesc(DeploymentTask::getCreatedTime)
                .last("LIMIT 5");

        return deploymentTaskMapper.selectList(wrapper).stream()
                .map(task -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", task.getId());
                    map.put("modelVersionId", task.getModelVersionId());
                    map.put("target", task.getTarget());
                    map.put("confidence", task.getConfidence());
                    map.put("latencyMs", task.getLatencyMs());
                    map.put("status", task.getStatus());
                    map.put("createdTime", task.getCreatedTime());
                    return map;
                })
                .collect(Collectors.toList());
    }

    private List<BatchInferenceTask> latestBatchTasks(Long userId, Long modelId) {
        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .eq(BatchInferenceTask::getModelId, modelId)
                .orderByDesc(BatchInferenceTask::getCreatedTime)
                .last("LIMIT 5");
        return batchInferenceTaskMapper.selectList(wrapper);
    }

    private List<Map<String, Object>> latestCompressionExperiments(Long userId) {
        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId)
                .orderByDesc(CompressionExperiment::getCreatedTime)
                .last("LIMIT 5");

        return compressionExperimentMapper.selectList(wrapper).stream()
                .map(experiment -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", experiment.getId());
                    map.put("experimentName", experiment.getExperimentName());
                    map.put("method", experiment.getMethod());
                    map.put("compressionRate", experiment.getCompressionRate());
                    map.put("accuracyDrop", experiment.getAccuracyDrop());
                    map.put("latencySpeedup", experiment.getLatencySpeedup());
                    map.put("status", experiment.getStatus());
                    return map;
                })
                .collect(Collectors.toList());
    }

    private List<ModelVersion> listVersions(Long userId, Long modelId) {
        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, modelId)
                .orderByDesc(ModelVersion::getCreatedTime);
        return modelVersionMapper.selectList(wrapper);
    }

    private BatchInferenceTask latestBatchTaskByVersion(Long userId, Long modelVersionId) {
        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .eq(BatchInferenceTask::getModelVersionId, modelVersionId)
                .orderByDesc(BatchInferenceTask::getCreatedTime)
                .last("LIMIT 1");
        return batchInferenceTaskMapper.selectOne(wrapper);
    }

    private List<BatchInferenceItem> listBatchItems(Long userId, Long batchTaskId) {
        LambdaQueryWrapper<BatchInferenceItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceItem::getUserId, userId)
                .eq(BatchInferenceItem::getBatchTaskId, batchTaskId)
                .orderByAsc(BatchInferenceItem::getId);
        return batchInferenceItemMapper.selectList(wrapper);
    }

    private ModelVersion getVersionAndCheckOwner(Long userId, Long versionId) {
        if (versionId == null || versionId <= 0) {
            throw new BusinessException("模型版本 id 不合法");
        }

        ModelVersion version = modelVersionMapper.selectById(versionId);
        if (version == null || !userId.equals(version.getUserId())) {
            throw new BusinessException("模型版本不存在");
        }
        return version;
    }

    private ModelAsset getModelAndCheckOwner(Long userId, Long modelId) {
        if (modelId == null || modelId <= 0) {
            throw new BusinessException("模型 id 不合法");
        }

        ModelAsset model = modelAssetMapper.selectById(modelId);
        if (model == null || !userId.equals(model.getUserId())) {
            throw new BusinessException("模型不存在");
        }
        return model;
    }

    private BatchInferenceTask getBatchTaskAndCheckOwner(Long userId, Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException("批量推理任务 id 不合法");
        }

        BatchInferenceTask task = batchInferenceTaskMapper.selectById(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BusinessException("批量推理任务不存在");
        }
        return task;
    }

    private BigDecimal toMb(Long bytes) {
        if (bytes == null) {
            return null;
        }
        return BigDecimal.valueOf(bytes).divide(BYTES_PER_MB, 4, RoundingMode.HALF_UP);
    }

    private BigDecimal p95(List<BigDecimal> sortedLatencies) {
        if (sortedLatencies == null || sortedLatencies.isEmpty()) {
            return null;
        }

        if (sortedLatencies.size() < 20) {
            return scale(sortedLatencies.get(sortedLatencies.size() - 1));
        }

        int index = BigDecimal.valueOf(sortedLatencies.size())
                .multiply(new BigDecimal("0.95"))
                .setScale(0, RoundingMode.CEILING)
                .intValue() - 1;
        return scale(sortedLatencies.get(Math.max(0, Math.min(index, sortedLatencies.size() - 1))));
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }

        BigDecimal sum = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return scale(sum.divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP));
    }

    private BigDecimal min(List<BigDecimal> values) {
        return values == null || values.isEmpty() ? null : scale(values.stream().min(BigDecimal::compareTo).orElse(null));
    }

    private BigDecimal max(List<BigDecimal> values) {
        return values == null || values.isEmpty() ? null : scale(values.stream().max(BigDecimal::compareTo).orElse(null));
    }

    private BigDecimal rate(Integer numerator, Integer denominator) {
        if (denominator == null || denominator == 0 || numerator == null) {
            return null;
        }
        return scale(BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 6, RoundingMode.HALF_UP));
    }

    private BigDecimal reductionRate(BigDecimal before, BigDecimal after) {
        if (before == null || after == null || before.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return scale(before.subtract(after).divide(before, 6, RoundingMode.HALF_UP));
    }

    private BigDecimal diff(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return null;
        }
        return scale(left.subtract(right));
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(4, RoundingMode.HALF_UP);
    }

    private Integer valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String decimal(BigDecimal value) {
        return value == null ? "未知" : value.stripTrailingZeros().toPlainString();
    }

    private String percent(BigDecimal value) {
        if (value == null) {
            return "未知";
        }
        return value.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%";
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
