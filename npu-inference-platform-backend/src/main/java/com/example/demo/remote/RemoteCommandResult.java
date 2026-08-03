package com.example.demo.remote;

/**
 * 远程命令执行结果。
 *
 * 后续 SSH 执行命令后，用这个类封装：
 * 1. 退出码
 * 2. 标准输出
 * 3. 错误输出
 * 4. 执行耗时
 * 5. 是否超时
 */
public class RemoteCommandResult {

    /**
     * 远程命令退出码。
     *
     * 一般 0 表示成功，非 0 表示失败。
     */
    private Integer exitCode;

    /**
     * 标准输出。
     */
    private String stdout;

    /**
     * 错误输出。
     */
    private String stderr;

    /**
     * 执行耗时，单位毫秒。
     */
    private Long durationMs;

    /**
     * 是否超时。
     */
    private Boolean timeout;

    public RemoteCommandResult() {
    }

    public RemoteCommandResult(Integer exitCode,
                               String stdout,
                               String stderr,
                               Long durationMs,
                               Boolean timeout) {
        this.exitCode = exitCode;
        this.stdout = stdout;
        this.stderr = stderr;
        this.durationMs = durationMs;
        this.timeout = timeout;
    }

    /**
     * 判断命令是否执行成功。
     */
    public boolean isSuccess() {
        return Integer.valueOf(0).equals(exitCode) && !Boolean.TRUE.equals(timeout);
    }

    public Integer getExitCode() {
        return exitCode;
    }

    public String getStdout() {
        return stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public Boolean getTimeout() {
        return timeout;
    }

    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }

    public void setStdout(String stdout) {
        this.stdout = stdout;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public void setTimeout(Boolean timeout) {
        this.timeout = timeout;
    }
}