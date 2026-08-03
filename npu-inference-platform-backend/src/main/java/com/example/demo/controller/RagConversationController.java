package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.RagConversationService;
import com.example.demo.vo.RagConversationVO;
import com.example.demo.vo.RagMessageVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * RAG 会话管理接口。
 */
@RestController
@RequestMapping("/rag/conversations")
public class RagConversationController {

    private final RagConversationService ragConversationService;

    public RagConversationController(RagConversationService ragConversationService) {
        this.ragConversationService = ragConversationService;
    }

    /**
     * 查询当前用户的 RAG 会话列表。
     *
     * GET /rag/conversations
     */
    @GetMapping
    public Result<List<RagConversationVO>> list(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(ragConversationService.listConversations(currentUserId));
    }

    /**
     * 查询某个会话的消息列表。
     *
     * GET /rag/conversations/{id}/messages
     */
    @GetMapping("/{id}/messages")
    public Result<List<RagMessageVO>> messages(@PathVariable("id") Long id,
                                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(ragConversationService.listMessages(currentUserId, id));
    }

    /**
     * 删除某个 RAG 会话。
     *
     * DELETE /rag/conversations/{id}
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        ragConversationService.deleteConversation(currentUserId, id);

        return Result.success();
    }
}