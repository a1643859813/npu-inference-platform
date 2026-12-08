package com.example.demo.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.observability.ModelForgeMetrics;
import com.example.demo.service.TaskStatusLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Persists exhausted RabbitMQ tasks into MySQL (`task_dead_letter`) and supports manual DLQ replay.
 */
@Service
public class AsyncTaskDlqService {

    private static final Logger log = LoggerFactory.getLogger(AsyncTaskDlqService.class);

    private final TaskDeadLetterMapper taskDeadLetterMapper;
    private final DeploymentTaskMapper deploymentTaskMapper;
    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final TaskStatusLogService taskStatusLogService;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final ModelForgeMetrics metrics;

    @Autowired
    public AsyncTaskDlqService(TaskDeadLetterMapper taskDeadLetterMapper,
                               DeploymentTaskMapper deploymentTaskMapper,
                               ModelConversionTaskMapper modelConversionTaskMapper,
                               TaskStatusLogService taskStatusLogService,
                               RabbitTemplate rabbitTemplate,
                               ObjectMapper objectMapper,
                               ObjectProvider<ModelForgeMetrics> metricsProvider) {
        this(taskDeadLetterMapper, deploymentTaskMapper, modelConversionTaskMapper,
                taskStatusLogService, rabbitTemplate, objectMapper,
                metricsProvider == null ? null : metricsProvider.getIfAvailable());
    }

    public AsyncTaskDlqService(TaskDeadLetterMapper taskDeadLetterMapper,
                               DeploymentTaskMapper deploymentTaskMapper,
                               ModelConversionTaskMapper modelConversionTaskMapper,
                               TaskStatusLogService taskStatusLogService,
                               RabbitTemplate rabbitTemplate,
                               ObjectMapper objectMapper,
                               ModelForgeMetrics metrics) {
        this.taskDeadLetterMapper = taskDeadLetterMapper;
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.taskStatusLogService = taskStatusLogService;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    public TaskDeadLetter recordDeadLetter(AsyncTaskMessage msg, String errorMessage) {
        if (msg == null || msg.getTaskId() == null) {
            return null;
        }
        TaskDeadLetter record = new TaskDeadLetter();
        record.setUserId(msg.getUserId() == null ? 0L : msg.getUserId());
        record.setTaskType(normalizeTaskType(msg.getTaskType()));
        record.setTaskId(msg.getTaskId());
        record.setModelVersionId(msg.getModelVersionId());
        record.setRuntimeMode(msg.getRuntimeMode());
        record.setObjectKey(msg.getObjectKey());
        record.setOriginalFilename(msg.getOriginalFilename());
        record.setRequestId(msg.getRequestId());
        record.setPayloadJson(serializePayload(msg));
        record.setErrorMessage(truncate(errorMessage, 2000));
        record.setStatus("PENDING");
        record.setReplayCount(0);
        record.setCreatedTime(LocalDateTime.now());
        taskDeadLetterMapper.insert(record);
        return record;
    }

    public List<TaskDeadLetter> listByUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
        return taskDeadLetterMapper.selectList(
                new LambdaQueryWrapper<TaskDeadLetter>()
                        .eq(TaskDeadLetter::getUserId, userId)
                        .orderByDesc(TaskDeadLetter::getCreatedTime)
                        .orderByDesc(TaskDeadLetter::getId)
                        .last("LIMIT 50")
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public AsyncTaskReceiptVO replay(Long userId, Long dlqId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
        if (dlqId == null || dlqId <= 0) {
            throw new BusinessException("死信记录 ID 不合法");
        }
        TaskDeadLetter dlq = taskDeadLetterMapper.selectById(dlqId);
        if (dlq == null) {
            throw new BusinessException("死信记录不存在");
        }
        if (!userId.equals(dlq.getUserId())) {
            throw new BusinessException("无权重放该死信记录");
        }

        String taskType = normalizeTaskType(dlq.getTaskType());
        TaskType enumType = "CONVERSION".equals(taskType) ? TaskType.CONVERSION : TaskType.DEPLOYMENT;

        if ("CONVERSION".equals(taskType)) {
            ModelConversionTask conv = modelConversionTaskMapper.selectById(dlq.getTaskId());
            if (conv == null || !userId.equals(conv.getUserId())) {
                throw new BusinessException("关联的模型转换任务不存在");
            }
            if ("RUNNING".equals(conv.getStatus()) || "SUCCESS".equals(conv.getStatus())) {
                throw new BusinessException("转换任务当前状态为 " + conv.getStatus() + "，无需重放");
            }
            int updated = modelConversionTaskMapper.update(
                    null,
                    new LambdaUpdateWrapper<ModelConversionTask>()
                            .eq(ModelConversionTask::getId, conv.getId())
                            .eq(ModelConversionTask::getUserId, userId)
                            .in(ModelConversionTask::getStatus, "FAILED", "DEAD_LETTER", "QUEUED")
                            .set(ModelConversionTask::getStatus, "QUEUED")
                            .set(ModelConversionTask::getErrorMessage, null)
                            .set(ModelConversionTask::getFinishedTime, null)
                            .set(ModelConversionTask::getUpdatedTime, LocalDateTime.now())
            );
            if (updated == 0) {
                throw new BusinessException("转换任务状态已变更，重放失败");
            }
        } else {
            DeploymentTask dep = deploymentTaskMapper.selectById(dlq.getTaskId());
            if (dep == null || !userId.equals(dep.getUserId())) {
                throw new BusinessException("关联的推理部署任务不存在");
            }
            if ("RUNNING".equals(dep.getStatus()) || "SUCCESS".equals(dep.getStatus())) {
                throw new BusinessException("部署任务当前状态为 " + dep.getStatus() + "，无需重放");
            }
            int updated = deploymentTaskMapper.update(
                    null,
                    new LambdaUpdateWrapper<DeploymentTask>()
                            .eq(DeploymentTask::getId, dep.getId())
                            .eq(DeploymentTask::getUserId, userId)
                            .in(DeploymentTask::getStatus, "FAILED", "DEAD_LETTER", "QUEUED")
                            .set(DeploymentTask::getStatus, "QUEUED")
                            .set(DeploymentTask::getErrorMessage, null)
                            .set(DeploymentTask::getFinishedTime, null)
            );
            if (updated == 0) {
                throw new BusinessException("部署任务状态已变更，重放失败");
            }
        }

        String newRequestId = "replay-" + UUID.randomUUID().toString().replace("-", "");
        AsyncTaskMessage msg = reconstructMessage(dlq, newRequestId);
        rabbitTemplate.convertAndSend(RabbitMqConfig.TASK_EXCHANGE, RabbitMqConfig.TASK_ROUTING_KEY, msg);

        dlq.setStatus("REPLAYED");
        dlq.setReplayCount((dlq.getReplayCount() == null ? 0 : dlq.getReplayCount()) + 1);
        dlq.setReplayedTime(LocalDateTime.now());
        taskDeadLetterMapper.updateById(dlq);

        taskStatusLogService.record(
                userId,
                enumType,
                dlq.getTaskId(),
                "DEAD_LETTER",
                "QUEUED",
                "死信队列人工重放至 RabbitMQ，dlqId=" + dlqId + ", replayCount=" + dlq.getReplayCount()
        );
        if (metrics != null) {
            metrics.recordDlqReplay(taskType);
            metrics.recordTaskSubmitted(taskType);
        }

        return new AsyncTaskReceiptVO(
                taskType,
                dlq.getTaskId(),
                "QUEUED",
                newRequestId,
                dlq.getObjectKey(),
                "死信任务已重新投递至 RabbitMQ 调度队列"
        );
    }

    private AsyncTaskMessage reconstructMessage(TaskDeadLetter dlq, String newRequestId) {
        if (dlq.getPayloadJson() != null && !dlq.getPayloadJson().isBlank()) {
            try {
                AsyncTaskMessage parsed = objectMapper.readValue(dlq.getPayloadJson(), AsyncTaskMessage.class);
                parsed.setRequestId(newRequestId);
                return parsed;
            } catch (Exception e) {
                log.warn("Failed to deserialize DLQ payloadJson for id={}, rebuilding from columns", dlq.getId(), e);
            }
        }
        return new AsyncTaskMessage(
                normalizeTaskType(dlq.getTaskType()),
                dlq.getTaskId(),
                dlq.getUserId(),
                dlq.getModelVersionId(),
                dlq.getRuntimeMode(),
                dlq.getObjectKey(),
                dlq.getOriginalFilename(),
                newRequestId
        );
    }

    private String serializePayload(AsyncTaskMessage msg) {
        try {
            return objectMapper.writeValueAsString(msg);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String normalizeTaskType(String value) {
        return "CONVERSION".equalsIgnoreCase(value) ? "CONVERSION" : "DEPLOYMENT";
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
