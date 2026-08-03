package com.example.demo.remote;

import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.exception.BusinessException;
import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.connection.channel.direct.Session;
import net.schmizz.sshj.sftp.SFTPClient;
import net.schmizz.sshj.transport.verification.PromiscuousVerifier;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * 基于 SSHJ 的板端远程操作实现类。
 *
 * 作用：
 * 1. 用 SFTP 上传文件到板子
 * 2. 用 SSH 在板子上执行命令
 * 3. 用 SSH 读取板子上的文本文件
 *
 * 对应人工操作：
 * WinSCP    -> upload()
 * MobaXterm -> execute()
 */
@Component
public class SshRemoteBoardClient implements RemoteBoardClient {

    private final NpuRemoteProperties properties;

    public SshRemoteBoardClient(NpuRemoteProperties properties) {
        this.properties = properties;
    }

    /**
     * 上传本地文件到板子。
     *
     * 例如：
     * localPath  = D:/workspace/demo/npu-temp/input.jpg
     * remotePath = /root/input.jpg
     */
    @Override
    public void upload(Path localPath, String remotePath) {

        if (localPath == null) {
            throw new BusinessException("本地文件路径不能为空");
        }

        if (remotePath == null || remotePath.isBlank()) {
            throw new BusinessException("远程文件路径不能为空");
        }

        try (SSHClient sshClient = connect();
             SFTPClient sftpClient = sshClient.newSFTPClient()) {

            sftpClient.put(localPath.toString(), remotePath);

        } catch (Exception e) {
            throw new BusinessException("上传文件到板子失败：" + e.getMessage());
        }
    }

    /**
     * 在板子上执行命令。
     *
     * 例如：
     * cd /root && export LD_LIBRARY_PATH=... && chmod ... && ./HXAI... out.json
     */
    @Override
    public RemoteCommandResult execute(String command, int timeoutSeconds) {

        if (command == null || command.isBlank()) {
            throw new BusinessException("远程命令不能为空");
        }

        long startTime = System.currentTimeMillis();

        try (SSHClient sshClient = connect();
             Session session = sshClient.startSession()) {

            Session.Command sshCommand = session.exec(command);

            sshCommand.join(timeoutSeconds, TimeUnit.SECONDS);

            long durationMs = System.currentTimeMillis() - startTime;

            Integer exitCode = sshCommand.getExitStatus();

            boolean timeout = exitCode == null;

            String stdout = readStream(sshCommand.getInputStream());

            String stderr = readStream(sshCommand.getErrorStream());

            if (timeout) {
                try {
                    sshCommand.close();
                } catch (Exception ignored) {
                }
            }

            return new RemoteCommandResult(
                    exitCode,
                    stdout,
                    stderr,
                    durationMs,
                    timeout
            );

        } catch (Exception e) {
            throw new BusinessException("远程命令执行失败：" + e.getMessage());
        }
    }

    /**
     * 读取板子上的文本文件。
     *
     * 第一版直接通过 cat 读取 /root/out.json。
     */
    @Override
    public String readText(String remotePath) {

        if (remotePath == null || remotePath.isBlank()) {
            throw new BusinessException("远程文件路径不能为空");
        }

        String command = "cat " + shellQuote(remotePath);

        RemoteCommandResult result = execute(command, properties.getTimeoutSeconds());

        if (!result.isSuccess()) {
            throw new BusinessException(
                    "读取远程文件失败，exitCode=" + result.getExitCode()
                            + "，stderr=" + result.getStderr()
            );
        }

        return result.getStdout();
    }

    /**
     * 创建 SSH 连接。
     *
     * 学习阶段先用 PromiscuousVerifier 跳过 host key 校验。
     * 正式项目不要这样做，应该校验服务器指纹。
     */
    private SSHClient connect() throws IOException {

        SSHClient sshClient = new SSHClient();

        /**
         * 重要：
         * 第一版为了方便连接开发板，先跳过 host key 校验。
         */
        sshClient.addHostKeyVerifier(new PromiscuousVerifier());

        sshClient.connect(properties.getHost(), properties.getPort());

        sshClient.authPassword(
                properties.getUsername(),
                properties.getPassword()
        );

        return sshClient;
    }

    /**
     * 读取命令输出流。
     */
    private String readStream(java.io.InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return "";
        }

        byte[] bytes = inputStream.readAllBytes();

        return new String(bytes, StandardCharsets.UTF_8);
    }

    /**
     * 简单 shell 参数转义。
     *
     * 防止路径里出现空格或特殊字符导致命令异常。
     */
    private String shellQuote(String text) {
        return "'" + text.replace("'", "'\\''") + "'";
    }
}