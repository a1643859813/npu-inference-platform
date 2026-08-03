package com.example.demo.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档详情返回对象。
 *
 * 用于 GET /documents/{id}
 */
public class DocumentDetailVO {

    private Long id;

    private String title;

    private LocalDateTime createdTime;

    private List<ChunkVO> chunks;

    public DocumentDetailVO(Long id,
                            String title,
                            LocalDateTime createdTime,
                            List<ChunkVO> chunks) {
        this.id = id;
        this.title = title;
        this.createdTime = createdTime;
        this.chunks = chunks;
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

    public List<ChunkVO> getChunks() {
        return chunks;
    }
}