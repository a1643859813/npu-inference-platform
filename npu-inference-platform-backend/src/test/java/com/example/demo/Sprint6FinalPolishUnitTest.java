package com.example.demo;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.demo.config.ModelConversionProperties;
import com.example.demo.dto.LoginRequest;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.mapper.UserMapper;
import com.example.demo.mq.AsyncTaskMessage;
import com.example.demo.mq.RabbitMqConfig;
import com.example.demo.mq.TaskOutboxMessage;
import com.example.demo.mq.TaskOutboxMessageMapper;
import com.example.demo.mq.TaskOutboxService;
import com.example.demo.runtime.ConversionExecutionResult;
import com.example.demo.runtime.InferenceRuntimeExecutor;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeType;
import com.example.demo.service.AuthService;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.service.RedisService;
import com.example.demo.service.TaskStatusLogService;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import com.example.demo.vo.LoginResponse;
import com.example.demo.vo.ModelConversionTaskVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Sprint6FinalPolishUnitTest {

    @BeforeAll
    static void initMybatisPlusCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, TaskOutboxMessage.class);
        TableInfoHelper.initTableInfo(assistant, ModelConversionTask.class);
    }

    @Test
    void outboxServicePublishesAndRetriesOnBrokerFailure() throws Exception {
        TaskOutboxMessageMapper mapper = mock(TaskOutboxMessageMapper.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        DistributedLockService lock = mock(DistributedLockService.class);
        ObjectMapper objectMapper = new ObjectMapper();

        TaskOutboxService service = new TaskOutboxService(mapper, rabbit, objectMapper, lock);
        AsyncTaskMessage msg = new AsyncTaskMessage("DEPLOYMENT", 99L, 7L, 2L, "SIMULATED_CLUSTER", "k", "f.jpg", "req-99");

        TaskOutboxMessage saved = service.savePending(msg);
        saved.setId(1L);
        assertEquals("PENDING", saved.getStatus());
        verify(mapper).insert(any(TaskOutboxMessage.class));

        when(mapper.selectById(1L)).thenReturn(saved);
        when(mapper.update(isNull(), any())).thenReturn(1);

        service.tryPublishNow(1L);
        verify(rabbit).convertAndSend(eq(RabbitMqConfig.TASK_EXCHANGE), eq(RabbitMqConfig.TASK_ROUTING_KEY), any(AsyncTaskMessage.class));

        // Failure triggers exponential backoff and subsequent relay succeeds
        doThrow(new RuntimeException("Broker temporarily down"))
                .doNothing()
                .when(rabbit).convertAndSend(anyString(), anyString(), any(AsyncTaskMessage.class));
        when(mapper.selectList(any())).thenReturn(List.of(saved));

        int failedRelay = service.relayPendingMessages();
        assertEquals(0, failedRelay);

        int recoveredRelay = service.relayPendingMessages();
        assertEquals(1, recoveredRelay);
    }

    @Test
    void authServiceIssuesRotatesAndRevokesRefreshTokens() {
        UserMapper userMapper = mock(UserMapper.class);
        RedisService redisService = mock(RedisService.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        User user = new User(7L, "mf_ops", "OPS");
        user.setPassword(encoder.encode("OpsPass123!"));

        when(userMapper.selectOne(any())).thenReturn(user);
        when(userMapper.selectById(7L)).thenReturn(user);

        AuthService authService = new AuthService(userMapper, redisService);

        LoginRequest loginReq = new LoginRequest();
        loginReq.setName("mf_ops");
        loginReq.setPassword("OpsPass123!");

        LoginResponse loginRes = authService.login(loginReq);
        assertNotNull(loginRes.getToken());
        assertNotNull(loginRes.getRefreshToken());
        verify(redisService).set(eq("auth:refresh:" + loginRes.getRefreshToken()), eq("7"), eq(604800L));

        when(redisService.get("auth:refresh:" + loginRes.getRefreshToken())).thenReturn("7");
        user.setRole("ADMIN");
        LoginResponse refreshed = authService.refresh(loginRes.getRefreshToken());
        assertEquals("ADMIN", refreshed.getRole());
        assertNotEquals(loginRes.getRefreshToken(), refreshed.getRefreshToken());
        verify(redisService).delete("auth:refresh:" + loginRes.getRefreshToken());

        when(redisService.get("auth:user-refresh:7")).thenReturn(refreshed.getRefreshToken());
        authService.logout(refreshed.getToken());
        verify(redisService).delete("auth:refresh:" + refreshed.getRefreshToken());
        verify(redisService).set(startsWith("token:blacklist:"), eq("logout"), anyLong());

        when(redisService.get("auth:refresh:revoked")).thenReturn(null);
        BusinessException ex = assertThrows(BusinessException.class, () -> authService.refresh("revoked"));
        assertEquals(401, ex.getCode());
    }

    @Test
    void conversionOutputVersionAutoSyncsSha256ToMinio(@TempDir Path tempDir) throws Exception {
        ModelConversionTaskMapper convMapper = mock(ModelConversionTaskMapper.class);
        ModelVersionMapper versionMapper = mock(ModelVersionMapper.class);
        ModelConversionProperties props = new ModelConversionProperties();
        TaskStatusLogService statusLog = mock(TaskStatusLogService.class);
        RuntimeExecutorRegistry registry = mock(RuntimeExecutorRegistry.class);
        InferenceRuntimeExecutor executor = mock(InferenceRuntimeExecutor.class);
        MinioStorageService minio = mock(MinioStorageService.class);

        Path modelDir = tempDir.resolve("model-1");
        Files.createDirectories(modelDir);
        Path srcFile = modelDir.resolve("sar_res_v1.pth");
        byte[] srcBytes = "source-pth".getBytes(StandardCharsets.UTF_8);
        Files.write(srcFile, srcBytes);

        ModelVersion sourceVersion = new ModelVersion();
        sourceVersion.setId(1L);
        sourceVersion.setUserId(7L);
        sourceVersion.setModelId(1L);
        sourceVersion.setFormat("PTH");
        sourceVersion.setOriginalFilename("sar_res_v1.pth");
        sourceVersion.setFilePath("model-1/sar_res_v1.pth");

        ModelConversionTask task = new ModelConversionTask();
        task.setId(55L);
        task.setUserId(7L);
        task.setModelId(1L);
        task.setSourceModelVersionId(1L);
        task.setConversionType("PTH_TO_ONNX");
        task.setTargetFormat("ONNX");
        task.setTargetVersionName("v2-onnx");
        task.setOutputFilename("sar_res_v2.onnx");
        task.setOutputRelativePath("model-1/sar_res_v2.onnx");
        task.setStatus("QUEUED");

        when(convMapper.selectById(55L)).thenReturn(task);
        when(versionMapper.selectById(1L)).thenReturn(sourceVersion);
        when(registry.resolve(null)).thenReturn(executor);
        when(executor.getType()).thenReturn(RuntimeType.SIMULATED_CLUSTER);
        when(convMapper.update(isNull(), any())).thenReturn(1);

        byte[] onnxBytes = "converted-onnx-binary".getBytes(StandardCharsets.UTF_8);
        String expectedSha = MinioStorageService.sha256Hex(onnxBytes);
        when(executor.convertModel(any(), any(), anyString(), anyString())).thenAnswer(inv -> {
            Path out = inv.getArgument(1);
            Files.createDirectories(out.getParent());
            Files.write(out, onnxBytes);
            return new ConversionExecutionResult(true, false, 0, "SIMULATED_CLUSTER", "sim-node", "sim", "ok", "");
        });
        when(minio.isEnabled()).thenReturn(true);
        when(minio.uploadContentAddressed(eq("models/sha256"), eq("sar_res_v2.onnx"), any(), eq("application/octet-stream")))
                .thenReturn(new StoredObjectVO("modelforge-assets", "models/sha256/" + expectedSha + ".onnx", expectedSha, onnxBytes.length, "http://url", false));

        ModelConversionTaskService service = new ModelConversionTaskService(
                convMapper, versionMapper, props, statusLog, registry, minio
        );
        ReflectionTestUtils.setField(service, "modelStorageDir", tempDir.toString());

        ModelConversionTaskVO vo = service.executeQueuedTask(55L, 7L);
        assertEquals("SUCCESS", vo.getStatus());

        ArgumentCaptor<ModelVersion> versionCaptor = ArgumentCaptor.forClass(ModelVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        ModelVersion outputVersion = versionCaptor.getValue();
        assertEquals(expectedSha, outputVersion.getFileSha256());
        assertEquals("models/sha256/" + expectedSha + ".onnx", outputVersion.getStorageObjectKey());
    }
}
