package com.example.demo.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.demo.common.Result;
import com.example.demo.dto.ChatRequest;
import com.example.demo.entity.ChatMessage;
import com.example.demo.service.AiService;
import com.example.demo.vo.ChatResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }
    @PostMapping("/chat")
    public Result<ChatResponse> chat(
            @Valid @RequestBody ChatRequest chatRequest,
            HttpServletRequest request) {
        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(aiService.chat(currentUserId, chatRequest));
}
    @GetMapping("/history")
    public Result<Page<ChatMessage>> history(
            @RequestParam(value = "pageNum", defaultValue = "1") Long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Long pageSize,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(aiService.getHistory(currentUserId, pageNum, pageSize));
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(
            @Valid @RequestBody ChatRequest requestBody,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return aiService.chatStream(currentUserId, requestBody);


}}
