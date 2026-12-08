package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.demo.common.TaskType;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.runtime.InferenceRuntimeExecutor;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeType;
import com.example.demo.runtime.SingleInferenceExecutionResult;
import com.example.demo.vo.DeploymentTaskVO;
import com.example.demo.vo.NpuRemoteInferResult;
import com.example.demo.vo.SarInferResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.nio.file.Files;
/**
 * 部署 / 推理任务服务。
 */

@Service
public class DeploymentTaskService {

    private static final Logger log = LoggerFactory.getLogger(DeploymentTaskService.class);

    private final DeploymentTaskMapper deploymentTaskMapper;

    private final ModelVersionMapper modelVersionMapper;

    private final NpuInferService npuInferService;
    private final TaskStatusLogService taskStatusLogService;
    private final RuntimeExecutorRegistry runtimeExecutorRegistry;

    public DeploymentTaskService(DeploymentTaskMapper deploymentTaskMapper,
                                 ModelVersionMapper modelVersionMapper,
                                 NpuInferService npuInferService,
                                 TaskStatusLogService taskStatusLogService,
                                 RuntimeExecutorRegistry runtimeExecutorRegistry) {
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.npuInferService = npuInferService;
        this.taskStatusLogService = taskStatusLogService;
        this.runtimeExecutorRegistry = runtimeExecutorRegistry;
    }

    /**
     * 创建并执行一次远程 SAR 推理任务（默认走配置的算力执行引擎）。
     */
    public DeploymentTaskVO runSarRemoteTask(Long userId,
                                             Long modelVersionId,
                                             MultipartFile file) {
        return runSarRemoteTask(userId, modelVersionId, file, null);
    }

    /**
     * 创建并执行一次 SAR 推理任务，支持指定算力执行引擎（如 SIMULATED_CLUSTER / SSH_EDGE_NPU）。
     */
    public DeploymentTaskVO runSarRemoteTask(Long userId,
                                             Long modelVersionId,
                                             MultipartFile file,
                                             String runtimeMode) {

        checkUser(userId);

        ModelVersion modelVersion = getModelVersionAndCheckOwner(userId, modelVersionId);
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(runtimeMode);

        validateModelFormatForRuntime(modelVersion, executor.getType());

        if (file == null || file.isEmpty()) {
            throw new BusinessException("输入图片不能为空");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = "unknown.jpg";
        }

        LocalDateTime now = LocalDateTime.now();

        DeploymentTask task = new DeploymentTask();
        task.setUserId(userId);
        task.setModelId(modelVersion.getModelId());
        task.setModelVersionId(modelVersion.getId());
        task.setTaskName("SAR推理-" + originalFilename);
        task.setInputFilename(originalFilename);
        task.setStatus("RUNNING");
        task.setCreatedTime(now);
        task.setStartedTime(now);

        deploymentTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                null, "RUNNING", "部署/推理任务开始执行，runtime=" + executor.getType().name());

        try {
            if (executor.getType() == RuntimeType.SSH_EDGE_NPU) {
                Path localModelFile = resolveModelVersionFilePath(modelVersion.getFilePath());

                NpuRemoteInferResult inferResult = npuInferService.remoteAnalyzeWithModel(
                        userId,
                        file,
                        localModelFile,
                        modelVersion.getOriginalFilename()
                );

                SarInferResponse response = inferResult.getResponse();

                task.setRemoteInputPath(inferResult.getRemoteInputPath());
                task.setRemoteModelPath(inferResult.getRemoteModelPath());
                task.setRemoteOutputPath(inferResult.getRemoteOutputPath());
                task.setInferCommand(inferResult.getInferCommand());
                task.setStdout(inferResult.getStdout());
                task.setStderr(inferResult.getStderr());
                task.setResultJson(inferResult.getResultJson());

                task.setTarget(response.getTarget());
                task.setConfidence(toBigDecimal(response.getConfidence()));
                task.setLatencyMs(toBigDecimal(response.getLatencyMs()));
                task.setNpuModelVersion(response.getModelVersion());
            } else {
                Path localModelFile = tryResolveExistingModelFile(modelVersion.getFilePath());
                String modelFilename = modelVersion.getOriginalFilename();
                if (modelFilename == null || modelFilename.isBlank()) {
                    modelFilename = "model-" + modelVersion.getId() + "." + modelVersion.getFormat().toLowerCase();
                }

                SingleInferenceExecutionResult execResult = executor.inferSingle(
                        localModelFile,
                        modelFilename,
                        originalFilename,
                        file.getBytes()
                );

                SarInferResponse response = execResult.response();

                task.setRemoteInputPath("runtime://" + execResult.nodeName() + "/input/" + originalFilename);
                task.setRemoteModelPath("runtime://" + execResult.nodeName() + "/models/" + modelFilename);
                task.setRemoteOutputPath("runtime://" + execResult.nodeName() + "/out.json");
                task.setInferCommand(execResult.command());
                task.setStdout(execResult.stdout());
                task.setStderr(execResult.stderr());
                task.setResultJson(execResult.resultJson());

                task.setTarget(response.getTarget());
                task.setConfidence(toBigDecimal(response.getConfidence()));
                task.setLatencyMs(toBigDecimal(response.getLatencyMs()));
                task.setNpuModelVersion(response.getModelVersion());
            }

            task.setStatus("SUCCESS");
            task.setErrorMessage(null);
            task.setFinishedTime(LocalDateTime.now());

            deploymentTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                    "RUNNING", "SUCCESS", "部署/推理任务执行成功");

            return toVO(task);

        } catch (Exception e) {

            task.setStatus("FAILED");
            task.setErrorMessage(e.getMessage());
            task.setFinishedTime(LocalDateTime.now());

            deploymentTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                    "RUNNING", "FAILED", e.getMessage());

            if (e instanceof BusinessException be) {
                throw be;
            }
            throw new BusinessException("推理任务执行失败：" + e.getMessage());
        }
    }

    /**
     * 创建一条处于 QUEUED 状态的异步推理任务记录（供 RabbitMQ 异步调度使用）。
     */
    public DeploymentTask createQueuedTask(Long userId,
                                           Long modelVersionId,
                                           String originalFilename,
                                           String objectKey,
                                           String runtimeMode) {
        checkUser(userId);
        ModelVersion modelVersion = getModelVersionAndCheckOwner(userId, modelVersionId);
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(runtimeMode);
        validateModelFormatForRuntime(modelVersion, executor.getType());

        String safeFilename = (originalFilename == null || originalFilename.isBlank())
                ? "unknown.jpg"
                : originalFilename;
        String modelFilename = modelVersion.getOriginalFilename();
        if (modelFilename == null || modelFilename.isBlank()) {
            modelFilename = "model-" + modelVersion.getId() + "." + modelVersion.getFormat().toLowerCase();
        }

        LocalDateTime now = LocalDateTime.now();
        DeploymentTask task = new DeploymentTask();
        task.setUserId(userId);
        task.setModelId(modelVersion.getModelId());
        task.setModelVersionId(modelVersion.getId());
        task.setTaskName("异步SAR推理-" + safeFilename);
        task.setInputFilename(safeFilename);
        task.setRemoteInputPath(objectKey);
        task.setRemoteModelPath("runtime://" + executor.getType().name() + "/models/" + modelFilename);
        task.setInferCommand("queued:runtime=" + executor.getType().name());
        task.setStatus("QUEUED");
        task.setCreatedTime(now);

        deploymentTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                null, "QUEUED", "异步推理任务已入队，等待消费者调度，runtime=" + executor.getType().name());
        return task;
    }

    /**
     * 执行已入队的推理任务（由 RabbitMQ 消费者调用）。
     */
    public DeploymentTaskVO executeQueuedTask(Long taskId,
                                              Long userId,
                                              byte[] imageBytes,
                                              String originalFilename,
                                              String runtimeMode) {
        DeploymentTask task = getTaskAndCheckOwner(userId, taskId);
        ModelVersion modelVersion = getModelVersionAndCheckOwner(userId, task.getModelVersionId());
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(runtimeMode);

        LocalDateTime startedAt = LocalDateTime.now();
        int claimed = deploymentTaskMapper.update(
                null,
                new LambdaUpdateWrapper<DeploymentTask>()
                        .eq(DeploymentTask::getId, taskId)
                        .eq(DeploymentTask::getUserId, userId)
                        .eq(DeploymentTask::getStatus, "QUEUED")
                        .set(DeploymentTask::getStatus, "RUNNING")
                        .set(DeploymentTask::getStartedTime, startedAt)
        );
        if (claimed == 0) {
            DeploymentTask latest = deploymentTaskMapper.selectById(taskId);
            log.warn("Skip duplicate/non-queued deployment task execution: taskId={}, currentStatus={}",
                    taskId, latest == null ? task.getStatus() : latest.getStatus());
            return toVO(latest != null ? latest : task);
        }

        task.setStatus("RUNNING");
        task.setStartedTime(startedAt);
        taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                "QUEUED", "RUNNING", "消费者CAS抢占并开始执行推理任务，runtime=" + executor.getType().name());

        try {
            Path localModelFile = tryResolveExistingModelFile(modelVersion.getFilePath());
            String modelFilename = modelVersion.getOriginalFilename();
            if (modelFilename == null || modelFilename.isBlank()) {
                modelFilename = "model-" + modelVersion.getId() + "." + modelVersion.getFormat().toLowerCase();
            }

            SingleInferenceExecutionResult execResult = executor.inferSingle(
                    localModelFile,
                    modelFilename,
                    originalFilename == null || originalFilename.isBlank() ? task.getInputFilename() : originalFilename,
                    imageBytes
            );

            SarInferResponse response = execResult.response();
            task.setRemoteModelPath("runtime://" + execResult.nodeName() + "/models/" + modelFilename);
            task.setRemoteOutputPath("runtime://" + execResult.nodeName() + "/out.json");
            task.setInferCommand(execResult.command());
            task.setStdout(execResult.stdout());
            task.setStderr(execResult.stderr());
            task.setResultJson(execResult.resultJson());
            task.setTarget(response.getTarget());
            task.setConfidence(toBigDecimal(response.getConfidence()));
            task.setLatencyMs(toBigDecimal(response.getLatencyMs()));
            task.setNpuModelVersion(response.getModelVersion());
            task.setStatus("SUCCESS");
            task.setErrorMessage(null);
            task.setFinishedTime(LocalDateTime.now());

            deploymentTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                    "RUNNING", "SUCCESS", "异步推理任务执行成功，node=" + execResult.nodeName());
            return toVO(task);
        } catch (Exception e) {
            task.setStatus("FAILED");
            task.setErrorMessage(e.getMessage());
            task.setFinishedTime(LocalDateTime.now());
            deploymentTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                    "RUNNING", "FAILED", e.getMessage());
            if (e instanceof BusinessException be) {
                throw be;
            }
            throw new BusinessException("异步推理任务执行失败：" + e.getMessage());
        }
    }

    private void validateModelFormatForRuntime(ModelVersion modelVersion, RuntimeType runtimeType) {
        String format = modelVersion.getFormat();
        if (runtimeType == RuntimeType.SSH_EDGE_NPU) {
            if (!"HXNN".equalsIgnoreCase(format)) {
                throw new BusinessException("当前 SSH 板端引擎只支持使用 HXNN 模型版本进行推理");
            }
            return;
        }
        if (format == null || (!"HXNN".equalsIgnoreCase(format)
                && !"ONNX".equalsIgnoreCase(format)
                && !"PTH".equalsIgnoreCase(format))) {
            throw new BusinessException("不支持的模型格式：" + format);
        }
    }

    private Path tryResolveExistingModelFile(String relativePath) {
        if (relativePath == null || relativePath.isBlank() || modelStorageDir == null || modelStorageDir.isBlank()) {
            return null;
        }
        try {
            Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();
            Path filePath = rootDir.resolve(relativePath).normalize();
            if (filePath.startsWith(rootDir) && Files.exists(filePath)) {
                return filePath;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /**
     * 查询当前用户部署/推理任务列表。
     */
    public List<DeploymentTaskVO> listTasks(Long userId) {

        checkUser(userId);

        LambdaQueryWrapper<DeploymentTask> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(DeploymentTask::getUserId, userId)
                .orderByDesc(DeploymentTask::getCreatedTime);

        List<DeploymentTask> tasks = deploymentTaskMapper.selectList(wrapper);

        return tasks.stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    /**
     * 查询任务详情。
     */
    public DeploymentTaskVO getTaskDetail(Long userId, Long taskId) {

        DeploymentTask task = getTaskAndCheckOwner(userId, taskId);

        return toVO(task);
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

    private DeploymentTask getTaskAndCheckOwner(Long userId, Long taskId) {

        checkUser(userId);

        if (taskId == null || taskId <= 0) {
            throw new BusinessException("任务 id 不合法");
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

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }

    private BigDecimal toBigDecimal(Double value) {
        if (value == null) {
            return null;
        }

        return BigDecimal.valueOf(value);
    }

    private DeploymentTaskVO toVO(DeploymentTask task) {
        return new DeploymentTaskVO(
                task.getId(),
                task.getModelId(),
                task.getModelVersionId(),
                task.getTaskName(),
                task.getInputFilename(),
                task.getRemoteInputPath(),
                task.getRemoteOutputPath(),
                task.getInferCommand(),
                task.getTarget(),
                task.getConfidence(),
                task.getLatencyMs(),
                task.getNpuModelVersion(),
                task.getResultJson(),
                task.getStdout(),
                task.getStderr(),
                task.getStatus(),
                task.getErrorMessage(),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getRemoteModelPath(),
                task.getFinishedTime()
        );
    }
    /**
     * 根据 model_version.file_path 解析出本机真实模型文件路径。
     *
     * 数据库中存的是相对路径：
     * model-1/xxx_sar_res_preBuild.hxnn
     *
     * 本机实际路径：
     * D:/workspace/demo/model-files/model-1/xxx_sar_res_preBuild.hxnn
     */
    private Path resolveModelVersionFilePath(String relativePath) {

        if (relativePath == null || relativePath.isBlank()) {
            throw new BusinessException("模型版本文件路径为空");
        }

        Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();

        Path filePath = rootDir.resolve(relativePath).normalize();

        if (!filePath.startsWith(rootDir)) {
            throw new BusinessException("非法模型文件路径");
        }

        if (!Files.exists(filePath)) {
            throw new BusinessException("模型版本文件不存在：" + filePath);
        }

        return filePath;
    }
    @Value("${model.storage-dir}")
    private String modelStorageDir;
}
