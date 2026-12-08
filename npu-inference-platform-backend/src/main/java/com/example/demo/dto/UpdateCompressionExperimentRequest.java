package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "更新模型压缩实验请求，仅更新传入的字段")
public class UpdateCompressionExperimentRequest {

    @Schema(description = "实验名称", example = "SAR 模型 INT8 量化实验")
    @Size(max = 255, message = "实验名称长度不能超过 255 个字符")
    private String experimentName;

    @Schema(description = "实验描述", example = "对 v1-pth 版本进行 INT8 量化并对比精度与延迟")
    @Size(max = 2000, message = "实验描述长度不能超过 2000 个字符")
    private String description;

    @Schema(description = "压缩后模型版本 ID", example = "2")
    @Positive(message = "压缩后模型版本 ID 必须为正整数")
    private Long compressedModelVersionId;

    @Schema(description = "压缩前的批量推理任务 ID", example = "10")
    @Positive(message = "压缩前批量推理任务 ID 必须为正整数")
    private Long beforeBatchTaskId;

    @Schema(description = "压缩后的批量推理任务 ID", example = "11")
    @Positive(message = "压缩后批量推理任务 ID 必须为正整数")
    private Long afterBatchTaskId;

    @Schema(description = "压缩方法：PRUNING / QUANTIZATION / DISTILLATION / MIXED / OTHER",
            example = "QUANTIZATION")
    @Size(max = 50, message = "压缩方法长度不能超过 50 个字符")
    private String method;

    @Schema(description = "剪枝比例，取值范围 0 到 1", example = "0.3")
    @DecimalMin(value = "0.0", message = "剪枝比例不能小于 0")
    @DecimalMax(value = "1.0", message = "剪枝比例不能大于 1")
    private BigDecimal pruneRatio;

    @Schema(description = "量化类型：FP32 / FP16 / INT8 / INT4 / NONE", example = "INT8")
    @Size(max = 50, message = "量化类型长度不能超过 50 个字符")
    private String quantType;

    @Schema(description = "实验状态：CREATED / RUNNING / COMPLETED / FAILED", example = "COMPLETED")
    @Size(max = 50, message = "实验状态长度不能超过 50 个字符")
    private String status;

    @Schema(description = "实验结果摘要", example = "模型体积缩小 4 倍，精度下降 0.8%")
    @Size(max = 2000, message = "实验结果摘要长度不能超过 2000 个字符")
    private String resultSummary;

    @Schema(description = "失败原因描述", example = "远程推理进程退出码非 0")
    @Size(max = 2000, message = "错误信息长度不能超过 2000 个字符")
    private String errorMessage;

    public String getExperimentName() { return experimentName; }
    public String getDescription() { return description; }
    public Long getCompressedModelVersionId() { return compressedModelVersionId; }
    public Long getBeforeBatchTaskId() { return beforeBatchTaskId; }
    public Long getAfterBatchTaskId() { return afterBatchTaskId; }
    public String getMethod() { return method; }
    public BigDecimal getPruneRatio() { return pruneRatio; }
    public String getQuantType() { return quantType; }
    public String getStatus() { return status; }
    public String getResultSummary() { return resultSummary; }
    public String getErrorMessage() { return errorMessage; }

    public void setExperimentName(String experimentName) { this.experimentName = experimentName; }
    public void setDescription(String description) { this.description = description; }
    public void setCompressedModelVersionId(Long compressedModelVersionId) { this.compressedModelVersionId = compressedModelVersionId; }
    public void setBeforeBatchTaskId(Long beforeBatchTaskId) { this.beforeBatchTaskId = beforeBatchTaskId; }
    public void setAfterBatchTaskId(Long afterBatchTaskId) { this.afterBatchTaskId = afterBatchTaskId; }
    public void setMethod(String method) { this.method = method; }
    public void setPruneRatio(BigDecimal pruneRatio) { this.pruneRatio = pruneRatio; }
    public void setQuantType(String quantType) { this.quantType = quantType; }
    public void setStatus(String status) { this.status = status; }
    public void setResultSummary(String resultSummary) { this.resultSummary = resultSummary; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
