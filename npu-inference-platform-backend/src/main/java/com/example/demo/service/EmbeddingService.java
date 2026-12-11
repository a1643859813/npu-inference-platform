package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    private static final int LOCAL_VECTOR_DIM = 128;
    private static final int MAX_REMOTE_BATCH_SIZE = 10;

    private final EmbeddingModel embeddingModel;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${spring.ai.openai.api-key:}")
    private String apiKey;

    @Value("${ai.local-fallback-enabled:true}")
    private boolean localFallbackEnabled = true;

    @Value("${ai.embedding.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String embeddingBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    @Value("${ai.embedding.api-key:}")
    private String embeddingApiKey = "";

    @Value("${ai.embedding.model:text-embedding-v4}")
    private String embeddingModelName = "text-embedding-v4";

    @Value("${ai.embedding.batch-size:10}")
    private int embeddingBatchSize = MAX_REMOTE_BATCH_SIZE;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public int getBatchSize() {
        return Math.max(1, Math.min(embeddingBatchSize, MAX_REMOTE_BATCH_SIZE));
    }

    public String getActiveEmbeddingModelName() {
        if (!isPlaceholderKey(embeddingApiKey) || !isPlaceholderKey(apiKey)) {
            return (embeddingModelName == null || embeddingModelName.isBlank())
                    ? "text-embedding-v4"
                    : embeddingModelName.trim();
        }
        return "local-hash-128d";
    }

    /**
     * 将单条文本转换为向量（优先使用独立的 ai.embedding 配置，未配置或失败时按策略降级）。
     */
    public List<Double> embed(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("文本内容不能为空");
        }
        if (!isPlaceholderKey(embeddingApiKey)) {
            return embedBatch(List.of(text)).get(0);
        }
        if (isPlaceholderKey(apiKey) && localFallbackEnabled) {
            return buildLocalEmbedding(text);
        }

        try {
            float[] vector = embeddingModel.embed(text);
            List<Double> result = new ArrayList<>(vector.length);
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

    /**
     * 批量生成向量（自动按每批最多 10 条拆批发送，兼容百炼 DashScope text-embedding-v4 上限）。
     */
    public List<List<Double>> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        for (String t : texts) {
            if (t == null || t.isBlank()) {
                throw new BusinessException("文本内容不能为空");
            }
        }

        if (isPlaceholderKey(embeddingApiKey)) {
            List<List<Double>> results = new ArrayList<>(texts.size());
            for (String text : texts) {
                results.add(embed(text));
            }
            return results;
        }

        int batchSize = getBatchSize();
        List<List<Double>> all = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += batchSize) {
            int end = Math.min(start + batchSize, texts.size());
            List<String> subBatch = texts.subList(start, end);
            all.addAll(requestRemoteBatchWithRetry(subBatch));
        }
        return all;
    }

    private List<List<Double>> requestRemoteBatchWithRetry(List<String> subBatch) {
        long[] backoffsMs = {500L, 1500L};
        Exception lastError = null;
        for (int attempt = 0; attempt <= backoffsMs.length; attempt++) {
            try {
                return callRemoteEmbeddingEndpoint(subBatch);
            } catch (Exception e) {
                lastError = e;
                if (attempt < backoffsMs.length) {
                    try {
                        Thread.sleep(backoffsMs[attempt]);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        if (localFallbackEnabled) {
            log.warn("Dedicated remote embedding batch failed after retries, falling back to local vector: {}",
                    lastError == null ? "unknown" : lastError.getMessage());
            List<List<Double>> fallback = new ArrayList<>(subBatch.size());
            for (String text : subBatch) {
                fallback.add(buildLocalEmbedding(text));
            }
            return fallback;
        }
        throw new BusinessException("批量生成向量失败：" + (lastError == null ? "unknown" : lastError.getMessage()));
    }

    private List<List<Double>> callRemoteEmbeddingEndpoint(List<String> inputs) throws Exception {
        String normalizedBase = embeddingBaseUrl == null ? "" : embeddingBaseUrl.trim().replaceAll("/+$", "");
        String url = normalizedBase.endsWith("/embeddings") ? normalizedBase : normalizedBase + "/embeddings";

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", getActiveEmbeddingModelName());
        payload.put("input", inputs);

        String requestBody = objectMapper.writeValueAsString(payload);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + embeddingApiKey.trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + truncate(response.body(), 240));
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode dataNode = root.path("data");
        if (!dataNode.isArray() || dataNode.size() != inputs.size()) {
            throw new IllegalStateException("Embedding response size mismatch: expected " + inputs.size() + ", got " + dataNode.size());
        }

        List<IndexedVector> indexed = new ArrayList<>(dataNode.size());
        for (int i = 0; i < dataNode.size(); i++) {
            JsonNode item = dataNode.get(i);
            int idx = item.has("index") ? item.get("index").asInt(i) : i;
            JsonNode vecNode = item.path("embedding");
            List<Double> vec = new ArrayList<>(vecNode.size());
            for (JsonNode num : vecNode) {
                vec.add(num.asDouble());
            }
            if (vec.isEmpty()) {
                throw new IllegalStateException("Empty embedding vector returned at index " + idx);
            }
            indexed.add(new IndexedVector(idx, vec));
        }
        indexed.sort(Comparator.comparingInt(IndexedVector::index));

        List<List<Double>> ordered = new ArrayList<>(indexed.size());
        for (IndexedVector iv : indexed) {
            ordered.add(iv.vector());
        }
        return ordered;
    }

    private static String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen) + "...";
    }

    private record IndexedVector(int index, List<Double> vector) {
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
