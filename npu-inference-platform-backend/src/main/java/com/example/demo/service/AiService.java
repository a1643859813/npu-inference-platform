package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.demo.dto.ChatRequest;
import com.example.demo.entity.ChatMessage;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.ChatMessageMapper;
import com.example.demo.vo.ChatResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class AiService {

    private final ChatMessageMapper chatMessageMapper;

    private final RateLimitService rateLimitService;

    private final ExecutorService aiStreamExecutor = Executors.newCachedThreadPool();

    //private final ObjectMapper obj4ectMapper = new ObjectMapper();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${spring.ai.openai.base-url}")
    private String baseUrl;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    @Value("${spring.ai.openai.chat.options.model}")
    private String model;

    public AiService(ChatMessageMapper chatMessageMapper, RateLimitService rateLimitService) {
        this.chatMessageMapper = chatMessageMapper;
        this.rateLimitService = rateLimitService;
    }

    public ChatResponse chat(Long userId, ChatRequest request) {
        checkUserId(userId);

        String question = getMessage(request);
        String rateLimitKey = "rate:ai:chat:user:" + userId;
        rateLimitService.checkRateLimit(rateLimitKey, 5, 60);

        String answer = callLargeModel(question);
        saveChatMessage(userId, question, answer);

        return new ChatResponse(answer);
    }

    public Page<ChatMessage> getHistory(Long userId, Long pageNum, Long pageSize) {
        checkUserId(userId);

        if (pageNum == null || pageNum <= 0) {
            pageNum = 1L;
        }

        if (pageSize == null || pageSize <= 0) {
            pageSize = 10L;
        }

        Page<ChatMessage> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ChatMessage> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(ChatMessage::getUserId, userId)
                .orderByDesc(ChatMessage::getCreatedTime);

        return chatMessageMapper.selectPage(page, wrapper);
    }

    public SseEmitter chatStream(Long userId, ChatRequest request) {
        checkUserId(userId);

        String message = getMessage(request);
        String rateLimitKey = "rate:ai:chat:user:" + userId;
        rateLimitService.checkRateLimit(rateLimitKey, 5, 60);

        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);

        aiStreamExecutor.submit(() -> {
            StringBuilder fullAnswer = new StringBuilder();

            try {
                streamLargeModel(message, emitter, fullAnswer);
                saveChatMessage(userId, message, fullAnswer.toString());

                emitter.send(SseEmitter.event()
                        .name("done")
                        .data("[DONE]"));

                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("error")
                            .data("AI 流式调用失败：" + e.getMessage()));
                } catch (Exception ignored) {
                }

                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    private String callLargeModel(String message) {
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", buildMessages(message)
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

            JsonNode jsonNode = objectMapper.readTree(response.body());
            String answer = jsonNode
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
            throw new BusinessException("AI 服务调用失败：" + e.getMessage());
        }
    }

    private void streamLargeModel(
            String message,
            SseEmitter emitter,
            StringBuilder fullAnswer) throws Exception {

        Map<String, Object> body = Map.of(
                "model", model,
                "stream", true,
                "messages", buildMessages(message)
        );

        String requestJson = objectMapper.writeValueAsString(body);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/chat/completions"))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        HttpResponse<InputStream> response = httpClient.send(
                httpRequest,
                HttpResponse.BodyHandlers.ofInputStream()
        );

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new BusinessException("AI 服务响应异常，状态码：" + response.statusCode());
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || !line.startsWith("data:")) {
                    continue;
                }

                String data = line.substring(5).trim();

                if ("[DONE]".equals(data)) {
                    break;
                }

                String delta = parseDeltaContent(data);

                if (delta == null || delta.isBlank()) {
                    continue;
                }

                fullAnswer.append(delta);

                emitter.send(SseEmitter.event()
                        .name("message")
                        .data(delta));
            }
        }
    }

    private List<Map<String, String>> buildMessages(String message) {
        return List.of(
                Map.of(
                        "role", "system",
                        "content", "你是一个耐心的 Java 后端学习助手，回答要通俗、准确、简洁。"
                ),
                Map.of(
                        "role", "user",
                        "content", message
                )
        );
    }

    private String parseDeltaContent(String data) {
        try {
            JsonNode jsonNode = objectMapper.readTree(data);

            return jsonNode
                    .path("choices")
                    .path(0)
                    .path("delta")
                    .path("content")
                    .asText();
        } catch (Exception e) {
            return "";
        }
    }

    private void saveChatMessage(Long userId, String question, String answer) {
        ChatMessage chatMessage = new ChatMessage();
        chatMessage.setUserId(userId);
        chatMessage.setQuestion(question);
        chatMessage.setAnswer(answer);
        chatMessage.setCreatedTime(LocalDateTime.now());

        chatMessageMapper.insert(chatMessage);
    }

    private String getMessage(ChatRequest request) {
        if (request == null || request.getMessage() == null || request.getMessage().isBlank()) {
            throw new BusinessException("消息内容不能为空");
        }

        return request.getMessage();
    }

    private void checkUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
    }
}
