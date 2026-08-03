package com.example.demo.remote;

import java.nio.file.Path;

/**
 * 板端远程操作接口。
 *
 * 这个接口只定义能力，不关心具体怎么实现。
 *
 * 后续实现类可以用：
 * 1. SSHJ
 * 2. JSch
 * 3. Apache MINA SSHD
 *
 * 第一版我们后面优先用 SSHJ 实现。
 */
public interface RemoteBoardClient {

    /**
     * 上传本地文件到板子。
     *
     * 对应你手动使用 WinSCP 上传文件。
     *
     * @param localPath 本地文件路径
     * @param remotePath 板端目标路径
     */
    void upload(Path localPath, String remotePath);

    /**
     * 在板子上执行命令。
     *
     * 对应你手动使用 MobaXterm 输入命令。
     *
     * @param command 远程命令
     * @param timeoutSeconds 超时时间，单位秒
     * @return 命令执行结果
     */
    RemoteCommandResult execute(String command, int timeoutSeconds);

    /**
     * 读取板子上的文本文件。
     *
     * 后续用来读取 /root/out.json。
     *
     * @param remotePath 板端文件路径
     * @return 文件文本内容
     */
    String readText(String remotePath);
}