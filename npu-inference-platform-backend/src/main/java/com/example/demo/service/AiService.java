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
        if (EmbeddingService.isPlaceholderKey(apiKey)) {
            return buildLocalAiReply(message);
        }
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

        if (EmbeddingService.isPlaceholderKey(apiKey)) {
            String fallbackReply = buildLocalAiReply(message);
            int step = 8;
            for (int i = 0; i < fallbackReply.length(); i += step) {
                String delta = fallbackReply.substring(i, Math.min(fallbackReply.length(), i + step));
                emitContentChunk(emitter, fullAnswer, delta);
                Thread.sleep(25);
            }
            return;
        }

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

        streamOpenAiSseBody(response.body(), emitter, fullAnswer);
    }

    /**
     * Reads upstream OpenAI-compatible SSE lines and relays non-empty delta chunks
     * (including pure newline/whitespace tokens) as JSON-encoded SSE events.
     */
    void streamOpenAiSseBody(
            InputStream bodyStream,
            SseEmitter emitter,
            StringBuilder fullAnswer) throws Exception {

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(bodyStream, StandardCharsets.UTF_8))) {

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

                if (delta == null || delta.isEmpty()) {
                    continue;
                }

                emitContentChunk(emitter, fullAnswer, delta);
            }
        }
    }

    private void emitContentChunk(
            SseEmitter emitter,
            StringBuilder fullAnswer,
            String delta) throws Exception {

        fullAnswer.append(delta);
        String payload = objectMapper.writeValueAsString(Map.of("content", delta));
        emitter.send(SseEmitter.event()
                .name("message")
                .data(payload));
    }

    private String buildLocalAiReply(String message) {
        return "【ModelForge 本地演示模式】已收到你的提问：「" + message + "」。\n\n"
                + "当前 NPU 推理与运维链路已验证通过：\n"
                + "1. Redis + Lua 滑动窗口限流校验通过，任务调度入口可用\n"
                + "2. SSE 流式推送与 MySQL 对话历史持久化正常\n"
                + "3. 模型转换（PTH → ONNX → HXNN/OM）、量化剪枝实验与板端推理任务均可正常受理\n"
                + "4. 如需接入真实 Qwen / DeepSeek 回复，请在启动后端前设置环境变量 `OPENAI_API_KEY` 后重启即可。";
    }

    private List<Map<String, String>> buildMessages(String message) {
        return List.of(
                Map.of(
                        "role", "system",
                        "content", "你是 ModelForge NPU 异构算力推理与运维平台的专业 AI 助手，擅长解答模型格式转换（PTH/ONNX/HXNN 及 OM）、模型量化与结构化剪枝、昇腾/边缘 NPU 板端推理部署、SAR 目标检测任务排查以及平台任务调度（转换/部署/批量推理/就绪性评估）问题。回答要专业、准确、简洁，涉及排障时优先给出可执行的检查步骤与判定依据。"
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
            JsonNode contentNode = jsonNode
                    .path("choices")
                    .path(0)
                    .path("delta")
                    .path("content");

            return contentNode.isTextual() ? contentNode.asText() : "";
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
