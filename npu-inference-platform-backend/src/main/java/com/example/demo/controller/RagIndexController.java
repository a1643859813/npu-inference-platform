package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.RagIndexService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

/**
 * RAG 索引管理接口。
 */
@RestController
@RequestMapping("/rag")
public class RagIndexController {

    private final RagIndexService ragIndexService;

    public RagIndexController(RagIndexService ragIndexService) {
        this.ragIndexService = ragIndexService;
    }

    /**
     * 重建当前用户全部文档 chunk 的向量索引。
     *
     * POST /rag/reindex
     */
    @PostMapping("/reindex")
    public Result<Integer> reindex(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        Integer count = ragIndexService.reindexCurrentUser(currentUserId);

        return Result.success(count);
    }

    /**
     * 重建当前用户某个文档的向量索引。
     *
     * POST /rag/reindex/{documentId}
     */
    @PostMapping("/reindex/{documentId}")
    public Result<Integer> reindexDocument(@PathVariable("documentId") Long documentId,
                                           HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        Integer count = ragIndexService.reindexDocument(currentUserId, documentId);

        return Result.success(count);
    }
}