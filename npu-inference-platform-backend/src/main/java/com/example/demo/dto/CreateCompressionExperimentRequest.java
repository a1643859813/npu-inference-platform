package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "创建模型压缩实验请求")
public class CreateCompressionExperimentRequest {

    @Schema(description = "实验名称", example = "SAR 模型 INT8 量化实验",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "实验名称不能为空")
    @Size(max = 255, message = "实验名称长度不能超过 255 个字符")
    private String experimentName;

    @Schema(description = "实验描述", example = "对 v1-pth 版本进行 INT8 量化并对比精度与延迟")
    @Size(max = 2000, message = "实验描述长度不能超过 2000 个字符")
    private String description;

    @Schema(description = "基准模型版本 ID", example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "基准模型版本 ID 不能为空")
    @Positive(message = "基准模型版本 ID 必须为正整数")
    private Long baseModelVersionId;

    @Schema(description = "压缩后模型版本 ID，实验完成前可为空", example = "2")
    @Positive(message = "压缩后模型版本 ID 必须为正整数")
    private Long compressedModelVersionId;

    @Schema(description = "压缩前的批量推理任务 ID", example = "10")
    @Positive(message = "压缩前批量推理任务 ID 必须为正整数")
    private Long beforeBatchTaskId;

    @Schema(description = "压缩后的批量推理任务 ID", example = "11")
    @Positive(message = "压缩后批量推理任务 ID 必须为正整数")
    private Long afterBatchTaskId;

    @Schema(description = "压缩方法：PRUNING / QUANTIZATION / DISTILLATION / MIXED / OTHER",
            example = "QUANTIZATION",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "压缩方法不能为空")
    @Size(max = 50, message = "压缩方法长度不能超过 50 个字符")
    private String method;

    @Schema(description = "剪枝比例，取值范围 0 到 1", example = "0.3")
    @DecimalMin(value = "0.0", message = "剪枝比例不能小于 0")
    @DecimalMax(value = "1.0", message = "剪枝比例不能大于 1")
    private BigDecimal pruneRatio;

    @Schema(description = "量化类型：FP32 / FP16 / INT8 / INT4 / NONE", example = "INT8")
    @Size(max = 50, message = "量化类型长度不能超过 50 个字符")
    private String quantType;

    @Schema(description = "实验状态：CREATED / RUNNING / COMPLETED / FAILED，缺省为 CREATED",
            example = "CREATED")
    @Size(max = 50, message = "实验状态长度不能超过 50 个字符")
    private String status;

    @Schema(description = "实验结果摘要", example = "模型体积缩小 4 倍，精度下降 0.8%")
    @Size(max = 2000, message = "实验结果摘要长度不能超过 2000 个字符")
    private String resultSummary;

    public String getExperimentName() { return experimentName; }
    public String getDescription() { return description; }
    public Long getBaseModelVersionId() { return baseModelVersionId; }
    public Long getCompressedModelVersionId() { return compressedModelVersionId; }
    public Long getBeforeBatchTaskId() { return beforeBatchTaskId; }
    public Long getAfterBatchTaskId() { return afterBatchTaskId; }
    public String getMethod() { return method; }
    public BigDecimal getPruneRatio() { return pruneRatio; }
    public String getQuantType() { return quantType; }
    public String getStatus() { return status; }
    public String getResultSummary() { return resultSummary; }

    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setDescription(String description) { this.description = description; }
    public void setBaseModelVersionId(Long baseModelVersionId) { this.baseModelVersionId = baseModelVersionId; }
    public void setCompressedModelVersionId(Long compressedModelVersionId) { this.compressedModelVersionId = compressedModelVersionId; }
    public void setBeforeBatchTaskId(Long beforeBatchTaskId) { this.beforeBatchTaskId = beforeBatchTaskId; }
    public void setAfterBatchTaskId(Long afterBatchTaskId) { this.afterBatchTaskId = afterBatchTaskId; }
    public void setMethod(String method) { this.method = method; }
    public void setPruneRatio(BigDecimal pruneRatio) { this.pruneRatio = pruneRatio; }
    public void setQuantType(String quantType) { this.quantType = quantType; }
    public void setStatus(String status) { this.status = status; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
}
