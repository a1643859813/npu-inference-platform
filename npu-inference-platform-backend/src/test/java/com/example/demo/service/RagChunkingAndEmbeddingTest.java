package com.example.demo.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class RagChunkingAndEmbeddingTest {

    @Test
    void splitTextPreservesMarkdownCodeFencesAndOverlap() {
        DocumentService service = new DocumentService(null, null, null, null, null);
        StringBuilder doc = new StringBuilder();
        doc.append("# Ascend NPU 部署手册\n\n");
        doc.append("## 一、环境初始化\n");
        doc.append("A".repeat(420)).append("\n\n");
        doc.append("```bash\nset_env.sh\nnpu-smi info\n```\n\n");
        doc.append("## 二、常见故障排查\n");
        doc.append("B".repeat(450)).append("\n");

        List<String> chunks = service.splitText(doc.toString(), 600, 750, 80);

        assertTrue(chunks.size() >= 2, "Expected at least 2 chunks");
        for (String chunk : chunks) {
            assertFalse(chunk.isBlank());
            assertTrue(chunk.length() <= 750, "Chunk exceeded max size: " + chunk.length());
        }
        assertTrue(chunks.stream().anyMatch(c -> c.contains("npu-smi info")));
        assertTrue(chunks.stream().anyMatch(c -> c.contains("常见故障排查")));
    }

    @Test
    void splitTextSplitsOversizedBlockCleanly() {
        DocumentService service = new DocumentService(null, null, null, null, null);
        String line = "昇腾 NPU CANN 推理性能优化参数配置与显存分页检查说明。\n";
        String bigBlock = line.repeat(35);

        List<String> chunks = service.splitText(bigBlock, 600, 750, 80);

        assertTrue(chunks.size() >= 2);
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 750, "Oversized chunk len=" + chunk.length());
        }
    }

    @Test
    void embeddingServiceLocalBatchReturnsNormalized128DimVectors() {
        EmbeddingService service = new EmbeddingService(mock(EmbeddingModel.class));
        List<List<Double>> vectors = service.embedBatch(List.of(
                "Ascend NPU MindIE deployment SOP",
                "ONNX Runtime INT8 quantization guide"
        ));

        assertEquals(2, vectors.size());
        assertEquals(128, vectors.get(0).size());
        assertEquals(128, vectors.get(1).size());
        assertEquals("local-hash-128d", service.getActiveEmbeddingModelName());

        double norm = Math.sqrt(vectors.get(0).stream().mapToDouble(v -> v * v).sum());
        assertTrue(Math.abs(norm - 1.0) < 1e-6, "Vector should be L2 normalized, got " + norm);
    }
}
