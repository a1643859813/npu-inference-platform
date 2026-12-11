package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.KnowledgeChunk;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.KnowledgeChunkMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class RagIndexService {

    private final KnowledgeChunkMapper chunkMapper;

    private final EmbeddingService embeddingService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.embedding.model:text-embedding-v4}")
    private String embeddingModel = "text-embedding-v4";

    public RagIndexService(KnowledgeChunkMapper chunkMapper,
                           EmbeddingService embeddingService) {
        this.chunkMapper = chunkMapper;
        this.embeddingService = embeddingService;
    }

    /**
     * 重建当前用户的全部 chunk 向量。
     *
     * @return 成功重建的 chunk 数量
     */
    public Integer reindexCurrentUser(Long userId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        LambdaQueryWrapper<KnowledgeChunk> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeChunk::getUserId, userId);

        List<KnowledgeChunk> chunks = chunkMapper.selectList(wrapper);
        return reindexChunkList(chunks);
    }

    /**
     * 重建当前用户某个文档的 chunk 向量。
     */
    public Integer reindexDocument(Long userId, Long documentId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (documentId == null || documentId <= 0) {
            throw new BusinessException("文档 id 不合法");
        }

        LambdaQueryWrapper<KnowledgeChunk> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeChunk::getUserId, userId)
                .eq(KnowledgeChunk::getDocumentId, documentId);

        List<KnowledgeChunk> chunks = chunkMapper.selectList(wrapper);
        return reindexChunkList(chunks);
    }

    private int reindexChunkList(List<KnowledgeChunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return 0;
        }
        List<KnowledgeChunk> validChunks = new ArrayList<>();
        List<String> contents = new ArrayList<>();
        for (KnowledgeChunk chunk : chunks) {
            if (chunk.getContent() != null && !chunk.getContent().isBlank()) {
                validChunks.add(chunk);
                contents.add(chunk.getContent());
            }
        }
        if (validChunks.isEmpty()) {
            return 0;
        }

        List<List<Double>> vectors = embeddingService.embedBatch(contents);
        String activeModel = embeddingService.getActiveEmbeddingModelName();
        if (activeModel == null || activeModel.isBlank()) {
            activeModel = embeddingModel;
        }
        LocalDateTime now = LocalDateTime.now();

        int successCount = 0;
        int count = Math.min(validChunks.size(), vectors.size());
        for (int i = 0; i < count; i++) {
            KnowledgeChunk chunk = validChunks.get(i);
            chunk.setEmbeddingJson(toJson(vectors.get(i)));
            chunk.setEmbeddingModel(activeModel);
            chunk.setEmbeddingUpdatedTime(now);
            chunkMapper.updateById(chunk);
            successCount++;
        }
        return successCount;
    }

    /**
     * 把向量转成 JSON 字符串。
     */
    private String toJson(List<Double> vector) {
        try {
            return objectMapper.writeValueAsString(vector);
        } catch (Exception e) {
            throw new BusinessException("向量序列化失败：" + e.getMessage());
        }
    }

    /**
     * 后面查询时可以复用：
     * 把 JSON 字符串转回向量。
     */
    public List<Double> fromJson(String embeddingJson) {
        try {
            return objectMapper.readValue(
                    embeddingJson,
                    new TypeReference<List<Double>>() {}
            );
        } catch (Exception e) {
            throw new BusinessException("向量反序列化失败：" + e.getMessage());
        }
    }
}
