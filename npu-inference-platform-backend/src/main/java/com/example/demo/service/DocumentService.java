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

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.ai.vectorstore.VectorStore;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class DocumentService {

    private static final Pattern MARKDOWN_HEADING_PATTERN = Pattern.compile("^#{1,4}\\s+.+$");
    private static final int DEFAULT_TARGET_CHUNK_SIZE = 600;
    private static final int DEFAULT_MAX_CHUNK_SIZE = 750;
    private static final int DEFAULT_CHUNK_OVERLAP = 80;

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

            List<String> chunks = splitText(
                    text,
                    DEFAULT_TARGET_CHUNK_SIZE,
                    DEFAULT_MAX_CHUNK_SIZE,
                    DEFAULT_CHUNK_OVERLAP
            );

            LocalDateTime now = LocalDateTime.now();
            for (String chunkText : chunks) {
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setDocumentId(document.getId());
                chunk.setUserId(userId);
                chunk.setContent(chunkText);
                chunk.setCreatedTime(now);
                chunkMapper.insert(chunk);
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
     * Markdown 结构感知 + 滑窗重叠切分。
     */
    List<String> splitText(String text, int targetSize, int maxSize, int overlap) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        int safeTarget = Math.max(100, targetSize);
        int safeMax = Math.max(safeTarget, maxSize);
        int safeOverlap = Math.max(0, Math.min(overlap, safeTarget / 2));

        String normalized = text.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        List<String> semanticBlocks = new ArrayList<>();
        StringBuilder currentBlock = new StringBuilder();
        boolean inCodeFence = false;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence;
                appendLine(currentBlock, line);
                continue;
            }
            if (!inCodeFence && MARKDOWN_HEADING_PATTERN.matcher(trimmed).matches()) {
                flushBlock(semanticBlocks, currentBlock);
                appendLine(currentBlock, line);
                continue;
            }
            if (!inCodeFence && trimmed.isEmpty()) {
                flushBlock(semanticBlocks, currentBlock);
                continue;
            }
            appendLine(currentBlock, line);
        }
        flushBlock(semanticBlocks, currentBlock);

        List<String> atomicBlocks = new ArrayList<>();
        for (String block : semanticBlocks) {
            if (block.length() <= safeMax) {
                atomicBlocks.add(block);
            } else {
                splitOversizedBlock(block, safeTarget, safeMax, safeOverlap, atomicBlocks);
            }
        }

        List<String> chunks = new ArrayList<>();
        String buffer = "";
        for (String block : atomicBlocks) {
            String candidate = buffer.isEmpty() ? block : buffer + "\n\n" + block;
            if (candidate.length() <= safeTarget || (buffer.isEmpty() && candidate.length() <= safeMax)) {
                buffer = candidate;
                continue;
            }
            if (!buffer.isBlank()) {
                chunks.add(buffer.trim());
            }
            String tail = (safeOverlap > 0 && buffer.length() > safeOverlap)
                    ? buffer.substring(buffer.length() - safeOverlap).trim()
                    : "";
            if (!tail.isEmpty() && tail.length() + 2 + block.length() <= safeMax) {
                buffer = tail + "\n\n" + block;
            } else {
                buffer = block;
            }
        }
        if (!buffer.isBlank()) {
            chunks.add(buffer.trim());
        }
        return chunks;
    }

    private static void appendLine(StringBuilder block, String line) {
        if (block.length() > 0) {
            block.append('\n');
        }
        block.append(line);
    }

    private static void flushBlock(List<String> blocks, StringBuilder currentBlock) {
        if (currentBlock.length() == 0) {
            return;
        }
        String joined = currentBlock.toString().trim();
        if (!joined.isEmpty()) {
            blocks.add(joined);
        }
        currentBlock.setLength(0);
    }

    private static void splitOversizedBlock(String block,
                                            int targetSize,
                                            int maxSize,
                                            int overlap,
                                            List<String> output) {
        int start = 0;
        int len = block.length();
        int minSearchOffset = Math.max(120, targetSize / 2);
        while (start < len) {
            int end = Math.min(start + maxSize, len);
            if (end < len) {
                int searchFrom = Math.min(len - 1, start + minSearchOffset);
                int nl = block.lastIndexOf('\n', end);
                if (nl > searchFrom) {
                    end = nl;
                }
            }
            String piece = block.substring(start, end).trim();
            if (!piece.isEmpty()) {
                output.add(piece);
            }
            if (end >= len) {
                break;
            }
            start = Math.max(end - overlap, start + 1);
        }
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