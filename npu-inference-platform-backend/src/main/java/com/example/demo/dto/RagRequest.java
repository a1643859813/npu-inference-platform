package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * RAG 问答请求。
 */
@Schema(description = "RAG 知识库问答请求")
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
    @Schema(description = "会话 ID，首次提问可不传，由后端自动创建新会话", example = "1")
    @Positive(message = "会话 ID 必须为正整数")
    private Long conversationId;

    @Schema(description = "用户提出的问题", example = "SAR 模型支持哪些输入尺寸？",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "问题不能为空")
    @Size(max = 2000, message = "问题长度不能超过 2000 个字符")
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
