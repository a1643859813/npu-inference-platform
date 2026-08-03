package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.DocumentService;
import com.example.demo.vo.DocumentDetailVO;
import com.example.demo.vo.DocumentVO;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequestMapping("/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /**
     * 上传知识库文档。
     *
     * POST /documents/upload
     *
     * form-data:
     * file: xxx.txt
     */
    @PostMapping("/upload")
    public Result<Long> upload(@RequestParam("file") MultipartFile file,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        Long documentId = documentService.upload(currentUserId, file);

        return Result.success(documentId);
    }
    @GetMapping
    public Result<List<DocumentVO>> list(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(documentService.listDocuments(currentUserId));
    }
    @GetMapping("/{id}")
    public Result<DocumentDetailVO> detail(@PathVariable("id") Long id,
                                           HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(documentService.getDocumentDetail(currentUserId, id));
    }

    /**
     * 删除文档。
     *
     * DELETE /documents/{id}
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        documentService.deleteDocument(currentUserId, id);

        return Result.success();
    }
}