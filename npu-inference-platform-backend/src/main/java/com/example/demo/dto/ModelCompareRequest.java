package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "模型版本对比请求")
public class ModelCompareRequest {

    @Schema(description = "基准模型版本 ID", example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "基准模型版本 ID 不能为空")
    @Positive(message = "基准模型版本 ID 必须为正整数")
    private Long baseVersionId;

    @Schema(description = "对比模型版本 ID", example = "2",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "对比模型版本 ID 不能为空")
    @Positive(message = "对比模型版本 ID 必须为正整数")
    private Long compareVersionId;

    public Long getBaseVersionId() {
        return baseVersionId;
    }

    public Long getCompareVersionId() {
        return compareVersionId;
    }

    public void setBaseVersionId(Long baseVersionId) {
        this.baseVersionId = baseVersionId;
    }

    public void setCompareVersionId(Long compareVersionId) {
        this.compareVersionId = compareVersionId;
    }
}
