package com.example.demo.vo;

import java.time.LocalDateTime;

/**
 * 文档列表返回对象。
 *
 * 用于 GET /documents
 */
public class DocumentVO {

    private Long id;

    private String title;

    private Long chunkCount;

    private LocalDateTime createdTime;

    public DocumentVO(Long id, String title, Long chunkCount, LocalDateTime createdTime) {
        this.id = id;
        this.title = title;
        this.chunkCount = chunkCount;
        this.createdTime = createdTime;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public Long getChunkCount() {
        return chunkCount;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }
}