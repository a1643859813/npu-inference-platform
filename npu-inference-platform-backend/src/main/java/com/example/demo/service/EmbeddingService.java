package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /**
     * 将文本转换为向量
     *
     * @param text 输入文本
     * @return List<Double> 向量表示
     */
    public List<Double> embed(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("文本内容不能为空");
        }

        try {
            float[] vector = embeddingModel.embed(text);
            List<Double> result = new ArrayList<>();
            for (float value : vector) {
                result.add((double) value);
            }
            return result;
        } catch (Exception e) {
            throw new BusinessException("生成向量失败：" + e.getMessage());
        }
    }
}
