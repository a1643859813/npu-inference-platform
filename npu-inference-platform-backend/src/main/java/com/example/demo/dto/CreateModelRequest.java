package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 创建模型请求。
 */
@Schema(description = "创建模型请求")
public class CreateModelRequest {

    @Schema(description = "模型名称", example = "SAR 船舶识别模型",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "模型名称不能为空")
    @Size(max = 128, message = "模型名称长度不能超过 128 个字符")
    private String name;

    @Schema(description = "任务类型，例如 SAR_CLASSIFICATION / IR_CLASSIFICATION / FUSION_DETECTION",
            example = "SAR_CLASSIFICATION",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "任务类型不能为空")
    @Size(max = 64, message = "任务类型长度不能超过 64 个字符")
    private String taskType;

    @Schema(description = "模型描述", example = "用于 SAR 图像舰船目标分类")
    @Size(max = 1000, message = "模型描述长度不能超过 1000 个字符")
    private String description;

    public String getName() {
        return name;
    }

    public String getTaskType() {
        return taskType;
    }

    public String getDescription() {
        return description;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
