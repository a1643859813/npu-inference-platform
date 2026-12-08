package com.example.demo.runtime;

import com.example.demo.dto.BatchInferJsonItem;
import com.example.demo.dto.BatchInferJsonResult;
import com.example.demo.exception.BusinessException;
import com.example.demo.vo.SarInferResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Zero-hardware simulated compute cluster runtime supporting multi-node round-robin scheduling,
 * deterministic inference scoring, and configurable fault injection.
 */
@Component
public class SimulatedClusterRuntimeExecutor implements InferenceRuntimeExecutor {

    private static final List<String> TARGET_LABELS = List.of("ship", "cargo", "tanker", "fishing", "none");

    private final ComputeRuntimeProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger nodeCounter = new AtomicInteger(0);

    public SimulatedClusterRuntimeExecutor(ComputeRuntimeProperties properties) {
        this.properties = properties;
    }

    @Override
    public RuntimeType getType() {
        return RuntimeType.SIMULATED_CLUSTER;
    }

    @Override
    public String getDisplayName() {
        return "Simulated Compute Cluster";
    }

    @Override
    public String getDescription() {
        return "无硬件多节点模拟算力集群（支持轮询调度、确定性推理输出与故障率注入压测）";
    }

    @Override
    public List<String> getNodes() {
        List<String> nodes = properties.getSimNodes();
        if (nodes == null || nodes.isEmpty()) {
            return List.of("npu-sim-node-01");
        }
        return List.copyOf(nodes);
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public RuntimeHealthVO healthCheck() {
        long start = System.currentTimeMillis();
        String node = nextNode();
        long elapsed = Math.max(1L, System.currentTimeMillis() - start);
        return new RuntimeHealthVO(
                getType().name(),
                getDisplayName(),
                true,
                "UP",
                elapsed,
                node,
                "Simulated cluster ready with " + getNodes().size() + " worker nodes"
        );
    }

    @Override
    public SingleInferenceExecutionResult inferSingle(Path modelFile,
                                                    String modelFilename,
                                                    String imageFilename,
                                                    byte[] imageBytes) {
        String safeModelName = safeName(modelFilename, "default-model.hxnn");
        String safeImageName = safeName(imageFilename, "unknown.jpg");
        byte[] safeBytes = imageBytes == null ? new byte[0] : imageBytes;
        String node = nextNode();

        if (shouldInjectFailure(safeImageName, safeBytes)) {
            throw new BusinessException("模拟算力节点 [" + node + "] 执行推理超时/OOM（注入故障）");
        }

        Prediction prediction = computePrediction(safeModelName, safeImageName, safeBytes);
        simulateComputeDelay(prediction.latencyMs);

        SarInferResponse response = new SarInferResponse(
                safeImageName,
                prediction.target,
                prediction.confidence,
                prediction.latencyMs,
                safeModelName,
                true
        );

        String resultJson = toJson(response);
        String command = String.format(
                "sim-runner --node %s --model %s --input %s",
                node,
                safeModelName,
                safeImageName
        );
        String stdout = String.format(
                "[%s] assigned node=%s, model=%s, image=%s, target=%s, confidence=%.2f, latencyMs=%.2f",
                Instant.now(),
                node,
                safeModelName,
                safeImageName,
                prediction.target,
                prediction.confidence,
                prediction.latencyMs
        );

        return new SingleInferenceExecutionResult(
                response,
                getType().name(),
                node,
                command,
                stdout,
                "",
                resultJson
        );
    }

    @Override
    public BatchInferenceExecutionResult inferBatch(Path modelFile,
                                                  String modelFilename,
                                                  List<BatchInputImage> images) {
        if (images == null || images.isEmpty()) {
            throw new BusinessException("批量推理输入图片不能为空");
        }

        String safeModelName = safeName(modelFilename, "default-model.hxnn");
        String node = nextNode();

        List<BatchInferJsonItem> items = new ArrayList<>(images.size());
        int successCount = 0;
        int failedCount = 0;
        double totalLatency = 0.0;

        for (BatchInputImage image : images) {
            String imageName = safeName(image.originalFilename(), "unknown.jpg");
            byte[] content = image.content() == null ? new byte[0] : image.content();
            Prediction prediction = computePrediction(safeModelName, imageName, content);
            simulateComputeDelay(prediction.latencyMs);

            BatchInferJsonItem item = new BatchInferJsonItem();
            item.setImageName(imageName);
            if (shouldInjectFailure(imageName, content)) {
                item.setTarget(null);
                item.setConfidence(null);
                item.setLatencyMs(prediction.latencyMs);
                item.setSuccess(false);
                item.setErrorMessage("模拟算力节点 [" + node + "] 推理失败（注入故障）");
                failedCount++;
            } else {
                item.setTarget(prediction.target);
                item.setConfidence(prediction.confidence);
                item.setLatencyMs(prediction.latencyMs);
                item.setSuccess(true);
                item.setErrorMessage(null);
                successCount++;
            }
            totalLatency += prediction.latencyMs;
            items.add(item);
        }

        double avgLatency = round2(totalLatency / images.size());

        BatchInferJsonResult batchResult = new BatchInferJsonResult();
        batchResult.setModelVersion(safeModelName);
        batchResult.setTotal(images.size());
        batchResult.setSuccess(successCount);
        batchResult.setFailed(failedCount);
        batchResult.setAvgLatencyMs(avgLatency);
        batchResult.setItems(items);

        String resultJson = toJson(batchResult);
        String command = String.format(
                "sim-batch-runner --node %s --model %s --count %d",
                node,
                safeModelName,
                images.size()
        );
        String stdout = String.format(
                "[%s] batch completed on node=%s, model=%s, total=%d, success=%d, failed=%d, avgLatencyMs=%.2f",
                Instant.now(),
                node,
                safeModelName,
                images.size(),
                successCount,
                failedCount,
                avgLatency
        );

        return new BatchInferenceExecutionResult(
                batchResult,
                getType().name(),
                node,
                command,
                stdout,
                "",
                resultJson
        );
    }

    @Override
    public ConversionExecutionResult convertModel(Path sourceFile,
                                                  Path outputFile,
                                                  String conversionType,
                                                  String targetFormat) {
        if (sourceFile == null || !Files.exists(sourceFile)) {
            throw new BusinessException("源模型文件不存在：" + sourceFile);
        }
        if (outputFile == null) {
            throw new BusinessException("输出模型路径不能为空");
        }

        String node = nextNode();
        String command = String.format(
                "sim-converter --node %s --type %s --input %s --output %s",
                node,
                conversionType,
                sourceFile.getFileName(),
                outputFile.getFileName()
        );

        try {
            Path parent = outputFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            long sourceSize = Files.size(sourceFile);
            String header = "MODELFORGE_SIM_ARTIFACT\n"
                    + "conversionType=" + conversionType + "\n"
                    + "targetFormat=" + targetFormat + "\n"
                    + "sourceFile=" + sourceFile.getFileName() + "\n"
                    + "sourceBytes=" + sourceSize + "\n"
                    + "workerNode=" + node + "\n"
                    + "generatedAt=" + Instant.now() + "\n"
                    + "---PAYLOAD---\n";

            byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);
            byte[] sourceBytes = Files.readAllBytes(sourceFile);
            int sampleLen = Math.min(sourceBytes.length, 4096);
            byte[] artifact = new byte[headerBytes.length + sampleLen];
            System.arraycopy(headerBytes, 0, artifact, 0, headerBytes.length);
            if (sampleLen > 0) {
                System.arraycopy(sourceBytes, 0, artifact, headerBytes.length, sampleLen);
            }
            Files.write(outputFile, artifact);

            String stdout = String.format(
                    "[%s] simulated conversion succeeded on node=%s, type=%s, output=%s (%d bytes)",
                    Instant.now(),
                    node,
                    conversionType,
                    outputFile.getFileName(),
                    artifact.length
            );

            return new ConversionExecutionResult(
                    true,
                    false,
                    0,
                    getType().name(),
                    node,
                    command,
                    stdout,
                    ""
            );
        } catch (Exception e) {
            return new ConversionExecutionResult(
                    false,
                    false,
                    1,
                    getType().name(),
                    node,
                    command,
                    "",
                    "Simulated conversion failed: " + e.getMessage()
            );
        }
    }

    private String nextNode() {
        List<String> nodes = getNodes();
        int idx = Math.floorMod(nodeCounter.getAndIncrement(), nodes.size());
        return nodes.get(idx);
    }

    private boolean shouldInjectFailure(String imageName, byte[] content) {
        double rate = properties.getSimFailureRate();
        if (rate <= 0.0) {
            return false;
        }
        if (rate >= 1.0) {
            return true;
        }
        return ThreadLocalRandom.current().nextDouble() < rate;
    }

    private Prediction computePrediction(String modelName, String imageName, byte[] imageBytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(modelName.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) ':');
            digest.update(imageName.getBytes(StandardCharsets.UTF_8));
            digest.update(ByteBuffer.allocate(4).putInt(imageBytes.length).array());
            if (imageBytes.length > 0) {
                digest.update(imageBytes, 0, Math.min(imageBytes.length, 64));
            }
            byte[] hash = digest.digest();

            int labelIdx = Math.floorMod(hash[0], TARGET_LABELS.size());
            String target = TARGET_LABELS.get(labelIdx);

            int confRaw = Byte.toUnsignedInt(hash[1]);
            double confidence = "none".equals(target)
                    ? 0.12 + (confRaw % 17) * 0.01
                    : 0.82 + (confRaw % 17) * 0.01;

            long minLatency = Math.max(1L, properties.getSimMinLatencyMs());
            long maxLatency = Math.max(minLatency, properties.getSimMaxLatencyMs());
            long span = (maxLatency - minLatency) + 1L;
            int latRaw = Byte.toUnsignedInt(hash[2]);
            double latencyMs = minLatency + (latRaw % span) + (Byte.toUnsignedInt(hash[3]) % 10) * 0.1;

            return new Prediction(target, round2(confidence), round2(latencyMs));
        } catch (Exception e) {
            return new Prediction("ship", 0.90, 12.5);
        }
    }

    private void simulateComputeDelay(double latencyMs) {
        long sleepMs = Math.min(50L, Math.max(0L, Math.round(latencyMs / 2.0)));
        if (sleepMs > 0) {
            try {
                Thread.sleep(sleepMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private String safeName(String name, String fallback) {
        return (name == null || name.isBlank()) ? fallback : name.trim();
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BusinessException("序列化推理结果失败：" + e.getMessage());
        }
    }

    private record Prediction(String target, double confidence, double latencyMs) {
    }
}
