package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * RAG 问答请求。
 */
public class RagRequest {

    /**
     * 会话 id。
     *
     * 第一次提问可以不传。
     * 如果不传，后端会自动创建新会话。
     *
     * 后续追问时传 conversationId，
     * 系统就能找到上一轮对话历史。
     */
    private Long conversationId;

    @NotBlank(message = "问题不能为空")
    private String question;

    public Long getConversationId() {
        return conversationId;
    }

    public String getQuestion() {
        return question;
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public void setQuestion(String question) {
        this.question = question;
    }
}