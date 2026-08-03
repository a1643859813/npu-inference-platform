package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.dto.CreateCompressionExperimentRequest;
import com.example.demo.dto.UpdateCompressionExperimentRequest;
import com.example.demo.entity.BatchInferenceTask;
import com.example.demo.entity.CompressionExperiment;
import com.example.demo.entity.ModelVersion;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.BatchInferenceTaskMapper;
import com.example.demo.mapper.CompressionExperimentMapper;
import com.example.demo.mapper.ModelVersionMapper;
import com.example.demo.vo.CompressionExperimentReportVO;
import com.example.demo.vo.CompressionExperimentVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class CompressionExperimentService {

    private static final BigDecimal BYTES_PER_MB = BigDecimal.valueOf(1024L * 1024L);
    private static final BigDecimal SMALL_ACCURACY_DROP = new BigDecimal("0.02");
    private static final BigDecimal LARGE_ACCURACY_DROP = new BigDecimal("0.05");

    private final CompressionExperimentMapper compressionExperimentMapper;
    private final ModelVersionMapper modelVersionMapper;
    private final BatchInferenceTaskMapper batchInferenceTaskMapper;
    private final TaskStatusLogService taskStatusLogService;

    public CompressionExperimentService(CompressionExperimentMapper compressionExperimentMapper,
                                        ModelVersionMapper modelVersionMapper,
                                        BatchInferenceTaskMapper batchInferenceTaskMapper,
                                        TaskStatusLogService taskStatusLogService) {
        this.compressionExperimentMapper = compressionExperimentMapper;
        this.modelVersionMapper = modelVersionMapper;
        this.batchInferenceTaskMapper = batchInferenceTaskMapper;
        this.taskStatusLogService = taskStatusLogService;
    }

    public CompressionExperimentVO create(Long userId, CreateCompressionExperimentRequest request) {
        checkUser(userId);

        ModelVersion baseVersion = getModelVersionAndCheckOwner(userId, request.getBaseModelVersionId(), true);
        ModelVersion compressedVersion = getModelVersionAndCheckOwner(userId, request.getCompressedModelVersionId(), false);
        BatchInferenceTask beforeTask = getBatchTaskAndCheckOwner(userId, request.getBeforeBatchTaskId(), false);
        BatchInferenceTask afterTask = getBatchTaskAndCheckOwner(userId, request.getAfterBatchTaskId(), false);

        LocalDateTime now = LocalDateTime.now();
        String status = normalizeStatus(request.getStatus(), "CREATED");

        CompressionExperiment experiment = new CompressionExperiment();
        experiment.setUserId(userId);
        experiment.setExperimentName(requireText(request.getExperimentName(), "experimentName cannot be blank"));
        experiment.setDescription(request.getDescription());
        experiment.setBaseModelVersionId(baseVersion.getId());
        experiment.setCompressedModelVersionId(idOf(compressedVersion));
        experiment.setBeforeBatchTaskId(idOf(beforeTask));
        experiment.setAfterBatchTaskId(idOf(afterTask));
        experiment.setMethod(normalizeMethod(request.getMethod()));
        experiment.setPruneRatio(request.getPruneRatio());
        experiment.setQuantType(normalizeQuantType(request.getQuantType()));
        experiment.setStatus(status);
        experiment.setResultSummary(request.getResultSummary());
        experiment.setCreatedTime(now);
        experiment.setUpdatedTime(now);
        experiment.setFinishedTime("COMPLETED".equals(status) ? now : null);

        calculateMetrics(experiment, baseVersion, compressedVersion, beforeTask, afterTask);

        compressionExperimentMapper.insert(experiment);
        taskStatusLogService.record(userId, TaskType.COMPRESSION, experiment.getId(),
                null, status, "压缩实验已创建");

        return toVO(experiment);
    }

    public List<CompressionExperimentVO> list(Long userId, String status, String method) {
        checkUser(userId);

        LambdaQueryWrapper<CompressionExperiment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CompressionExperiment::getUserId, userId);

        if (status != null && !status.isBlank()) {
            wrapper.eq(CompressionExperiment::getStatus, normalizeStatus(status, null));
        }

        if (method != null && !method.isBlank()) {
            wrapper.eq(CompressionExperiment::getMethod, normalizeMethod(method));
        }

        wrapper.orderByDesc(CompressionExperiment::getCreatedTime);

        return compressionExperimentMapper.selectList(wrapper)
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    public CompressionExperimentVO detail(Long userId, Long id) {
        return toVO(getExperimentAndCheckOwner(userId, id));
    }

    public CompressionExperimentVO update(Long userId, Long id, UpdateCompressionExperimentRequest request) {
        CompressionExperiment experiment = getExperimentAndCheckOwner(userId, id);
        String oldStatus = experiment.getStatus();

        if (request.getExperimentName() != null) {
            experiment.setExperimentName(requireText(request.getExperimentName(), "experimentName cannot be blank"));
        }

        if (request.getDescription() != null) {
            experiment.setDescription(request.getDescription());
        }

        if (request.getCompressedModelVersionId() != null) {
            experiment.setCompressedModelVersionId(
                    getModelVersionAndCheckOwner(userId, request.getCompressedModelVersionId(), false).getId()
            );
        }

        if (request.getBeforeBatchTaskId() != null) {
            experiment.setBeforeBatchTaskId(
                    getBatchTaskAndCheckOwner(userId, request.getBeforeBatchTaskId(), false).getId()
            );
        }

        if (request.getAfterBatchTaskId() != null) {
            experiment.setAfterBatchTaskId(
                    getBatchTaskAndCheckOwner(userId, request.getAfterBatchTaskId(), false).getId()
            );
        }

        if (request.getMethod() != null) {
            experiment.setMethod(normalizeMethod(request.getMethod()));
        }

        if (request.getPruneRatio() != null) {
            experiment.setPruneRatio(request.getPruneRatio());
        }

        if (request.getQuantType() != null) {
            experiment.setQuantType(normalizeQuantType(request.getQuantType()));
        }

        if (request.getStatus() != null) {
            String status = normalizeStatus(request.getStatus(), null);
            experiment.setStatus(status);
            if ("COMPLETED".equals(status) && experiment.getFinishedTime() == null) {
                experiment.setFinishedTime(LocalDateTime.now());
            }
        }

        if (request.getResultSummary() != null) {
            experiment.setResultSummary(request.getResultSummary());
        }

        if (request.getErrorMessage() != null) {
            experiment.setErrorMessage(request.getErrorMessage());
        }

        recalculateMetrics(experiment);
        experiment.setUpdatedTime(LocalDateTime.now());
        compressionExperimentMapper.updateById(experiment);
        if (request.getStatus() != null && !Objects.equals(oldStatus, experiment.getStatus())) {
            taskStatusLogService.record(userId, TaskType.COMPRESSION, experiment.getId(),
                    oldStatus, experiment.getStatus(), "压缩实验状态更新");
        }

        return toVO(experiment);
    }

    public void delete(Long userId, Long id) {
        CompressionExperiment experiment = getExperimentAndCheckOwner(userId, id);
        compressionExperimentMapper.deleteById(experiment.getId());
    }

    public CompressionExperimentVO recalculate(Long userId, Long id) {
        CompressionExperiment experiment = getExperimentAndCheckOwner(userId, id);
        recalculateMetrics(experiment);
        experiment.setUpdatedTime(LocalDateTime.now());
        compressionExperimentMapper.updateById(experiment);
        return toVO(experiment);
    }

    public CompressionExperimentReportVO report(Long userId, Long id) {
        CompressionExperiment experiment = getExperimentAndCheckOwner(userId, id);

        return new CompressionExperimentReportVO(
                experiment.getId(),
                experiment.getExperimentName(),
                experiment.getDescription(),
                experiment.getBaseModelVersionId(),
                experiment.getCompressedModelVersionId(),
                experiment.getBeforeBatchTaskId(),
                experiment.getAfterBatchTaskId(),
                experiment.getMethod(),
                experiment.getPruneRatio(),
                experiment.getQuantType(),
                experiment.getOriginalSizeMb(),
                experiment.getCompressedSizeMb(),
                experiment.getCompressionRate(),
                experiment.getAccuracyBefore(),
                experiment.getAccuracyAfter(),
                experiment.getAccuracyDrop(),
                experiment.getLatencyBeforeMs(),
                experiment.getLatencyAfterMs(),
                experiment.getLatencySpeedup(),
                experiment.getStatus(),
                experiment.getResultSummary(),
                buildAutoConclusion(experiment),
                experiment.getCreatedTime(),
                experiment.getUpdatedTime(),
                experiment.getFinishedTime()
        );
    }

    private void recalculateMetrics(CompressionExperiment experiment) {
        ModelVersion baseVersion = getModelVersionAndCheckOwner(
                experiment.getUserId(),
                experiment.getBaseModelVersionId(),
                true
        );
        ModelVersion compressedVersion = getModelVersionAndCheckOwner(
                experiment.getUserId(),
                experiment.getCompressedModelVersionId(),
                false
        );
        BatchInferenceTask beforeTask = getBatchTaskAndCheckOwner(
                experiment.getUserId(),
                experiment.getBeforeBatchTaskId(),
                false
        );
        BatchInferenceTask afterTask = getBatchTaskAndCheckOwner(
                experiment.getUserId(),
                experiment.getAfterBatchTaskId(),
                false
        );

        calculateMetrics(experiment, baseVersion, compressedVersion, beforeTask, afterTask);
    }

    private void calculateMetrics(CompressionExperiment experiment,
                                  ModelVersion baseVersion,
                                  ModelVersion compressedVersion,
                                  BatchInferenceTask beforeTask,
                                  BatchInferenceTask afterTask) {
        BigDecimal originalSizeMb = toMb(baseVersion.getFileSize());
        BigDecimal compressedSizeMb = compressedVersion == null ? null : toMb(compressedVersion.getFileSize());

        experiment.setOriginalSizeMb(originalSizeMb);
        experiment.setCompressedSizeMb(compressedSizeMb);
        experiment.setCompressionRate(calculateCompressionRate(originalSizeMb, compressedSizeMb));

        BigDecimal accuracyBefore = baseVersion.getAccuracy();
        BigDecimal accuracyAfter = compressedVersion == null ? null : compressedVersion.getAccuracy();

        experiment.setAccuracyBefore(accuracyBefore);
        experiment.setAccuracyAfter(accuracyAfter);
        experiment.setAccuracyDrop(
                accuracyBefore == null || accuracyAfter == null ? null : accuracyBefore.subtract(accuracyAfter)
        );

        BigDecimal latencyBefore = beforeTask == null ? null : beforeTask.getAvgLatencyMs();
        BigDecimal latencyAfter = afterTask == null ? null : afterTask.getAvgLatencyMs();

        experiment.setLatencyBeforeMs(latencyBefore);
        experiment.setLatencyAfterMs(latencyAfter);
        experiment.setLatencySpeedup(calculateLatencySpeedup(latencyBefore, latencyAfter));
    }

    private BigDecimal toMb(Long bytes) {
        if (bytes == null) {
            return null;
        }

        return BigDecimal.valueOf(bytes)
                .divide(BYTES_PER_MB, 3, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateCompressionRate(BigDecimal originalSizeMb, BigDecimal compressedSizeMb) {
        if (originalSizeMb == null
                || compressedSizeMb == null
                || originalSizeMb.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }

        return BigDecimal.ONE
                .subtract(compressedSizeMb.divide(originalSizeMb, 6, RoundingMode.HALF_UP))
                .setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateLatencySpeedup(BigDecimal latencyBefore, BigDecimal latencyAfter) {
        if (latencyBefore == null
                || latencyAfter == null
                || latencyAfter.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }

        return latencyBefore.divide(latencyAfter, 6, RoundingMode.HALF_UP);
    }

    private String buildAutoConclusion(CompressionExperiment experiment) {
        if (experiment.getCompressionRate() == null
                && experiment.getAccuracyDrop() == null
                && experiment.getLatencySpeedup() == null) {
            return "当前实验尚未绑定完整模型版本或批量推理结果，暂时无法生成完整对比结论。";
        }

        StringBuilder conclusion = new StringBuilder();

        if (isLessThan(experiment.getCompressedSizeMb(), experiment.getOriginalSizeMb())) {
            conclusion.append("压缩后模型体积下降。");
        }

        if (isLessThan(experiment.getLatencyAfterMs(), experiment.getLatencyBeforeMs())) {
            conclusion.append("压缩后板端平均推理延迟降低。");
        }

        if (experiment.getAccuracyDrop() != null) {
            if (experiment.getAccuracyDrop().compareTo(SMALL_ACCURACY_DROP) <= 0) {
                conclusion.append("精度下降较小，压缩效果较稳定。");
            } else if (experiment.getAccuracyDrop().compareTo(LARGE_ACCURACY_DROP) > 0) {
                conclusion.append("精度下降较明显，需要进一步微调或降低压缩强度。");
            }
        }

        if (conclusion.length() == 0) {
            conclusion.append("当前实验已有部分指标，但暂未形成明显的压缩收益结论。");
        }

        return conclusion.toString();
    }

    private boolean isLessThan(BigDecimal left, BigDecimal right) {
        return left != null && right != null && left.compareTo(right) < 0;
    }

    private ModelVersion getModelVersionAndCheckOwner(Long userId, Long modelVersionId, boolean required) {
        if (modelVersionId == null) {
            if (required) {
                throw new BusinessException("modelVersionId cannot be null");
            }
            return null;
        }

        if (modelVersionId <= 0) {
            throw new BusinessException("modelVersionId is invalid");
        }

        ModelVersion version = modelVersionMapper.selectById(modelVersionId);

        if (version == null) {
            throw new BusinessException("model version does not exist");
        }

        if (!version.getUserId().equals(userId)) {
            throw new BusinessException("no permission to access this model version");
        }

        return version;
    }

    private BatchInferenceTask getBatchTaskAndCheckOwner(Long userId, Long batchTaskId, boolean required) {
        if (batchTaskId == null) {
            if (required) {
                throw new BusinessException("batchTaskId cannot be null");
            }
            return null;
        }

        if (batchTaskId <= 0) {
            throw new BusinessException("batchTaskId is invalid");
        }

        BatchInferenceTask task = batchInferenceTaskMapper.selectById(batchTaskId);

        if (task == null) {
            throw new BusinessException("batch inference task does not exist");
        }

        if (!task.getUserId().equals(userId)) {
            throw new BusinessException("no permission to access this batch inference task");
        }

        return task;
    }

    private CompressionExperiment getExperimentAndCheckOwner(Long userId, Long id) {
        checkUser(userId);

        if (id == null || id <= 0) {
            throw new BusinessException("compression experiment id is invalid");
        }

        CompressionExperiment experiment = compressionExperimentMapper.selectById(id);

        if (experiment == null) {
            throw new BusinessException("compression experiment does not exist");
        }

        if (!experiment.getUserId().equals(userId)) {
            throw new BusinessException("no permission to access this compression experiment");
        }

        return experiment;
    }

    private String normalizeMethod(String method) {
        String value = requireText(method, "method cannot be blank").toUpperCase();

        if (!List.of("PRUNING", "QUANTIZATION", "DISTILLATION", "MIXED", "OTHER").contains(value)) {
            throw new BusinessException("unsupported compression method: " + method);
        }

        return value;
    }

    private String normalizeQuantType(String quantType) {
        if (quantType == null || quantType.isBlank()) {
            return "NONE";
        }

        String value = quantType.trim().toUpperCase();

        if (!List.of("FP32", "FP16", "INT8", "INT4", "NONE").contains(value)) {
            throw new BusinessException("unsupported quant type: " + quantType);
        }

        return value;
    }

    private String normalizeStatus(String status, String defaultStatus) {
        String value = status == null || status.isBlank() ? defaultStatus : status.trim().toUpperCase();

        if (value == null || value.isBlank()) {
            throw new BusinessException("status cannot be blank");
        }

        if (!List.of("CREATED", "RUNNING", "COMPLETED", "FAILED").contains(value)) {
            throw new BusinessException("unsupported compression experiment status: " + status);
        }

        return value;
    }

    private String requireText(String text, String message) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(message);
        }

        return text.trim();
    }

    private void checkUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("user is not logged in");
        }
    }

    private Long idOf(ModelVersion version) {
        return version == null ? null : version.getId();
    }

    private Long idOf(BatchInferenceTask task) {
        return task == null ? null : task.getId();
    }

    private CompressionExperimentVO toVO(CompressionExperiment experiment) {
        return new CompressionExperimentVO(
                experiment.getId(),
                experiment.getExperimentName(),
                experiment.getDescription(),
                experiment.getBaseModelVersionId(),
                experiment.getCompressedModelVersionId(),
                experiment.getBeforeBatchTaskId(),
                experiment.getAfterBatchTaskId(),
                experiment.getMethod(),
                experiment.getPruneRatio(),
                experiment.getQuantType(),
                experiment.getOriginalSizeMb(),
                experiment.getCompressedSizeMb(),
                experiment.getCompressionRate(),
                experiment.getAccuracyBefore(),
                experiment.getAccuracyAfter(),
                experiment.getAccuracyDrop(),
                experiment.getLatencyBeforeMs(),
                experiment.getLatencyAfterMs(),
                experiment.getLatencySpeedup(),
                experiment.getStatus(),
                experiment.getResultSummary(),
                experiment.getErrorMessage(),
                experiment.getCreatedTime(),
                experiment.getUpdatedTime(),
                experiment.getFinishedTime()
        );
    }
}
