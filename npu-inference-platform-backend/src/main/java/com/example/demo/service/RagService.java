package com.example.demo.service;

import com.example.demo.dto.RagRequest;
import com.example.demo.vo.RagResponse;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.KnowledgeChunkMapper;
import com.example.demo.mapper.KnowledgeDocumentMapper;
import com.example.demo.entity.RagConversation;
import com.example.demo.entity.RagMessage;
import com.example.demo.mapper.RagConversationMapper;
import com.example.demo.mapper.RagMessageMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.example.demo.vo.SourceVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.KnowledgeChunk;
import java.util.Comparator;

import com.example.demo.entity.KnowledgeDocument;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
public class RagService {

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final EmbeddingService embeddingService;
    private final RagIndexService ragIndexService;
    private final RagConversationMapper ragConversationMapper;
    private final RagMessageMapper ragMessageMapper;


    @Value("${spring.ai.openai.base-url}")
    private String baseUrl;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    public RagService(KnowledgeChunkMapper chunkMapper,
                      KnowledgeDocumentMapper documentMapper,
                      EmbeddingService embeddingService,
                      RagIndexService ragIndexService,
                      RagConversationMapper ragConversationMapper,
                      RagMessageMapper ragMessageMapper) {
        this.chunkMapper = chunkMapper;
        this.documentMapper = documentMapper;
        this.embeddingService = embeddingService;
        this.ragIndexService = ragIndexService;
        this.ragConversationMapper = ragConversationMapper;
        this.ragMessageMapper = ragMessageMapper;
    }

    /**
     * 基于知识库回答问题。
     */
    public RagResponse chat(Long userId, RagRequest request) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        String question = request.getQuestion();

        /**
         * 1. 获取或创建会话。
         *
         * 第一次提问：conversationId 为空，创建新会话。
         * 后续追问：conversationId 不为空，校验会话归属。
         */
        RagConversation conversation = getOrCreateConversation(
                userId,
                request.getConversationId(),
                question
        );

        /**
         * 2. 查询最近几轮历史。
         *
         * 这里先取最近 6 条消息：
         * user + assistant 算 2 条，
         * 所以 6 条大约是最近 3 轮。
         */
        List<RagMessage> recentMessages = getRecentMessages(
                userId,
                conversation.getId(),
                6
        );

        /**
         * 3. 检索当前问题相关的文档来源。
         */
        List<SourceVO> sources = searchSources(userId, question, 5);

        if (sources.isEmpty()) {
            throw new BusinessException("没有检索到相关资料，请先上传相关文档");
        }

        /**
         * 4. 拼接参考资料。
         */
        String context = buildContext(sources);

        /**
         * 5. 拼接历史对话。
         */
        String historyText = buildHistoryText(recentMessages);

        /**
         * 6. 调用大模型回答（未配置真实 API Key 时走本地检索摘要降级）。
         */
        String answer = EmbeddingService.isPlaceholderKey(apiKey)
                ? buildLocalGroundedAnswer(question, sources)
                : callLargeModel(question, context, historyText);

        /**
         * 7. 保存用户问题和 AI 回答。
         */
        saveMessage(conversation.getId(), userId, "user", question);
        saveMessage(conversation.getId(), userId, "assistant", answer);

        /**
         * 8. 更新会话时间。
         */
        conversation.setUpdatedTime(LocalDateTime.now());
        ragConversationMapper.updateById(conversation);

        return new RagResponse(conversation.getId(), answer, sources);
    }

    /**
     * 检索相关 chunk。
     *
     * v0.1 先用 LIKE 检索。
     * 后面升级成向量检索。
     */
    private List<String> retrieveContents(Long userId, String question, int topK) {

        List<Double> questionVector = embeddingService.embed(question);

        List<KnowledgeChunk> chunks = chunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeChunk>()
                        .eq(KnowledgeChunk::getUserId, userId)
                        .isNotNull(KnowledgeChunk::getEmbeddingJson)
        );

        return chunks.stream()
                .map(chunk -> {
                    List<Double> chunkVector = ragIndexService.fromJson(chunk.getEmbeddingJson());
                    double score = cosineSimilarity(questionVector, chunkVector);
                    return new ChunkScore(chunk, score);
                })
                .filter(item -> item.score > 0.3)
                .sorted(Comparator.comparingDouble(ChunkScore::score).reversed())
                .limit(topK)
                .map(item -> item.chunk.getContent())
                .toList();
    }

    /**
     * 把检索到的资料 + 用户问题发给大模型。
     */
    private String callLargeModel(String question, String context, String historyText) {

        try {
            String prompt = """
                    你是一个严谨的知识库问答助手。
                    
                            请遵守以下规则：
                            1. 优先根据【参考资料】回答用户问题。
                            2. 可以参考【最近对话历史】理解用户追问中的“它、这个、上面、这些”等指代。
                            3. 如果参考资料中没有答案，请明确回答：根据已上传资料无法确定。
                            4. 不要编造参考资料中不存在的信息。
                            5. 回答时可以提到“根据来源1/来源2”。
                    
                            【最近对话历史】
                            %s
                    
                            【参考资料】
                            %s
                    
                            【当前用户问题】
                            %s
                    """.formatted(historyText, context, question) ;

            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of(
                                    "role", "system",
                                    "content", "你是一个基于知识库回答问题的助手，必须忠于参考资料。"
                            ),
                            Map.of(
                                    "role", "user",
                                    "content", prompt
                            )
                    )
            );

            String requestJson = objectMapper.writeValueAsString(body);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException("AI 服务响应异常，状态码：" + response.statusCode());
            }

            JsonNode responseJson = objectMapper.readTree(response.body());
            String answer = responseJson
                    .path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asText();

            if (answer == null || answer.isBlank()) {
                throw new BusinessException("AI 返回内容为空");
            }

            return answer;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("RAG 调用失败：" + e.getMessage());
        }
    }
    private double cosineSimilarity(List<Double> a, List<Double> b) {

        if (a == null || b == null || a.size() != b.size()) {
            return 0.0;
        }

        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < a.size(); i++) {
            double x = a.get(i);
            double y = b.get(i);

            dot += x * y;
            normA += x * x;
            normB += y * y;
        }

        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }

        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
    private record ChunkScore(KnowledgeChunk chunk, double score) {
    }
    public List<SourceVO> searchSources(Long userId, String question, int topK) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (question == null || question.isBlank()) {
            throw new BusinessException("检索问题不能为空");
        }

        /**
         * 1. 给用户问题生成 embedding。
         */
        List<Double> questionVector = embeddingService.embed(question);

        /**
         * 2. 查询当前用户所有已经生成向量的 chunk。
         */
        LambdaQueryWrapper<KnowledgeChunk> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(KnowledgeChunk::getUserId, userId)
                .isNotNull(KnowledgeChunk::getEmbeddingJson);

        List<KnowledgeChunk> chunks = chunkMapper.selectList(wrapper);

        if (chunks.isEmpty()) {
            return List.of();
        }

        List<KnowledgeDocument> docs = documentMapper.selectList(
                new LambdaQueryWrapper<KnowledgeDocument>().eq(KnowledgeDocument::getUserId, userId)
        );
        Map<Long, String> docTitleMap = new java.util.HashMap<>();
        for (KnowledgeDocument doc : docs) {
            if (doc.getId() != null && doc.getTitle() != null) {
                docTitleMap.put(doc.getId(), doc.getTitle());
            }
        }

        /**
         * 3. 计算相似度、排序、取 topK。
         */
        List<SourceVO> allScored = chunks.stream()
                .map(chunk -> {
                    List<Double> chunkVector = ragIndexService.fromJson(chunk.getEmbeddingJson());

                    double score = cosineSimilarity(questionVector, chunkVector);

                    String title = chunk.getDocumentId() == null
                            ? "未知文档"
                            : docTitleMap.getOrDefault(chunk.getDocumentId(), "未知文档");

                    return new SourceVO(
                            chunk.getDocumentId(),
                            chunk.getId(),
                            title,
                            chunk.getContent(),
                            score
                    );
                })
                .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                .toList();

        List<SourceVO> filtered = allScored.stream()
                .filter(source -> source.getScore() != null && source.getScore() >= 0.2)
                .limit(topK)
                .toList();

        if (!filtered.isEmpty()) {
            return filtered;
        }

        return allScored.stream()
                .filter(source -> source.getScore() != null && source.getScore() > 0.0)
                .limit(topK)
                .toList();
    }

    private String buildLocalGroundedAnswer(String question, List<SourceVO> sources) {
        StringBuilder sb = new StringBuilder();
        sb.append("【本地 RAG 检索模式】针对你的问题「").append(question).append("」，已从知识库命中 ")
                .append(sources.size()).append(" 条最相关片段：\n\n");
        for (int i = 0; i < sources.size(); i++) {
            SourceVO s = sources.get(i);
            String snippet = s.getContent() == null ? "" : s.getContent().trim();
            if (snippet.length() > 220) {
                snippet = snippet.substring(0, 220) + "...";
            }
            sb.append(i + 1).append(". **").append(s.getTitle()).append("**（相似度 ")
                    .append(String.format("%.2f", s.getScore() == null ? 0.0 : s.getScore()))
                    .append("）：\n").append(snippet).append("\n\n");
        }
        sb.append("> 提示：当前未配置外部 `OPENAI_API_KEY`，以上为本地 128 维向量检索结果；配置环境变量 `OPENAI_API_KEY` 后即可自动切换至云端大模型深度归纳。");
        return sb.toString();
    }
    /**
     * 把检索到的 sources 拼成 Prompt 上下文。
     */
    private String buildContext(List<SourceVO> sources) {

        StringBuilder context = new StringBuilder();

        for (int i = 0; i < sources.size(); i++) {
            SourceVO source = sources.get(i);

            context.append("【来源")
                    .append(i + 1)
                    .append("】\n");

            context.append("文档：")
                    .append(source.getTitle())
                    .append("\n");

            context.append("片段ID：")
                    .append(source.getChunkId())
                    .append("\n");

            context.append("相似度：")
                    .append(source.getScore())
                    .append("\n");

            context.append("内容：\n")
                    .append(source.getContent())
                    .append("\n\n");
        }

        return context.toString();
    }
    /**
     * 获取或创建 RAG 会话。
     */
    private RagConversation getOrCreateConversation(Long userId,
                                                    Long conversationId,
                                                    String firstQuestion) {

        /**
         * 如果 conversationId 为空，说明是第一次提问。
         * 后端自动创建新会话。
         */
        if (conversationId == null) {
            RagConversation conversation = new RagConversation();
            conversation.setUserId(userId);
            conversation.setTitle(generateTitle(firstQuestion));
            conversation.setCreatedTime(LocalDateTime.now());
            conversation.setUpdatedTime(LocalDateTime.now());

            ragConversationMapper.insert(conversation);

            return conversation;
        }

        /**
         * 如果传了 conversationId，就查询已有会话。
         */
        RagConversation conversation = ragConversationMapper.selectById(conversationId);

        if (conversation == null) {
            throw new BusinessException("会话不存在");
        }

        /**
         * 权限校验：
         * 只能访问自己的会话。
         */
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该会话");
        }

        return conversation;
    }
    /**
     * 根据首个问题生成会话标题。
     */
    private String generateTitle(String question) {

        if (question == null || question.isBlank()) {
            return "新的 RAG 对话";
        }

        String cleanQuestion = question.trim();

        if (cleanQuestion.length() <= 20) {
            return cleanQuestion;
        }

        return cleanQuestion.substring(0, 20) + "...";
    }
    /**
     * 查询最近 N 条消息。
     *
     * 注意：
     * 数据库按 createdTime 倒序查出来后，
     * 需要再反转成正序，方便 Prompt 阅读。
     */
    private List<RagMessage> getRecentMessages(Long userId,
                                               Long conversationId,
                                               int limit) {

        LambdaQueryWrapper<RagMessage> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(RagMessage::getUserId, userId)
                .eq(RagMessage::getConversationId, conversationId)
                .orderByDesc(RagMessage::getCreatedTime)
                .last("LIMIT " + limit);

        List<RagMessage> messages = ragMessageMapper.selectList(wrapper);

        /**
         * 查出来是从新到旧。
         * Prompt 里更适合从旧到新。
         */
        return messages.stream()
                .sorted((a, b) -> a.getCreatedTime().compareTo(b.getCreatedTime()))
                .toList();
    }
    /**
     * 把最近几轮对话拼成文本。
     */
    private String buildHistoryText(List<RagMessage> messages) {

        if (messages == null || messages.isEmpty()) {
            return "无历史对话。";
        }

        StringBuilder builder = new StringBuilder();

        for (RagMessage message : messages) {
            if ("user".equals(message.getRole())) {
                builder.append("用户：")
                        .append(message.getContent())
                        .append("\n");
            } else if ("assistant".equals(message.getRole())) {
                builder.append("助手：")
                        .append(message.getContent())
                        .append("\n");
            }
        }

        return builder.toString();
    }
    /**
     * 保存一条 RAG 消息。
     */
    private void saveMessage(Long conversationId,
                             Long userId,
                             String role,
                             String content) {

        RagMessage message = new RagMessage();
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        message.setCreatedTime(LocalDateTime.now());

        ragMessageMapper.insert(message);
    }
}
