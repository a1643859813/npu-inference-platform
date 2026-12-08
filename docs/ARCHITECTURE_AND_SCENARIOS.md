# ModelForge 架构与企业级应用场景设计

> 适用版本：`npu-inference-platform` 当前仓库（Spring Boot 3.5 / Java 17 / MySQL / Redis / RabbitMQ / MinIO）
> 文档范围：企业级 NPU 与异构算力模型推理、模型资产治理、上线门禁、智能运维
> 配套监控：`npu-inference-platform-backend/docker/prometheus.yml`、`npu-inference-platform-backend/docker/grafana-dashboard.json`

本文不讨论抽象概念，所有场景都对应仓库中已经落地的接口、表结构、状态机或指标。为避免"PPT 架构"，每个场景都按 **业务问题 → 平台落地链路 → 控制点 → 可观测指标 → 商业价值 → 当前边界** 展开。

---

## 1. 平台能力基线

ModelForge 当前已经具备一条从"模型文件"到"板端推理"再到"运维闭环"的最小企业级流水线。

| 能力域 | 已落地实现 | 对外入口 / 关键类 |
| --- | --- | --- |
| 模型资产与版本 | 模型、版本、原始文件、SHA-256、MinIO objectKey | `ModelAssetController` (`/models`)、`ModelVersionController` (`/model-versions`)、`ModelVersion` |
| 格式转换 | PTH→ONNX、ONNX→HXNN 异步转换任务，保留命令、stdout/stderr、退出码 | `ModelConversionTaskController` (`/model-conversion-tasks`)、`application-docker.yml` 中 `model.conversion.*` |
| SAR 单图推理 | SSH 上传模型与 ELF，远端执行 `main_sar_json.elf`，回传 JSON | `InferController` (`/infer`)、`DeploymentTaskController` (`/deployments`)、`NpuRemoteProperties` |
| SAR 批量推理 | 批量上传图片目录，执行 `main_sar_batch_json.elf`，逐样本统计成功率、时延、置信度 | `BatchInferenceController` (`/batch-inferences/sar/remote`) |
| 压缩实验 | 剪枝比例、量化类型、压缩前后体积、精度下降、时延加速比 | `CompressionExperimentController` (`/compression-experiments`) |
| 上线就绪门禁 | 规则引擎打分，输出 READY / CAUTION / NOT_READY 与风险、缺失项、证据引用 | `DeploymentReadinessAssessmentController` (`/deployment-readiness`)、`DeploymentReadinessRuleEngine` |
| 对象存储 | SHA-256 内容寻址、MinIO 去重、预签名下载 | `MinioStorageService`、`StorageController` (`/storage`) |
| 异步可靠性 | RabbitMQ 投递、DB CAS 状态机、死信落库、人工重放、Watchdog 僵尸任务恢复 | `AsyncTaskDispatcherService`、`AsyncTaskConsumer`、`AsyncTaskDlqService`、`StaleTaskRecoveryScheduler` |
| 权限与审计 | JWT 角色、`@RequireRole`、AOP 审计、敏感字段脱敏 | `RoleAuthorizationAspect`、`AuditLogAspect`、`AuditLogController` |
| 知识库与 Agent | 文档解析、chunk、向量检索、多轮会话、LangGraph4j 工具编排、危险操作确认 | `DocumentController`、`RagController`、`RagConversationController`、`AgentController` |
| 可观测性 | Micrometer 业务 Counter/Timer、Actuator Prometheus | `ModelForgeMetrics`、`/actuator/prometheus` |

### 1.1 统一任务状态机

异步部署与转换任务共享同一套可恢复状态语义：

```text
QUEUED ──CAS 抢占──> RUNNING ──成功──> SUCCESS
   │                    │
   │                    ├──业务失败──> FAILED
   │                    └──超过 10 分钟仍 RUNNING──> Watchdog 置为 FAILED
   │
   └──消费重试耗尽──> DLQ 记录 task_dead_letter(PENDING) + 状态日志 DEAD_LETTER ──人工重放──> QUEUED
```

这条状态机是后文所有场景的可靠性底座：**任务不会永久卡在 RUNNING，失败任务可以被人工重放，状态变化有 `task_status_log` 可追溯**。

### 1.2 三角色边界

| 角色 | 代码中的角色值 | 主要职责 | 当前权限边界 |
| --- | --- | --- | --- |
| 算法工程师 | `USER` | 模型上传、格式转换、批量推理、压缩实验、发起 Readiness 评估 | 业务数据按 `userId` 做归属校验；不可访问用户管理与全局审计 |
| NPU 运维工程师 | `OPS` | 板端部署验证、失败任务排障、DLQ 重放、Agent 诊断、危险操作确认 | 可查看用户列表与审计日志（`@RequireRole({"ADMIN","OPS"})`） |
| 平台管理员 | `ADMIN` | 用户与角色管理、审计复核、平台容量与监控治理 | 拥有用户管理、角色变更、审计查询的最高权限 |

> 说明：当前"多租户/多工厂"维度尚未落入独立组织表，数据隔离主要依靠 `userId` 归属校验与角色注解。第 2 个场景会明确给出从当前能力扩展到多工厂的落点，避免把规划能力说成已交付能力。

### 1.3 部署架构

```mermaid
flowchart LR
    subgraph CLIENT["接入层"]
        WEB["Vue 3 前端"]
    end

    subgraph APP["应用层 · Spring Boot 3.5 :8080"]
        API["REST API<br/>JWT 登录 / RBAC / 审计 AOP"]
        TASK["异步任务编排<br/>RabbitMQ + DB CAS"]
        AGENT["Agent / RAG<br/>LangGraph4j + 向量检索"]
        METRIC["Actuator<br/>/actuator/prometheus"]
    end

    subgraph MIDDLEWARE["中间件层"]
        DB[("MySQL 8.0<br/>业务表 / 状态日志 / DLQ")]
        REDIS[("Redis + Redisson<br/>缓存 / 限流 / 幂等 / 分布式锁")]
        MQ[("RabbitMQ<br/>转换与部署队列")]
        MINIO[("MinIO / S3<br/>SHA-256 内容寻址")]
    end

    subgraph EDGE["边缘 / 板端"]
        BOARD["NPU 板卡"]
        ELF["SAR 推理 ELF<br/>main_sar_json.elf / batch"]
    end

    subgraph OBSERVE["可观测层"]
        PROM["Prometheus :9090"]
        GRAF["Grafana<br/>ModelForge Overview"]
    end

    WEB --> API
    API --> DB
    API --> REDIS
    API --> MINIO
    API --> TASK
    API --> AGENT
    TASK --> MQ
    MQ -->|"SSH / SFTP"| BOARD
    BOARD --> ELF
    AGENT --> DB
    AGENT --> MINIO
    METRIC --> PROM
    PROM --> GRAF
```

架构要点：

- **应用层无状态**：会话与缓存放 Redis，任务状态放 MySQL，文件放 MinIO，便于水平扩容；
- **异步链路可恢复**：RabbitMQ 只做投递，真正的状态以 MySQL 为准，配合 CAS、幂等、死信与 Watchdog；
- **板端执行外置**：NPU 板卡、ELF、驱动、模型文件不打进镜像，通过环境变量与挂载目录接入；
- **可观测性旁路**：Prometheus 只抓取 `/actuator/prometheus`，不侵入业务请求路径。

---

## 2. 五大企业应用场景

### 场景一：遥感 / SAR 卫星影像与机载边缘 NPU 目标检测流水线

#### 业务问题

遥感与应急测绘团队通常面对三类现实约束：

1. 原始模型是算法团队产出的 PTH/ONNX，而机载或地面站边缘盒子只接受厂商预编译的 HXNN；
2. 单张 SAR 图像需要快速验证，成百上千张灾后影像又需要批量跑，人工 SSH 上传模型、ELF、图片、收结果不可规模化；
3. 板端环境（`LD_LIBRARY_PATH`、ELF 可执行权限、模型路径、输入目录结构）任何一项配错，都会表现为"推理失败"，但根因藏在 stderr 里。

#### 平台落地链路

```text
算法工程师上传 PTH
      │
      ▼
ModelVersion(fileSha256, storageObjectKey)
      │  MinIO 内容寻址写入 models/sha256/<sha256>.pth
      ▼
POST /model-conversion-tasks  (PTH -> ONNX)
      │  RabbitMQ 异步执行，记录 actualCommand / stdout / stderr / exitCode
      ▼
POST /model-conversion-tasks  (ONNX -> HXNN)
      │  生成可直接上板的 HXNN 版本
      ▼
POST /infer/sar/remote 或 POST /deployments       单图验证
POST /batch-inferences/sar/remote      批量验证
      │  SSH 上传 runtime ELF + 模型 + 输入
      │  远端执行 main_sar_json.elf / main_sar_batch_json.elf
      ▼
DeploymentTask / BatchInferenceTask
      │  status / confidence / latencyMs / resultJson
      ▼
Readiness 评估 + 任务中心 + Prometheus 监控
```

单图与批量分别对应 `application-docker.yml` 中的命令模板：

- 单图：`./main_sar_json.elf {model} {input} {output}`
- 批量：`./main_sar_batch_json.elf {model} {inputDir} {outputJson}`
- 运行前统一执行：`export LD_LIBRARY_PATH=/usr/share/drivers/nna:$LD_LIBRARY_PATH` 与 `chmod a+x main_sar_json.elf main_sar_batch_json.elf`

#### 关键控制点

| 风险 | 平台控制 |
| --- | --- |
| 模型文件传错版本 | `model_version` 保存 `fileSha256` 与 `storageObjectKey`，版本与任务强关联 |
| 板端依赖缺失 | 部署任务保存 `inferCommand`、`stdout`、`stderr`，失败可直接在任务详情定位 |
| 批量任务长时间卡住 | Watchdog 每 60 秒扫描，超过 `stale-timeout-minutes=10` 的 RUNNING 任务通过 DB CAS 置为 FAILED |
| 消费失败丢任务 | 重试 3 次后进入 `task_dead_letter`，支持按用户归属校验后人工重放 |
| 批量结果无法验收 | 批量任务统计 `totalCount / successCount / failedCount / avgLatencyMs / avgConfidence` |

#### 可观测指标

- 提交速率：`sum by (task_type) (rate(modelforge_async_tasks_submitted_total[5m]))`
- 终态分布：`sum by (status, task_type) (modelforge_async_tasks_completed_total)`
- P95 耗时：`histogram_quantile(0.95, sum by (le, task_type) (rate(modelforge_async_task_duration_seconds_bucket[5m])))`
- 卡死恢复：`sum(rate(modelforge_watchdog_recovered_total[5m]))`

#### 商业价值

把"算法团队的模型"变成"遥感业务可复用的推理服务"：单图验证用于外场快速排障，批量推理用于灾后大面积筛查；模型、ELF、输入、输出、失败原因全部留痕，减少反复 SSH 和口头交接。对应急场景，价值不在单次推理快几十毫秒，而在**从模型交付到批量出图的可重复性**。

#### 当前边界

- 当前是"平台侧 SSH 到单板/单机"的执行模型，尚未实现多板卡集群调度与任务分片；
- 批量任务以同步调用返回结果为主，超大目录需要结合异步任务与对象存储做进一步拆分；
- 真实卫星影像的坐标系、切片、地理栅格后处理不在本仓库范围内，平台负责模型推理与结果 JSON 的闭环。

---

### 场景二：工业视觉质检产线多工厂边缘 NPU 盒子模型统一分发与版本治理

#### 业务问题

制造企业常见形态是"总部算法团队 + 多个工厂 + 每个工厂若干边缘 NPU 盒子"。痛点不是没有模型，而是：

- 同一缺陷检测模型在 A 厂、B 厂、C 厂各自拷贝，版本很快分叉；
- 某条产线要回滚到上周版本时，找不到"当时到底是哪个文件"；
- 新模型直接上线导致误检率上升，停线后无法快速定位是模型问题、阈值问题还是板端环境问题；
- 总部与工厂之间缺少统一的发布记录和权限边界。

#### 平台落地链路

当前仓库已经提供了"模型—版本—部署任务"三件套，可以直接承载多工厂版本治理的主干：

```text
总部算法团队
  │ 上传 PTH / ONNX / HXNN，形成不可变版本（fileSha256）
  ▼
ModelAsset + ModelVersion
  │ 版本命名：v1-pth / v2-onnx / v3-hxnn / v4-pruned-quant
  │ 同一内容只存一份 MinIO 对象
  ▼
各工厂部署任务（DeploymentTask）
  │ 选择明确的 modelVersionId + target + runtimeMode
  │ 每次部署保留 inferCommand / remote paths / stdout / stderr
  ▼
批量抽检（BatchInferenceTask）
  │ 按工厂产线样本集评估 successRate / avgConfidence / avgLatencyMs
  ▼
Readiness 评估
  │ READY 才进入正式发布；CAUTION 需人工复核；NOT_READY 阻断
  ▼
审计日志（谁在什么时候把哪个版本发到哪个目标）
```

多工厂映射建议：

| 多工厂要素 | 当前可复用能力 | 需要扩展的落点 |
| --- | --- | --- |
| 工厂/产线维度 | `DeploymentTask.target`、任务名称、模型版本 | 增加 `org_id / factory_id / line_id` 维度表与查询过滤 |
| 版本基线 | `ModelVersion` 不可变版本 + SHA-256 | 增加"发布通道"（DEV/CANARY/PROD）与版本标签 |
| 发布记录 | `DeploymentTask` + `task_status_log` | 增加发布单/审批单实体，把"部署任务"聚合为一次发布 |
| 工厂侧权限 | `USER/OPS/ADMIN` + `userId` 归属 | 增加组织级 RBAC（用户—组织—角色） |
| 回滚 | 重新选择历史 `modelVersionId` 发起部署 | 增加"一键回滚到上一成功版本"接口与发布单关联 |

> 这里必须说清楚：仓库当前没有"工厂"实体。正确表述是"模型版本与部署任务原语已经支持多工厂治理，组织维度是下一阶段扩展点"，而不是宣称已经内置多工厂多租户。

#### 关键控制点

1. **版本不可变**：`ModelVersion` 一旦上传即绑定 `fileSha256`，同名版本不会覆盖内容，回滚时可精确指向历史文件。
2. **发布可追溯**：每次部署都有 `userId`、`modelVersionId`、`target`、`inferCommand`、`status`、`errorMessage` 和时间戳。
3. **失败可回放**：DLQ 保存原始 `payloadJson`，人工重放会重建消息并生成新的 `requestId`，避免重复消费。
4. **权限分层**：普通算法工程师只能操作自己的模型与任务；OPS/ADMIN 才能进入用户管理与审计页面。

#### 可观测指标

- 各工厂/目标的部署成功率：`sum by (status) (rate(modelforge_async_tasks_completed_total{task_type="DEPLOYMENT"}[30m]))`
- 失败任务积压：`sum by (task_type) (modelforge_async_tasks_completed_total{status="FAILED"})`
- 死信捕获：`sum(rate(modelforge_dlq_messages_total{task_type="DEPLOYMENT"}[10m]))`
- 去重命中率：`sum(rate(modelforge_minio_dedup_hits_total[5m])) / clamp_min(sum(rate(modelforge_minio_uploads_total[5m])), 0.000001)`

#### 商业价值

- **降低停线风险**：版本、样本、时延、置信度、失败原因可追溯，异常时能快速判断是模型退化还是环境漂移；
- **降低分发成本**：同一模型文件在多个工厂复用，SHA-256 去重直接减少对象存储与跨厂传输；
- **把发布变成流程**：从"谁拷了哪个文件"变成"哪个版本、在哪个目标、由谁、经过什么门禁"。

#### 当前边界

- 当前部署执行是单目标 SSH，不是大规模边缘集群的灰度发布系统；
- 工厂网络隔离、断点续传、边缘侧离线缓存需要额外的边缘代理与同步协议；
- 多工厂组织模型、发布审批流需要按第 2 节扩展表落地。

---

### 场景三：智慧交通 / 安防路侧边缘设备模型量化压缩压测与上线门禁（Readiness Assessment）

#### 业务问题

路侧相机、雷达、边缘计算单元对模型的约束非常硬：

- 算力、功耗、内存有限，原始模型必须剪枝或量化；
- 压缩不能只看体积，必须同时看精度下降与推理时延；
- 新模型直接推到路口设备，一旦误检/漏检，影响的是交通秩序与安全；
- "我觉得这个模型没问题"不能作为上线依据，需要可复核的量化证据。

#### 平台落地链路

```text
基线模型版本（PTH/ONNX）
      │
      ├── 压缩实验：pruneRatio / quantType
      │       记录 originalSizeMb / compressedSizeMb / compressionRate
      │
      ├── 压缩前批量推理：accuracyBefore / latencyBeforeMs
      └── 压缩后批量推理：accuracyAfter / latencyAfterMs
               │
               ▼
        CompressionExperiment
        accuracyDrop / latencySpeedup / resultSummary
               │
               ▼
        POST /deployment-readiness/assess/model/{modelId}
        POST /deployment-readiness/assess/version/{modelVersionId}
               │
               ▼
        DeploymentReadinessRuleEngine
        score 100 分起扣，输出风险项 / 缺失项 / 建议 / 证据引用
```

`DeploymentReadinessRuleEngine` 的默认门禁阈值来自 `application-docker.yml`：

| 规则 | 默认值 | 扣分/影响 |
| --- | --- | --- |
| 批量推理成功率 | ≥ 0.95 | 低于阈值扣 20 分，HIGH |
| 平均推理时延 | ≤ 20 ms | 超出扣 10 分，MEDIUM |
| 平均置信度 | ≥ 0.80 | 低于阈值扣 10 分，MEDIUM |
| 压缩精度下降 | ≤ 0.03 | 超出扣 15 分，HIGH |
| 必须有 HXNN 版本 | true | 缺失扣 25 分，HIGH |
| 必须有成功批量推理 | true | 缺失扣 25 分，HIGH |
| 最新转换失败 | — | 扣 20 分，HIGH |
| 最新部署失败 | — | 扣 15 分，HIGH |

最终结论：

- `score >= 80` 且无 HIGH 风险 → **READY**，可进入人工确认或下一步部署；
- `score >= 60` → **CAUTION**，允许继续评估，但必须处理剩余风险；
- 其余 → **NOT_READY**，阻断上线，先修复关键缺失项。

#### 关键控制点

1. **量化/剪枝不是"感觉"**：压缩实验强制记录压缩前后体积、精度、时延，形成可比较的实验对象。
2. **门禁不是单点判断**：Readiness 同时检查版本格式、转换结果、批量推理、部署结果、压缩实验，任何一项缺失都会进入 `missingItems`。
3. **证据链可复核**：报告返回 `evidenceRefs`，例如 `conversionTaskId=...`、`batchTaskId=...`、`accuracyDrop=...`，评审时可以回到原始任务。
4. **结论可分级**：READY / CAUTION / NOT_READY 对应不同的发布动作，避免"一刀切"阻塞所有迭代。

#### 可观测指标

- 异步任务 P95 时延（转换与部署）：`histogram_quantile(0.95, sum by (le, task_type) (rate(modelforge_async_task_duration_seconds_bucket[5m])))`
- 任务失败分布：`sum by (status, task_type) (modelforge_async_tasks_completed_total)`
- HTTP 提交 QPS：`sum(rate(http_server_requests_seconds_count{uri=~"/deployment-readiness/.*"}[5m]))`
- JVM 堆压力（批量压测与报告生成期间）：`sum by (id) (jvm_memory_used_bytes{area="heap"})`

#### 商业价值

把"模型压缩—压测—上线"从个人经验变成组织门禁：

- 减少因压缩过度导致的误检/漏检事故；
- 让算法团队与运维团队用同一份报告对话，减少"模型没问题，是环境问题"的扯皮；
- 压缩带来的带宽、功耗、硬件成本下降可以被量化（压缩率、时延加速比、精度损失）；
- 对路侧设备这种"上线容易、回滚困难"的场景，门禁本身就是风险控制产品。

#### 当前边界

- Readiness 是规则引擎 + 证据聚合，不是自动学习的最优发布策略；
- 精度指标依赖批量推理返回的置信度/标注对比，当前仓库未内置完整标注平台；
- 真实路侧设备的长期漂移监控（数据分布变化、夜间/雨天场景）需要额外的数据闭环。

---

### 场景四：多算法团队异构算力共享与大权重资产 SHA-256 去重与审计合规治理

#### 业务问题

多个算法团队共享一套 NPU/GPU/CPU 异构算力时，常见问题不是"没有机器"，而是：

- 每个团队重复上传同一份基础模型/预训练权重，存储成本快速膨胀；
- 大文件上传占满带宽，转换任务与推理任务互相挤占；
- 谁在什么时候调用了哪块算力、跑了什么任务、失败了几次，缺少统一账本；
- 审计或合规检查时，无法证明"某个模型版本没有被篡改"。

#### 平台落地链路

**（1）SHA-256 内容寻址与去重**

`MinioStorageService.uploadContentAddressed` 的行为：

```text
payload ──SHA-256──> <prefix>/<sha256><ext>
                         │
                         ├── StatObject 已存在 → 跳过 putObject，标记 deduplicated=true
                         └── 不存在 → putObject 写入
```

对应指标：

- `modelforge_minio_uploads_total`：上传请求总数；
- `modelforge_minio_dedup_hits_total`：命中已存在对象、跳过物理写入的次数；
- 去重命中率：`sum(rate(dedup_hits[5m])) / clamp_min(sum(rate(uploads[5m])), 1e-6)`。

仓库基准报告中的实测结果：10 次 2 MB 的 `.pth` 上传，逻辑 20 MB、物理 2 MB，**节省 90%**；重复上传响应均值从冷写 172.73 ms 降到 82.88 ms。

**（2）异构算力与异步削峰**

- `compute.runtime.default-mode` 支持 `SIMULATED_CLUSTER` 等运行时模式，`ComputeRuntimeController` (`/runtimes`) 暴露运行时信息；
- 大模型转换与批量推理通过 RabbitMQ 异步化，HTTP 请求只负责提交与查询，避免长任务占满 Web 线程；
- `TaskIdempotencyService` 基于 Redis 做幂等，重复提交不会产生重复任务；
- `DistributedLockService` 基于 Redisson 保护 Watchdog 等后台任务，避免多实例重复执行。

**（3）RBAC 与审计账本**

`AuditLogAspect` 在带 `@AuditLog` 的方法上记录：

| 字段 | 含义 |
| --- | --- |
| `traceId` | 与日志 MDC 关联的链路 ID |
| `operatorId` / `operatorRole` | 操作者与角色 |
| `module` / `action` | 业务模块与动作 |
| `httpMethod` / `requestUri` | 请求方法与路径 |
| `clientIp` | 客户端 IP（支持 X-Forwarded-For） |
| `requestSummary` | 请求参数摘要，密码/secret/token/apiKey 自动脱敏 |
| `status` | SUCCESS / FAILED / DENIED |
| `latencyMs` | 方法执行耗时 |

审计切面 `@Order(1)` 先于 RBAC 切面 `@Order(2)`，因此**权限拒绝也会被记录为 DENIED**，而不是只留下一条 403 响应。

#### 关键控制点

1. **内容不可变**：对象键由 SHA-256 决定，同一内容天然只有一份；模型版本记录 `fileSha256`，可用于完整性校验。
2. **上传不重复写**：先 `StatObject` 再决定是否 `putObject`，大权重文件在团队间复用时显著降低存储与网络开销。
3. **任务可限流、可幂等**：Redis Lua 滑动窗口限流 + SETNX 幂等，避免一个团队刷爆共享算力。
4. **操作可审计**：成功、失败、越权三种结果都留痕；敏感字段脱敏后再入库。
5. **角色可治理**：ADMIN 管理用户与角色，OPS 可查审计，USER 只能操作自己的资产与任务。

#### 可观测指标

- 上传与去重吞吐：`sum(rate(modelforge_minio_uploads_total[5m]))`、`sum(rate(modelforge_minio_dedup_hits_total[5m]))`
- 去重命中率：`sum(rate(modelforge_minio_dedup_hits_total[5m])) / clamp_min(sum(rate(modelforge_minio_uploads_total[5m])), 0.000001)`
- 接口 QPS（识别异常刷接口）：`topk(10, sum by (method, uri) (rate(http_server_requests_seconds_count{uri!~"/actuator.*"}[5m])))`
- JVM 堆（大文件上传/解析期间）：`sum by (id) (jvm_memory_used_bytes{area="heap"})`

#### 商业价值

- **直接降低存储成本**：重复基础模型只存一份，基准场景节省 90% 物理空间；
- **降低共享算力冲突**：异步队列 + 限流 + 幂等，让多团队共享而不互相拖垮；
- **把合规变成默认能力**：模型指纹、操作者、角色、IP、结果、耗时自动沉淀，审计时不需要临时拼日志；
- **支撑内部结算**：任务与资产都有归属，未来可按团队统计算力消耗与存储占用。

#### 当前边界

- 当前没有独立的"团队/项目"实体，资产归属是 `userId`；按团队结算需要增加组织维度；
- MinIO 去重是对象级去重，不是块级去重/跨区域复制；
- 审计日志是应用层 AOP 记录，数据库直接变更、绕开应用的运维操作不在覆盖范围内。

---

### 场景五：AI Ops 运维副驾驶：面向一线运维的 NPU 故障知识库 RAG 排查与高危指令二次确认审批闭环

#### 业务问题

NPU 板端故障的典型特征：

- 报错信息晦涩，`stderr` 里可能同时出现驱动、权限、模型格式、输入解码多个线索；
- 资深运维的经验散落在聊天记录、Wiki、个人笔记里，新人排查靠猜；
- 大模型可以给出"看起来很对"的建议，但直接让 Agent 执行重启、删除、重新部署，风险不可控；
- 出事后需要回答"是谁让 Agent 执行了什么、依据是什么、有没有人确认"。

#### 平台落地链路

```text
一线运维描述现象 / 粘贴 stderr
        │
        ▼
AgentController POST /agent/chat
        │
        ▼
LangGraph4j 编排：意图识别 → 工具选择 → 槽位抽取 → 工具调用 → 回答
        │
        ├── RagAgentTool.searchKnowledge(...)      检索 NPU 运维知识库
        ├── NpuDiagnosisAgentTool.diagnose...      结合失败任务 stderr/stdout 给出根因候选
        ├── DeploymentTaskAgentTool               查询部署任务详情/失败列表
        ├── BatchInferenceAgentTool               汇总批量推理成功率、低置信度样本
        ├── ModelVersionAgentTool                 校验版本是否为 HXNN、是否可部署
        └── DeploymentReadinessAgentTool          读取上线就绪报告
        │
        ▼
风险分级（ToolRiskLevel）
        ├── READ_ONLY / ANALYSIS  → 直接执行
        ├── CREATE_TASK / DEPLOYMENT / DANGEROUS → 创建待确认记录
        └── DELETE → Agent 禁止执行
        │
        ▼
AgentConfirmationService
  PENDING ──用户确认──> CONFIRMED ──执行工具──> 结果写回
     │
     ├──用户取消──> CANCELED
     └──超过 5 分钟──> EXPIRED
        │
        ▼
Agent Trace + AuditLog（AGENT_SAFETY / CONFIRM_ACTION / CANCEL_ACTION）
```

#### 知识库 RAG 已落地能力

- 文档上传与解析：`DocumentController` (`/documents`)，支持 PDF（PDFBox）、Word（POI）等；
- 文档切分与向量化：`knowledge_document` / `knowledge_chunk`，`RagIndexService` 支持全量或单文档重建索引；
- 检索问答：`RagController` (`/rag`)、`RagConversationController` (`/rag/conversations`) 支持多轮会话；
- 回答带来源：`SourceVO` 返回文档与片段，便于运维核对依据；
- 诊断融合：`NpuDiagnosisAgentTool` 会把失败任务的 `errorMessage`、`stderr`、`stdout`、`inferCommand` 拼成检索 query，再与知识库结果合并成"可能原因 + 建议动作"。

#### 高危操作二次确认

`ToolRiskLevel` 的边界非常明确：

| 等级 | 行为 |
| --- | --- |
| `READ_ONLY` | 直接执行，例如查询任务、查模型版本 |
| `ANALYSIS` | 直接执行，例如生成诊断报告 |
| `CREATE_TASK` | 需要用户二次确认 |
| `DEPLOYMENT` | 需要用户二次确认 |
| `DANGEROUS` | 需要用户二次确认 |
| `DELETE` | Agent 禁止执行，必须去管理后台手动操作 |

确认记录包含 `confirmToken`、`toolName`、`riskLevel`、`argumentsJson`、`userMessage`、`expireTime`、`executeResult`；确认令牌 5 分钟过期，且只能由创建者本人确认。确认与取消都会写审计日志，Agent Trace 中也会留下 `SAFETY` 与 `TOOL` 步骤。

#### 关键控制点

1. **先检索、再回答**：知识库引用与任务日志同时进入诊断，降低"大模型凭空编造"的概率。
2. **只读优先**：`agent.readonly-mode` 默认开启，高风险工具必须走确认流程。
3. **确认令牌不可转发**：`confirmToken` 与 `userId` 绑定，别人拿到令牌也无法执行。
4. **过期即失效**：超过 5 分钟自动 `EXPIRED`，避免"昨天点了一半的确认"在今天生效。
5. **全链路可追溯**：`traceId` 串起 Agent 步骤、工具日志、审计日志与业务任务。

#### 可观测指标

- Agent 接口 QPS：`sum(rate(http_server_requests_seconds_count{uri=~"/agent/.*"}[5m]))`
- 任务失败与 DLQ：`sum by (task_type) (modelforge_async_tasks_completed_total{status="FAILED"})`、`sum(rate(modelforge_dlq_messages_total[10m]))`
- 僵尸任务恢复：`sum(rate(modelforge_watchdog_recovered_total[10m]))`，突增说明板端或消费者异常
- JVM 堆：RAG 索引重建期间观察 `jvm_memory_used_bytes{area="heap"}`

#### 商业价值

- **缩短 MTTR**：把"翻聊天记录 + 猜 + 试"变成"检索知识库 + 对齐任务日志 + 给出根因候选"；
- **沉淀组织经验**：老运维的排障经验进入知识库，新人可以直接复用；
- **控制 Agent 风险**：读操作自动化，写操作必须人确认，删除直接禁止；
- **满足审计要求**：谁提问、Agent 调用了什么工具、依据哪些文档、谁确认、执行结果如何，全链路留痕。

#### 当前边界

- 知识库按用户隔离（文档有 `userId`），跨团队共享需要公共知识库/组织维度；
- RAG 依赖外部 Embedding 服务（默认 OpenAI 兼容接口），离线环境需要替换为本地向量化；
- Agent 目前是"辅助诊断 + 受控执行"，不是完全自治的故障自愈系统；
- 高危操作的"审批"目前是创建者本人二次确认，尚不支持多级审批链。

---

## 3. 三角色日常协同工作流闭环

### 3.1 角色协同闭环图

```mermaid
flowchart TD
    subgraph USER["算法工程师 · USER"]
        U1["上传模型 PTH / ONNX / HXNN"]
        U2["创建 PTH→ONNX→HXNN 转换任务"]
        U3["SAR 单图验证 / 批量推理"]
        U4["量化剪枝实验与前后对比"]
        U5["发起 Readiness 评估"]
        U1 --> U2 --> U3
        U3 --> U4 --> U5
    end

    subgraph PLATFORM["ModelForge 平台能力层"]
        P1["SHA-256 内容寻址 + MinIO 去重"]
        P2["RabbitMQ 异步任务 + DB CAS 状态机"]
        P3["Readiness 规则引擎 + 风险证据链"]
        P4["三角色 RBAC + 审计日志"]
        P5["RAG 知识库 + Agent 工具编排"]
        P6["Prometheus 指标 + Grafana 大盘"]
    end

    subgraph OPS["NPU 运维工程师 · OPS"]
        O1["任务中心排障 / DLQ 人工重放"]
        O2["板端部署验证 / Watchdog 兜底"]
        O3["Agent 诊断 / 高危操作二次确认"]
    end

    subgraph ADMIN["平台管理员 · ADMIN"]
        A1["用户与角色管理"]
        A2["审计日志复核与合规追溯"]
        A3["容量、告警与监控治理"]
    end

    U1 --> P1
    U2 --> P2
    U5 --> P3
    P2 --> P6
    P1 --> P6
    P3 -->|"READY"| O2
    P3 -->|"CAUTION / NOT_READY"| U4
    O1 --> P2
    O2 --> P2
    O3 --> P5
    P5 --> P4
    P1 --> A2
    P4 --> A2
    A1 --> P4
    A3 --> P6
    O2 -->|"部署成功/失败证据回写"| P3
    P2 -->|"DEAD_LETTER"| O1
    O1 -->|"重放回 QUEUED"| P2
```

### 3.2 一次完整发布的时间线

```mermaid
sequenceDiagram
    autonumber
    participant U as USER 算法工程师
    participant P as ModelForge 平台
    participant O as OPS 运维工程师
    participant A as ADMIN 平台管理员

    U->>P: 上传 PTH，计算 SHA-256 并写入 MinIO
    P-->>U: 返回 fileSha256 / objectKey / 是否去重命中
    U->>P: 创建 PTH→ONNX→HXNN 转换任务
    P->>P: RabbitMQ 异步执行，记录 stdout/stderr/exitCode
    P-->>U: 转换完成，生成 HXNN 版本
    U->>P: 批量推理 + 量化剪枝实验
    P-->>U: successRate / avgLatency / accuracyDrop / latencySpeedup
    U->>P: 发起 Readiness 评估
    P-->>U: READY / CAUTION / NOT_READY + 风险项 + 证据引用

    alt 结论为 READY
        U->>O: 提交上板验证
        O->>P: 选择 modelVersionId 执行部署任务
        P-->>O: SUCCESS / FAILED + 板端日志
        O->>P: 回写部署证据，重新评估
    else 存在 HIGH 风险或缺失项
        P-->>U: 返回 missingItems 与改进建议
        U->>P: 修复后重新转换 / 重新压测
    end

    O->>P: 查询失败任务 / DLQ 列表
    O->>P: 人工重放死信任务
    P-->>O: 新 requestId，任务重新 QUEUED
    O->>P: Agent 诊断 stderr，检索知识库
    P-->>O: 根因候选 + 知识库来源 + 建议动作
    O->>P: 对高危工具发起确认
    P-->>O: 5 分钟内确认后执行，写审计与 Trace

    A->>P: 复核审计日志 / 调整用户角色
    P-->>A: operatorRole / traceId / status / latencyMs
```

### 3.3 职责分工

| 阶段 | USER | OPS | ADMIN |
| --- | --- | --- | --- |
| 模型准备 | 上传、转换、版本命名 | 提供板端兼容性反馈 | 维护算力与存储配额 |
| 效果验证 | 批量推理、压缩实验、Readiness | 协助板端环境验证 | 查看平台整体成功率 |
| 上线发布 | 提交 READY 版本 | 执行部署、处理失败、DLQ 重放 | 监督发布合规性 |
| 故障处理 | 判断模型侧问题 | 看板端日志、Agent 诊断、确认高危操作 | 审计追责、权限调整 |
| 持续治理 | 迭代模型版本 | 沉淀知识库、优化排障路径 | 监控容量、审计与角色治理 |

---

## 4. 监控与可观测性落地

### 4.1 Prometheus 抓取配置

`npu-inference-platform-backend/docker/prometheus.yml` 的核心配置：

```yaml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: 'modelforge-backend'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['backend:8080', 'host.docker.internal:8080']
```

两个 target 分别覆盖：

- `backend:8080`：`docker-compose.full.yml` 中的后端容器；
- `host.docker.internal:8080`：本机 IDEA / `mvn spring-boot:run` 启动的后端。

前提是后端已暴露 Prometheus 端点。`application-docker.yml` 与 `application-dev.yml` 均已配置：

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
```

### 4.2 Grafana Dashboard 面板

`grafana-dashboard.json`（`schemaVersion: 38`，标题 `ModelForge NPU Inference & Ops Overview`）包含 8 个面板：

| # | 面板 | PromQL | 用途 |
| --- | --- | --- | --- |
| 1 | Async Task Submission Rate | `sum by (task_type) (rate(modelforge_async_tasks_submitted_total[5m]))` | 观察转换/部署提交是否突增或停滞 |
| 2 | Completion Status Distribution | `sum by (status, task_type) (modelforge_async_tasks_completed_total)` | 识别失败集中在哪类任务 |
| 3 | P95 / P50 / AVG Duration | `histogram_quantile(0.95, sum by (le, task_type) (rate(modelforge_async_task_duration_seconds_bucket[5m])))` 等 | 判断转换/部署是否变慢 |
| 4 | MinIO Upload & Dedup Hits | `sum(rate(modelforge_minio_uploads_total[5m]))`、`sum(rate(modelforge_minio_dedup_hits_total[5m]))` | 观察上传吞吐与去重效果 |
| 5 | SHA-256 Dedup Hit Ratio | `dedup_hits / clamp_min(uploads, 1e-6)` | 单值展示存储复用率 |
| 6 | DLQ / Replay / Watchdog | `sum(rate(modelforge_dlq_messages_total[5m]))` 等 3 条 | 发现消息积压、死信与僵尸任务 |
| 7 | HTTP API QPS by Route | `topk(10, sum by (method, uri) (rate(http_server_requests_seconds_count{uri!~"/actuator.*"}[5m])))` | 定位异常流量与热点接口 |
| 8 | JVM Heap Memory Used | `sum by (id) (jvm_memory_used_bytes{area="heap"})` | 观察批量转换/RAG 索引期堆压力 |

> P95 面板说明：`histogram_quantile` 依赖 Micrometer 输出 `_bucket` 序列。若部署环境未开启 Timer 直方图，P95 曲线可能为空，此时面板中的 AVG 曲线仍可用。建议在需要严格 P95 的环境中开启：
> `management.metrics.distribution.percentiles-histogram.modelforge_async_task_duration_seconds=true`，并按 SLO 配置 bucket（例如 10ms、20ms、50ms、100ms、500ms、1s、5s、30s、60s、300s）。

### 4.3 建议告警规则

| 告警 | 表达式 | 建议阈值 | 含义 |
| --- | --- | --- | --- |
| DLQ 持续捕获 | `sum(rate(modelforge_dlq_messages_total[5m]))` | `> 0` 持续 10m | 消费端持续失败，需排查 |
| Watchdog 频繁恢复 | `sum(increase(modelforge_watchdog_recovered_total[10m]))` | `> 0` | 存在卡死任务，检查板端/消费者 |
| 任务 P95 超门禁 | `histogram_quantile(0.95, sum by (le) (rate(modelforge_async_task_duration_seconds_bucket[5m])))` | `> 20ms` 持续 15m | 推理/转换退化 |
| 去重率过低 | `sum(rate(modelforge_minio_dedup_hits_total[1h])) / clamp_min(sum(rate(modelforge_minio_uploads_total[1h])), 1e-6)` | `< 0.2` | 模型文件变化过频或去重未生效 |
| JVM 堆高位 | `sum(jvm_memory_used_bytes{area="heap"}) / sum(jvm_memory_max_bytes{area="heap"} > 0)` | `> 0.85` 持续 10m | 存在 OOM 风险 |
| HTTP 5xx | `sum(rate(http_server_requests_seconds_count{status=~"5.."}[5m]))` | `> 0.5` | 接口异常 |

### 4.4 快速启动

```bash
# 1. 启动后端（示例：完整 compose）
docker compose -f docker-compose.full.yml --env-file .env up --build -d

# 2. 启动 Prometheus（在 backend 目录执行，挂载新建的配置文件）
docker run -d --name modelforge-prometheus \
  -p 9090:9090 \
  -v "$(pwd)/docker/prometheus.yml:/etc/prometheus/prometheus.yml:ro" \
  prom/prometheus:v2.54.1

# 3. 启动 Grafana
docker run -d --name modelforge-grafana \
  -p 3001:3000 \
  -e GF_SECURITY_ADMIN_PASSWORD=admin \
  grafana/grafana:10.4.2
```

然后在 Grafana 中导入 `docker/grafana-dashboard.json`，选择 Prometheus 数据源即可。

> Linux 环境下 `host.docker.internal` 默认不可解析。若后端跑在宿主机，可将 target 改为宿主机网桥地址（例如 `172.17.0.1:8080`），或在启动 Prometheus 时增加 `--add-host=host.docker.internal:host-gateway`。

---

## 5. 一分钟面试"应用场景 + 商业价值"标准口述稿

> 建议语速：约 55–60 秒。可按面试节奏删减最后一句。

"ModelForge 是一个面向企业 NPU 和异构算力的模型推理与运维平台。它把算法团队的 PTH、ONNX 模型，通过 RabbitMQ 异步转换成板端可执行的 HXNN，再用 SHA-256 内容寻址存进 MinIO，重复的模型文件自动去重。上线前，平台用批量推理、量化剪枝实验和 Readiness 规则引擎做门禁，默认要求成功率 95%、平均时延 20 毫秒、置信度 0.8、精度下降不超过 3 个百分点，只有 READY 才允许上板，CAUTION 要人工复核，NOT_READY 直接阻断。运行期用死信重放和 Watchdog 兜底，Prometheus 加 Grafana 监控任务时延、失败分布、DLQ 和去重命中率。面向运维，平台还提供 RAG 知识库和 Agent 诊断，高危操作必须二次确认并写审计日志。它的商业价值是把模型上线从人工 SSH 排障变成一条可审计、可回滚、可度量的流水线，降低边缘模型分发成本、停线风险和合规成本。"

### 5.1 面试官追问速答

| 追问 | 回答要点 |
| --- | --- |
| 这和普通模型管理平台有什么区别？ | 不只是存模型：有 PTH→ONNX→HXNN 转换、板端 SSH 推理、批量压测、Readiness 门禁、死信/看门狗、RAG 运维闭环 |
| 怎么证明不是"玩具"？ | 真实压测：Redis 热点读 2053 QPS、异步链路 54/54 成功、MinIO 10 次 2MB 上传节省 90% 物理空间；指标可在 `/actuator/prometheus` 核验 |
| 最难的点是什么？ | 异步任务的一致性：RabbitMQ + DB CAS + 幂等 + 死信 + Watchdog，保证任务不丢、不重复、不永久卡死 |
| 安全怎么保证？ | 三角色 RBAC、数据按 userId 归属、审计日志脱敏、Agent 只读优先、写操作二次确认、DELETE 禁止 |
| 如果要做多工厂？ | 现有 ModelVersion + DeploymentTask 原语可直接复用，扩展 org/factory 维度、发布单与组织级 RBAC 即可，不推翻现有架构 |

---

## 6. 当前边界与演进建议

| 方向 | 当前状态 | 下一步 |
| --- | --- | --- |
| 多工厂/多租户 | 以 `userId` 归属为主 | 增加组织、工厂、产线维度与组织级 RBAC |
| 边缘集群调度 | 单目标 SSH 执行 | 增加边缘代理、任务分片、灰度发布与断点续传 |
| 模型监控 | 任务级成功率/时延/置信度 | 增加数据漂移、场景维度（昼夜/天气）监控 |
| Agent 审批 | 创建者本人二次确认 | 增加多级审批链、角色阈值与审批 SLA |
| 存储治理 | 对象级 SHA-256 去重 | 增加生命周期策略、冷热分层、跨区域复制 |
| 可观测性 | 业务指标 + JVM/HTTP | 增加 Trace 链路、告警路由、SLO 看板 |

> 结论：ModelForge 的竞争力不在"又一个模型仓库"，而在于把**模型转换、边缘推理、上线门禁、资产去重、审计合规、AI 运维**串成一条可验证的闭环。上述五个场景都可以用当前仓库的真实能力做 Demo，扩展点也已经在架构上留好。
