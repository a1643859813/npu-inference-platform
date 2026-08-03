package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Agent 确认 / 取消请求。
 *
 * POST /agent/confirm
 * POST /agent/confirm/cancel
 */
public class AgentConfirmRequest {

    @NotBlank(message = "confirmToken 不能为空")
    private String confirmToken;

    public String getConfirmToken() {
        return confirmToken;
    }

    public void setConfirmToken(String confirmToken) {
        this.confirmToken = confirmToken;
    }
}
