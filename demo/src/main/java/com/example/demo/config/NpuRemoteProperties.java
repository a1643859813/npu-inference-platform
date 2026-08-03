package com.example.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.List;
/**
 * NPU 板端远程连接配置。
 *
 * 这些配置来自 application.yml：
 *
 * npu:
 *   remote:
 *     host: 192.168.1.111
 *     port: 22
 *     username: root
 *     password: root123
 *     remote-work-dir: /root
 *     ...
 */
@Component
@ConfigurationProperties(prefix = "npu.remote")
public class NpuRemoteProperties {

    /**
     * 板子 IP。
     */
    private String host;

    /**
     * SSH / SFTP 端口，一般是 22。
     */
    private Integer port;

    /**
     * 登录用户名。
     */
    private String username;

    /**
     * 登录密码。
     *
     * 学习阶段可以先放 yml。
     * 后续正式项目建议改成环境变量。
     */
    private String password;

    /**
     * 远程工作目录。
     *
     * 第一版先用 /root。
     */
    private String remoteWorkDir;

    /**
     * 输入文件上传目录。
     *
     * 第一版先用 /root。
     */
    private String remoteInputDir;

    /**
     * 输出文件目录。
     *
     * 第一版先用 /root。
     */
    private String remoteOutputDir;

    /**
     * 环境变量命令。
     *
     * 例如：
     * export LD_LIBRARY_PATH=/usr/share/drivers/nna:$LD_LIBRARY_PATH
     */
    private String envCommand;

    /**
     * 给 elf 文件加执行权限的命令。
     */
    private String chmodCommand;

    /**
     * 推理命令模板。
     *
     * 第一版直接使用固定命令：
     * ./HXAI_SHUFFLENETV3_TEST.elf model_resnet2_preBuild.hxnn Cargo1 Fishing1 Tanker1 likeship1 out.json
     */
    private String inferCommandTemplate;

    private String batchElfName;

    private String batchInferCommandTemplate;

    /**
     * 输出文件名。
     *
     * 统一使用 out.json。
     */
    private String outputFile;

    /**
     * 命令超时时间，单位秒。
     */
    private String localTempDir;
    private Integer timeoutSeconds;
    private String runtimeAssetsDir;

    private List<String> runtimeFiles;

    private Boolean alwaysUploadRuntimeAssets;
    public String getHost() {
        return host;
    }

    public Integer getPort() {
        return port;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getRemoteWorkDir() {
        return remoteWorkDir;
    }

    public String getRemoteInputDir() {
        return remoteInputDir;
    }

    public String getRemoteOutputDir() {
        return remoteOutputDir;
    }

    public String getEnvCommand() {
        return envCommand;
    }

    public String getChmodCommand() {
        return chmodCommand;
    }

    public String getInferCommandTemplate() {
        return inferCommandTemplate;
    }

    public String getBatchElfName() {
        return batchElfName;
    }

    public String getBatchInferCommandTemplate() {
        return batchInferCommandTemplate;
    }

    public String getOutputFile() {
        return outputFile;
    }

    public Integer getTimeoutSeconds() {
        return timeoutSeconds;
    }
    public String getLocalTempDir() {
        return localTempDir;
    }
    public String getRuntimeAssetsDir() {
        return runtimeAssetsDir;
    }

    public List<String> getRuntimeFiles() {
        return runtimeFiles;
    }

    public Boolean getAlwaysUploadRuntimeAssets() {
        return alwaysUploadRuntimeAssets;
    }
    public void setHost(String host) {
        this.host = host;
    }

    public void setPort(Integer port) {
        this.port = port;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setRemoteWorkDir(String remoteWorkDir) {
        this.remoteWorkDir = remoteWorkDir;
    }

    public void setRemoteInputDir(String remoteInputDir) {
        this.remoteInputDir = remoteInputDir;
    }

    public void setRemoteOutputDir(String remoteOutputDir) {
        this.remoteOutputDir = remoteOutputDir;
    }

    public void setEnvCommand(String envCommand) {
        this.envCommand = envCommand;
    }

    public void setChmodCommand(String chmodCommand) {
        this.chmodCommand = chmodCommand;
    }

    public void setInferCommandTemplate(String inferCommandTemplate) {
        this.inferCommandTemplate = inferCommandTemplate;
    }

    public void setBatchElfName(String batchElfName) {
        this.batchElfName = batchElfName;
    }

    public void setBatchInferCommandTemplate(String batchInferCommandTemplate) {
        this.batchInferCommandTemplate = batchInferCommandTemplate;
    }

    public void setOutputFile(String outputFile) {
        this.outputFile = outputFile;
    }

    public void setTimeoutSeconds(Integer timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public void setLocalTempDir(String localTempDir) {
        this.localTempDir = localTempDir;
    }
    public void setRuntimeAssetsDir(String runtimeAssetsDir) {
        this.runtimeAssetsDir = runtimeAssetsDir;
    }

    public void setRuntimeFiles(List<String> runtimeFiles) {
        this.runtimeFiles = runtimeFiles;
    }

    public void setAlwaysUploadRuntimeAssets(Boolean alwaysUploadRuntimeAssets) {
        this.alwaysUploadRuntimeAssets = alwaysUploadRuntimeAssets;
    }
}
