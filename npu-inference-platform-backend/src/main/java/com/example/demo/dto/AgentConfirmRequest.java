package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Agent 确认 / 取消请求。
 *
 * POST /agent/confirm
 * POST /agent/confirm/cancel
 */
@Schema(description = "Agent 危险操作确认 / 取消请求")
public class AgentConfirmRequest {

    @Schema(description = "确认令牌，由 Agent 对话接口返回，用于确认或取消待执行的危险操作",
            example = "9f8e7d6c5b4a39281706f5e4d3c2b1a0",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "confirmToken 不能为空")
    @Size(max = 64, message = "confirmToken 长度不能超过 64 个字符")
    private String confirmToken;

    public String getConfirmToken() {
        return confirmToken;
    }

    public void setConfirmToken(String confirmToken) {
        this.confirmToken = confirmToken;
    }
}
