package com.example.demo.service;

import com.example.demo.mapper.ChatMessageMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AiServiceStreamTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void streamOpenAiSseBodyPreservesNewlinesSpacesAndEncodesJsonPayloads() throws Exception {
        ChatMessageMapper chatMessageMapper = mock(ChatMessageMapper.class);
        RateLimitService rateLimitService = mock(RateLimitService.class);
        AiService aiService = new AiService(chatMessageMapper, rateLimitService);

        String upstreamSse = String.join("\n",
                "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\",\"content\":null}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"### \"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"检查步骤\"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"\\n\\n\"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"  \"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"- **核心状态**：\"}}]}",
                "data: {\"choices\":[{\"delta\":{\"content\":\"UP\"}}]}",
                "data: [DONE]",
                ""
        );

        List<String> sentJsonPayloads = new ArrayList<>();
        SseEmitter capturingEmitter = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) {
                Set<ResponseBodyEmitter.DataWithMediaType> parts = builder.build();
                for (ResponseBodyEmitter.DataWithMediaType part : parts) {
                    if (part.getData() instanceof String text) {
                        String trimmed = text.trim();
                        if (trimmed.startsWith("{")) {
                            sentJsonPayloads.add(trimmed);
                        }
                    }
                }
            }
        };

        StringBuilder fullAnswer = new StringBuilder();
        aiService.streamOpenAiSseBody(
                new ByteArrayInputStream(upstreamSse.getBytes(StandardCharsets.UTF_8)),
                capturingEmitter,
                fullAnswer
        );

        assertEquals("### 检查步骤\n\n  - **核心状态**：UP", fullAnswer.toString());
        assertEquals(6, sentJsonPayloads.size());

        StringBuilder reconstructed = new StringBuilder();
        for (String json : sentJsonPayloads) {
            JsonNode node = objectMapper.readTree(json);
            assertTrue(node.has("content"));
            reconstructed.append(node.get("content").asText());
        }
        assertEquals(fullAnswer.toString(), reconstructed.toString());
    }
}
