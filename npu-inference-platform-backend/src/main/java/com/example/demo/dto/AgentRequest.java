package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Agent 对话请求。
 *
 * 用户用自然语言提出问题。
 */
public class AgentRequest {

    @NotBlank(message = "消息不能为空")
    private String message;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}