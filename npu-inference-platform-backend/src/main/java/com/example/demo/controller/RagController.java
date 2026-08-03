package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.RagRequest;
import com.example.demo.vo.RagResponse;
import com.example.demo.service.RagService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    /**
     * RAG 问答接口。
     *
     * POST /rag/chat
     *
     * Body:
     * {
     *   "question": "文档里讲了什么？"
     * }
     */
    @PostMapping("/chat")
    public Result<RagResponse> chat(@Valid @RequestBody RagRequest requestBody,
                                    HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(ragService.chat(currentUserId, requestBody));
    }
}
