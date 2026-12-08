package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "创建模型转换任务请求")
public class CreateModelConversionTaskRequest {

    @Schema(description = "源模型版本 ID", example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "源模型版本 ID 不能为空")
    @Positive(message = "源模型版本 ID 必须为正整数")
    private Long sourceModelVersionId;

    @Schema(description = "转换类型：PTH_TO_ONNX / ONNX_TO_HXNN / PTH_TO_HXNN",
            example = "PTH_TO_ONNX",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "转换类型不能为空")
    @Size(max = 50, message = "转换类型长度不能超过 50 个字符")
    private String conversionType;

    @Schema(description = "转换后的版本名称", example = "v2-onnx",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "目标版本名称不能为空")
    @Size(max = 100, message = "目标版本名称长度不能超过 100 个字符")
    private String targetVersionName;

    @Schema(description = "输出文件名", example = "sar_res.onnx",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "输出文件名不能为空")
    @Size(max = 255, message = "输出文件名长度不能超过 255 个字符")
    private String outputFilename;

    @Schema(description = "任务名称，缺省时由后端自动生成", example = "SAR 模型转 ONNX")
    @Size(max = 255, message = "任务名称长度不能超过 255 个字符")
    private String taskName;

    public Long getSourceModelVersionId() {
        return sourceModelVersionId;
    }

    public String getConversionType() {
        return conversionType;
    }

    public String getTargetVersionName() {
        return targetVersionName;
    }

    public String getOutputFilename() {
        return outputFilename;
    }

    public String getTaskName() {
        return taskName;
    }

    public void setSourceModelVersionId(Long sourceModelVersionId) {
        this.sourceModelVersionId = sourceModelVersionId;
    }

    public void setConversionType(String conversionType) {
        this.conversionType = conversionType;
    }

    public void setTargetVersionName(String targetVersionName) {
        this.targetVersionName = targetVersionName;
    }

    public void setOutputFilename(String outputFilename) {
        this.outputFilename = outputFilename;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }
}
