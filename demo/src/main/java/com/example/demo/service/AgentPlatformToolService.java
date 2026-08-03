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
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AgentPlatformToolService {

    private final ModelAssetMapper modelAssetMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final DeploymentTaskMapper deploymentTaskMapper;
    private final BatchInferenceTaskMapper batchInferenceTaskMapper;
    private final BatchInferenceItemMapper batchInferenceItemMapper;
    private final CompressionExperimentMapper compressionExperimentMapper;
    private final UnifiedTaskService unifiedTaskService;
    private final AgentTraceService agentTraceService;
    private final ModelAnalysisService modelAnalysisService;

    public AgentPlatformToolService(ModelAssetMapper modelAssetMapper,
                                    ModelVersionMapper modelVersionMapper,
                                    ModelConversionTaskMapper modelConversionTaskMapper,
                                    DeploymentTaskMapper deploymentTaskMapper,
                                    BatchInferenceTaskMapper batchInferenceTaskMapper,
                                    BatchInferenceItemMapper batchInferenceItemMapper,
                                    CompressionExperimentMapper compressionExperimentMapper,
                                    UnifiedTaskService unifiedTaskService,
                                    AgentTraceService agentTraceService,
                                    ModelAnalysisService modelAnalysisService) {
        this.modelAssetMapper = modelAssetMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.batchInferenceTaskMapper = batchInferenceTaskMapper;
        this.batchInferenceItemMapper = batchInferenceItemMapper;
        this.compressionExperimentMapper = compressionExperimentMapper;
        this.unifiedTaskService = unifiedTaskService;
        this.agentTraceService = agentTraceService;
        this.modelAnalysisService = modelAnalysisService;
    }

    public List<Map<String, Object>> queryModelList(Long userId) {
        checkUser(userId);

        LambdaQueryWrapper<ModelAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelAsset::getUserId, userId)
                .orderByDesc(ModelAsset::getCreatedTime);

        return modelAssetMapper.selectList(wrapper)
                .stream()
                .map(this::modelAssetMap)
                .collect(Collectors.toList());
    }

    public Object queryModelVersion(Long userId, Long modelId, Long modelVersionId) {
        checkUser(userId);

        if (modelVersionId != null) {
            ModelVersion version = getModelVersionAndCheckOwner(userId, modelVersionId);
            return modelVersionMap(version);
        }

        if (modelId == null || modelId <= 0) {
            throw new BusinessException("modelId 或 modelVersionId 必须提供一个");
        }

        ModelAsset model = getModelAndCheckOwner(userId, modelId);
        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, model.getId())
                .orderByDesc(ModelVersion::getCreatedTime);

        return modelVersionMapper.selectList(wrapper)
                .stream()
                .map(this::modelVersionMap)
                .collect(Collectors.toList());
    }

    public Object queryConversionTask(Long userId, Long taskId, Integer limit) {
        checkUser(userId);

        if (taskId != null) {
            return conversionTaskMap(getConversionTaskAndCheckOwner(userId, taskId));
        }

        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId)
                .orderByDesc(ModelConversionTask::getCreatedTime)
                .last("LIMIT " + normalizeLimit(limit));

        return modelConversionTaskMapper.selectList(wrapper)
                .stream()
                .map(this::conversionTaskMap)
                .collect(Collectors.toList());
    }

    public Object queryDeploymentTask(Long userId, Long taskId, Integer limit) {
        checkUser(userId);

        if (taskId != null) {
            return deploymentTaskMap(getDeploymentTaskAndCheckOwner(userId, taskId));
        }

        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentTask::getUserId, userId)
                .orderByDesc(DeploymentTask::getCreatedTime)
                .last("LIMIT " + normalizeLimit(limit));

        return deploymentTaskMapper.selectList(wrapper)
                .stream()
                .map(this::deploymentTaskMap)
                .collect(Collectors.toList());
    }

    public Object queryBatchInferenceTask(Long userId, Long taskId, Integer limit) {
        checkUser(userId);

        if (taskId != null) {
            return batchTaskDetailMap(getBatchTaskAndCheckOwner(userId, taskId));
        }

        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .orderByDesc(BatchInferenceTask::getCreatedTime)
                .last("LIMIT " + normalizeLimit(limit));

        return batchInferenceTaskMapper.selectList(wrapper)
                .stream()
                .map(this::batchTaskSummaryMap)
                .collect(Collectors.toList());
    }

    public Object queryCompressionExperiment(Long userId, Long experimentId, Integer limit) {
        checkUser(userId);

        if (experimentId != null) {
            return compressionExperimentMap(getCompressionExperimentAndCheckOwner(userId, experimentId));
        }

        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId)
                .orderByDesc(CompressionExperiment::getCreatedTime)
                .last("LIMIT " + normalizeLimit(limit));

        return compressionExperimentMapper.selectList(wrapper)
                .stream()
                .map(this::compressionExperimentMap)
                .collect(Collectors.toList());
    }

    public Map<String, Object> generateModelReport(Long userId, Long modelId) {
        checkUser(userId);

        ModelAsset model = modelId == null ? latestModel(userId) : getModelAndCheckOwner(userId, modelId);

        if (model == null) {
            throw new BusinessException("当前用户暂无模型数据");
        }

        ModelVersion latestVersion = latestModelVersion(userId, model.getId());
        ModelConversionTask latestConversionTask = latestConversionTask(userId, model.getId());
        DeploymentTask latestDeploymentTask = latestDeploymentTask(userId, model.getId());
        BatchInferenceTask latestBatchTask = latestBatchTask(userId, model.getId());
        CompressionExperiment latestExperiment = latestCompressionExperiment(userId);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("model", modelAssetMap(model));
        report.put("latestModelVersion", latestVersion == null ? null : modelVersionMap(latestVersion));
        report.put("recentConversionTask", latestConversionTask == null ? null : conversionTaskMap(latestConversionTask));
        report.put("recentDeploymentTask", latestDeploymentTask == null ? null : deploymentTaskMap(latestDeploymentTask));
        report.put("recentBatchInferenceTask", latestBatchTask == null ? null : batchTaskDetailMap(latestBatchTask));
        report.put("recentCompressionExperiment", latestExperiment == null ? null : compressionExperimentMap(latestExperiment));
        report.put("conclusion", buildConclusion(latestVersion, latestConversionTask, latestDeploymentTask, latestBatchTask, latestExperiment));

        return report;
    }

    public Object queryUnifiedTaskList(Long userId, String taskType, String status, Integer limit) {
        checkUser(userId);
        return unifiedTaskService.list(userId, taskType, status, limit);
    }

    public Object queryAgentTrace(Long userId, String traceId, String status, Integer limit) {
        checkUser(userId);
        return agentTraceService.queryForTool(userId, traceId, status, limit);
    }

    public Object compareModelVersions(Long userId, Long baseVersionId, Long compareVersionId) {
        checkUser(userId);
        return modelAnalysisService.compareModelVersions(userId, baseVersionId, compareVersionId);
    }

    public Object analyzeModelPerformance(Long userId, Long modelId) {
        checkUser(userId);
        return modelAnalysisService.analyzeModel(userId, modelId);
    }

    private Map<String, Object> modelAssetMap(ModelAsset model) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", model.getId());
        map.put("name", model.getName());
        map.put("taskType", model.getTaskType());
        map.put("description", model.getDescription());
        map.put("createdTime", model.getCreatedTime());
        return map;
    }

    private Map<String, Object> modelVersionMap(ModelVersion version) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", version.getId());
        map.put("modelId", version.getModelId());
        map.put("versionName", version.getVersionName());
        map.put("format", version.getFormat());
        map.put("fileSize", version.getFileSize());
        map.put("accuracy", version.getAccuracy());
        map.put("status", version.getStatus());
        map.put("createdTime", version.getCreatedTime());
        return map;
    }

    private Map<String, Object> conversionTaskMap(ModelConversionTask task) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.getId());
        map.put("modelId", task.getModelId());
        map.put("sourceModelVersionId", task.getSourceModelVersionId());
        map.put("outputModelVersionId", task.getOutputModelVersionId());
        map.put("conversionType", task.getConversionType());
        map.put("sourceFormat", task.getSourceFormat());
        map.put("targetFormat", task.getTargetFormat());
        map.put("status", task.getStatus());
        map.put("exitCode", task.getExitCode());
        map.put("errorMessage", task.getErrorMessage());
        map.put("createdTime", task.getCreatedTime());
        map.put("finishedTime", task.getFinishedTime());
        return map;
    }

    private Map<String, Object> deploymentTaskMap(DeploymentTask task) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.getId());
        map.put("modelId", task.getModelId());
        map.put("modelVersionId", task.getModelVersionId());
        map.put("target", task.getTarget());
        map.put("confidence", task.getConfidence());
        map.put("latencyMs", task.getLatencyMs());
        map.put("status", task.getStatus());
        map.put("errorMessage", task.getErrorMessage());
        map.put("createdTime", task.getCreatedTime());
        return map;
    }

    private Map<String, Object> batchTaskSummaryMap(BatchInferenceTask task) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.getId());
        map.put("modelId", task.getModelId());
        map.put("modelVersionId", task.getModelVersionId());
        map.put("totalCount", task.getTotalCount());
        map.put("successCount", task.getSuccessCount());
        map.put("failedCount", task.getFailedCount());
        map.put("avgLatencyMs", task.getAvgLatencyMs());
        map.put("status", task.getStatus());
        map.put("errorMessage", task.getErrorMessage());
        map.put("createdTime", task.getCreatedTime());
        return map;
    }

    private Map<String, Object> batchTaskDetailMap(BatchInferenceTask task) {
        Map<String, Object> map = batchTaskSummaryMap(task);
        map.put("items", listBatchItems(task.getUserId(), task.getId()));
        return map;
    }

    private List<Map<String, Object>> listBatchItems(Long userId, Long batchTaskId) {
        LambdaQueryWrapper<BatchInferenceItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceItem::getUserId, userId)
                .eq(BatchInferenceItem::getBatchTaskId, batchTaskId)
                .orderByAsc(BatchInferenceItem::getId);

        return batchInferenceItemMapper.selectList(wrapper)
                .stream()
                .map(this::batchItemMap)
                .collect(Collectors.toList());
    }

    private Map<String, Object> batchItemMap(BatchInferenceItem item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.getId());
        map.put("inputFilename", item.getInputFilename());
        map.put("target", item.getTarget());
        map.put("confidence", item.getConfidence());
        map.put("latencyMs", item.getLatencyMs());
        map.put("success", item.getSuccess());
        map.put("status", item.getStatus());
        map.put("errorMessage", item.getErrorMessage());
        return map;
    }

    private Map<String, Object> compressionExperimentMap(CompressionExperiment experiment) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", experiment.getId());
        map.put("experimentName", experiment.getExperimentName());
        map.put("method", experiment.getMethod());
        map.put("pruneRatio", experiment.getPruneRatio());
        map.put("quantType", experiment.getQuantType());
        map.put("compressionRate", experiment.getCompressionRate());
        map.put("accuracyDrop", experiment.getAccuracyDrop());
        map.put("latencySpeedup", experiment.getLatencySpeedup());
        map.put("status", experiment.getStatus());
        map.put("resultSummary", experiment.getResultSummary());
        map.put("createdTime", experiment.getCreatedTime());
        return map;
    }

    private String buildConclusion(ModelVersion latestVersion,
                                   ModelConversionTask conversionTask,
                                   DeploymentTask deploymentTask,
                                   BatchInferenceTask batchTask,
                                   CompressionExperiment experiment) {
        StringBuilder conclusion = new StringBuilder();

        if (latestVersion != null) {
            conclusion.append("最新模型版本为 ")
                    .append(latestVersion.getVersionName())
                    .append("，格式为 ")
                    .append(latestVersion.getFormat())
                    .append("。");
        }

        if (conversionTask != null) {
            conclusion.append("最近转换任务状态为 ")
                    .append(conversionTask.getStatus())
                    .append("。");
        }

        if (deploymentTask != null) {
            conclusion.append("最近单图推理状态为 ")
                    .append(deploymentTask.getStatus())
                    .append("，延迟 ")
                    .append(formatDecimal(deploymentTask.getLatencyMs()))
                    .append(" ms。");
        }

        if (batchTask != null) {
            conclusion.append("最近批量推理成功 ")
                    .append(batchTask.getSuccessCount())
                    .append("/")
                    .append(batchTask.getTotalCount())
                    .append("，平均延迟 ")
                    .append(formatDecimal(batchTask.getAvgLatencyMs()))
                    .append(" ms。");
        }

        if (experiment != null) {
            conclusion.append("最近压缩实验状态为 ")
                    .append(experiment.getStatus())
                    .append("，压缩率 ")
                    .append(formatDecimal(experiment.getCompressionRate()))
                    .append("。");
        }

        if (conclusion.length() == 0) {
            conclusion.append("当前模型相关数据较少，暂无完整部署效果结论。");
        }

        return conclusion.toString();
    }

    private String formatDecimal(BigDecimal value) {
        return value == null ? "未知" : value.stripTrailingZeros().toPlainString();
    }

    private ModelAsset latestModel(Long userId) {
        LambdaQueryWrapper<ModelAsset> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelAsset::getUserId, userId)
                .orderByDesc(ModelAsset::getCreatedTime)
                .last("LIMIT 1");
        return modelAssetMapper.selectOne(wrapper);
    }

    private ModelVersion latestModelVersion(Long userId, Long modelId) {
        LambdaQueryWrapper<ModelVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelVersion::getUserId, userId)
                .eq(ModelVersion::getModelId, modelId)
                .orderByDesc(ModelVersion::getCreatedTime)
                .last("LIMIT 1");
        return modelVersionMapper.selectOne(wrapper);
    }

    private ModelConversionTask latestConversionTask(Long userId, Long modelId) {
        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId)
                .eq(ModelConversionTask::getModelId, modelId)
                .orderByDesc(ModelConversionTask::getCreatedTime)
                .last("LIMIT 1");
        return modelConversionTaskMapper.selectOne(wrapper);
    }

    private DeploymentTask latestDeploymentTask(Long userId, Long modelId) {
        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentTask::getUserId, userId)
                .eq(DeploymentTask::getModelId, modelId)
                .orderByDesc(DeploymentTask::getCreatedTime)
                .last("LIMIT 1");
        return deploymentTaskMapper.selectOne(wrapper);
    }

    private BatchInferenceTask latestBatchTask(Long userId, Long modelId) {
        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .eq(BatchInferenceTask::getModelId, modelId)
                .orderByDesc(BatchInferenceTask::getCreatedTime)
                .last("LIMIT 1");
        return batchInferenceTaskMapper.selectOne(wrapper);
    }

    private CompressionExperiment latestCompressionExperiment(Long userId) {
        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId)
                .orderByDesc(CompressionExperiment::getCreatedTime)
                .last("LIMIT 1");
        return compressionExperimentMapper.selectOne(wrapper);
    }

    private ModelAsset getModelAndCheckOwner(Long userId, Long modelId) {
        if (modelId == null || modelId <= 0) {
            throw new BusinessException("模型 id 不合法");
        }

        ModelAsset model = modelAssetMapper.selectById(modelId);

        if (model == null) {
            throw new BusinessException("模型不存在");
        }

        if (!model.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该模型");
        }

        return model;
    }

    private ModelVersion getModelVersionAndCheckOwner(Long userId, Long modelVersionId) {
        if (modelVersionId == null || modelVersionId <= 0) {
            throw new BusinessException("模型版本 id 不合法");
        }

        ModelVersion version = modelVersionMapper.selectById(modelVersionId);

        if (version == null) {
            throw new BusinessException("模型版本不存在");
        }

        if (!version.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该模型版本");
        }

        return version;
    }

    private ModelConversionTask getConversionTaskAndCheckOwner(Long userId, Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException("转换任务 id 不合法");
        }

        ModelConversionTask task = modelConversionTaskMapper.selectById(taskId);

        if (task == null) {
            throw new BusinessException("转换任务不存在");
        }

        if (!task.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该转换任务");
        }

        return task;
    }

    private DeploymentTask getDeploymentTaskAndCheckOwner(Long userId, Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException("部署任务 id 不合法");
        }

        DeploymentTask task = deploymentTaskMapper.selectById(taskId);

        if (task == null) {
            throw new BusinessException("部署任务不存在");
        }

        if (!task.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该部署任务");
        }

        return task;
    }

    private BatchInferenceTask getBatchTaskAndCheckOwner(Long userId, Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException("批量推理任务 id 不合法");
        }

        BatchInferenceTask task = batchInferenceTaskMapper.selectById(taskId);

        if (task == null) {
            throw new BusinessException("批量推理任务不存在");
        }

        if (!task.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该批量推理任务");
        }

        return task;
    }

    private CompressionExperiment getCompressionExperimentAndCheckOwner(Long userId, Long experimentId) {
        if (experimentId == null || experimentId <= 0) {
            throw new BusinessException("压缩实验 id 不合法");
        }

        CompressionExperiment experiment = compressionExperimentMapper.selectById(experimentId);

        if (experiment == null) {
            throw new BusinessException("压缩实验不存在");
        }

        if (!experiment.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该压缩实验");
        }

        return experiment;
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return 5;
        }

        return Math.min(limit, 20);
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
