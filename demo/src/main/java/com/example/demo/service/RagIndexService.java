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
import java.util.List;

@Service
public class RagIndexService {

    private final KnowledgeChunkMapper chunkMapper;

    private final EmbeddingService embeddingService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 当前使用的 embedding 模型名。
     *
     * 例如：
     * text-embedding-v4
     */
    @Value("${ai.bailian.embedding-model:text-embedding-v4}")
    private String embeddingModel;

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

        if (chunks.isEmpty()) {
            return 0;
        }

        int successCount = 0;

        for (KnowledgeChunk chunk : chunks) {
            if (chunk.getContent() == null || chunk.getContent().isBlank()) {
                continue;
            }

            List<Double> vector = embeddingService.embed(chunk.getContent());

            String embeddingJson = toJson(vector);

            chunk.setEmbeddingJson(embeddingJson);
            chunk.setEmbeddingModel(embeddingModel);
            chunk.setEmbeddingUpdatedTime(LocalDateTime.now());

            chunkMapper.updateById(chunk);

            successCount++;
        }

        return successCount;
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

        int successCount = 0;

        for (KnowledgeChunk chunk : chunks) {
            if (chunk.getContent() == null || chunk.getContent().isBlank()) {
                continue;
            }

            List<Double> vector = embeddingService.embed(chunk.getContent());

            chunk.setEmbeddingJson(toJson(vector));
            chunk.setEmbeddingModel(embeddingModel);
            chunk.setEmbeddingUpdatedTime(LocalDateTime.now());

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
