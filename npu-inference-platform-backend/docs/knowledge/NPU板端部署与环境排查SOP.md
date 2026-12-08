# NPU 板端部署与环境排查 SOP

> 适用对象：ModelForge 平台运维人员、边缘 NPU 板端调试人员
> 适用场景：算力引擎切换、SSH 板端连通性检查、健康检查、板端推理任务失败恢复

## 1. 两种运行时模式

ModelForge 通过 `RuntimeType` 抽象算力执行引擎，当前支持两种模式：

| 模式 | 枚举值 | 说明 | 适用场景 |
| --- | --- | --- | --- |
| 模拟集群 | `SIMULATED_CLUSTER` | 由 `SimulatedClusterRuntimeExecutor` 在本地模拟 NPU 节点与推理延迟（默认 8–28ms），不依赖真实板卡 | 联调、演示、CI 回归 |
| 边缘 NPU 板端 | `SSH_EDGE_NPU` | 通过 SSH/SFTP 连接真实开发板，上传图片与 HXNN 模型后在板端执行 ELF 推理 | 真机验证、性能基准测试 |

默认模式由 `compute.runtime.default-mode` 决定（默认 `SIMULATED_CLUSTER`）。当请求的引擎不可用且 `compute.runtime.allow-fallback-to-simulated=true` 时，`RuntimeExecutorRegistry.resolve()` 会自动降级到模拟集群，并在日志中打印 `falling back to SIMULATED_CLUSTER`；若关闭降级，则直接抛出 `算力执行引擎不可用`。

## 2. 模式切换步骤

1. 确认目标板 IP、SSH 端口、用户名与密码已通过环境变量注入：`NPU_HOST`、`NPU_PORT`、`NPU_USERNAME`、`NPU_PASSWORD`。
2. 修改 `compute.runtime.default-mode` 为 `SSH_EDGE_NPU`（或调用接口时显式传入 `runtimeMode`）。
3. 重启后端使 `NpuRemoteProperties` 重新绑定；`SshEdgeNpuRuntimeExecutor.isAvailable()` 只有在 host 非空、非 `your-board-ip` 占位且 username 非空时才返回 true。
4. 调用 `/runtimes` 确认 `SSH_EDGE_NPU` 条目的 `available=true`，且 `default=true` 落在预期引擎上。
5. 注意：`SSH_EDGE_NPU` 仅接受 `HXNN` 格式的模型版本；若传入 ONNX/PTH，`DeploymentTaskService.validateModelFormatForRuntime` 会直接拒绝。

## 3. SSH 连接与健康检查

`GET /runtimes` 返回所有引擎的 `type`、`displayName`、`available`、`default`、`nodes`、`description`。
`GET /runtimes/{type}/health` 返回 `status`（UP/DOWN）、`latencyMs`、`activeNode`、`message`。

- `SSH_EDGE_NPU` 的健康检查实际执行 `pwd && uname -a`，超时 5 秒。
- 未配置真实 IP 时返回 `DOWN`，message 为“未配置真实 NPU 板端 IP 或 SSH 凭据”。
- 返回 `SSH 执行失败: ...` 说明网络可达但认证或命令执行异常，优先核对密码、`sshd` 状态与用户权限。
- 返回 `SSH 连通性检查失败` 说明 TCP 层不可达，检查网段、防火墙、板卡是否上电。

手工验证命令：`ssh -p 22 root@<board-ip> "pwd && uname -a"`；对比平台返回的 `latencyMs` 可判断是否为网络抖动。

## 4. 常见板端故障排查

### 4.1 环境变量缺失
现象：ELF 启动即报 `libnnrt.so: cannot open shared object file`。
处理：确认 `npu.remote.env-command` 已注入 `LD_LIBRARY_PATH=/usr/share/drivers/nna:$LD_LIBRARY_PATH`；板端执行 `echo $LD_LIBRARY_PATH`、`ldd ./main_sar_json.elf | grep "not found"` 验证依赖是否齐全。

### 4.2 CANN / 驱动异常
现象：推理返回空结果、`npu-smi` 无设备或报错。
处理：执行 `npu-smi info` 查看芯片状态与显存占用；检查驱动版本与固件版本是否匹配；必要时重启板卡后再做一次 `/runtimes/SSH_EDGE_NPU/health`。

### 4.3 模型路径错误
现象：`Failed to load model` 或“模型版本文件不存在”。
处理：确认 `model.storage-dir` 下存在对应 `model-{id}/xxx.hxnn`；确认远端工作目录 `npu.remote.remote-work-dir` 可写；确认上传后的文件名与 `infer-command-template` 中 `{model}` 占位一致，避免中文或空格路径。

### 4.4 超时与 Watchdog 僵尸任务
现象：任务长时间停留在 `RUNNING`，或 SSH 执行超时（`exitStatus=null`）。
原因：`npu.remote.timeout-seconds`（默认 300s）到期后，客户端仅关闭 SSH 通道，板端进程可能仍在运行并占用 NPU。
处理：
1. 板端执行 `ps -ef | grep -E "main_sar|elf"` 定位残留进程；
2. 使用 `kill -TERM <pid>`，10 秒后仍存在则 `kill -9 <pid>`；
3. 检查 `/root/out.json` 是否被旧任务占用或截断；
4. 清理后重新提交任务，并将该任务的 `status` 从 `FAILED` 恢复为可重试状态（平台侧重跑而非手工改库）；
5. 若反复超时，调大 `NPU_TIMEOUT_SECONDS` 或缩小批量规模，并对单图延迟做基准记录。

### 4.5 ELF 权限问题
现象：`Permission denied`。
处理：确认 `npu.remote.chmod-command` 已执行（`chmod a+x main_sar_json.elf main_sar_batch_json.elf`），并检查文件系统是否以 `noexec` 挂载。

## 5. 恢复验收

故障恢复后必须完成三项验收：`/runtimes/SSH_EDGE_NPU/health` 返回 `UP`；单图推理任务 `SUCCESS` 且 `latencyMs` 在基线范围内；批量推理成功率不低于 95%。三项通过后方可解除故障标记。
