package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.dto.BatchInferJsonItem;
import com.example.demo.dto.BatchInferJsonResult;
import com.example.demo.entity.BatchInferenceItem;
import com.example.demo.entity.BatchInferenceTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.BatchInferenceItemMapper;
import com.example.demo.mapper.BatchInferenceTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.remote.RemoteBoardClient;
import com.example.demo.remote.RemoteCommandResult;
import com.example.demo.runtime.BatchInferenceExecutionResult;
import com.example.demo.runtime.BatchInputImage;
import com.example.demo.runtime.InferenceRuntimeExecutor;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeType;
import com.example.demo.vo.BatchInferenceDetailVO;
import com.example.demo.vo.BatchInferenceItemVO;
import com.example.demo.vo.BatchInferenceTaskVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BatchInferenceService {

    private final BatchInferenceTaskMapper batchInferenceTaskMapper;
    private final BatchInferenceItemMapper batchInferenceItemMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final RemoteBoardClient remoteBoardClient;
    private final NpuRemoteProperties npuRemoteProperties;
    private final TaskStatusLogService taskStatusLogService;
    private final RuntimeExecutorRegistry runtimeExecutorRegistry;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${model.storage-dir}")
    private String modelStorageDir;

    public BatchInferenceService(BatchInferenceTaskMapper batchInferenceTaskMapper,
                                 BatchInferenceItemMapper batchInferenceItemMapper,
                                 ModelVersionMapper modelVersionMapper,
                                 RemoteBoardClient remoteBoardClient,
                                 NpuRemoteProperties npuRemoteProperties,
                                 TaskStatusLogService taskStatusLogService,
                                 RuntimeExecutorRegistry runtimeExecutorRegistry) {
        this.batchInferenceTaskMapper = batchInferenceTaskMapper;
        this.batchInferenceItemMapper = batchInferenceItemMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.remoteBoardClient = remoteBoardClient;
        this.npuRemoteProperties = npuRemoteProperties;
        this.taskStatusLogService = taskStatusLogService;
        this.runtimeExecutorRegistry = runtimeExecutorRegistry;
    }

    public BatchInferenceDetailVO runSarRemoteBatch(Long userId,
                                                    Long modelVersionId,
                                                    String taskName,
                                                    List<MultipartFile> files) {
        return runSarRemoteBatch(userId, modelVersionId, taskName, files, null);
    }

    public BatchInferenceDetailVO runSarRemoteBatch(Long userId,
                                                    Long modelVersionId,
                                                    String taskName,
                                                    List<MultipartFile> files,
                                                    String runtimeMode) {
        checkUser(userId);
        validateFiles(files);

        ModelVersion modelVersion = getModelVersionAndCheckOwner(userId, modelVersionId);
        InferenceRuntimeExecutor executor = runtimeExecutorRegistry.resolve(runtimeMode);

        if (executor.getType() != RuntimeType.SSH_EDGE_NPU) {
            return runWithPluggableRuntime(userId, modelVersion, taskName, files, executor);
        }

        if (!"HXNN".equalsIgnoreCase(modelVersion.getFormat())) {
            throw new BusinessException("当前只支持使用 HXNN 模型版本进行板端批量推理");
        }

        Path localModelFile = resolveModelVersionFilePath(modelVersion.getFilePath());
        Path localBatchElf = resolveRuntimeAsset(getBatchElfName());

        String jobId = UUID.randomUUID().toString().replace("-", "");
        String remoteWorkDir = requireRemoteWorkDir();
        String remoteModelPath = joinRemotePath(remoteWorkDir, "model-" + jobId + ".hxnn");
        String remoteInputDir = joinRemotePath(remoteWorkDir, "batch-input-" + jobId);
        String remoteOutputPath = joinRemotePath(remoteWorkDir, "batch-out-" + jobId + ".json");
        String remoteElfPath = joinRemotePath(remoteWorkDir, getBatchElfName());

        LocalDateTime now = LocalDateTime.now();

        BatchInferenceTask task = new BatchInferenceTask();
        task.setUserId(userId);
        task.setModelId(modelVersion.getModelId());
        task.setModelVersionId(modelVersion.getId());
        task.setTaskName(normalizeTaskName(taskName, jobId));
        task.setTotalCount(files.size());
        task.setSuccessCount(0);
        task.setFailedCount(0);
        task.setStatus("RUNNING");
        task.setRemoteModelPath(remoteModelPath);
        task.setRemoteInputDir(remoteInputDir);
        task.setRemoteOutputPath(remoteOutputPath);
        task.setCreatedTime(now);
        task.setStartedTime(now);

        batchInferenceTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.BATCH_INFERENCE, task.getId(),
                null, "RUNNING", "批量推理任务开始执行");

        Path localBatchDir = null;
        RemoteCommandResult commandResult = null;

        try {
            localBatchDir = createLocalBatchInputDir(jobId);
            List<Path> localInputFiles = saveInputFiles(files, localBatchDir);

            RemoteCommandResult mkdirResult = remoteBoardClient.execute(
                    "mkdir -p " + shellQuote(remoteInputDir),
                    npuRemoteProperties.getTimeoutSeconds()
            );

            if (!mkdirResult.isSuccess()) {
                String errorMessage = "创建板端批量输入目录失败：exitCode="
                        + mkdirResult.getExitCode()
                        + "，timeout="
                        + mkdirResult.getTimeout()
                        + "，stderr="
                        + mkdirResult.getStderr()
                        + "，stdout="
                        + mkdirResult.getStdout();

                markFailedIfRunning(task, errorMessage, mkdirResult);
                throw new BusinessException(errorMessage);
            }

            remoteBoardClient.upload(localBatchElf, remoteElfPath);
            remoteBoardClient.upload(localModelFile, remoteModelPath);

            for (Path localInputFile : localInputFiles) {
                remoteBoardClient.upload(localInputFile,
                        joinRemotePath(remoteInputDir, localInputFile.getFileName().toString()));
            }

            String command = buildBatchInferCommand(remoteModelPath, remoteInputDir, remoteOutputPath);
            task.setInferCommand(command);
            batchInferenceTaskMapper.updateById(task);

            commandResult = remoteBoardClient.execute(command, npuRemoteProperties.getTimeoutSeconds());
            task.setStdout(commandResult.getStdout());
            task.setStderr(commandResult.getStderr());

            if (!commandResult.isSuccess()) {
                String fromStatus = task.getStatus();
                task.setStatus("FAILED");
                task.setErrorMessage(buildRemoteCommandError(commandResult));
                task.setFinishedTime(LocalDateTime.now());
                batchInferenceTaskMapper.updateById(task);
                taskStatusLogService.record(userId, TaskType.BATCH_INFERENCE, task.getId(),
                        fromStatus, "FAILED", task.getErrorMessage());
                throw new BusinessException(task.getErrorMessage());
            }

            String resultJson = remoteBoardClient.readText(remoteOutputPath);
            BatchInferJsonResult result = objectMapper.readValue(resultJson, BatchInferJsonResult.class);

            updateTaskFromResult(task, result, resultJson, commandResult.getStdout(), commandResult.getStderr());
            insertItems(task, result);

            return getBatchDetail(userId, task.getId());
        } catch (BusinessException e) {
            markFailedIfRunning(task, e.getMessage(), commandResult);
            throw e;
        } catch (Exception e) {
            markFailedIfRunning(task, e.getMessage(), commandResult);
            throw new BusinessException("板端批量推理失败：" + e.getMessage());
        } finally {
            deleteLocalDirectory(localBatchDir);
        }
    }

    private BatchInferenceDetailVO runWithPluggableRuntime(Long userId,
                                                         ModelVersion modelVersion,
                                                         String taskName,
                                                         List<MultipartFile> files,
                                                         InferenceRuntimeExecutor executor) {
        String format = modelVersion.getFormat();
        if (format == null || (!"HXNN".equalsIgnoreCase(format)
                && !"ONNX".equalsIgnoreCase(format)
                && !"PTH".equalsIgnoreCase(format))) {
            throw new BusinessException("不支持的模型格式：" + format);
        }

        String jobId = UUID.randomUUID().toString().replace("-", "");
        String modelFilename = modelVersion.getOriginalFilename();
        if (modelFilename == null || modelFilename.isBlank()) {
            modelFilename = "model-" + modelVersion.getId() + "." + format.toLowerCase();
        }

        LocalDateTime now = LocalDateTime.now();
        BatchInferenceTask task = new BatchInferenceTask();
        task.setUserId(userId);
        task.setModelId(modelVersion.getModelId());
        task.setModelVersionId(modelVersion.getId());
        task.setTaskName(normalizeTaskName(taskName, jobId));
        task.setTotalCount(files.size());
        task.setSuccessCount(0);
        task.setFailedCount(0);
        task.setStatus("RUNNING");
        task.setRemoteModelPath("runtime://" + executor.getType().name() + "/models/" + modelFilename);
        task.setRemoteInputDir("runtime://" + executor.getType().name() + "/batch-input-" + jobId);
        task.setRemoteOutputPath("runtime://" + executor.getType().name() + "/batch-out-" + jobId + ".json");
        task.setCreatedTime(now);
        task.setStartedTime(now);

        batchInferenceTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.BATCH_INFERENCE, task.getId(),
                null, "RUNNING", "批量推理任务开始执行，runtime=" + executor.getType().name());

        try {
            List<BatchInputImage> inputImages = new ArrayList<>(files.size());
            for (MultipartFile file : files) {
                String origName = file.getOriginalFilename();
                if (origName == null || origName.isBlank()) {
                    origName = "unknown.jpg";
                }
                inputImages.add(new BatchInputImage(origName, file.getBytes()));
            }

            Path localModelFile = tryResolveExistingModelFile(modelVersion.getFilePath());
            BatchInferenceExecutionResult execResult = executor.inferBatch(localModelFile, modelFilename, inputImages);

            task.setRemoteModelPath("runtime://" + execResult.nodeName() + "/models/" + modelFilename);
            task.setInferCommand(execResult.command());

            updateTaskFromResult(task, execResult.result(), execResult.resultJson(), execResult.stdout(), execResult.stderr());
            insertItems(task, execResult.result());

            return getBatchDetail(userId, task.getId());
        } catch (BusinessException e) {
            markFailedIfRunning(task, e.getMessage(), null);
            throw e;
        } catch (Exception e) {
            markFailedIfRunning(task, e.getMessage(), null);
            throw new BusinessException("批量推理失败：" + e.getMessage());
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

    public List<BatchInferenceTaskVO> listTasks(Long userId) {
        checkUser(userId);

        LambdaQueryWrapper<BatchInferenceTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceTask::getUserId, userId)
                .orderByDesc(BatchInferenceTask::getCreatedTime);

        return batchInferenceTaskMapper.selectList(wrapper)
                .stream()
                .map(this::toTaskVO)
                .collect(Collectors.toList());
    }

    public BatchInferenceDetailVO getBatchDetail(Long userId, Long taskId) {
        BatchInferenceTask task = getTaskAndCheckOwner(userId, taskId);

        LambdaQueryWrapper<BatchInferenceItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BatchInferenceItem::getUserId, userId)
                .eq(BatchInferenceItem::getBatchTaskId, task.getId())
                .orderByAsc(BatchInferenceItem::getId);

        List<BatchInferenceItemVO> items = batchInferenceItemMapper.selectList(wrapper)
                .stream()
                .map(this::toItemVO)
                .collect(Collectors.toList());

        return new BatchInferenceDetailVO(toTaskVO(task), items);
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

    private BatchInferenceTask getTaskAndCheckOwner(Long userId, Long taskId) {
        checkUser(userId);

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

    private void validateFiles(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new BusinessException("输入图片不能为空");
        }

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                throw new BusinessException("输入图片不能为空");
            }
        }
    }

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

    private Path resolveRuntimeAsset(String filename) {
        String assetsDir = npuRemoteProperties.getRuntimeAssetsDir();

        if (assetsDir == null || assetsDir.isBlank()) {
            throw new BusinessException("未配置 npu.remote.runtime-assets-dir");
        }

        String safeFilename = sanitizeFilename(filename);
        Path rootDir = Paths.get(assetsDir).toAbsolutePath().normalize();
        Path filePath = rootDir.resolve(safeFilename).normalize();

        if (!filePath.startsWith(rootDir)) {
            throw new BusinessException("非法运行资产路径：" + filename);
        }

        if (!Files.exists(filePath)) {
            throw new BusinessException("本地批量推理 ELF 不存在：" + filePath);
        }

        return filePath;
    }

    private Path createLocalBatchInputDir(String jobId) throws Exception {
        String localTempDir = npuRemoteProperties.getLocalTempDir();

        if (localTempDir == null || localTempDir.isBlank()) {
            throw new BusinessException("未配置 npu.remote.local-temp-dir");
        }

        Path tempRoot = Paths.get(localTempDir).toAbsolutePath().normalize();
        Path batchDir = tempRoot.resolve("batch-input-" + jobId).normalize();

        if (!batchDir.startsWith(tempRoot)) {
            throw new BusinessException("非法临时批量输入目录");
        }

        Files.createDirectories(batchDir);

        return batchDir;
    }

    private List<Path> saveInputFiles(List<MultipartFile> files, Path batchDir) throws Exception {
        List<Path> paths = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);
            String originalFilename = file.getOriginalFilename();

            if (originalFilename == null || originalFilename.isBlank()) {
                originalFilename = "unknown.jpg";
            }

            String extension = getSafeImageExtension(originalFilename);
            String filename = String.format("%03d%s", i + 1, extension);
            Path target = batchDir.resolve(filename).normalize();

            if (!target.startsWith(batchDir)) {
                throw new BusinessException("非法输入图片路径");
            }

            file.transferTo(target.toFile());
            paths.add(target);
        }

        return paths;
    }

    private String buildBatchInferCommand(String remoteModelPath,
                                          String remoteInputDir,
                                          String remoteOutputPath) {
        String template = npuRemoteProperties.getBatchInferCommandTemplate();

        if (template == null || template.isBlank()) {
            throw new BusinessException("未配置 NPU 批量推理命令模板");
        }

        if (!template.contains("{model}")
                || !template.contains("{inputDir}")
                || !template.contains("{outputJson}")) {
            throw new BusinessException("NPU 批量推理命令模板必须包含 {model}、{inputDir} 和 {outputJson}");
        }

        String inferCommand = template
                .replace("{model}", shellQuote(remoteModelPath))
                .replace("{inputDir}", shellQuote(remoteInputDir))
                .replace("{outputJson}", shellQuote(remoteOutputPath));

        StringBuilder command = new StringBuilder();
        command.append("cd ").append(shellQuote(requireRemoteWorkDir()));

        if (npuRemoteProperties.getEnvCommand() != null
                && !npuRemoteProperties.getEnvCommand().isBlank()) {
            command.append(" && ").append(npuRemoteProperties.getEnvCommand());
        }

        command.append(" && chmod a+x ").append(shellQuote(getBatchElfName()));
        command.append(" && ").append(inferCommand);

        return command.toString();
    }

    private void updateTaskFromResult(BatchInferenceTask task,
                                      BatchInferJsonResult result,
                                      String resultJson,
                                      String stdout,
                                      String stderr) {
        int total = valueOrZero(result.getTotal());
        int success = valueOrZero(result.getSuccess());
        int failed = valueOrZero(result.getFailed());

        task.setTotalCount(total);
        task.setSuccessCount(success);
        task.setFailedCount(failed);
        task.setAvgLatencyMs(toBigDecimal(result.getAvgLatencyMs()));
        task.setResultJson(resultJson);
        task.setStdout(stdout);
        task.setStderr(stderr);
        task.setErrorMessage(null);
        task.setFinishedTime(LocalDateTime.now());
        task.setStatus(resolveTaskStatus(success, failed, total));

        batchInferenceTaskMapper.updateById(task);
        taskStatusLogService.record(task.getUserId(), TaskType.BATCH_INFERENCE, task.getId(),
                "RUNNING", task.getStatus(), "批量推理任务执行完成");
    }

    private void insertItems(BatchInferenceTask task, BatchInferJsonResult result) {
        List<BatchInferJsonItem> items = result.getItems();

        if (items == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (BatchInferJsonItem jsonItem : items) {
            boolean success = Boolean.TRUE.equals(jsonItem.getSuccess());

            BatchInferenceItem item = new BatchInferenceItem();
            item.setBatchTaskId(task.getId());
            item.setUserId(task.getUserId());
            item.setInputFilename(sanitizeFilenameWithFallback(jsonItem.getImageName()));
            item.setTarget(jsonItem.getTarget());
            item.setConfidence(toBigDecimal(jsonItem.getConfidence()));
            item.setLatencyMs(toBigDecimal(jsonItem.getLatencyMs()));
            item.setSuccess(success);
            item.setStatus(success ? "SUCCESS" : "FAILED");
            item.setErrorMessage(jsonItem.getErrorMessage());
            item.setCreatedTime(now);

            batchInferenceItemMapper.insert(item);
        }
    }

    private String resolveTaskStatus(int success, int failed, int total) {
        if (total > 0 && success == total && failed == 0) {
            return "SUCCESS";
        }

        if (success > 0 && failed > 0) {
            return "PARTIAL_SUCCESS";
        }

        return "FAILED";
    }

    private void markFailedIfRunning(BatchInferenceTask task,
                                     String errorMessage,
                                     RemoteCommandResult commandResult) {
        if (task == null || task.getId() == null || !"RUNNING".equals(task.getStatus())) {
            return;
        }

        if (commandResult != null) {
            task.setStdout(commandResult.getStdout());
            task.setStderr(commandResult.getStderr());
        }

        String fromStatus = task.getStatus();
        task.setStatus("FAILED");
        task.setErrorMessage(errorMessage);
        task.setFinishedTime(LocalDateTime.now());
        batchInferenceTaskMapper.updateById(task);
        taskStatusLogService.record(task.getUserId(), TaskType.BATCH_INFERENCE, task.getId(),
                fromStatus, "FAILED", errorMessage);
    }

    private String buildRemoteCommandError(RemoteCommandResult result) {
        return "NPU 批量推理命令执行失败：exitCode="
                + result.getExitCode()
                + "，timeout="
                + result.getTimeout()
                + "，stderr="
                + result.getStderr()
                + "，stdout="
                + result.getStdout();
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }

    private String normalizeTaskName(String taskName, String jobId) {
        if (taskName == null || taskName.isBlank()) {
            return "SAR批量推理-" + jobId;
        }

        return taskName.trim();
    }

    private String getBatchElfName() {
        String batchElfName = npuRemoteProperties.getBatchElfName();

        if (batchElfName == null || batchElfName.isBlank()) {
            throw new BusinessException("未配置 npu.remote.batch-elf-name");
        }

        return sanitizeFilename(batchElfName);
    }

    private String requireRemoteWorkDir() {
        String remoteWorkDir = npuRemoteProperties.getRemoteWorkDir();

        if (remoteWorkDir == null || remoteWorkDir.isBlank()) {
            throw new BusinessException("远程工作目录不能为空");
        }

        return remoteWorkDir;
    }

    private String joinRemotePath(String dir, String filename) {
        if (dir == null || dir.isBlank()) {
            throw new BusinessException("远程目录不能为空");
        }

        if (filename == null || filename.isBlank()) {
            throw new BusinessException("远程文件名不能为空");
        }

        String safeFilename = filename.startsWith("/") ? filename : sanitizeFilename(filename);
        String cleanDir = dir.endsWith("/") ? dir.substring(0, dir.length() - 1) : dir;

        return cleanDir + "/" + safeFilename;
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

    private String sanitizeFilenameWithFallback(String filename) {
        if (filename == null || filename.isBlank()) {
            return "unknown.jpg";
        }

        return sanitizeFilename(filename);
    }

    private String getSafeImageExtension(String filename) {
        String lower = filename.toLowerCase();

        if (lower.endsWith(".jpg")) {
            return ".jpg";
        }

        if (lower.endsWith(".jpeg")) {
            return ".jpeg";
        }

        if (lower.endsWith(".png")) {
            return ".png";
        }

        if (lower.endsWith(".bmp")) {
            return ".bmp";
        }

        return ".jpg";
    }

    private String shellQuote(String text) {
        if (text == null) {
            return "''";
        }

        return "'" + text.replace("'", "'\\''") + "'";
    }

    private BigDecimal toBigDecimal(Double value) {
        if (value == null) {
            return null;
        }

        return BigDecimal.valueOf(value);
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private void deleteLocalDirectory(Path path) {
        if (path == null || !Files.exists(path)) {
            return;
        }

        try {
            Files.walk(path)
                    .sorted(Comparator.reverseOrder())
                    .forEach(this::deletePathQuietly);
        } catch (Exception ignored) {
        }
    }

    private void deletePathQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
        }
    }

    private BatchInferenceTaskVO toTaskVO(BatchInferenceTask task) {
        return new BatchInferenceTaskVO(
                task.getId(),
                task.getModelId(),
                task.getModelVersionId(),
                task.getTaskName(),
                task.getTotalCount(),
                task.getSuccessCount(),
                task.getFailedCount(),
                task.getAvgLatencyMs(),
                task.getRemoteModelPath(),
                task.getRemoteInputDir(),
                task.getRemoteOutputPath(),
                task.getInferCommand(),
                task.getResultJson(),
                task.getStdout(),
                task.getStderr(),
                task.getStatus(),
                task.getErrorMessage(),
                task.getCreatedTime(),
                task.getStartedTime(),
                task.getFinishedTime()
        );
    }

    private BatchInferenceItemVO toItemVO(BatchInferenceItem item) {
        return new BatchInferenceItemVO(
                item.getId(),
                item.getBatchTaskId(),
                item.getInputFilename(),
                item.getTarget(),
                item.getConfidence(),
                item.getLatencyMs(),
                item.getSuccess(),
                item.getStatus(),
                item.getErrorMessage(),
                item.getCreatedTime()
        );
    }
}
