package com.example.demo.vo;

/**
 * NPU 远程推理详细结果。
 */
public class NpuRemoteInferResult {

    private SarInferResponse response;

    private String remoteInputPath;

    private String remoteModelPath;

    private String remoteOutputPath;

    private String inferCommand;

    private String stdout;

    private String stderr;

    private String resultJson;

    public NpuRemoteInferResult(SarInferResponse response,
                                String remoteInputPath,
                                String remoteModelPath,
                                String remoteOutputPath,
                                String inferCommand,
                                String stdout,
                                String stderr,
                                String resultJson) {
        this.response = response;
        this.remoteInputPath = remoteInputPath;
        this.remoteModelPath = remoteModelPath;
        this.remoteOutputPath = remoteOutputPath;
        this.inferCommand = inferCommand;
        this.stdout = stdout;
        this.stderr = stderr;
        this.resultJson = resultJson;
    }

    public SarInferResponse getResponse() {
        return response;
    }

    public String getRemoteInputPath() {
        return remoteInputPath;
    }

    public String getRemoteModelPath() {
        return remoteModelPath;
    }

    public String getRemoteOutputPath() {
        return remoteOutputPath;
    }

    public String getInferCommand() {
        return inferCommand;
    }

    public String getStdout() {
        return stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public String getResultJson() {
        return resultJson;
    }
}