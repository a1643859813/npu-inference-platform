package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.NormalizedTaskStatus;
import com.example.demo.common.TaskType;
import com.example.demo.entity.BatchInferenceTask;
import com.example.demo.entity.CompressionExperiment;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.BatchInferenceTaskMapper;
import com.example.demo.mapper.CompressionExperimentMapper;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.vo.TaskStatusLogVO;
import com.example.demo.vo.UnifiedTaskDetailVO;
import com.example.demo.vo.UnifiedTaskVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UnifiedTaskService {

    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final DeploymentTaskMapper deploymentTaskMapper;
    private final BatchInferenceTaskMapper batchInferenceTaskMapper;
    private final CompressionExperimentMapper compressionExperimentMapper;
    private final TaskStatusLogService taskStatusLogService;

    public UnifiedTaskService(ModelConversionTaskMapper modelConversionTaskMapper,
                              DeploymentTaskMapper deploymentTaskMapper,
                              BatchInferenceTaskMapper batchInferenceTaskMapper,
                              CompressionExperimentMapper compressionExperimentMapper,
                              TaskStatusLogService taskStatusLogService) {
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.batchInferenceTaskMapper = batchInferenceTaskMapper;
        this.compressionExperimentMapper = compressionExperimentMapper;
        this.taskStatusLogService = taskStatusLogService;
    }

    public List<UnifiedTaskVO> list(Long userId, String taskType, String status, Integer limit) {
        checkUser(userId);

        TaskType parsedType = taskType == null || taskType.isBlank() ? null : TaskType.parse(taskType);
        NormalizedTaskStatus parsedStatus = NormalizedTaskStatus.parse(status);
        int normalizedLimit = normalizeLimit(limit);

        List<UnifiedTaskVO> tasks = new ArrayList<>();

        if (parsedType == null || parsedType == TaskType.CONVERSION) {
            tasks.addAll(listConversionTasks(userId, normalizedLimit));
        }
        if (parsedType == null || parsedType == TaskType.DEPLOYMENT) {
            tasks.addAll(listDeploymentTasks(userId, normalizedLimit));
        }
        if (parsedType == null || parsedType == TaskType.BATCH_INFERENCE) {
            tasks.addAll(listBatchInferenceTasks(userId, normalizedLimit));
        }
        if (parsedType == null || parsedType == TaskType.COMPRESSION) {
            tasks.addAll(listCompressionTasks(userId, normalizedLimit));
        }

        return tasks.stream()
                .filter(task -> parsedStatus == null || parsedStatus.name().equals(task.getNormalizedStatus()))
                .sorted(Comparator.comparing(UnifiedTaskVO::getCreatedTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(normalizedLimit)
                .collect(Collectors.toList());
    }

    public UnifiedTaskDetailVO detail(Long userId, String taskType, Long taskId) {
        checkUser(userId);
        checkTaskId(taskId);

        TaskType type = TaskType.parse(taskType);
        return switch (type) {
            case CONVERSION -> {
                ModelConversionTask task = getConversionTask(userId, taskId);
                yield new UnifiedTaskDetailVO(toVO(task), task);
            }
            case DEPLOYMENT -> {
                DeploymentTask task = getDeploymentTask(userId, taskId);
                yield new UnifiedTaskDetailVO(toVO(task), task);
            }
            case BATCH_INFERENCE -> {
                BatchInferenceTask task = getBatchInferenceTask(userId, taskId);
                yield new UnifiedTaskDetailVO(toVO(task), task);
            }
            case COMPRESSION -> {
                CompressionExperiment task = getCompressionExperiment(userId, taskId);
                yield new UnifiedTaskDetailVO(toVO(task), task);
            }
        };
    }

    public List<TaskStatusLogVO> statusLogs(Long userId, String taskType, Long taskId) {
        checkUser(userId);
        detail(userId, taskType, taskId);
        return taskStatusLogService.list(userId, TaskType.parse(taskType), taskId);
    }

    private List<UnifiedTaskVO> listConversionTasks(Long userId, int limit) {
        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId)
                .orderByDesc(ModelConversionTask::getCreatedTime)
                .last("LIMIT " + limit);

        return modelConversionTaskMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private List<UnifiedTaskVO> listDeploymentTasks(Long userId, int limit) {
        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeploymentTask::getUserId, userId)
                .orderByDesc(DeploymentTask::getCreatedTime)
                .last("LIMIT " + limit);

        return deploymentTaskMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private List<UnifiedTaskVO> listBatchInferenceTasks(Long userId, int limit) {
        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .orderByDesc(BatchInferenceTask::getCreatedTime)
                .last("LIMIT " + limit);

        return batchInferenceTaskMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private List<UnifiedTaskVO> listCompressionTasks(Long userId, int limit) {
        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId)
                .orderByDesc(CompressionExperiment::getCreatedTime)
                .last("LIMIT " + limit);

        return compressionExperimentMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private UnifiedTaskVO toVO(ModelConversionTask task) {
        return new UnifiedTaskVO(
                task.getId(),
                TaskType.CONVERSION.name(),
                task.getTaskName(),
                task.getStatus(),
                NormalizedTaskStatus.fromRaw(task.getStatus()).name(),
                "conversionType=" + safe(task.getConversionType())
                        + "，sourceModelVersionId=" + safe(task.getSourceModelVersionId())
                        + "，outputModelVersionId=" + safe(task.getOutputModelVersionId())
                        + "，exitCode=" + safe(task.getExitCode()),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getFinishedTime(),
                task.getErrorMessage()
        );
    }

    private UnifiedTaskVO toVO(DeploymentTask task) {
        return new UnifiedTaskVO(
                task.getId(),
                TaskType.DEPLOYMENT.name(),
                task.getTaskName(),
                task.getStatus(),
                NormalizedTaskStatus.fromRaw(task.getStatus()).name(),
                "modelVersionId=" + safe(task.getModelVersionId())
                        + "，target=" + safe(task.getTarget())
                        + "，confidence=" + decimal(task.getConfidence())
                        + "，latencyMs=" + decimal(task.getLatencyMs()),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getFinishedTime(),
                task.getErrorMessage()
        );
    }

    private UnifiedTaskVO toVO(BatchInferenceTask task) {
        return new UnifiedTaskVO(
                task.getId(),
                TaskType.BATCH_INFERENCE.name(),
                task.getTaskName(),
                task.getStatus(),
                NormalizedTaskStatus.fromRaw(task.getStatus()).name(),
                "modelVersionId=" + safe(task.getModelVersionId())
                        + "，totalCount=" + safe(task.getTotalCount())
                        + "，successCount=" + safe(task.getSuccessCount())
                        + "，failedCount=" + safe(task.getFailedCount())
                        + "，avgLatencyMs=" + decimal(task.getAvgLatencyMs()),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getFinishedTime(),
                task.getErrorMessage()
        );
    }

    private UnifiedTaskVO toVO(CompressionExperiment task) {
        return new UnifiedTaskVO(
                task.getId(),
                TaskType.COMPRESSION.name(),
                task.getExperimentName(),
                task.getStatus(),
                NormalizedTaskStatus.fromRaw(task.getStatus()).name(),
                "method=" + safe(task.getMethod())
                        + "，compressionRate=" + decimal(task.getCompressionRate())
                        + "，accuracyDrop=" + decimal(task.getAccuracyDrop())
                        + "，latencySpeedup=" + decimal(task.getLatencySpeedup())
                        + "，status=" + safe(task.getStatus()),
                task.getCreatedTime(),
                null,
                task.getFinishedTime(),
                task.getErrorMessage()
        );
    }

    private ModelConversionTask getConversionTask(Long userId, Long taskId) {
        ModelConversionTask task = modelConversionTaskMapper.selectById(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BusinessException("模型转换任务不存在");
        }
        return task;
    }

    private DeploymentTask getDeploymentTask(Long userId, Long taskId) {
        DeploymentTask task = deploymentTaskMapper.selectById(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BusinessException("部署任务不存在");
        }
        return task;
    }

    private BatchInferenceTask getBatchInferenceTask(Long userId, Long taskId) {
        BatchInferenceTask task = batchInferenceTaskMapper.selectById(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BusinessException("批量推理任务不存在");
        }
        return task;
    }

    private CompressionExperiment getCompressionExperiment(Long userId, Long taskId) {
        CompressionExperiment task = compressionExperimentMapper.selectById(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BusinessException("压缩实验不存在");
        }
        return task;
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }

    private void checkTaskId(Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException("taskId 不合法");
        }
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return 20;
        }
        return Math.min(limit, 100);
    }

    private String safe(Object value) {
        return value == null ? "null" : String.valueOf(value);
    }

    private String decimal(BigDecimal value) {
        return value == null ? "null" : value.stripTrailingZeros().toPlainString();
    }
}
