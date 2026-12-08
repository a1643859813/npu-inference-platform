package com.example.demo.service;

import com.example.demo.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * 大模型调用服务。
 *
 * 作用：
 * 统一封装 DeepSeek / OpenAI-compatible Chat API 调用。
 */
@Service
public class LlmService {

    private final RestClient restClient;

    @Value("${ai.deepseek.base-url}")
    private String baseUrl;

    @Value("${ai.deepseek.api-key}")
    private String apiKey;

    @Value("${ai.deepseek.model}")
    private String model;

    public LlmService(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    /**
     * 调用聊天模型。
     *
     * @param systemPrompt 系统提示词，用来规定模型行为
     * @param userPrompt 用户提示词，包含具体任务
     * @return 模型回答文本
     */
    public String chat(String systemPrompt, String userPrompt) {
        if (EmbeddingService.isPlaceholderKey(apiKey)) {
            return "【本地降级回复】当前未配置 DEEPSEEK_API_KEY，已跳过远程调用。收到提示词摘要："
                    + (userPrompt == null ? "" : userPrompt.substring(0, Math.min(userPrompt.length(), 120)));
        }

        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of(
                                    "role", "system",
                                    "content", systemPrompt
                            ),
                            Map.of(
                                    "role", "user",
                                    "content", userPrompt
                            )
                    )
            );

            JsonNode response = restClient.post()
                    .uri(baseUrl + "/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null) {
                throw new BusinessException("大模型服务无响应");
            }

            String answer = response
                    .path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asText();

            if (answer == null || answer.isBlank()) {
                throw new BusinessException("大模型返回内容为空");
            }

            return answer;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("大模型调用失败：" + e.getMessage());
        }
    }
}