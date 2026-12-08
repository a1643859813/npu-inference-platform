package com.example.demo.runtime;

import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.dto.BatchInferJsonResult;
import com.example.demo.exception.BusinessException;
import com.example.demo.remote.RemoteBoardClient;
import com.example.demo.remote.RemoteCommandResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuntimeExecutorRegistryTest {

    @Test
    void simulatedSingleInferenceIsDeterministicAndRoundRobin() {
        ComputeRuntimeProperties props = new ComputeRuntimeProperties();
        props.setSimMinLatencyMs(10L);
        props.setSimMaxLatencyMs(20L);
        props.setSimNodes(List.of("node-a", "node-b"));

        SimulatedClusterRuntimeExecutor executor = new SimulatedClusterRuntimeExecutor(props);
        byte[] sampleBytes = "sar-image-payload".getBytes(StandardCharsets.UTF_8);

        SingleInferenceExecutionResult r1 = executor.inferSingle(null, "sar_v1.hxnn", "ship_01.jpg", sampleBytes);
        SingleInferenceExecutionResult r2 = executor.inferSingle(null, "sar_v1.hxnn", "ship_01.jpg", sampleBytes);

        assertEquals("node-a", r1.nodeName());
        assertEquals("node-b", r2.nodeName());
        assertEquals(r1.response().getTarget(), r2.response().getTarget());
        assertEquals(r1.response().getConfidence(), r2.response().getConfidence());
        assertTrue(r1.response().getLatencyMs() >= 10.0 && r1.response().getLatencyMs() <= 21.0);
        assertTrue(r1.resultJson().contains("\"target\""));
    }

    @Test
    void simulatedBatchInferenceAggregatesCountsAndLatency() {
        ComputeRuntimeProperties props = new ComputeRuntimeProperties();
        props.setSimMinLatencyMs(5L);
        props.setSimMaxLatencyMs(15L);

        SimulatedClusterRuntimeExecutor executor = new SimulatedClusterRuntimeExecutor(props);
        List<BatchInputImage> images = List.of(
                new BatchInputImage("img1.jpg", "img-1".getBytes(StandardCharsets.UTF_8)),
                new BatchInputImage("img2.jpg", "img-2".getBytes(StandardCharsets.UTF_8)),
                new BatchInputImage("img3.jpg", "img-3".getBytes(StandardCharsets.UTF_8))
        );

        BatchInferenceExecutionResult batchResult = executor.inferBatch(null, "sar_v1.hxnn", images);
        BatchInferJsonResult summary = batchResult.result();

        assertEquals(3, summary.getTotal());
        assertEquals(3, summary.getSuccess());
        assertEquals(0, summary.getFailed());
        assertNotNull(summary.getAvgLatencyMs());
        assertEquals(3, summary.getItems().size());
    }

    @Test
    void simulatedModelConversionCreatesNonEmptyOutputArtifact(@TempDir Path tempDir) throws Exception {
        ComputeRuntimeProperties props = new ComputeRuntimeProperties();
        SimulatedClusterRuntimeExecutor executor = new SimulatedClusterRuntimeExecutor(props);

        Path source = tempDir.resolve("custom_resnet.pth");
        Path output = tempDir.resolve("out").resolve("custom_resnet.onnx");
        Files.writeString(source, "dummy-pth-weights");

        ConversionExecutionResult result = executor.convertModel(source, output, "PTH_TO_ONNX", "ONNX");

        assertTrue(result.success());
        assertFalse(result.timeout());
        assertEquals(0, result.exitCode());
        assertTrue(Files.exists(output));
        assertTrue(Files.size(output) > 0);
    }

    @Test
    void registryResolvesDefaultAndHandlesFallbackPolicy() {
        ComputeRuntimeProperties props = new ComputeRuntimeProperties();
        props.setDefaultMode("SIMULATED_CLUSTER");
        props.setAllowFallbackToSimulated(true);

        NpuRemoteProperties npuProps = new NpuRemoteProperties();
        npuProps.setHost("your-board-ip");
        npuProps.setUsername("root");

        RemoteBoardClient unusedClient = new RemoteBoardClient() {
            @Override
            public void upload(Path localPath, String remotePath) {
            }

            @Override
            public RemoteCommandResult execute(String command, int timeoutSeconds) {
                return new RemoteCommandResult(0, "", "", 0L, false);
            }

            @Override
            public String readText(String remotePath) {
                return "";
            }
        };

        SimulatedClusterRuntimeExecutor simExecutor = new SimulatedClusterRuntimeExecutor(props);
        SshEdgeNpuRuntimeExecutor sshExecutor = new SshEdgeNpuRuntimeExecutor(unusedClient, npuProps);
        RuntimeExecutorRegistry registry = new RuntimeExecutorRegistry(List.of(simExecutor, sshExecutor), props);

        assertEquals(RuntimeType.SIMULATED_CLUSTER, registry.resolve(null).getType());
        assertEquals(RuntimeType.SIMULATED_CLUSTER, registry.resolve("SSH_EDGE_NPU").getType());
        assertEquals(2, registry.listRuntimes().size());

        props.setAllowFallbackToSimulated(false);
        assertThrows(BusinessException.class, () -> registry.resolve("SSH_EDGE_NPU"));
    }
}
