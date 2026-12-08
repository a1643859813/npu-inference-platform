package com.example.demo.mq;

import com.example.demo.common.TaskType;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.example.demo.observability.ModelForgeMetrics;
import com.example.demo.service.DeploymentTaskService;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.service.TaskStatusLogService;
import com.example.demo.storage.MinioStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * RabbitMQ consumer executing queued inference and model conversion jobs under Redisson locks,
 * with Dead-Letter Queue (DLQ) auditing for exhausted retries.
 */
@Component
public class AsyncTaskConsumer {

    private static final Logger log = LoggerFactory.getLogger(AsyncTaskConsumer.class);

    private final DistributedLockService distributedLockService;
    private final MinioStorageService minioStorageService;
    private final DeploymentTaskService deploymentTaskService;
    private final ModelConversionTaskService modelConversionTaskService;
    private final TaskStatusLogService taskStatusLogService;
    private final AsyncTaskDlqService asyncTaskDlqService;
    private final ModelForgeMetrics metrics;

    @Value("${modelforge.lock.wait-seconds:3}")
    private long lockWaitSeconds;

    @Value("${modelforge.lock.lease-seconds:60}")
    private long lockLeaseSeconds;

    public AsyncTaskConsumer(DistributedLockService distributedLockService,
                             MinioStorageService minioStorageService,
                             DeploymentTaskService deploymentTaskService,
                             ModelConversionTaskService modelConversionTaskService,
                             TaskStatusLogService taskStatusLogService) {
        this(distributedLockService, minioStorageService, deploymentTaskService,
                modelConversionTaskService, taskStatusLogService,
                (AsyncTaskDlqService) null, (ModelForgeMetrics) null);
    }

    @Autowired
    public AsyncTaskConsumer(DistributedLockService distributedLockService,
                             MinioStorageService minioStorageService,
                             DeploymentTaskService deploymentTaskService,
                             ModelConversionTaskService modelConversionTaskService,
                             TaskStatusLogService taskStatusLogService,
                             ObjectProvider<AsyncTaskDlqService> dlqServiceProvider,
                             ObjectProvider<ModelForgeMetrics> metricsProvider) {
        this(distributedLockService, minioStorageService, deploymentTaskService,
                modelConversionTaskService, taskStatusLogService,
                dlqServiceProvider == null ? null : dlqServiceProvider.getIfAvailable(),
                metricsProvider == null ? null : metricsProvider.getIfAvailable());
    }

    public AsyncTaskConsumer(DistributedLockService distributedLockService,
                             MinioStorageService minioStorageService,
                             DeploymentTaskService deploymentTaskService,
                             ModelConversionTaskService modelConversionTaskService,
                             TaskStatusLogService taskStatusLogService,
                             AsyncTaskDlqService asyncTaskDlqService,
                             ModelForgeMetrics metrics) {
        this.distributedLockService = distributedLockService;
        this.minioStorageService = minioStorageService;
        this.deploymentTaskService = deploymentTaskService;
        this.modelConversionTaskService = modelConversionTaskService;
        this.taskStatusLogService = taskStatusLogService;
        this.asyncTaskDlqService = asyncTaskDlqService;
        this.metrics = metrics;
    }

    @RabbitListener(queues = RabbitMqConfig.TASK_QUEUE)
    public void handleTask(AsyncTaskMessage msg) {
        if (msg == null || msg.getTaskType() == null || msg.getTaskId() == null) {
            log.warn("Received invalid async task message: {}", msg);
            return;
        }
        long startMs = System.currentTimeMillis();
        String status = "SUCCESS";
        try {
            String lockKey = "lock:async-task:" + msg.getTaskType() + ":" + msg.getTaskId();
            distributedLockService.tryLockAndRun(lockKey, lockWaitSeconds, lockLeaseSeconds, () -> {
                if ("DEPLOYMENT".equalsIgnoreCase(msg.getTaskType())) {
                    byte[] imageBytes = loadInputBytes(msg.getObjectKey());
                    deploymentTaskService.executeQueuedTask(
                            msg.getTaskId(),
                            msg.getUserId(),
                            imageBytes,
                            msg.getOriginalFilename(),
                            msg.getRuntimeMode()
                    );
                } else if ("CONVERSION".equalsIgnoreCase(msg.getTaskType())) {
                    String versionLock = "lock:model-convert:version:" + msg.getModelVersionId();
                    distributedLockService.tryLockAndRun(versionLock, lockWaitSeconds, lockLeaseSeconds, () ->
                            modelConversionTaskService.executeQueuedTask(msg.getTaskId(), msg.getUserId())
                    );
                } else {
                    throw new BusinessException("未知异步任务类型：" + msg.getTaskType());
                }
            });
        } catch (RuntimeException ex) {
            status = "FAILED";
            throw ex;
        } finally {
            if (metrics != null) {
                metrics.recordTaskCompleted(msg.getTaskType(), status, System.currentTimeMillis() - startMs);
            }
        }
    }

    @RabbitListener(queues = RabbitMqConfig.TASK_DLQ)
    public void handleDeadLetter(AsyncTaskMessage msg) {
        if (msg == null || msg.getTaskId() == null) {
            return;
        }
        log.error("Task entered DLQ after retries exhausted: taskType={}, taskId={}, requestId={}",
                msg.getTaskType(), msg.getTaskId(), msg.getRequestId());
        if (metrics != null) {
            metrics.recordDlqMessage(msg.getTaskType());
        }
        String reason = "重试耗尽进入死信队列，requestId=" + msg.getRequestId();
        try {
            if (asyncTaskDlqService != null) {
                asyncTaskDlqService.recordDeadLetter(msg, reason);
            }
            TaskType type = "CONVERSION".equalsIgnoreCase(msg.getTaskType())
                    ? TaskType.CONVERSION
                    : TaskType.DEPLOYMENT;
            taskStatusLogService.record(
                    msg.getUserId(),
                    type,
                    msg.getTaskId(),
                    "FAILED",
                    "DEAD_LETTER",
                    reason
            );
        } catch (Exception e) {
            log.warn("Failed to record DLQ status log for taskId={}", msg.getTaskId(), e);
        }
    }

    private byte[] loadInputBytes(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return new byte[0];
        }
        if (objectKey.startsWith("local://")) {
            try {
                Path path = Paths.get(objectKey.substring("local://".length()));
                return Files.readAllBytes(path);
            } catch (Exception e) {
                throw new BusinessException("读取本地临时输入文件失败：" + e.getMessage());
            }
        }
        return minioStorageService.downloadBytes(objectKey);
    }
}
