package com.example.demo;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.demo.common.TaskType;
import com.example.demo.config.ModelConversionProperties;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelAssetMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.mq.StaleTaskRecoveryScheduler;
import com.example.demo.runtime.InferenceRuntimeExecutor;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeType;
import com.example.demo.service.DeploymentTaskService;
import com.example.demo.service.ModelConversionTaskService;
import com.example.demo.service.ModelVersionService;
import com.example.demo.service.NpuInferService;
import com.example.demo.service.TaskStatusLogService;
import com.example.demo.storage.MinioProperties;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import com.example.demo.vo.DeploymentTaskVO;
import com.example.demo.vo.ModelConversionTaskVO;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.messages.ErrorResponse;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Sprint1ReliabilityUnitTest {

    @BeforeAll
    static void initMybatisPlusLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, DeploymentTask.class);
        TableInfoHelper.initTableInfo(assistant, ModelConversionTask.class);
    }

    @Test
    void deploymentExecuteQueuedTaskSkipsWhenCasFails() throws Exception {
        DeploymentTaskMapper deploymentTaskMapper = mock(DeploymentTaskMapper.class);
        ModelVersionMapper modelVersionMapper = mock(ModelVersionMapper.class);
        NpuInferService npuInferService = mock(NpuInferService.class);
        TaskStatusLogService taskStatusLogService = mock(TaskStatusLogService.class);
        RuntimeExecutorRegistry registry = mock(RuntimeExecutorRegistry.class);
        InferenceRuntimeExecutor executor = mock(InferenceRuntimeExecutor.class);

        DeploymentTask existing = new DeploymentTask();
        existing.setId(10L);
        existing.setUserId(7L);
        existing.setModelId(1L);
        existing.setModelVersionId(2L);
        existing.setStatus("RUNNING");

        ModelVersion version = new ModelVersion();
        version.setId(2L);
        version.setUserId(7L);
        version.setModelId(1L);
        version.setFormat("ONNX");

        when(deploymentTaskMapper.selectById(10L)).thenReturn(existing);
        when(modelVersionMapper.selectById(2L)).thenReturn(version);
        when(registry.resolve("SIMULATED_CLUSTER")).thenReturn(executor);
        when(executor.getType()).thenReturn(RuntimeType.SIMULATED_CLUSTER);
        when(deploymentTaskMapper.update(isNull(), any())).thenReturn(0);

        DeploymentTaskService service = new DeploymentTaskService(
                deploymentTaskMapper, modelVersionMapper, npuInferService, taskStatusLogService, registry
        );

        DeploymentTaskVO vo = service.executeQueuedTask(10L, 7L, new byte[]{1, 2, 3}, "sar.jpg", "SIMULATED_CLUSTER");
        assertEquals("RUNNING", vo.getStatus());
        verify(executor, never()).inferSingle(any(), anyString(), anyString(), any());
    }

    @Test
    void conversionExecuteQueuedTaskSkipsWhenCasFails() {
        ModelConversionTaskMapper conversionMapper = mock(ModelConversionTaskMapper.class);
        ModelVersionMapper versionMapper = mock(ModelVersionMapper.class);
        ModelConversionProperties props = new ModelConversionProperties();
        TaskStatusLogService statusLogService = mock(TaskStatusLogService.class);
        RuntimeExecutorRegistry registry = mock(RuntimeExecutorRegistry.class);
        InferenceRuntimeExecutor executor = mock(InferenceRuntimeExecutor.class);

        ModelConversionTask existing = new ModelConversionTask();
        existing.setId(20L);
        existing.setUserId(7L);
        existing.setModelId(1L);
        existing.setSourceModelVersionId(2L);
        existing.setStatus("SUCCESS");

        ModelVersion sourceVersion = new ModelVersion();
        sourceVersion.setId(2L);
        sourceVersion.setUserId(7L);
        sourceVersion.setModelId(1L);
        sourceVersion.setFormat("PTH");

        when(conversionMapper.selectById(20L)).thenReturn(existing);
        when(versionMapper.selectById(2L)).thenReturn(sourceVersion);
        when(registry.resolve(null)).thenReturn(executor);
        when(executor.getType()).thenReturn(RuntimeType.SIMULATED_CLUSTER);
        when(conversionMapper.update(isNull(), any())).thenReturn(0);

        ModelConversionTaskService service = new ModelConversionTaskService(
                conversionMapper, versionMapper, props, statusLogService, registry
        );

        ModelConversionTaskVO vo = service.executeQueuedTask(20L, 7L);
        assertEquals("SUCCESS", vo.getStatus());
        verify(executor, never()).convertModel(any(), any(), anyString(), anyString());
    }

    @Test
    void staleTaskRecoverySchedulerMarksRunningTasksFailed() {
        DeploymentTaskMapper deploymentMapper = mock(DeploymentTaskMapper.class);
        ModelConversionTaskMapper conversionMapper = mock(ModelConversionTaskMapper.class);
        TaskStatusLogService logService = mock(TaskStatusLogService.class);
        DistributedLockService lockService = mock(DistributedLockService.class);

        DeploymentTask staleDep = new DeploymentTask();
        staleDep.setId(101L);
        staleDep.setUserId(7L);
        staleDep.setStatus("RUNNING");

        ModelConversionTask staleConv = new ModelConversionTask();
        staleConv.setId(202L);
        staleConv.setUserId(7L);
        staleConv.setStatus("RUNNING");

        when(deploymentMapper.selectList(any())).thenReturn(List.of(staleDep));
        when(conversionMapper.selectList(any())).thenReturn(List.of(staleConv));
        when(deploymentMapper.update(isNull(), any())).thenReturn(1);
        when(conversionMapper.update(isNull(), any())).thenReturn(1);

        StaleTaskRecoveryScheduler scheduler = new StaleTaskRecoveryScheduler(
                deploymentMapper, conversionMapper, logService, lockService
        );

        int recovered = scheduler.recoverStaleTasksBefore(LocalDateTime.now());
        assertEquals(2, recovered);
        verify(logService).record(eq(7L), eq(TaskType.DEPLOYMENT), eq(101L), eq("RUNNING"), eq("FAILED"), anyString());
        verify(logService).record(eq(7L), eq(TaskType.CONVERSION), eq(202L), eq("RUNNING"), eq("FAILED"), anyString());
    }

    @Test
    void minioUploadContentAddressedDeduplicatesOnSecondUpload() throws Exception {
        MinioProperties props = new MinioProperties();
        props.setEnabled(true);
        props.setEndpoint("http://127.0.0.1:9000");
        props.setBucket("modelforge");
        props.setAccessKey("modelforge");
        props.setSecretKey("modelforge123");
        props.setPresignExpirySeconds(3600);

        MinioStorageService storageService = new MinioStorageService(props);
        MinioClient mockClient = mock(MinioClient.class);
        ReflectionTestUtils.setField(storageService, "cachedClient", mockClient);

        when(mockClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        ErrorResponseException notFound = mock(ErrorResponseException.class);
        when(notFound.errorResponse()).thenReturn(new ErrorResponse("NoSuchKey", "not found", "modelforge", "k", "r", "h", "i"));
        when(mockClient.statObject(any(StatObjectArgs.class)))
                .thenThrow(notFound)
                .thenReturn(mock(StatObjectResponse.class));
        when(mockClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://127.0.0.1:9000/modelforge/presigned");

        byte[] weights = "sar-resnet18-weights".getBytes(StandardCharsets.UTF_8);
        String expectedSha = MinioStorageService.sha256Hex(weights);

        StoredObjectVO first = storageService.uploadContentAddressed("models/sha256", "resnet.pth", weights, "application/octet-stream");
        StoredObjectVO second = storageService.uploadContentAddressed("models/sha256", "duplicate.pth", weights, "application/octet-stream");

        assertFalse(first.deduplicated());
        assertTrue(second.deduplicated());
        assertEquals(expectedSha, first.sha256());
        assertEquals(expectedSha, second.sha256());
        assertEquals("models/sha256/" + expectedSha + ".pth", first.objectKey());
        assertEquals(first.objectKey(), second.objectKey());
        verify(mockClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void modelVersionServiceReturnsPresignedUrlAndRejectsLegacyMissingKey() {
        ModelAssetMapper assetMapper = mock(ModelAssetMapper.class);
        ModelVersionMapper versionMapper = mock(ModelVersionMapper.class);
        MinioStorageService minioStorageService = mock(MinioStorageService.class);
        ObjectProvider<MinioStorageService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(minioStorageService);

        ModelVersion withMinio = new ModelVersion();
        withMinio.setId(5L);
        withMinio.setUserId(7L);
        withMinio.setStorageObjectKey("models/sha256/abc.pth");

        ModelVersion legacy = new ModelVersion();
        legacy.setId(6L);
        legacy.setUserId(7L);
        legacy.setStorageObjectKey(null);

        when(versionMapper.selectById(5L)).thenReturn(withMinio);
        when(versionMapper.selectById(6L)).thenReturn(legacy);
        when(minioStorageService.isEnabled()).thenReturn(true);
        when(minioStorageService.getPresignedUrl("models/sha256/abc.pth", 0))
                .thenReturn("http://127.0.0.1:9000/modelforge/models/sha256/abc.pth?sig=ok");

        ModelVersionService service = new ModelVersionService(assetMapper, versionMapper, provider);

        String url = service.getDownloadUrl(7L, 5L);
        assertTrue(url.contains("models/sha256/abc.pth"));
        assertThrows(BusinessException.class, () -> service.getDownloadUrl(7L, 6L));
    }
}
