package com.example.demo.mq;

import com.example.demo.dto.CreateModelConversionTaskRequest;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.example.demo.service.DeploymentTaskService;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.service.RateLimitService;
import com.example.demo.storage.MinioStorageService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class Phase2CoreUnitTest {

    @Test
    void rateLimitServiceAllowsOneAndRejectsZeroFromLuaScript() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        RateLimitService rateLimitService = new RateLimitService(redisTemplate);

        when(redisTemplate.execute(any(), eq(List.of("k1")), anyString(), anyString(), eq("5"), anyString()))
                .thenReturn(1L)
                .thenReturn(0L);

        assertDoesNotThrow(() -> rateLimitService.checkRateLimit("k1", 5, 60));
        assertThrows(BusinessException.class, () -> rateLimitService.checkRateLimit("k1", 5, 60));
    }

    @Test
    void distributedLockServiceExecutesWhenAcquiredAndRejectsWhenBusy() throws Exception {
        RedissonClient redisson = mock(RedissonClient.class);
        RLock lock = mock(RLock.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<RedissonClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redisson);
        when(redisson.getLock("lock:test")).thenReturn(lock);
        when(lock.tryLock(3L, 60L, TimeUnit.SECONDS)).thenReturn(true).thenReturn(false);
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        DistributedLockService lockService = new DistributedLockService(provider);

        String result = lockService.executeWithLock("lock:test", 3L, 60L, () -> "ok");
        assertEquals("ok", result);
        verify(lock, times(1)).unlock();

        assertThrows(BusinessException.class,
                () -> lockService.executeWithLock("lock:test", 3L, 60L, () -> "blocked"));
    }

    @Test
    void taskIdempotencyServiceRejectsDuplicateRequestId() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.setIfAbsent(eq("idempotency:task:1:req-100"), eq("LOCKED"), any(Duration.class)))
                .thenReturn(true)
                .thenReturn(false);

        TaskIdempotencyService service = new TaskIdempotencyService(redisTemplate, 600L);

        assertDoesNotThrow(() -> service.acquireOrThrow(1L, "req-100"));
        assertThrows(BusinessException.class, () -> service.acquireOrThrow(1L, "req-100"));
    }

    @Test
    void asyncTaskDispatcherPublishesConversionMessageToRabbitExchange() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        TaskIdempotencyService idempotencyService = mock(TaskIdempotencyService.class);
        MinioStorageService minioStorageService = mock(MinioStorageService.class);
        DeploymentTaskService deploymentTaskService = mock(DeploymentTaskService.class);
        ModelConversionTaskService conversionTaskService = mock(ModelConversionTaskService.class);

        ModelConversionTask queuedTask = new ModelConversionTask();
        queuedTask.setId(42L);
        queuedTask.setStatus("QUEUED");
        queuedTask.setOutputFilename("resnet.onnx");

        CreateModelConversionTaskRequest request = Mockito.mock(CreateModelConversionTaskRequest.class);
        when(request.getSourceModelVersionId()).thenReturn(7L);
        when(conversionTaskService.createQueuedTask(1L, request)).thenReturn(queuedTask);

        AsyncTaskDispatcherService dispatcher = new AsyncTaskDispatcherService(
                rabbitTemplate,
                idempotencyService,
                minioStorageService,
                deploymentTaskService,
                conversionTaskService
        );

        AsyncTaskReceiptVO receipt = dispatcher.submitConversion(1L, request, "req-conv-1");

        assertEquals("CONVERSION", receipt.taskType());
        assertEquals(42L, receipt.taskId());
        assertEquals("QUEUED", receipt.status());
        assertEquals("req-conv-1", receipt.requestId());

        verify(idempotencyService).acquireOrThrow(1L, "req-conv-1");
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.TASK_EXCHANGE),
                eq(RabbitMqConfig.TASK_ROUTING_KEY),
                any(AsyncTaskMessage.class)
        );
    }
}
