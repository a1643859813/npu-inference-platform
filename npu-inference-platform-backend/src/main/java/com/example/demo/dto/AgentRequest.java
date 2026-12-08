package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Agent 对话请求。
 *
 * 用户用自然语言提出问题。
 */
@Schema(description = "Agent 对话请求")
public class AgentRequest {

    @Schema(description = "用户发送给 Agent 的自然语言消息",
            example = "帮我查看 SAR 船舶识别模型的最新版本",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "消息不能为空")
    @Size(max = 2000, message = "消息长度不能超过 2000 个字符")
    private String message;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
