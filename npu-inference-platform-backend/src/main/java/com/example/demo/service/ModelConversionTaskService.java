package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.demo.common.TaskType;
import com.example.demo.config.ModelConversionProperties;
import com.example.demo.dto.CreateModelConversionTaskRequest;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.runtime.ConversionExecutionResult;
import com.example.demo.runtime.InferenceRuntimeExecutor;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeType;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import com.example.demo.vo.ModelConversionTaskVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class ModelConversionTaskService {

    private static final Logger log = LoggerFactory.getLogger(ModelConversionTaskService.class);
    private static final DateTimeFormatter TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final ModelConversionProperties modelConversionProperties;
    private final TaskStatusLogService taskStatusLogService;
    private final RuntimeExecutorRegistry runtimeExecutorRegistry;
    private final MinioStorageService minioStorageService;

    @Value("${model.storage-dir}")
    private String modelStorageDir;

    public ModelConversionTaskService(ModelConversionTaskMapper modelConversionTaskMapper,
                                      ModelVersionMapper modelVersionMapper,
                                      ModelConversionProperties modelConversionProperties,
                                      TaskStatusLogService taskStatusLogService,
                                      RuntimeExecutorRegistry runtimeExecutorRegistry) {
        this(modelConversionTaskMapper, modelVersionMapper, modelConversionProperties,
                taskStatusLogService, runtimeExecutorRegistry, (MinioStorageService) null);
    }

    @Autowired
    public ModelConversionTaskService(ModelConversionTaskMapper modelConversionTaskMapper,
                                      ModelVersionMapper modelVersionMapper,
                                      ModelConversionProperties modelConversionProperties,
                                      TaskStatusLogService taskStatusLogService,
                                      RuntimeExecutorRegistry runtimeExecutorRegistry,
                                      ObjectProvider<MinioStorageService> minioStorageServiceProvider) {
        this(modelConversionTaskMapper, modelVersionMapper, modelConversionProperties,
                taskStatusLogService, runtimeExecutorRegistry,
                minioStorageServiceProvider == null ? null : minioStorageServiceProvider.getIfAvailable());
    }

    public ModelConversionTaskService(ModelConversionTaskMapper modelConversionTaskMapper,
                                      ModelVersionMapper modelVersionMapper,
                                      ModelConversionProperties modelConversionProperties,
                                      TaskStatusLogService taskStatusLogService,
                                      RuntimeExecutorRegistry runtimeExecutorRegistry,
                                      MinioStorageService minioStorageService) {
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.modelConversionProperties = modelConversionProperties;
        this.taskStatusLogService = taskStatusLogService;
        this.runtimeExecutorRegistry = runtimeExecutorRegistry;
        this.minioStorageService = minioStorageService;
    }

    public ModelConversionTaskVO createAndRun(Long userId, CreateModelConversionTaskRequest request) {
        checkUser(userId);

        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(null);
        boolean simulatedRuntime = executor.getType() == RuntimeType.SIMULATED_CLUSTER;

        ModelVersion sourceVersion = getSourceVersionAndCheckOwner(userId, request.getSourceModelVersionId());
        ConversionPlan plan = buildConversionPlan(sourceVersion, request, !simulatedRuntime);

        Path sourcePath = resolveModelVersionPath(sourceVersion.getFilePath());
        Path outputPath = resolveOutputPath(sourceVersion.getModelId(), plan.outputFilename);
        String outputRelativePath = "model-" + sourceVersion.getModelId() + "/" + outputPath.getFileName();
        String actualCommand = simulatedRuntime
                ? "sim-converter --type " + plan.conversionType + " --input " + sourcePath.getFileName() + " --output " + outputPath.getFileName()
                : buildCommand(plan.commandTemplate, sourcePath, outputPath);

        LocalDateTime now = LocalDateTime.now();
        ModelConversionTask task = new ModelConversionTask();
        task.setUserId(userId);
        task.setModelId(sourceVersion.getModelId());
        task.setSourceModelVersionId(sourceVersion.getId());
        task.setTaskName(resolveTaskName(request.getTaskName(), plan.conversionType));
        task.setConversionType(plan.conversionType);
        task.setSourceFormat(sourceVersion.getFormat().toUpperCase());
        task.setTargetFormat(plan.targetFormat);
        task.setTargetVersionName(request.getTargetVersionName().trim());
        task.setOutputFilename(outputPath.getFileName().toString());
        task.setOutputRelativePath(outputRelativePath);
        task.setCommandTemplate(plan.commandTemplate);
        task.setActualCommand(actualCommand);
        task.setWorkingDir(resolveWorkingDir().toString());
        task.setStatus("RUNNING");
        task.setCreatedTime(now);
        task.setStartedTime(now);
        task.setUpdatedTime(now);

        modelConversionTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.CONVERSION, task.getId(),
                null, "RUNNING", "模型转换任务开始执行，runtime=" + executor.getType().name());

        try {
            CommandResult result;
            if (simulatedRuntime) {
                ConversionExecutionResult convResult = executor.convertModel(
                        sourcePath,
                        outputPath,
                        plan.conversionType,
                        plan.targetFormat
                );
                task.setActualCommand(convResult.command());
                result = new CommandResult(
                        convResult.exitCode(),
                        convResult.stdout(),
                        convResult.stderr(),
                        convResult.timeout()
                );
            } else {
                result = executeCommand(actualCommand, resolveWorkingDir(), getTimeoutSeconds());
            }

            task.setExitCode(result.exitCode);
            task.setStdout(result.stdout);
            task.setStderr(result.stderr);

            if (result.timeout) {
                markFailed(task, "模型转换命令执行超时");
                return toVO(task);
            }

            if (result.exitCode == null || result.exitCode != 0) {
                markFailed(task, "模型转换命令执行失败，exitCode=" + result.exitCode);
                return toVO(task);
            }

            if (!Files.exists(outputPath)) {
                markFailed(task, "模型转换命令执行成功，但输出文件不存在：" + outputPath);
                return toVO(task);
            }

            ModelVersion outputVersion = createOutputModelVersion(
                    userId,
                    sourceVersion,
                    plan.targetFormat,
                    request.getTargetVersionName().trim(),
                    outputPath,
                    outputRelativePath
            );

            task.setOutputModelVersionId(outputVersion.getId());
            task.setStatus("SUCCESS");
            task.setErrorMessage(null);
            task.setFinishedTime(LocalDateTime.now());
            task.setUpdatedTime(LocalDateTime.now());
            modelConversionTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.CONVERSION, task.getId(),
                    "RUNNING", "SUCCESS", "模型转换任务执行成功");

            return toVO(task);
        } catch (BusinessException e) {
            markFailed(task, e.getMessage());
            return toVO(task);
        } catch (Exception e) {
            markFailed(task, "模型转换任务执行失败：" + e.getMessage());
            return toVO(task);
        }
    }

    /**
     * 创建处于 QUEUED 状态的异步模型转换任务（供 RabbitMQ 异步调度使用）。
     */
    public ModelConversionTask createQueuedTask(Long userId, CreateModelConversionTaskRequest request) {
        checkUser(userId);
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(null);
        boolean simulatedRuntime = executor.getType() == RuntimeType.SIMULATED_CLUSTER;

        ModelVersion sourceVersion = getSourceVersionAndCheckOwner(userId, request.getSourceModelVersionId());
        ConversionPlan plan = buildConversionPlan(sourceVersion, request, !simulatedRuntime);

        Path sourcePath = resolveModelVersionPath(sourceVersion.getFilePath());
        Path outputPath = resolveOutputPath(sourceVersion.getModelId(), plan.outputFilename);
        String outputRelativePath = "model-" + sourceVersion.getModelId() + "/" + outputPath.getFileName();
        String actualCommand = simulatedRuntime
                ? "sim-converter --type " + plan.conversionType + " --input " + sourcePath.getFileName() + " --output " + outputPath.getFileName()
                : buildCommand(plan.commandTemplate, sourcePath, outputPath);

        LocalDateTime now = LocalDateTime.now();
        ModelConversionTask task = new ModelConversionTask();
        task.setUserId(userId);
        task.setModelId(sourceVersion.getModelId());
        task.setSourceModelVersionId(sourceVersion.getId());
        task.setTaskName(resolveTaskName(request.getTaskName(), plan.conversionType));
        task.setConversionType(plan.conversionType);
        task.setSourceFormat(sourceVersion.getFormat().toUpperCase());
        task.setTargetFormat(plan.targetFormat);
        task.setTargetVersionName(request.getTargetVersionName().trim());
        task.setOutputFilename(outputPath.getFileName().toString());
        task.setOutputRelativePath(outputRelativePath);
        task.setCommandTemplate(plan.commandTemplate);
        task.setActualCommand(actualCommand);
        task.setWorkingDir(resolveWorkingDir().toString());
        task.setStatus("QUEUED");
        task.setCreatedTime(now);
        task.setUpdatedTime(now);

        modelConversionTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.CONVERSION, task.getId(),
                null, "QUEUED", "模型转换任务已入队，等待消费者调度，runtime=" + executor.getType().name());
        return task;
    }

    /**
     * 执行已入队的模型转换任务（由 RabbitMQ 消费者调用）。
     */
    public ModelConversionTaskVO executeQueuedTask(Long taskId, Long userId) {
        ModelConversionTask task = getTaskAndCheckOwner(userId, taskId);
        ModelVersion sourceVersion = getSourceVersionAndCheckOwner(userId, task.getSourceModelVersionId());
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(null);
        boolean simulatedRuntime = executor.getType() == RuntimeType.SIMULATED_CLUSTER;

        LocalDateTime startedAt = LocalDateTime.now();
        int claimed = modelConversionTaskMapper.update(
                null,
                new LambdaUpdateWrapper<ModelConversionTask>()
                        .eq(ModelConversionTask::getId, taskId)
                        .eq(ModelConversionTask::getUserId, userId)
                        .eq(ModelConversionTask::getStatus, "QUEUED")
                        .set(ModelConversionTask::getStatus, "RUNNING")
                        .set(ModelConversionTask::getStartedTime, startedAt)
                        .set(ModelConversionTask::getUpdatedTime, startedAt)
        );
        if (claimed == 0) {
            ModelConversionTask latest = modelConversionTaskMapper.selectById(taskId);
            log.warn("Skip duplicate/non-queued conversion task execution: taskId={}, currentStatus={}",
                    taskId, latest == null ? task.getStatus() : latest.getStatus());
            return toVO(latest != null ? latest : task);
        }

        task.setStatus("RUNNING");
        task.setStartedTime(startedAt);
        task.setUpdatedTime(startedAt);
        taskStatusLogService.record(userId, TaskType.CONVERSION, task.getId(),
                "QUEUED", "RUNNING", "消费者CAS抢占并开始执行模型转换，runtime=" + executor.getType().name());

        try {
            Path sourcePath = resolveModelVersionPath(sourceVersion.getFilePath());
            Path outputPath = resolveOutputPath(sourceVersion.getModelId(), task.getOutputFilename());

            CommandResult result;
            if (simulatedRuntime) {
                ConversionExecutionResult convResult = executor.convertModel(
                        sourcePath,
                        outputPath,
                        task.getConversionType(),
                        task.getTargetFormat()
                );
                task.setActualCommand(convResult.command());
                result = new CommandResult(
                        convResult.exitCode(),
                        convResult.stdout(),
                        convResult.stderr(),
                        convResult.timeout()
                );
            } else {
                result = executeCommand(task.getActualCommand(), resolveWorkingDir(), getTimeoutSeconds());
            }

            task.setExitCode(result.exitCode);
            task.setStdout(result.stdout);
            task.setStderr(result.stderr);

            if (result.timeout) {
                markFailed(task, "模型转换命令执行超时");
                throw new BusinessException("模型转换命令执行超时");
            }
            if (result.exitCode == null || result.exitCode != 0) {
                markFailed(task, "模型转换命令执行失败，exitCode=" + result.exitCode);
                throw new BusinessException("模型转换命令执行失败，exitCode=" + result.exitCode);
            }
            if (!Files.exists(outputPath)) {
                markFailed(task, "模型转换命令执行成功，但输出文件不存在：" + outputPath);
                throw new BusinessException("模型转换输出文件不存在：" + outputPath);
            }

            ModelVersion outputVersion = createOutputModelVersion(
                    userId,
                    sourceVersion,
                    task.getTargetFormat(),
                    task.getTargetVersionName(),
                    outputPath,
                    task.getOutputRelativePath()
            );

            task.setOutputModelVersionId(outputVersion.getId());
            task.setStatus("SUCCESS");
            task.setErrorMessage(null);
            task.setFinishedTime(LocalDateTime.now());
            task.setUpdatedTime(LocalDateTime.now());
            modelConversionTaskMapper.updateById(task);
            taskStatusLogService.record(userId, TaskType.CONVERSION, task.getId(),
                    "RUNNING", "SUCCESS", "异步模型转换任务执行成功");
            return toVO(task);
        } catch (BusinessException e) {
            markFailed(task, e.getMessage());
            throw e;
        } catch (Exception e) {
            markFailed(task, "异步模型转换任务执行失败：" + e.getMessage());
            throw new BusinessException("异步模型转换任务执行失败：" + e.getMessage());
        }
    }

    public List<ModelConversionTaskVO> list(Long userId, String status, String conversionType) {
        checkUser(userId);

        LambdaQueryWrapper<ModelConversionTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ModelConversionTask::getUserId, userId);

        if (status != null && !status.isBlank()) {
            wrapper.eq(ModelConversionTask::getStatus, normalizeStatus(status));
        }

        if (conversionType != null && !conversionType.isBlank()) {
            wrapper.eq(ModelConversionTask::getConversionType, normalizeConversionType(conversionType));
        }

        wrapper.orderByDesc(ModelConversionTask::getCreatedTime);

        return modelConversionTaskMapper.selectList(wrapper)
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    public ModelConversionTaskVO detail(Long userId, Long id) {
        return toVO(getTaskAndCheckOwner(userId, id));
    }

    public void delete(Long userId, Long id) {
        ModelConversionTask task = getTaskAndCheckOwner(userId, id);
        modelConversionTaskMapper.deleteById(task.getId());
    }

    private ConversionPlan buildConversionPlan(ModelVersion sourceVersion,
                                               CreateModelConversionTaskRequest request,
                                               boolean strictResNet18Filename) {
        String conversionType = normalizeConversionType(request.getConversionType());
        String sourceFormat = sourceVersion.getFormat() == null ? "" : sourceVersion.getFormat().toUpperCase();

        if ("PTH_TO_ONNX".equals(conversionType)) {
            if (!"PTH".equals(sourceFormat)) {
                throw new BusinessException("PTH_TO_ONNX 要求源模型格式为 PTH");
            }
            if (strictResNet18Filename) {
                validateResNet18PthFilename(sourceVersion);
            }
            String outputFilename = requireExtension(request.getOutputFilename(), ".onnx");
            return new ConversionPlan(
                    conversionType,
                    "ONNX",
                    makeUniqueFilename(sourceVersion.getModelId(), sanitizeFilename(outputFilename)),
                    requireTemplate(modelConversionProperties.getPthToOnnxCommandTemplate(), "PTH_TO_ONNX")
            );
        }

        if ("ONNX_TO_HXNN".equals(conversionType)) {
            if (!"ONNX".equals(sourceFormat)) {
                throw new BusinessException("ONNX_TO_HXNN 要求源模型格式为 ONNX");
            }
            String outputFilename = requireHxnnExtension(request.getOutputFilename());
            return new ConversionPlan(
                    conversionType,
                    "HXNN",
                    makeUniqueFilename(sourceVersion.getModelId(), sanitizeFilename(outputFilename)),
                    requireTemplate(modelConversionProperties.getOnnxToHxnnCommandTemplate(), "ONNX_TO_HXNN")
            );
        }

        throw new BusinessException("PTH_TO_HXNN 暂未实现，请先执行 PTH_TO_ONNX 再执行 ONNX_TO_HXNN");
    }

    private void validateResNet18PthFilename(ModelVersion sourceVersion) {
        String filename = sourceVersion.getOriginalFilename();

        if (filename == null || filename.isBlank()) {
            filename = Paths.get(sourceVersion.getFilePath()).getFileName().toString();
        }

        String lower = filename.toLowerCase(Locale.ROOT);
        boolean supported = lower.matches("sar_res_.*\\.pth")
                || lower.matches("mon_res_.*\\.pth")
                || lower.matches("rd_res_.*\\.pth");

        if (!supported) {
            throw new BusinessException("第一版仅支持 sar_res_*.pth、mon_res_*.pth、rd_res_*.pth 的 ResNet18 模型");
        }
    }

    private ModelVersion createOutputModelVersion(Long userId,
                                                  ModelVersion sourceVersion,
                                                  String targetFormat,
                                                  String targetVersionName,
                                                  Path outputPath,
                                                  String outputRelativePath) throws Exception {
        byte[] outputBytes = Files.readAllBytes(outputPath);
        String sha256 = MinioStorageService.sha256Hex(outputBytes);
        String storageObjectKey = null;
        if (minioStorageService != null && minioStorageService.isEnabled()) {
            StoredObjectVO stored = minioStorageService.uploadContentAddressed(
                    "models/sha256",
                    outputPath.getFileName().toString(),
                    outputBytes,
                    "application/octet-stream"
            );
            sha256 = stored.sha256();
            storageObjectKey = stored.objectKey();
        }

        ModelVersion version = new ModelVersion();
        version.setUserId(userId);
        version.setModelId(sourceVersion.getModelId());
        version.setVersionName(targetVersionName);
        version.setFormat(targetFormat);
        version.setOriginalFilename(outputPath.getFileName().toString());
        version.setFilePath(outputRelativePath);
        version.setFileSha256(sha256);
        version.setStorageObjectKey(storageObjectKey);
        version.setFileSize(Files.size(outputPath));
        version.setAccuracy((BigDecimal) null);
        version.setStatus("CONVERTED");
        version.setCreatedTime(LocalDateTime.now());
        version.setUpdatedTime(LocalDateTime.now());

        modelVersionMapper.insert(version);

        return version;
    }

    private CommandResult executeCommand(String actualCommand, Path workingDir, int timeoutSeconds) throws Exception {
        Files.createDirectories(workingDir);

        ProcessBuilder processBuilder = new ProcessBuilder("cmd.exe", "/c", actualCommand);
        processBuilder.directory(workingDir.toFile());

        Process process = processBuilder.start();

        CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readStream(process.getInputStream()));
        CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readStream(process.getErrorStream()));

        boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);

        if (!finished) {
            process.destroyForcibly();
            return new CommandResult(null, stdoutFuture.get(5, TimeUnit.SECONDS), stderrFuture.get(5, TimeUnit.SECONDS), true);
        }

        return new CommandResult(process.exitValue(), stdoutFuture.get(), stderrFuture.get(), false);
    }

    private String readStream(InputStream inputStream) {
        try {
            if (inputStream == null) {
                return "";
            }
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "读取进程输出失败：" + e.getMessage();
        }
    }

    private String buildCommand(String template, Path input, Path output) {
        if (!template.contains("{input}") || !template.contains("{output}")) {
            throw new BusinessException("模型转换命令模板必须包含 {input} 和 {output}");
        }

        return template
                .replace("{input}", quoteForCmd(input.toAbsolutePath().normalize().toString()))
                .replace("{output}", quoteForCmd(output.toAbsolutePath().normalize().toString()));
    }

    private Path resolveModelVersionPath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new BusinessException("源模型文件路径为空");
        }

        Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();
        Path sourcePath = rootDir.resolve(relativePath).normalize();

        if (!sourcePath.startsWith(rootDir)) {
            throw new BusinessException("非法源模型文件路径");
        }

        if (!Files.exists(sourcePath)) {
            throw new BusinessException("源模型文件不存在：" + sourcePath);
        }

        return sourcePath;
    }

    private Path resolveOutputPath(Long modelId, String outputFilename) {
        Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();
        Path modelDir = rootDir.resolve("model-" + modelId).normalize();

        if (!modelDir.startsWith(rootDir)) {
            throw new BusinessException("非法输出模型目录");
        }

        try {
            Files.createDirectories(modelDir);
        } catch (Exception e) {
            throw new BusinessException("创建输出模型目录失败：" + e.getMessage());
        }

        Path outputPath = modelDir.resolve(outputFilename).normalize();

        if (!outputPath.startsWith(modelDir)) {
            throw new BusinessException("非法输出模型文件路径");
        }

        return outputPath;
    }

    private String makeUniqueFilename(Long modelId, String filename) {
        Path rootDir = Paths.get(modelStorageDir).toAbsolutePath().normalize();
        Path modelDir = rootDir.resolve("model-" + modelId).normalize();
        Path target = modelDir.resolve(filename).normalize();

        if (!Files.exists(target)) {
            return filename;
        }

        int dotIndex = filename.lastIndexOf(".");
        String baseName = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
        String extension = dotIndex > 0 ? filename.substring(dotIndex) : "";

        return baseName + "_" + LocalDateTime.now().format(TIMESTAMP_FORMATTER) + extension;
    }

    private ModelVersion getSourceVersionAndCheckOwner(Long userId, Long sourceModelVersionId) {
        if (sourceModelVersionId == null || sourceModelVersionId <= 0) {
            throw new BusinessException("sourceModelVersionId 不合法");
        }

        ModelVersion sourceVersion = modelVersionMapper.selectById(sourceModelVersionId);

        if (sourceVersion == null) {
            throw new BusinessException("源模型版本不存在");
        }

        if (!sourceVersion.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该源模型版本");
        }

        return sourceVersion;
    }

    private ModelConversionTask getTaskAndCheckOwner(Long userId, Long id) {
        checkUser(userId);

        if (id == null || id <= 0) {
            throw new BusinessException("转换任务 id 不合法");
        }

        ModelConversionTask task = modelConversionTaskMapper.selectById(id);

        if (task == null) {
            throw new BusinessException("转换任务不存在");
        }

        if (!task.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该转换任务");
        }

        return task;
    }

    private void markFailed(ModelConversionTask task, String errorMessage) {
        String fromStatus = task.getStatus();
        task.setStatus("FAILED");
        task.setErrorMessage(errorMessage);
        task.setFinishedTime(LocalDateTime.now());
        task.setUpdatedTime(LocalDateTime.now());
        modelConversionTaskMapper.updateById(task);
        taskStatusLogService.record(task.getUserId(), TaskType.CONVERSION, task.getId(),
                fromStatus, "FAILED", errorMessage);
    }

    private String normalizeConversionType(String conversionType) {
        if (conversionType == null || conversionType.isBlank()) {
            throw new BusinessException("conversionType 不能为空");
        }

        String value = conversionType.trim().toUpperCase();

        if (!List.of("PTH_TO_ONNX", "ONNX_TO_HXNN", "PTH_TO_HXNN").contains(value)) {
            throw new BusinessException("不支持的转换类型：" + conversionType);
        }

        return value;
    }

    private String normalizeStatus(String status) {
        String value = status.trim().toUpperCase();

        if (!List.of("CREATED", "RUNNING", "SUCCESS", "FAILED").contains(value)) {
            throw new BusinessException("不支持的转换任务状态：" + status);
        }

        return value;
    }

    private String requireTemplate(String template, String conversionType) {
        if (template == null || template.isBlank()) {
            throw new BusinessException("未配置 " + conversionType + " 命令模板");
        }

        return template;
    }

    private String requireExtension(String filename, String extension) {
        String safeFilename = sanitizeFilename(filename);

        if (!safeFilename.toLowerCase(Locale.ROOT).endsWith(extension)) {
            throw new BusinessException("输出文件名必须以 " + extension + " 结尾");
        }

        return safeFilename;
    }

    private String requireHxnnExtension(String filename) {
        String safeFilename = sanitizeFilename(filename);

        if (!safeFilename.toLowerCase(Locale.ROOT).endsWith(".hxnn")) {
            throw new BusinessException("输出文件名必须以 .hxnn 结尾");
        }

        return safeFilename;
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            throw new BusinessException("文件名不能为空");
        }

        String safeName = Paths.get(filename).getFileName().toString();
        String sanitized = safeName.replaceAll("[^a-zA-Z0-9._-]", "_");

        if (sanitized.isBlank() || ".".equals(sanitized) || "..".equals(sanitized)) {
            throw new BusinessException("文件名不合法");
        }

        return sanitized;
    }

    private String resolveTaskName(String taskName, String conversionType) {
        if (taskName == null || taskName.isBlank()) {
            return "模型转换-" + conversionType;
        }

        return taskName.trim();
    }

    private Path resolveWorkingDir() {
        String workDir = modelConversionProperties.getWorkDir();

        if (workDir == null || workDir.isBlank()) {
            throw new BusinessException("未配置 model.conversion.work-dir");
        }

        return Paths.get(workDir).toAbsolutePath().normalize();
    }

    private int getTimeoutSeconds() {
        Integer timeoutSeconds = modelConversionProperties.getTimeoutSeconds();
        return timeoutSeconds == null || timeoutSeconds <= 0 ? 600 : timeoutSeconds;
    }

    private String quoteForCmd(String text) {
        return "\"" + text.replace("\"", "\\\"") + "\"";
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }

    private ModelConversionTaskVO toVO(ModelConversionTask task) {
        return new ModelConversionTaskVO(
                task.getId(),
                task.getModelId(),
                task.getSourceModelVersionId(),
                task.getOutputModelVersionId(),
                task.getTaskName(),
                task.getConversionType(),
                task.getSourceFormat(),
                task.getTargetFormat(),
                task.getTargetVersionName(),
                task.getOutputFilename(),
                task.getOutputRelativePath(),
                task.getCommandTemplate(),
                task.getActualCommand(),
                task.getWorkingDir(),
                task.getExitCode(),
                task.getStdout(),
                task.getStderr(),
                task.getStatus(),
                task.getErrorMessage(),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getFinishedTime(),
                task.getUpdatedTime()
        );
    }

    private static class ConversionPlan {
        private final String conversionType;
        private final String targetFormat;
        private final String outputFilename;
        private final String commandTemplate;

        private ConversionPlan(String conversionType,
                               String targetFormat,
                               String outputFilename,
                               String commandTemplate) {
            this.conversionType = conversionType;
            this.targetFormat = targetFormat;
            this.outputFilename = outputFilename;
            this.commandTemplate = commandTemplate;
        }
    }

    private static class CommandResult {
        private final Integer exitCode;
        private final String stdout;
        private final String stderr;
        private final boolean timeout;

        private CommandResult(Integer exitCode, String stdout, String stderr, boolean timeout) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
            this.timeout = timeout;
        }
    }
}
