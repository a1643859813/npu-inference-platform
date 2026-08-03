package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * 文档切片返回对象。
 *
 * 注意：
 * 不返回 embeddingJson。
 * 因为向量很长，返回给前端没有意义。
 */
public class ChunkVO {

    private Long id;

    private String content;

    private String embeddingModel;

    private LocalDateTime createdTime;

    private LocalDateTime embeddingUpdatedTime;

    public ChunkVO(Long id,
                   String content,
                   String embeddingModel,
                   LocalDateTime createdTime,
                   LocalDateTime embeddingUpdatedTime) {
        this.id = id;
        this.content = content;
        this.embeddingModel = embeddingModel;
        this.createdTime = createdTime;
        this.embeddingUpdatedTime = embeddingUpdatedTime;
    }

    public Long getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public String getEmbeddingModel() {
        return embeddingModel;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getEmbeddingUpdatedTime() {
        return embeddingUpdatedTime;
    }
}