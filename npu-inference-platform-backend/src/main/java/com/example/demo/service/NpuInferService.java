package com.example.demo.service;

import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.exception.BusinessException;
import com.example.demo.remote.RemoteBoardClient;
import com.example.demo.remote.RemoteCommandResult;
import com.example.demo.vo.SarInferResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.demo.vo.NpuRemoteInferResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.List;
/**
 * NPU 推理服务。
 */
@Service
public class NpuInferService {

    @Value("${npu.manual.result-dir:}")
    private String manualResultDir;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final RemoteBoardClient remoteBoardClient;

    private final NpuRemoteProperties npuRemoteProperties;

    public NpuInferService(RemoteBoardClient remoteBoardClient,
                           NpuRemoteProperties npuRemoteProperties) {
        this.remoteBoardClient = remoteBoardClient;
        this.npuRemoteProperties = npuRemoteProperties;
    }

    /**
     * 真实远程版 SAR 图像识别。
     *
     * 流程：
     * 1. 接收用户上传的图片
     * 2. 保存到本机临时目录
     * 3. 上传到板子 /root
     * 4. SSH 执行推理命令
     * 5. 读取板子生成的 out.json
     * 6. 解析成 SarInferResponse
     */

    public NpuRemoteInferResult remoteAnalyzeWithDetail(Long userId, MultipartFile file){
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (file == null || file.isEmpty()) {
            throw new BusinessException("图像文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = "unknown.jpg";
        }

        /**
         * 每次请求生成一个 jobId。
         *
         * 这样可以避免多个请求同时使用 /root/out.json 互相覆盖。
         */
        String jobId = UUID.randomUUID().toString().replace("-", "");

        String extension = getSafeExtension(originalFilename);

        String remoteInputName = "input-" + jobId + extension;
        String remoteOutputName = "out-" + jobId + ".json";

        Path localTempFile = null;

        try {
            /**
             * 1. 保存到本机临时目录。
             */
            localTempFile = saveToLocalTemp(file, remoteInputName);

            /**
             * 2. 拼接远程路径。
             */
            String remoteInputPath = joinRemotePath(
                    npuRemoteProperties.getRemoteInputDir(),
                    remoteInputName
            );

            String remoteOutputPath = joinRemotePath(
                    npuRemoteProperties.getRemoteOutputDir(),
                    remoteOutputName
            );
            String remoteModelPath = joinRemotePath(
                    npuRemoteProperties.getRemoteWorkDir(),
                    "sar_res_preBuild.hxnn"
            );

            /**
             * 3. 上传输入图片到板子。
             */
            uploadRuntimeAssets();
            remoteBoardClient.upload(localTempFile, remoteInputPath);

            /**
             * 4. 构造远程推理命令。
             */
            String command = buildInferCommand( remoteOutputPath,remoteInputPath,remoteOutputPath);

            /**
             * 5. 执行远程命令。
             */
            RemoteCommandResult commandResult = remoteBoardClient.execute(
                    command,
                    npuRemoteProperties.getTimeoutSeconds()
            );

            if (!commandResult.isSuccess()) {
                throw new BusinessException(
                        "NPU 推理命令执行失败，exitCode="
                                + commandResult.getExitCode()
                                + "，timeout="
                                + commandResult.getTimeout()
                                + "，stderr="
                                + commandResult.getStderr()
                                + "，stdout="
                                + commandResult.getStdout()
                );
            }

            String resultJson = remoteBoardClient.readText(remoteOutputPath);

            SarInferResponse response = objectMapper.readValue(
                    resultJson,
                    SarInferResponse.class
            );

            if (response.getImageName() == null || response.getImageName().isBlank()) {
                response.setImageName(originalFilename);
            }

            if (response.getMock() == null) {
                response.setMock(false);
            }

            return new NpuRemoteInferResult(
                    response,
                    remoteInputPath,
                    remoteModelPath,
                    remoteOutputPath,
                    command,
                    commandResult.getStdout(),
                    commandResult.getStderr(),
                    resultJson
            );
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("远程 NPU 推理失败：" + e.getMessage());
        } finally {
            /**
             * 9. 清理本机临时文件。
             *
             * 板端临时文件先不清理，方便你调试。
             * 后续 v0.3.4 再加远程清理。
             */
            deleteLocalTempFile(localTempFile);
        }
    }
    public SarInferResponse remoteAnalyze(Long userId, MultipartFile file) {
        return remoteAnalyzeWithDetail(userId, file).getResponse();
    }

    /**
     * 保存上传文件到本机临时目录。
     */
    private Path saveToLocalTemp(MultipartFile file, String filename) throws Exception {

        String localTempDir = npuRemoteProperties.getLocalTempDir();

        if (localTempDir == null || localTempDir.isBlank()) {
            throw new BusinessException("未配置 npu.remote.local-temp-dir");
        }

        Path tempDir = Paths.get(localTempDir).toAbsolutePath().normalize();

        Files.createDirectories(tempDir);

        Path tempFile = tempDir.resolve(filename).normalize();

        if (!tempFile.startsWith(tempDir)) {
            throw new BusinessException("非法临时文件路径");
        }

        file.transferTo(tempFile.toFile());

        return tempFile;
    }

    /**
     * 构造远程推理命令。
     *
     * 最终类似：
     * cd /root &&
     * export LD_LIBRARY_PATH=/usr/share/drivers/nna:$LD_LIBRARY_PATH &&
     * chmod a+x HXAI_SHUFFLENETV3_TEST.elf &&
     * ./HXAI_SHUFFLENETV3_TEST.elf model_resnet2_preBuild.hxnn '/root/input-xxx.jpg' '/root/out-xxx.json'
     */
    private String buildInferCommand(String remoteModelPath,
                                     String remoteInputPath,
                                     String remoteOutputPath) {

        String template = npuRemoteProperties.getInferCommandTemplate();

        if (template == null || template.isBlank()) {
            throw new BusinessException("未配置 NPU 推理命令模板");
        }

        if (!template.contains("{model}")
                || !template.contains("{input}")
                || !template.contains("{output}")) {
            throw new BusinessException("NPU 推理命令模板必须包含 {model}、{input} 和 {output}");
        }

        String inferCommand = template
                .replace("{model}", shellQuote(remoteModelPath))
                .replace("{input}", shellQuote(remoteInputPath))
                .replace("{output}", shellQuote(remoteOutputPath));

        StringBuilder command = new StringBuilder();

        command.append("cd ")
                .append(shellQuote(npuRemoteProperties.getRemoteWorkDir()));

        if (npuRemoteProperties.getEnvCommand() != null
                && !npuRemoteProperties.getEnvCommand().isBlank()) {
            command.append(" && ")
                    .append(npuRemoteProperties.getEnvCommand());
        }

        if (npuRemoteProperties.getChmodCommand() != null
                && !npuRemoteProperties.getChmodCommand().isBlank()) {
            command.append(" && ")
                    .append(npuRemoteProperties.getChmodCommand());
        }

        command.append(" && ")
                .append(inferCommand);

        return command.toString();
    }
    /**
     * 拼接远程 Linux 路径。
     */
    private String joinRemotePath(String dir, String filename) {

        if (dir == null || dir.isBlank()) {
            throw new BusinessException("远程目录不能为空");
        }

        if (filename == null || filename.isBlank()) {
            throw new BusinessException("远程文件名不能为空");
        }

        String cleanDir = dir.endsWith("/")
                ? dir.substring(0, dir.length() - 1)
                : dir;

        return cleanDir + "/" + filename;
    }

    /**
     * 获取安全扩展名。
     *
     * 只保留常见图片后缀。
     */
    private String getSafeExtension(String filename) {

        String lower = filename.toLowerCase();

        if (lower.endsWith(".jpg")) {
            return ".jpg";
        }

        if (lower.endsWith(".jpeg")) {
            return ".jpeg";
        }

        if (lower.endsWith(".png")) {
            return ".png";
        }

        if (lower.endsWith(".bmp")) {
            return ".bmp";
        }

        return ".jpg";
    }

    /**
     * shell 参数转义。
     */
    private String shellQuote(String text) {
        if (text == null) {
            return "''";
        }

        return "'" + text.replace("'", "'\\''") + "'";
    }

    /**
     * 删除本机临时文件。
     */
    private void deleteLocalTempFile(Path path) {
        if (path == null) {
            return;
        }

        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
        }
    }

    /**
     * 下面这些是你之前 v0.1 / v0.2 的方法。
     * 如果你的项目里已经有，就不用重复粘。
     */

    public SarInferResponse mockAnalyze(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("图像文件不能为空");
        }

        String imageName = file.getOriginalFilename();

        if (imageName == null || imageName.isBlank()) {
            imageName = "unknown_sar_image";
        }

        return buildMockResult(imageName);
    }

    public SarInferResponse mockAnalyzeByImageName(Long userId, String imageName) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (imageName == null || imageName.isBlank()) {
            throw new BusinessException("图像名称不能为空");
        }

        return buildMockResult(imageName);
    }

    public SarInferResponse manualAnalyzeByImageName(Long userId, String imageName) {
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (imageName == null || imageName.isBlank()) {
            throw new BusinessException("图像名称不能为空");
        }

        try {
            String safeImageName = Paths.get(imageName).getFileName().toString();
            String baseName = removeExtension(safeImageName);

            Path rootDir = Paths.get(manualResultDir).toAbsolutePath().normalize();
            Path resultPath = rootDir.resolve(baseName + ".json").normalize();

            if (!resultPath.startsWith(rootDir)) {
                throw new BusinessException("非法文件路径");
            }

            if (!Files.exists(resultPath)) {
                throw new BusinessException("未找到推理结果文件：" + resultPath);
            }

            String json = Files.readString(resultPath);

            return parseManualResult(json, safeImageName);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("读取手动推理结果失败：" + e.getMessage());
        }
    }

    private SarInferResponse parseManualResult(String json, String defaultImageName) throws Exception {
        JsonNode node = objectMapper.readTree(json);

        String imageName = node.path("imageName").asText(defaultImageName);
        String target = node.path("target").asText("unknown");
        double confidence = node.path("confidence").asDouble(0.0);
        double latencyMs = node.path("latencyMs").asDouble(0.0);
        String modelVersion = node.path("modelVersion").asText("manual-npu-result");
        boolean mock = node.path("mock").asBoolean(false);

        return new SarInferResponse(
                imageName,
                target,
                confidence,
                latencyMs,
                modelVersion,
                mock
        );
    }

    private String removeExtension(String filename) {
        int index = filename.lastIndexOf(".");

        if (index <= 0) {
            return filename;
        }

        return filename.substring(0, index);
    }

    private SarInferResponse buildMockResult(String imageName) {
        int hash = Math.abs(imageName.hashCode());

        boolean hasShip = hash % 10 < 8;

        String target = hasShip ? "ship" : "none";

        double confidence = hasShip
                ? 0.85 + (hash % 10) * 0.01
                : 0.10 + (hash % 10) * 0.01;

        double latencyMs = 10.0 + (hash % 50) * 0.3;

        return new SarInferResponse(
                imageName,
                target,
                round(confidence),
                round(latencyMs),
                "mock-sar-npu-v0.1",
                true
        );
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
    private void uploadRuntimeAssets() {

        Boolean alwaysUpload = npuRemoteProperties.getAlwaysUploadRuntimeAssets();

        /**
         * 第一版你这里建议配置为 true。
         *
         * 如果以后改成 /mnt/custom 持久化，
         * 可以把 always-upload-runtime-assets 改成 false，
         * 再做文件存在性检查。
         */
        if (!Boolean.TRUE.equals(alwaysUpload)) {
            return;
        }

        String assetsDir = npuRemoteProperties.getRuntimeAssetsDir();

        if (assetsDir == null || assetsDir.isBlank()) {
            throw new BusinessException("未配置 npu.remote.runtime-assets-dir");
        }

        List<String> runtimeFiles = npuRemoteProperties.getRuntimeFiles();

        if (runtimeFiles == null || runtimeFiles.isEmpty()) {
            throw new BusinessException("未配置 npu.remote.runtime-files");
        }

        Path localAssetsDir = Paths.get(assetsDir).toAbsolutePath().normalize();

        for (String filename : runtimeFiles) {

            if (filename == null || filename.isBlank()) {
                continue;
            }

            /**
             * 只取文件名，避免配置里出现 ../ 之类路径。
             */
            String safeFilename = Paths.get(filename).getFileName().toString();

            Path localFile = localAssetsDir.resolve(safeFilename).normalize();

            if (!localFile.startsWith(localAssetsDir)) {
                throw new BusinessException("非法运行资产路径：" + filename);
            }

            if (!Files.exists(localFile)) {
                throw new BusinessException("本地运行资产不存在：" + localFile);
            }

            String remotePath = joinRemotePath(
                    npuRemoteProperties.getRemoteWorkDir(),
                    safeFilename
            );

            remoteBoardClient.upload(localFile, remotePath);
        }
    }
    public NpuRemoteInferResult remoteAnalyzeWithModel(Long userId,
                                                       MultipartFile file,
                                                       Path localModelFile,
                                                       String modelFilename) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (file == null || file.isEmpty()) {
            throw new BusinessException("图像文件不能为空");
        }

        if (localModelFile == null || !Files.exists(localModelFile)) {
            throw new BusinessException("本地 HXNN 模型文件不存在：" + localModelFile);
        }

        if (modelFilename == null || modelFilename.isBlank()) {
            modelFilename = localModelFile.getFileName().toString();
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null || originalFilename.isBlank()) {
            originalFilename = "unknown.jpg";
        }

        String jobId = UUID.randomUUID().toString().replace("-", "");

        String imageExtension = getSafeExtension(originalFilename);
        String modelExtension = getSafeModelExtension(modelFilename);

        String remoteInputName = "input-" + jobId + imageExtension;
        String remoteModelName = "model-" + jobId + modelExtension;
        String remoteOutputName = "out-" + jobId + ".json";

        Path localTempFile = null;

        try {
            /**
             * 1. 保存输入图片到本机临时目录。
             */
            localTempFile = saveToLocalTemp(file, remoteInputName);

            /**
             * 2. 拼接远程路径。
             */
            String remoteInputPath = joinRemotePath(
                    npuRemoteProperties.getRemoteInputDir(),
                    remoteInputName
            );

            String remoteModelPath = joinRemotePath(
                    npuRemoteProperties.getRemoteWorkDir(),
                    remoteModelName
            );

            String remoteOutputPath = joinRemotePath(
                    npuRemoteProperties.getRemoteOutputDir(),
                    remoteOutputName
            );

            /**
             * 3. 上传运行资产。
             *
             * 这里主要上传 main_sar_json.elf。
             */
            uploadRuntimeAssets();

            /**
             * 4. 上传本次选择的 HXNN 模型文件。
             */
            remoteBoardClient.upload(localModelFile, remoteModelPath);

            /**
             * 5. 上传输入图片。
             */
            remoteBoardClient.upload(localTempFile, remoteInputPath);

            /**
             * 6. 构造推理命令。
             */
            String command = buildInferCommand(
                    remoteModelPath,
                    remoteInputPath,
                    remoteOutputPath
            );

            /**
             * 7. 执行远程命令。
             */
            RemoteCommandResult commandResult = remoteBoardClient.execute(
                    command,
                    npuRemoteProperties.getTimeoutSeconds()
            );

            if (!commandResult.isSuccess()) {
                throw new BusinessException(
                        "NPU 推理命令执行失败，exitCode="
                                + commandResult.getExitCode()
                                + "，timeout="
                                + commandResult.getTimeout()
                                + "，stderr="
                                + commandResult.getStderr()
                                + "，stdout="
                                + commandResult.getStdout()
                );
            }

            /**
             * 8. 读取板端 out.json。
             */
            String resultJson = remoteBoardClient.readText(remoteOutputPath);

            /**
             * 9. 解析推理结果。
             */
            SarInferResponse response = objectMapper.readValue(
                    resultJson,
                    SarInferResponse.class
            );

            if (response.getImageName() == null || response.getImageName().isBlank()) {
                response.setImageName(originalFilename);
            }

            if (response.getModelVersion() == null || response.getModelVersion().isBlank()) {
                response.setModelVersion(modelFilename);
            }

            if (response.getMock() == null) {
                response.setMock(false);
            }

            return new NpuRemoteInferResult(
                    response,
                    remoteInputPath,
                    remoteModelPath,
                    remoteOutputPath,
                    command,
                    commandResult.getStdout(),
                    commandResult.getStderr(),
                    resultJson
            );

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("远程 NPU 动态模型推理失败：" + e.getMessage());
        } finally {
            deleteLocalTempFile(localTempFile);
        }
    }
    /**
     * 获取安全的模型文件后缀。
     */
    private String getSafeModelExtension(String filename) {

        String lower = filename.toLowerCase();

        if (lower.endsWith(".hxnn")) {
            return ".hxnn";
        }

        if (lower.endsWith(".onnx")) {
            return ".onnx";
        }

        if (lower.endsWith(".pth")) {
            return ".pth";
        }

        return ".hxnn";
    }
}