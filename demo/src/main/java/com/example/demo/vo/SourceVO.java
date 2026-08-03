package com.example.demo.vo;

/**
 * RAG 引用来源返回对象。
 *
 * 表示本次回答参考了哪个文档片段。
 */
public class SourceVO {

    /**
     * 文档 id。
     */
    private Long documentId;

    /**
     * chunk id。
     */
    private Long chunkId;

    /**
     * 文档标题。
     */
    private String title;

    /**
     * 被检索到的文档片段内容。
     */
    private String content;

    /**
     * 相似度分数。
     *
     * 越接近 1，表示和用户问题越相似。
     */
    private Double score;

    public SourceVO(Long documentId,
                    Long chunkId,
                    String title,
                    String content,
                    Double score) {
        this.documentId = documentId;
        this.chunkId = chunkId;
        this.title = title;
        this.content = content;
        this.score = score;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public Long getChunkId() {
        return chunkId;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public Double getScore() {
        return score;
    }
}