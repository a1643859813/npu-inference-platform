package com.example.demo.mq;

import com.example.demo.dto.CreateModelConversionTaskRequest;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.exception.BusinessException;
import com.example.demo.observability.ModelForgeMetrics;
import com.example.demo.service.DeploymentTaskService;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Dispatches asynchronous inference and model conversion jobs to RabbitMQ with Redis idempotency
 * and MinIO object storage persistence.
 */
@Service
public class AsyncTaskDispatcherService {

    private final RabbitTemplate rabbitTemplate;
    private final TaskIdempotencyService taskIdempotencyService;
    private final MinioStorageService minioStorageService;
    private final DeploymentTaskService deploymentTaskService;
    private final ModelConversionTaskService modelConversionTaskService;
    private final ModelForgeMetrics metrics;
    private final TaskOutboxService taskOutboxService;

    @Value("${npu.remote.local-temp-dir:./data/npu-temp}")
    private String localTempDir;

    public AsyncTaskDispatcherService(RabbitTemplate rabbitTemplate,
                                      TaskIdempotencyService taskIdempotencyService,
                                      MinioStorageService minioStorageService,
                                      DeploymentTaskService deploymentTaskService,
                                      ModelConversionTaskService modelConversionTaskService) {
        this(rabbitTemplate, taskIdempotencyService, minioStorageService,
                deploymentTaskService, modelConversionTaskService, (ModelForgeMetrics) null, (TaskOutboxService) null);
    }

    @Autowired
    public AsyncTaskDispatcherService(RabbitTemplate rabbitTemplate,
                                      TaskIdempotencyService taskIdempotencyService,
                                      MinioStorageService minioStorageService,
                                      DeploymentTaskService deploymentTaskService,
                                      ModelConversionTaskService modelConversionTaskService,
                                      ObjectProvider<ModelForgeMetrics> metricsProvider,
                                      ObjectProvider<TaskOutboxService> outboxServiceProvider) {
        this(rabbitTemplate, taskIdempotencyService, minioStorageService,
                deploymentTaskService, modelConversionTaskService,
                metricsProvider == null ? null : metricsProvider.getIfAvailable(),
                outboxServiceProvider == null ? null : outboxServiceProvider.getIfAvailable());
    }

    public AsyncTaskDispatcherService(RabbitTemplate rabbitTemplate,
                                      TaskIdempotencyService taskIdempotencyService,
                                      MinioStorageService minioStorageService,
                                      DeploymentTaskService deploymentTaskService,
                                      ModelConversionTaskService modelConversionTaskService,
                                      ModelForgeMetrics metrics) {
        this(rabbitTemplate, taskIdempotencyService, minioStorageService,
                deploymentTaskService, modelConversionTaskService, metrics, null);
    }

    public AsyncTaskDispatcherService(RabbitTemplate rabbitTemplate,
                                      TaskIdempotencyService taskIdempotencyService,
                                      MinioStorageService minioStorageService,
                                      DeploymentTaskService deploymentTaskService,
                                      ModelConversionTaskService modelConversionTaskService,
                                      ModelForgeMetrics metrics,
                                      TaskOutboxService taskOutboxService) {
        this.rabbitTemplate = rabbitTemplate;
        this.taskIdempotencyService = taskIdempotencyService;
        this.minioStorageService = minioStorageService;
        this.deploymentTaskService = deploymentTaskService;
        this.modelConversionTaskService = modelConversionTaskService;
        this.metrics = metrics;
        this.taskOutboxService = taskOutboxService;
    }

    @Transactional(rollbackFor = Exception.class)
    public AsyncTaskReceiptVO submitInference(Long userId,
                                              Long modelVersionId,
                                              MultipartFile file,
                                              String runtimeMode,
                                              String requestId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("输入图片不能为空");
        }

        String resolvedRequestId = (requestId == null || requestId.isBlank())
                ? UUID.randomUUID().toString().replace("-", "")
                : requestId.trim();
        taskIdempotencyService.acquireOrThrow(userId, resolvedRequestId);

        String origFilename = file.getOriginalFilename();
        String safeFilename = (origFilename == null || origFilename.isBlank())
                ? "input.jpg"
                : Paths.get(origFilename).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");

        String objectKey;
        try {
            byte[] bytes = file.getBytes();
            if (minioStorageService.isEnabled()) {
                String key = "async-inputs/user-" + userId + "/" + resolvedRequestId + "_" + safeFilename;
                StoredObjectVO stored = minioStorageService.uploadBytes(key, bytes, file.getContentType());
                objectKey = stored.objectKey();
            } else {
                Path dir = Paths.get(localTempDir).toAbsolutePath().normalize();
                Files.createDirectories(dir);
                Path target = dir.resolve("async-" + resolvedRequestId + "_" + safeFilename).normalize();
                Files.write(target, bytes);
                objectKey = "local://" + target;
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("保存异步推理输入文件失败：" + e.getMessage());
        }

        DeploymentTask task = deploymentTaskService.createQueuedTask(
                userId,
                modelVersionId,
                safeFilename,
                objectKey,
                runtimeMode
        );

        AsyncTaskMessage message = new AsyncTaskMessage(
                "DEPLOYMENT",
                task.getId(),
                userId,
                modelVersionId,
                runtimeMode,
                objectKey,
                safeFilename,
                resolvedRequestId
        );
        publishAfterCommit(message);

        return new AsyncTaskReceiptVO(
                "DEPLOYMENT",
                task.getId(),
                task.getStatus(),
                resolvedRequestId,
                objectKey,
                "异步推理任务已提交至 RabbitMQ 调度队列"
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public AsyncTaskReceiptVO submitConversion(Long userId,
                                               CreateModelConversionTaskRequest request,
                                               String requestId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
        String resolvedRequestId = (requestId == null || requestId.isBlank())
                ? UUID.randomUUID().toString().replace("-", "")
                : requestId.trim();
        taskIdempotencyService.acquireOrThrow(userId, resolvedRequestId);

        ModelConversionTask task = modelConversionTaskService.createQueuedTask(userId, request);

        AsyncTaskMessage message = new AsyncTaskMessage(
                "CONVERSION",
                task.getId(),
                userId,
                request.getSourceModelVersionId(),
                null,
                null,
                task.getOutputFilename(),
                resolvedRequestId
        );
        publishAfterCommit(message);

        return new AsyncTaskReceiptVO(
                "CONVERSION",
                task.getId(),
                task.getStatus(),
                resolvedRequestId,
                null,
                "异步模型转换任务已提交至 RabbitMQ 调度队列"
        );
    }

    /**
     * Persists a Transactional Outbox row inside the active DB transaction and dispatches after commit.
     */
    private void publishAfterCommit(AsyncTaskMessage message) {
        if (metrics != null) {
            metrics.recordTaskSubmitted(message.getTaskType());
        }
        TaskOutboxMessage outbox = taskOutboxService == null ? null : taskOutboxService.savePending(message);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    if (taskOutboxService != null && outbox != null) {
                        taskOutboxService.tryPublishNow(outbox.getId());
                    } else {
                        rabbitTemplate.convertAndSend(RabbitMqConfig.TASK_EXCHANGE, RabbitMqConfig.TASK_ROUTING_KEY, message);
                    }
                }
            });
            return;
        }
        if (taskOutboxService != null && outbox != null) {
            taskOutboxService.tryPublishNow(outbox.getId());
        } else {
            rabbitTemplate.convertAndSend(RabbitMqConfig.TASK_EXCHANGE, RabbitMqConfig.TASK_ROUTING_KEY, message);
        }
    }
}
