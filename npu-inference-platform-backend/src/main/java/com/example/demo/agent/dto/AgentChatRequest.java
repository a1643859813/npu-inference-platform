package com.example.demo.agent.dto;

import jakarta.validation.constraints.NotBlank;

public class AgentChatRequest {

    private String conversationId;

    @NotBlank(message = "message 不能为空")
    private String message;

    public String getConversationId() { return conversationId; }
    public String getMessage() { return message; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public void setMessage(String message) { this.message = message; }
}
