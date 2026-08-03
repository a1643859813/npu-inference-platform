package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelVersionMapper;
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

    private final DeploymentTaskMapper deploymentTaskMapper;

    private final ModelVersionMapper modelVersionMapper;

    private final NpuInferService npuInferService;
    private final TaskStatusLogService taskStatusLogService;

    public DeploymentTaskService(DeploymentTaskMapper deploymentTaskMapper,
                                 ModelVersionMapper modelVersionMapper,
                                 NpuInferService npuInferService,
                                 TaskStatusLogService taskStatusLogService) {
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.npuInferService = npuInferService;
        this.taskStatusLogService = taskStatusLogService;
    }

    /**
     * 创建并执行一次远程 SAR 推理任务。
     */
    public DeploymentTaskVO runSarRemoteTask(Long userId,
                                             Long modelVersionId,
                                             MultipartFile file) {

        checkUser(userId);

        ModelVersion modelVersion = getModelVersionAndCheckOwner(userId, modelVersionId);

        if (!"HXNN".equalsIgnoreCase(modelVersion.getFormat())) {
            throw new BusinessException("当前只支持使用 HXNN 模型版本进行板端推理");
        }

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
        task.setTaskName("SAR远程推理-" + originalFilename);
        task.setInputFilename(originalFilename);
        task.setStatus("RUNNING");
        task.setCreatedTime(now);
        task.setStartedTime(now);

        deploymentTaskMapper.insert(task);
        taskStatusLogService.record(userId, TaskType.DEPLOYMENT, task.getId(),
                null, "RUNNING", "部署/推理任务开始执行");

        try {
            /**
             * 调用真实远程 NPU 推理。
             */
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

            throw e;
        }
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
