package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * RAG 消息返回对象。
 */
public class RagMessageVO {

    private Long id;

    private Long conversationId;

    private String role;

    private String content;

    private LocalDateTime createdTime;

    public RagMessageVO(Long id,
                        Long conversationId,
                        String role,
                        String content,
                        LocalDateTime createdTime) {
        this.id = id;
        this.conversationId = conversationId;
        this.role = role;
        this.content = content;
        this.createdTime = createdTime;
    }

    public Long getId() {
        return id;
    }

    public Long getConversationId() {
        return conversationId;
    }

    public String getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }
}