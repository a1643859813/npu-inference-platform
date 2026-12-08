package com.example.demo.runtime;

import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.exception.BusinessException;
import com.example.demo.remote.RemoteBoardClient;
import com.example.demo.remote.RemoteCommandResult;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

/**
 * Edge NPU runtime backed by SSH/SFTP board connection.
 */
@Component
public class SshEdgeNpuRuntimeExecutor implements InferenceRuntimeExecutor {

    private final RemoteBoardClient remoteBoardClient;
    private final NpuRemoteProperties npuRemoteProperties;

    public SshEdgeNpuRuntimeExecutor(RemoteBoardClient remoteBoardClient,
                                     NpuRemoteProperties npuRemoteProperties) {
        this.remoteBoardClient = remoteBoardClient;
        this.npuRemoteProperties = npuRemoteProperties;
    }

    @Override
    public RuntimeType getType() {
        return RuntimeType.SSH_EDGE_NPU;
    }

    @Override
    public String getDisplayName() {
        return "SSH Edge NPU Board";
    }

    @Override
    public String getDescription() {
        return "远程 SSH/SFTP 边缘 NPU 开发板执行引擎（需要配置真实目标板连接信息）";
    }

    @Override
    public List<String> getNodes() {
        String host = npuRemoteProperties.getHost();
        if (host == null || host.isBlank() || "your-board-ip".equalsIgnoreCase(host.trim())) {
            return List.of("unconfigured-board");
        }
        return List.of(host.trim());
    }

    @Override
    public boolean isAvailable() {
        String host = npuRemoteProperties.getHost();
        String username = npuRemoteProperties.getUsername();
        return host != null
                && !host.isBlank()
                && !"your-board-ip".equalsIgnoreCase(host.trim())
                && username != null
                && !username.isBlank();
    }

    @Override
    public RuntimeHealthVO healthCheck() {
        String activeNode = getNodes().get(0);
        if (!isAvailable()) {
            return new RuntimeHealthVO(
                    getType().name(),
                    getDisplayName(),
                    false,
                    "DOWN",
                    0L,
                    activeNode,
                    "未配置真实 NPU 板端 IP 或 SSH 凭据"
            );
        }

        long start = System.currentTimeMillis();
        try {
            RemoteCommandResult result = remoteBoardClient.execute("pwd && uname -a", 5);
            long latency = System.currentTimeMillis() - start;
            boolean ok = result != null && result.isSuccess();
            return new RuntimeHealthVO(
                    getType().name(),
                    getDisplayName(),
                    ok,
                    ok ? "UP" : "DOWN",
                    latency,
                    activeNode,
                    ok ? result.getStdout() : "SSH 执行失败: " + (result == null ? "null" : result.getStderr())
            );
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            return new RuntimeHealthVO(
                    getType().name(),
                    getDisplayName(),
                    false,
                    "DOWN",
                    latency,
                    activeNode,
                    "SSH 连通性检查失败：" + e.getMessage()
            );
        }
    }

    @Override
    public SingleInferenceExecutionResult inferSingle(Path modelFile,
                                                    String modelFilename,
                                                    String imageFilename,
                                                    byte[] imageBytes) {
        throw new BusinessException("SSH_EDGE_NPU 模式需通过原板端直连链路执行");
    }

    @Override
    public BatchInferenceExecutionResult inferBatch(Path modelFile,
                                                  String modelFilename,
                                                  List<BatchInputImage> images) {
        throw new BusinessException("SSH_EDGE_NPU 模式需通过原板端直连链路执行");
    }

    @Override
    public ConversionExecutionResult convertModel(Path sourceFile,
                                                  Path outputFile,
                                                  String conversionType,
                                                  String targetFormat) {
        throw new BusinessException("SSH_EDGE_NPU 模式需通过本地转换命令链路执行");
    }
}
