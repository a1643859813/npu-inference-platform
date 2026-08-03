package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * RAG 会话列表返回对象。
 */
public class RagConversationVO {

    private Long id;

    private String title;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    public RagConversationVO(Long id,
                             String title,
                             LocalDateTime createdTime,
                             LocalDateTime updatedTime) {
        this.id = id;
        this.title = title;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getUpdatedTime() {
        return updatedTime;
    }
}