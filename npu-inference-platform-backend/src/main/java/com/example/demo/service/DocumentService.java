package com.example.demo.service;

import com.example.demo.entity.KnowledgeChunk;
import com.example.demo.entity.KnowledgeDocument;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.KnowledgeChunkMapper;
import com.example.demo.mapper.KnowledgeDocumentMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.vo.ChunkVO;
import com.example.demo.vo.DocumentDetailVO;
import com.example.demo.vo.DocumentVO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.HashMap;
import java.util.Map;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private final KnowledgeDocumentMapper documentMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final VectorStore vectorStore;
    private final FileTextExtractor fileTextExtractor;
    private final RagIndexService ragIndexService;

    public DocumentService(KnowledgeDocumentMapper documentMapper,
                           KnowledgeChunkMapper chunkMapper,
                           VectorStore vectorStore,
                           FileTextExtractor fileTextExtractor,
                           RagIndexService ragIndexService) {
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.vectorStore = vectorStore;
        this.fileTextExtractor = fileTextExtractor;
        this.ragIndexService = ragIndexService;
    }

    /**
     * 上传文档，并切分成多个 chunk 存入 MySQL。
     */
    public Long upload(Long userId, MultipartFile file) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (file == null || file.isEmpty()) {
            throw new BusinessException("文件不能为空");
        }


        String filename = file.getOriginalFilename();

        if (filename == null || filename.isBlank()) {
            throw new BusinessException("文件名不能为空");
        }
        try {
            String text = fileTextExtractor.extractText(file);

            if (text == null || text.isBlank()) {
                throw new BusinessException("文档内容为空，可能是扫描版 PDF 或无法解析的文件");
            }

            KnowledgeDocument document = new KnowledgeDocument();
            document.setUserId(userId);
            document.setTitle(filename);
            document.setCreatedTime(LocalDateTime.now());

            documentMapper.insert(document);

            List<String> chunks = splitText(text, 500);

            for (String chunkText : chunks) {
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setDocumentId(document.getId());
                chunk.setUserId(userId);
                chunk.setContent(chunkText);
                chunk.setCreatedTime(LocalDateTime.now());

                /**
                 * 1. 先存 MySQL。
                 * insert 后，chunk.getId() 会有数据库生成的主键。
                 */
                chunkMapper.insert(chunk);

                /**
                 * 2. 再加入向量库。
                 *
                 * Document = Spring AI 的文档对象。
                 * text 是 chunk 内容。
                 * metadata 用来保存 userId、documentId、chunkId 等信息。
                 */
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("userId", userId);
                metadata.put("documentId", document.getId());
                metadata.put("chunkId", chunk.getId());
                metadata.put("title", document.getTitle());

                Document aiDocument = new Document(chunkText, metadata);

                try {
                    vectorStore.add(List.of(aiDocument));
                } catch (Exception e) {
                    log.warn("SimpleVectorStore add skipped (fallback to MySQL vector index): {}", e.getMessage());
                }
            }

            ragIndexService.reindexDocument(userId, document.getId());

            return document.getId();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文档上传失败：" + e.getMessage());
        }
    }

    /**
     * 简单文本切分。
     *
     * 学习阶段先按固定长度切。
     * 后面可以升级成按段落、标题、语义切分。
     */
    private List<String> splitText(String text, int chunkSize) {
        List<String> chunks = new ArrayList<>();

        int start = 0;

        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());
            String chunk = text.substring(start, end).trim();

            if (!chunk.isBlank()) {
                chunks.add(chunk);
            }

            start = end;
        }

        return chunks;
    }

    /**
     * 查询当前用户上传的文档列表。
     */
    public List<DocumentVO> listDocuments(Long userId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        LambdaQueryWrapper<KnowledgeDocument> documentWrapper = new LambdaQueryWrapper<>();
        documentWrapper.eq(KnowledgeDocument::getUserId, userId)
                .orderByDesc(KnowledgeDocument::getCreatedTime);

        List<KnowledgeDocument> documents = documentMapper.selectList(documentWrapper);

        return documents.stream()
                .map(document -> {

                    LambdaQueryWrapper<KnowledgeChunk> chunkWrapper = new LambdaQueryWrapper<>();
                    chunkWrapper.eq(KnowledgeChunk::getUserId, userId)
                            .eq(KnowledgeChunk::getDocumentId, document.getId());

                    Long chunkCount = chunkMapper.selectCount(chunkWrapper);

                    return new DocumentVO(
                            document.getId(),
                            document.getTitle(),
                            chunkCount,
                            document.getCreatedTime()
                    );
                })
                .collect(Collectors.toList());
    }

    /**
     * 查看某个文档详情。
     *
     * 包括文档基本信息 + 文档切片列表。
     */
    public DocumentDetailVO getDocumentDetail(Long userId, Long documentId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (documentId == null || documentId <= 0) {
            throw new BusinessException("文档 id 不合法");
        }

        KnowledgeDocument document = documentMapper.selectById(documentId);

        if (document == null) {
            throw new BusinessException("文档不存在");
        }

        /**
         * 权限校验：
         * 只能查看自己上传的文档。
         */
        if (!document.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该文档");
        }

        LambdaQueryWrapper<KnowledgeChunk> chunkWrapper = new LambdaQueryWrapper<>();
        chunkWrapper.eq(KnowledgeChunk::getUserId, userId)
                .eq(KnowledgeChunk::getDocumentId, documentId)
                .orderByAsc(KnowledgeChunk::getId);

        List<KnowledgeChunk> chunks = chunkMapper.selectList(chunkWrapper);

        List<ChunkVO> chunkVOList = chunks.stream()
                .map(chunk -> new ChunkVO(
                        chunk.getId(),
                        chunk.getContent(),
                        chunk.getEmbeddingModel(),
                        chunk.getCreatedTime(),
                        chunk.getEmbeddingUpdatedTime()
                ))
                .collect(Collectors.toList());

        return new DocumentDetailVO(
                document.getId(),
                document.getTitle(),
                document.getCreatedTime(),
                chunkVOList
        );
    }
    /**
     * 删除文档。
     *
     * 删除时要同时删除：
     * 1. knowledge_document 文档记录
     * 2. knowledge_chunk 文档切片记录
     *
     * 因为 embedding_json 存在 chunk 表里，
     * 所以删除 chunk 就等于删除对应向量。
     */
    public void deleteDocument(Long userId, Long documentId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (documentId == null || documentId <= 0) {
            throw new BusinessException("文档 id 不合法");
        }

        KnowledgeDocument document = documentMapper.selectById(documentId);

        if (document == null) {
            throw new BusinessException("文档不存在");
        }

        if (!document.getUserId().equals(userId)) {
            throw new BusinessException("无权删除该文档");
        }

        /**
         * 1. 先删除 chunk。
         */
        LambdaQueryWrapper<KnowledgeChunk> chunkWrapper = new LambdaQueryWrapper<>();
        chunkWrapper.eq(KnowledgeChunk::getUserId, userId)
                .eq(KnowledgeChunk::getDocumentId, documentId);

        chunkMapper.delete(chunkWrapper);

        /**
         * 2. 再删除 document。
         */
        documentMapper.deleteById(documentId);
    }


}