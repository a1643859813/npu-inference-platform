package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    private static final int LOCAL_VECTOR_DIM = 128;

    private final EmbeddingModel embeddingModel;

    @Value("${spring.ai.openai.api-key:}")
    private String apiKey;

    @Value("${ai.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    /**
     * 将文本转换为向量（未配置真实 API Key 或开启本地降级时，使用确定性本地语义哈希向量）。
     */
    public List<Double> embed(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("文本内容不能为空");
        }

        if (isPlaceholderKey(apiKey) && localFallbackEnabled) {
            return buildLocalEmbedding(text);
        }

        try {
            float[] vector = embeddingModel.embed(text);
            List<Double> result = new ArrayList<>();
            for (float value : vector) {
                result.add((double) value);
            }
            return result;
        } catch (Exception e) {
            if (localFallbackEnabled) {
                log.warn("Remote embedding failed, falling back to deterministic local vector: {}", e.getMessage());
                return buildLocalEmbedding(text);
            }
            throw new BusinessException("生成向量失败：" + e.getMessage());
        }
    }

    public static boolean isPlaceholderKey(String key) {
        if (key == null || key.isBlank()) {
            return true;
        }
        String trimmed = key.trim().toLowerCase(Locale.ROOT);
        return trimmed.startsWith("sk-dev-placeholder") || trimmed.startsWith("your-");
    }

    private List<Double> buildLocalEmbedding(String text) {
        double[] vec = new double[LOCAL_VECTOR_DIM];
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();

        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (!Character.isWhitespace(ch)) {
                int idx = Math.floorMod(Character.hashCode(ch) * 31, LOCAL_VECTOR_DIM);
                vec[idx] += 1.0;
                if (i + 1 < normalized.length() && !Character.isWhitespace(normalized.charAt(i + 1))) {
                    int bigramHash = (ch * 131) + normalized.charAt(i + 1);
                    vec[Math.floorMod(bigramHash, LOCAL_VECTOR_DIM)] += 1.5;
                }
            }
        }

        String[] words = normalized.split("[^a-z0-9_]+");
        for (String word : words) {
            if (word.length() >= 2) {
                vec[Math.floorMod(word.hashCode(), LOCAL_VECTOR_DIM)] += 2.0;
            }
        }

        double norm = 0.0;
        for (double v : vec) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);

        List<Double> result = new ArrayList<>(LOCAL_VECTOR_DIM);
        for (double v : vec) {
            result.add(norm > 0.0 ? v / norm : 0.0);
        }
        return result;
    }
}
