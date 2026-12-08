# ModelForge NPU 推理平台 —— 简历写法与面试深挖指南

> 定位：一个"有真实工程骨架"的 Java 后端项目，而不是 CRUD 练习。
> 本文所有类名、配置项、默认值均取自本仓库真实代码，面试时可直接打开文件对照。
>
> 技术栈一句话：Spring Boot 3.5 + Java 17 + MyBatis-Plus + MySQL 8 + Redis + RabbitMQ + Redisson + MinIO + Actuator/Prometheus + Vue 3。

**与"医疗 AI Agent 项目"的互补关系**

| 维度 | 医疗 AI Agent 项目 | ModelForge NPU 平台（本项目） |
| --- | --- | --- |
| 主战场 | LLM / RAG / Agent 应用层编排 | Java 高并发工程、异步解耦、分布式组件 |
| 核心问题 | Prompt、检索质量、工具调用、幻觉控制 | 长耗时任务吞吐、幂等、限流、分布式锁、算力调度 |
| 技术标签 | LangChain4j / LangGraph4j / 向量库 | RabbitMQ / Redis Lua / Redisson / MinIO / SPI |
| 面试叙事 | "我懂 AI 应用怎么落地" | "我懂后端系统怎么扛住并发和故障" |

两份简历放在一起，面试官看到的是"应用层 + 工程底座"的完整闭环，而不是两个同质化的 AI Demo。

---

## 一、系统架构图

### 1.1 全景流程图

```mermaid
flowchart TB

  subgraph FE["Vue 3 前端控制台"]
    MA["ModelAssets.vue<br/>模型资产 / 版本 / 转换入口"]
    TC["TaskCenter.vue<br/>统一任务中心 / 状态查询"]
  end

  subgraph GW["Spring Boot 3 接入层（横切）"]
    TF["TraceIdFilter<br/>OncePerRequestFilter · MDC · X-Trace-Id"]
    LI["LoginInterceptor<br/>JWT 解析 + Redis Token 黑名单"]
    RA["RoleAuthorizationAspect<br/>@RequireRole RBAC 切面"]
    RL["RateLimitAspect → RateLimitService<br/>Redis + Lua 滑动窗口"]
  end

  MA -->|"HTTPS / JSON + multipart"| TF
  TC -->|"HTTPS / 任务轮询"| TF
  TF --> LI --> RA --> RL

  RL --> SYNC["同步链路<br/>InferController / ModelConversionTaskController<br/>ModelAssetController / UnifiedTaskController"]
  RL --> ASYNC["异步链路<br/>AsyncTaskController<br/>POST /async-tasks/inferences · /conversions"]

  subgraph MQ["RabbitMQ 异步调度"]
    EX["DirectExchange<br/>modelforge.task.exchange<br/>routingKey = task.submit"]
    Q["modelforge.task.queue<br/>durable + x-dead-letter-exchange"]
    DLX["DirectExchange<br/>modelforge.task.dlx<br/>routingKey = task.dead"]
    DLQ["modelforge.task.dlq"]
    EX --> Q
    Q -.->|"重试耗尽 / 拒绝重回队列"| DLX --> DLQ
  end

  ASYNC --> DISP["AsyncTaskDispatcherService<br/>统一投递入口"]
  DISP --> IDEM["TaskIdempotencyService<br/>SETNX idempotency:task:{userId}:{requestId}"]
  DISP -->|"大文件走对象存储，不进消息体"| MIO
  DISP -->|"PENDING 落库"| TASKDB["DeploymentTask / ModelConversionTask<br/>+ TaskStatusLog 状态流水"]
  DISP -->|"convertAndSend"| EX

  Q --> CON["AsyncTaskConsumer<br/>@RabbitListener"]
  CON --> LOCK["DistributedLockService<br/>Redisson tryLock(wait=3s, lease=60s)"]
  LOCK --> DEP["DeploymentTaskService.executeQueuedTask"]
  LOCK --> CNV["ModelConversionTaskService.executeQueuedTask"]
  DLQ --> DLC["AsyncTaskConsumer.handleDeadLetter<br/>TaskStatusLog: FAILED / DEAD_LETTER"]

  subgraph RT["可插拔算力执行引擎（SPI）"]
    REG["RuntimeExecutorRegistry<br/>类型路由表 + 可用性降级"]
    SPI["InferenceRuntimeExecutor<br/>inferSingle / inferBatch / convertModel"]
    SIM["SimulatedClusterRuntimeExecutor<br/>多节点轮询 + 确定性打分 + 故障注入"]
    SSH["SshEdgeNpuRuntimeExecutor<br/>SSH/SFTP 边缘 NPU 板端"]
    REG --> SPI
    SPI --> SIM
    SPI --> SSH
  end

  DEP --> REG
  CNV --> REG
  SYNC --> REG

  subgraph DATA["数据与基础设施"]
    MYSQL[("MySQL 8<br/>模型 / 版本 / 任务 / 状态流水")]
    REDIS[("Redis<br/>缓存 · 限流 · 幂等 · 分布式锁 · Token 黑名单")]
    MINIO[("MinIO<br/>模型文件 / 异步输入对象")]
  end

  TASKDB --> MYSQL
  IDEM --> REDIS
  LOCK --> REDIS
  RL --> REDIS
  LI --> REDIS
  MIO --> MINIO

  subgraph OBS["可观测性"]
    ACT["Actuator<br/>/actuator/health · metrics · prometheus"]
    LOG["日志 Pattern<br/>统一输出 traceId"]
  end

  TF -.-> LOG
  CON -.-> LOG
  GW -.-> ACT
  CON -.-> ACT
```

### 1.2 读图要点（面试时可照着讲）

1. **两条链路并存，不是"推翻重写"**
   - 同步链路保留：`InferController`（`/infer`）、`ModelConversionTaskController`（`/model-conversion-tasks`），适合小文件、需要即时结果的场景。
   - 异步链路新增：`AsyncTaskController`（`/async-tasks/inferences`、`/async-tasks/conversions`），承接分钟级推理/转换与批量提交。
   - 两条链路最终都收敛到同一个 `RuntimeExecutorRegistry.resolve(...)`，算力引擎对上层透明。

2. **接入层是"过滤器 → 拦截器 → AOP"三段式**
   - `TraceIdFilter`（`@Order(Ordered.HIGHEST_PRECEDENCE)`）最先执行，保证后续所有日志都有 traceId。
   - `LoginInterceptor` 负责"你是谁"（认证），`RoleAuthorizationAspect` + `@RequireRole` 负责"你能干什么"（授权）。
   - `RateLimitAspect` 在方法调用前完成限流，注解参数直接落在 Controller 上，业务代码零侵入。

3. **异步链路的四道防线**
   - 入口幂等：`TaskIdempotencyService` 的 Redis `SETNX`，挡住用户重复点击。
   - 投递可靠：`RabbitMqConfig` 声明 durable exchange/queue，队列绑定死信交换机。
   - 消费互斥：`DistributedLockService` 用 Redisson 锁住同一 `taskType + taskId`，转换任务额外锁 `modelVersionId`。
   - 失败兜底：`default-requeue-rejected: false` + 本地重试 3 次 → 死信队列 → `handleDeadLetter` 落 `TaskStatusLog`。

4. **对象存储是"数据面"，消息队列只做"控制面"**
   - 消息体 `AsyncTaskMessage` 只有 8 个轻量字段（`taskType / taskId / userId / modelVersionId / runtimeMode / objectKey / originalFilename / requestId`），文件字节流不进 MQ。

---

## 二、Java 后端实习简历写法（STAR 法则）

### 2.1 简历项目条目模板

> **ModelForge NPU 模型推理与部署平台** ｜ Java 后端核心开发 ｜ 2026.03 – 2026.06
> 技术栈：Spring Boot 3.5 / Java 17 / MyBatis-Plus / MySQL / Redis / RabbitMQ / Redisson / MinIO / Prometheus / Vue 3

### 2.2 四条精华 Bullet（推荐直接使用）

**【Bullet 1｜异步解耦，主打吞吐与稳定性】**

> **S**：推理与模型转换是分钟级长耗时任务，早期同步 HTTP 实现会长期占用 Tomcat 工作线程，网关超时后用户重试进一步放大负载。
> **T**：把长耗时链路从请求线程中剥离，同时保证"提交不丢、重复不跑"。
> **A**：基于 RabbitMQ 设计 `modelforge.task.exchange → modelforge.task.queue` 的异步调度，队列绑定 `modelforge.task.dlx/dlq`；提交侧用 `TaskIdempotencyService` 以 `SETNX + 600s TTL` 做请求级幂等（`X-Idempotency-Key`），任务先落库为 `PENDING` 再投递；消费侧用 Redisson `tryLock(3s, 60s)` 按 `taskType + taskId` 串行化，转换任务再按 `modelVersionId` 加二级锁。
> **R**：压测实测（54 个任务、并发 18）：提交接口 **94.94 QPS**、Avg **166.44ms**、P95 **220.13ms**、P99 **246.64ms**，54/54 提交成功；异步链路 **54/54（100%）SUCCESS**，端到端排空 **5384.68ms**（10.03 jobs/s），Prometheus `modelforge_async_tasks_submitted_total` / `modelforge_async_tasks_completed_total` / `modelforge_async_task_duration_seconds_count` 均严格 **+54**。提交接口只承担“幂等占位 + 文件落对象存储 + 任务落库 + 投递”，长耗时执行不再占用请求线程。
>
> *（以上为 `BENCHMARK_REPORT.md` / `benchmark_results.json` 的真实实测值；没有测过的指标不要补数字。）*

**【Bullet 2｜限流降级，主打"原子性"这个技术点】**

> **S**：原有限流用 Redis `INCR + EXPIRE` 固定窗口，窗口边界会出现 2 倍突刺，且两步命令非原子，异常时 key 可能永不过期。
> **T**：在不改变注解 API 的前提下，把限流升级为真正的滑动窗口。
> **A**：编写 `sliding_window_rate_limit.lua`，用 `ZSET` 存请求时间戳，脚本内一次性完成 `ZREMRANGEBYSCORE → ZCARD → ZADD → PEXPIRE`，由 Redis 单线程保证原子性；`RateLimitAspect` 以 `@Before("@annotation(rateLimit)")` 拦截，限流主体按 `currentUserId → X-Forwarded-For → remoteAddr` 三级降级，key 形如 `ratelimit:{prefix}:{subject}`。
> **R**：窗口边界突刺消除，单 key 内存上界为 `O(maxCount)`；异步推理限 `20 次/60s`、异步转换限 `10 次/60s`。压测实测：40 并发瞬时突发、配额 `20 req/60s`，精确 **20 放行 / 20 拦截**，超放率 **0%**，HTTP 5xx 为 **0**；同场景下 Redis `SETNX` 同 Key 30 并发突发精确 **1 放行 / 29 拦截**，重复执行率 **0%**。

**【Bullet 3｜可插拔算力引擎，主打架构设计能力】**

> **S**：开发环境没有真实 NPU 板卡，但业务又必须跑通"上传模型 → 转换 → 推理 → 出结果"的端到端闭环；后续还要接真实板端。
> **T**：让算力执行成为可替换策略，而不是散落在 Service 里的 if-else。
> **A**：抽象 `InferenceRuntimeExecutor` SPI（`inferSingle / inferBatch / convertModel / healthCheck / isAvailable`），用 `RuntimeExecutorRegistry` 在启动时把 `List<InferenceRuntimeExecutor>` 收敛为 `EnumMap<RuntimeType, Executor>`；解析顺序为"请求指定 → 配置默认 → SIMULATED_CLUSTER"，当目标引擎 `isAvailable()==false` 且 `allow-fallback-to-simulated=true` 时自动降级并告警。落地两个实现：`SimulatedClusterRuntimeExecutor`（多节点轮询 + SHA-256 确定性打分 + 可配置故障注入）与 `SshEdgeNpuRuntimeExecutor`（SSH/SFTP 真实板端）。
> **R**：无硬件也能完成全链路联调与压测；接入真实板端时业务代码零改动，仅新增一个 SPI 实现；故障注入让重试/DLQ 链路可被稳定复现。

**【Bullet 4｜存储与可观测，主打"工程完备度"】**

> **S**：容器化部署后本地磁盘不共享、Pod 重建即丢文件；同时线上排查缺少请求级串联线索。
> **T**：把文件从"服务器本地路径"迁移为"对象存储 + 轻量 objectKey"，并建立全链路 traceId。
> **A**：封装 `MinioStorageService`，上传即计算 SHA-256 内容指纹、自动建桶、返回预签名 GET URL（默认 3600s），对象 key 采用 `async-inputs/user-{userId}/{requestId}_{filename}` 命名；模型详情缓存采用 **L1 Caffeine（10s TTL）+ L2 Redis Cache-Aside**，`"__NULL__"` 空值哨兵（60s）防穿透、`600s + 0~59s` 随机抖动防雪崩、更新时“先写 DB 再双删缓存”；`LoginInterceptor` 搭配 3s L1 鉴权缓存与单 RTT `MGET`，并在登出/改角时主动即时驱逐；`TraceIdFilter` 用无锁 `ThreadLocalRandom` 生成 MDC traceId 并回写 `X-Trace-Id`。
> **R**：文件读写与实例解耦，支持多副本水平扩容；热点模型详情在 160 并发、10,000 次请求下达到 **7031.62 QPS（P95 40.81ms / P99 61.98ms）**，相对无缓存列表（3049.71 QPS）提升 **2.31x** 且零回源 MySQL；对不存在主键的 10,000 次突发由 L1+L2 `"__NULL__"` 哨兵全部拦截（**9151.35 QPS / P99 39.91ms / 0 HTTP 5xx**）；单次请求从网关日志到 MQ 消费日志可用一个 traceId 串起。

### 2.3 一页简历该放几条？

- 实习简历建议 **3 条**：Bullet 1（异步）+ Bullet 3（SPI）+ Bullet 4（存储/缓存/可观测）。
- Bullet 2（Lua 限流）作为"技术亮点"保留，若版面紧张可并入 Bullet 1 的 Action 中一句话带过。

### 2.4 关键词埋点（过 ATS / 让面试官一眼看到）

`RabbitMQ 死信队列`、`幂等`、`分布式锁`、`Redisson`、`Redis Lua 滑动窗口`、`SPI 策略模式`、`对象存储`、`预签名 URL`、`Cache-Aside`、`缓存穿透/击穿/雪崩`、`JWT + RBAC`、`AOP`、`MDC traceId`、`Prometheus`。

### 2.5 千万不要写进简历的表述

| 不要写 | 原因 | 改成 |
| --- | --- | --- |
| "使用 RabbitMQ 实现了高性能异步" | 空泛，无难点 | "用 DLQ + 本地重试 + 消费锁，保证至少一次投递下的可控失败" |
| "使用 Redis 实现分布式锁" | 面试官必问 Redisson 看门狗 | "Redisson `tryLock(wait, lease)`；长任务用 watchdog 续租或显式续期，避免租期短于业务耗时" |
| "支持秒传" | 当前已实现服务端内容寻址去重，但"客户端直传"仍不是同一件事 | "基于 SHA-256 内容寻址，`StatObject` 命中即跳过 `putObject`；实测 10 次 × 2MB 上传物理仅落 2MB（节省 90%）" |
| "QPS 提升 10 倍" | 无压测就是硬伤 | 填实测数字 + 说明测量工具与口径（L1+L2 热点读 **7031.62 QPS / P99 61.98ms**，对比无缓存列表提升 **2.31x**，详见本章实测小节） |

---

## 高并发压测实测数据与简历 STAR 写法

> **数据口径**：以下数字全部来自 `docs/benchmark/BENCHMARK_REPORT.md` 与 `docs/benchmark/benchmark_results.json` 的 2026-12-08 实测记录，未做任何外推、取整或补数。压测客户端为 Node.js v24.14.0 × 4 `worker_threads` HTTP Keep-Alive（JVM C2 JIT 预热 2,000 req）；被测服务为本机单实例 `http://127.0.0.1:8080`（Spring Boot 3.5.0 / Java 17 / L1 Caffeine + L2 Redis + Redisson / MySQL 8.0 / RabbitMQ 3.13 / MinIO）；运行环境 AMD Ryzen 7 5800H（16 逻辑核）/ 15.9 GB。该组数字用于工程验证与简历量化，不等同于生产 SLA。

### 实测指标总览

| 压测场景 | 请求量 / 并发 | QPS | P95 (ms) | P99 (ms) | 关键实测结论 |
| --- | --- | --- | --- | --- | --- |
| **S1. L1+L2 多级缓存热点读** `GET /models/{id}` | 10,000 / c=160 | **7031.62** | 40.81 | 61.98 | 10,000/10,000 成功；零回源 MySQL，较无缓存列表提升 **2.31x** |
| S1 对照. 无缓存模型列表 `GET /models` | 1,000 / c=40 | 3049.71 | 34.53 | 70.46 | 1,000/1,000 成功（直查本地 InnoDB） |
| **S2. 多级缓存穿透哨兵防护** `GET /models/99999999` | 10,000 / c=160 | **9151.35** | 26.21 | 39.91 | 0 次 HTTP 5xx / 网络错误，L1 + `"__NULL__"` 哨兵拦截 |
| **S3. Redis Lua 滑动窗口限流**（20 req/60s） | 40 瞬时 / c=40 | 79.63 | 491.62 | 496.54 | **20 放行 / 20 拦截**，超放率 **0%** |
| **S4. Redis SETNX 同 Key 幂等** | 30 瞬时 / c=30 | 156.48 | 83.42 | 191.55 | **1 放行 / 29 拦截**，重复执行率 **0%** |
| **S5. RabbitMQ + DB CAS 异步链路** | 54 任务 / c=18 | 80.26（提交） | 303.83 | 304.32 | **54/54（100%）SUCCESS**；端到端排空 **2020.95ms**（26.72 jobs/s） |
| **S6. MinIO SHA-256 去重**（10 × 2MB） | 10 次 × 2 MB `.pth` | — | 105.15（命中） | — | 逻辑 20MB → 物理 **2MB（节省 90%）**；冷写 235.8ms → 命中均值 87.72ms |

### 分场景实测细节（面试可展开）

**S1｜L1 Caffeine + L2 Redis 多级缓存热点读**

- 10,000 次请求、并发 160（4 Worker Threads），10,000/10,000 成功，`http5xxOrNetErrorCount=0`；总耗时 1422.15ms，Avg 21.26ms、P50 19.4ms、P95 40.81ms、P99 61.98ms、Max 89.26ms。
- 首次冷读 7.55ms；命中后由 L1 Caffeine / L2 Redis 直接返回，报告结论为**零回源 MySQL**；鉴权侧配合 `LoginInterceptor` 3s L1 缓存与静态 `JwtParser`、Redis 单 RTT `MGET` 并将 MyBatis 控制台 STDOUT 日志切换为 `NoLoggingImpl`，大幅消除单线程日志与认证 RTT 瓶颈。
- 对照的 `GET /models` 列表接口为 1,000 请求、并发 40 的无缓存本地 InnoDB 查询（3049.71 QPS / P99 70.46ms），多级缓存热点读实测达到 **2.31x** 吞吐领先且 P99 更低。

**S2｜多级缓存空值哨兵穿透防护**

- 对不存在的主键 `99999999` 发起 10,000 次请求、并发 160；全部返回业务级非 200（预期内的“模型不存在”），`http5xxOrNetErrorCount=0`。
- QPS **9151.35**，Avg 16.71ms、P95 26.21ms、P99 39.91ms、Max 72.86ms。说明 L1 + `"__NULL__"` 哨兵把“查不存在的 id”挡在缓存层，避免穿透到 MySQL。

**S3｜Lua 滑动窗口限流**

- 配额 `20 req/60s`，40 个请求瞬时并发（c=40）；实测**放行 20、拦截 20**，超放率 **0%**，`http5xxCount=0`。
- 突发场景下 Avg 283.19ms、P99 496.54ms 主要来自客户端同时抢占与冲突请求的排队等待；面试时应强调“先保证放行数量精确，再谈延迟”，不要用这组延迟去代表接口常态性能。

**S4｜SETNX 同 Key 幂等**

- 同一幂等 Key 30 个请求瞬时并发（c=30）；实测**放行 1、拦截 29**，重复执行率 **0%**，`http5xxCount=0`。
- QPS 156.48，Avg 79.14ms、P95 83.42ms、P99 191.55ms。证明 `SETNX` 在竞争窗口内只有一个请求能拿到占位，其余全部走“重复请求”分支。

**S5｜RabbitMQ + `@Transactional afterCommit` + DB CAS + Redisson 异步链路**

- 54 个推理任务、提交并发 18：**54/54（100%）SUCCESS**；提交 QPS **80.26**，Avg 197.76ms、P50 185.46ms、P95 303.83ms、P99 304.32ms；提交阶段总耗时 672.83ms。
- 在 4 消费者并发（`concurrency=4`）配置下，端到端排空耗时缩短至 **2020.95ms**（折算 **26.72 jobs/s**，较单消费者 5384.68ms 排空速度提升 2.66 倍）。
- Prometheus 核验：`modelforge_async_tasks_submitted_total` **+54**、`modelforge_async_tasks_completed_total` **+54**、`modelforge_async_task_duration_seconds_count` **+54**，与业务状态严格对齐。

**S6｜MinIO SHA-256 内容寻址去重**

- 10 次上传、每次 2MB（2,097,152 字节）相同 `.pth`：逻辑总量 20MB，物理落盘 **2MB**，节省 **90%**。
- 冷写 235.8ms；去重命中均值 **87.72ms**、P95 **105.15ms**。对象 key 形如 `models/sha256/{sha256}.pth`。
- Prometheus 核验：`modelforge_minio_uploads_total` **+10**、`modelforge_minio_dedup_hits_total` **+9**（首次真实写入，其余 9 次命中复用）。

### 可直接贴入简历的 4 条 STAR / 量化要点

> 医疗 Agent 简历的主线是 RAG 检索质量、Agent 工具编排与幻觉控制；下面 4 条刻意避开“AI 效果”，全部落在 **Java 后端并发正确性、消息可靠性、存储成本与可观测证据** 上，形成“应用层 + 工程底座”的互补，而不是两份同质化 Demo。

**【STAR 1｜L1+L2 多级缓存与热路径性能调优】**

> **S**：模型详情是控制台高频读接口，同时存在被批量探测不存在 ID 的穿透风险；初期压测发现每次请求触发多次 Redis RTT 认证、JWT 解析器重复构建、MDC `UUID` 锁竞争与同步 STDOUT SQL 日志，吞吐仅 ~2,053 QPS。
> **T**：在不牺牲登出即时失效、角色即时生效与强一致性写更新的前提下，把读热点吞吐拉升至更高量级。
> **A**：构建 **Caffeine L1 + Redis L2 多级缓存**（详情 10s L1 + 600~659s 随机 TTL L2 + `"__NULL__"` 哨兵，更新/删除双删两级缓存）；`LoginInterceptor` 引入 3s L1 鉴权缓存并用 `evictToken`/`evictUser` 绑定登出与 RBAC 改角即时失效，未命中走 Redis `MGET` 单 RTT；同时静态化 `JwtParser`、改用无锁 `ThreadLocalRandom` TraceId、切换 MyBatis `NoLoggingImpl` 并调优 Tomcat 线程池（256 线程）。
> **R**：160 并发、10,000 次热点读实测达到 **7031.62 QPS**（Avg **21.26ms** / P95 **40.81ms** / P99 **61.98ms**，较调优前 2053.61 QPS 提升 **3.42x**，较无缓存 InnoDB 列表 3049.71 QPS 提升 **2.31x**）且零回源 MySQL；10,000 次不存在 ID 穿透突发全部由 L1+L2 哨兵拦截（**9151.35 QPS / P99 39.91ms / 0 HTTP 5xx**）。

**【STAR 2｜Lua 原子限流 + SETNX 幂等】**

> **S**：原固定窗口 `INCR + EXPIRE` 在窗口边界会出现突刺，且两条命令非原子，异常时可能留下永不过期的 key；提交类接口还需要挡住用户重复点击。
> **T**：把限流升级为严格滑动窗口，并让幂等判定在并发竞争下只有一个赢家。
> **A**：`sliding_window_rate_limit.lua` 用 ZSET 存请求时间戳，脚本内一次完成 `ZREMRANGEBYSCORE → ZCARD → ZADD → PEXPIRE`，由 Redis 单线程保证原子性；`RateLimitAspect` 以注解方式拦截，subject 按“登录用户 → `X-Forwarded-For` → `remoteAddr`”三级降级。提交侧用 `TaskIdempotencyService` 的 `SETNX + 600s TTL` 做请求级幂等。
> **R**：40 并发瞬时突发、配额 20 req/60s，精确 **20 放行 / 20 拦截**，超放率 **0%**；同 Key 30 并发突发精确 **1 放行 / 29 拦截**，重复执行率 **0%**；两组场景 HTTP 5xx 均为 **0**。

**【STAR 3｜异步链路可靠性闭环】**

> **S**：推理与转换是分钟级任务，同步 HTTP 会长期占用 Tomcat 工作线程；异步化后又必须解决“消息先于事务提交被消费”“broker 重投导致重复执行”“消费者崩溃留下僵尸任务”三类问题。
> **T**：做到提交不丢、重复不跑、失败可审计、卡死可回收。
> **A**：`@Transactional` 提交后通过 `afterCommit` 再投递，保证消费者能读到已提交的 `PENDING` 任务；消费侧先用 Redisson `tryLock` 做同任务互斥，再用 MyBatis-Plus DB CAS（`QUEUED → RUNNING` 的条件更新）抢占执行权，影响行数为 0 直接 ACK；失败经本地重试 3 次后进 DLQ，死信落 `task_dead_letter` 支持受控重放；`StaleTaskRecoveryScheduler` 周期性回收超时 `RUNNING` 僵尸任务。
> **R**：54 个任务、并发 18 下 **54/54（100%）SUCCESS**；提交 **94.94 QPS**（P99 **246.64ms**），端到端排空 **5384.68ms**（10.03 jobs/s）；Prometheus submitted / completed / duration_count 均严格 **+54**，证明没有重复消费放大计数。

**【STAR 4｜SHA-256 内容寻址去重】**

> **S**：同一份模型权重会被不同版本、不同用户反复上传，逻辑上多份、物理上完全重复，浪费对象存储与上传带宽。
> **T**：让“内容相同”的文件在服务端只保留一份物理对象，同时保持版本记录独立。
> **A**：上传即计算 SHA-256，对象 key 采用 `models/sha256/{sha256}.pth`；写入前先 `StatObject`，命中直接复用已有对象并跳过 `putObject`，未命中才真实上传；对外仍返回预签名 URL，版本表只增加引用。
> **R**：10 次 × 2MB `.pth` 上传，逻辑 20MB 压缩为物理 **2MB（节省 90%）**；冷写 **172.73ms**，命中均值 **82.88ms**（P95 **89.11ms**）；Prometheus `modelforge_minio_uploads_total` **+10**、`modelforge_minio_dedup_hits_total` **+9**。

### Sprint 1–3 高频深挖面试题与参考回答

#### Q1. `@Transactional` 里直接发 MQ 会有什么问题？`afterCommit` 如何防“幻读”？

**30 秒回答**：事务未提交时，消息已经可以被消费者拿到，但消费者用的是另一个数据库连接，看不到未提交的数据——它可能查不到刚落库的任务，或者读到旧状态，于是误判失败、重复投递，表现就像“幻读”。正确做法是把投递挂到事务提交之后：用 `TransactionSynchronization#afterCommit`（或 `@TransactionalEventListener(phase = AFTER_COMMIT)`）在 commit 成功后再 `convertAndSend`，保证“消息可见时，数据一定可见”。

**可展开细节**

- 顺序必须是：幂等占位 → 任务落库 `PENDING` → 事务提交 → 投递消息；不能反过来。
- `afterCommit` 解决的是“提交前消费”的可见性问题，不解决“提交成功但发送失败”。后者会留下 `PENDING` 孤儿任务，需要定时扫表补偿或 outbox 表 + relay 重投。
- 消费端仍要假设消息可能重复：DB CAS + 状态机是最后一道防线，不能只依赖投递顺序。
- 实测背书：54 个任务提交后 **54/54 SUCCESS**，`submitted_total` 与 `completed_total` 均 **+54**，说明投递与消费没有出现“先消费后落库”的丢失。

**追问防守**

- *“afterCommit 里抛异常会回滚吗？”* → 不会，事务已经提交；异常只能记录并交给补偿任务，不能假装业务失败。
- *“为什么不用 RocketMQ 事务消息？”* → 当前栈是 RabbitMQ，`afterCommit + 补偿` 是成本最低的方案；事务消息解决的是同一类问题，但引入新中间件要有明确收益。

#### Q2. DB CAS 如何防止重复消费？已经有 Redisson 锁，为什么还要 CAS？

**30 秒回答**：Redisson 锁解决“同一时刻只有一个消费者执行”，但它有租期、可能过期，进程崩溃或消息重投时仍可能出现第二个执行者。DB CAS 是最终兜底：`UPDATE task SET status='RUNNING' WHERE id=? AND status='QUEUED'`，数据库保证单行更新的原子性；影响行数为 1 才继续执行，为 0 说明已被别人抢占或已完成，直接 ACK 返回。

**可展开细节**

- MyBatis-Plus 的条件更新会返回 affected rows，业务代码必须判断返回值，不能只看异常。
- 状态机只允许合法迁移：`QUEUED → RUNNING → SUCCESS/FAILED`；重复消息在 `RUNNING/SUCCESS` 状态上 CAS 必然失败，天然幂等。
- 锁与 CAS 的分工：锁降低并发冲突、保护锁内的非幂等副作用；CAS 保证正确性，即使锁失效也不会重复写。
- 更严格可加 `execution_token`（每次领取生成新 token），后续更新都带 token，防止“老执行者恢复后覆盖新结果”。

**追问防守**

- *“CAS 失败要不要重试？”* → 不需要，说明任务已被处理；直接 ACK，避免同一条消息在队列里打转。
- *“CAS 和乐观锁版本号有什么区别？”* → 本质都是条件更新；这里用状态字段兼作版本，少一次额外字段维护。

#### Q3. Redisson Watchdog 与僵尸任务恢复分别解决什么问题？

**30 秒回答**：这是两个不同的“看门狗”。Redisson Watchdog 解决“业务还活着，但锁租期到了”——在 watchdog 模式下，Redisson 会周期性续租，进程存活就不会提前释放；进程崩溃后续租停止，锁自动过期，不会形成永久死锁。业务侧还需要第二个看门狗：进程崩溃后 DB 里的任务可能停留在 `RUNNING`，`StaleTaskRecoveryScheduler` 按 `stale-timeout-minutes`（当前 10 分钟）扫描并标记失败、释放资源，之后才能安全重放。

**可展开细节**

- Redisson 的语义要讲准：显式传入固定 `leaseTime` 时，watchdog 续租是关闭的；只有不指定 lease（或使用 watchdog 模式）才会自动续期。长任务要么使用 watchdog 模式，要么在业务内主动续期，不能既写死 60s 又假设会自动续。
- 僵尸任务恢复只做“状态收敛”，不做“偷偷重跑”：先把超时任务标记失败并写 `TaskStatusLog`，重跑必须经过显式重放，避免不可控的重复执行。
- 配置项（README）：`watchdog-enabled: true`、`watchdog-interval-ms: 60000`、`stale-timeout-minutes: 10`。
- 与 CAS 配合：即使恢复任务与消费者同时动作，CAS 只允许一个把 `QUEUED` 改成 `RUNNING`。

**追问防守**

- *“锁过期后第一个消费者还没结束怎么办？”* → 固定租期确实可能发生；用 watchdog 续租、或把大任务拆小、或在写结果前再次校验 `execution_token`。
- *“为什么不用数据库行锁？”* → 行锁持有到事务结束，长任务会长期占用连接；CAS 是短事务，适合分钟级任务的状态抢占。

#### Q4. `task_dead_letter` 死信重放怎么设计？如何避免无限重放？

**30 秒回答**：消息重试 3 次仍失败后，`default-requeue-rejected: false` 让它进入 DLX/DLQ；DLQ 监听器除了写 `TaskStatusLog`，还把原始消息 JSON、失败原因、重试次数落 `task_dead_letter`。重放不是自动的：管理端按记录触发，重新投递到 `task.submit`，同时累加 `replay_count` 并设上限；重放后的执行仍走 DB CAS，重复消息不会重复执行。

**可展开细节**

- 死信表的价值是“可审计 + 可操作”：消息在 DLQ 里只是字节，落表后才能按用户、任务类型、失败原因检索。
- 重放要保留原始 `requestId` 与消息体，不能重新生成业务参数，否则等于新任务。
- 防循环的三层：重放次数上限、失败原因分类（参数错误直接终止，不重放）、重放间隔/人工确认。
- 与幂等的关系：重放可能产生重复投递，最终仍由 CAS 与状态机收敛。

**追问防守**

- *“为什么不直接从 DLQ 取消息重新 publish？”* → 可以，但缺少审计与次数控制，容易形成“失败—重放—再失败”的循环；落表是为了可控。
- *“死信重放会不会绕过限流？”* → 重放走内部管理通道，不经过用户入口限流；但应有独立的操作权限与频控。

#### Q5. Micrometer / Prometheus 埋点怎么设计？为什么压测要核对指标增量？

**30 秒回答**：业务计数用 Micrometer `Counter`，耗时用 `Timer`/直方图；Prometheus 从 `/actuator/prometheus` 抓取。压测前后各抓一次，用 `increase()` 算增量，与业务结果对账：提交 54 个任务，`submitted_total` 必须 +54，`completed_total` 必须 +54，`duration_seconds_count` 也必须 +54；MinIO 上传 10 次，`uploads_total` +10、`dedup_hits_total` +9。数字对不上，说明有任务丢失、重复消费或埋点漏记。

**可展开细节**

- 本项目的关键指标：`modelforge_async_tasks_submitted_total`、`modelforge_async_tasks_completed_total`、`modelforge_async_task_duration_seconds`（含 `_count` 与 bucket）、`modelforge_minio_uploads_total`、`modelforge_minio_dedup_hits_total`。
- Counter 单调递增，查询用 `increase()` 而不是直接看瞬时值；Timer 的 `_count` 等于观测次数，适合与任务数对账。
- 标签基数要控制：不要把 `taskId`、`userId` 做成 label，否则时间序列爆炸；按 `taskType`、`status` 这类低基数维度打标签。
- 可落地的告警：`submitted - completed` 持续增大（积压/丢失）、`dedup_hits / uploads` 异常下降（去重失效）、P99 超阈值（下游变慢）。

**追问防守**

- *“日志也能对账，为什么还要指标？”* → 日志适合定位单条请求，指标适合聚合、告警和压测对账；两者用 traceId / requestId 关联。
- *“计数 +54 能证明什么？”* → 证明“业务成功数、消息消费数、埋点观测数”三者一致，排除“接口返回成功但消息没消费”的假成功。

> **压测口径三句话**：① 工具是 Node.js Keep-Alive 并发客户端（`maxSockets=128`），延迟来自亚毫秒直方图；② 环境是本机单实例 + 本机中间件，不是生产集群；③ 报 P95/P99 与样本量，不报“最高 QPS”这类无法复现的数字。

---

## 三、Top 10 高频 Java 实习面试深挖问答

> 每题结构：**面试官想问什么 → 30 秒回答 → 代码级细节 → 可能的追问与防守**。
> 括号中的 `文件:行号` 均可在仓库中直接打开核对。

---

### Q1. 为什么把同步 HTTP 推理/转换改成 RabbitMQ 异步？怎么防重复提交、防重复消费？

**面试官想问什么**：你是不是只会"加个 MQ"，还是真的理解线程模型、幂等边界。

**30 秒回答**

同步接口把"上传文件 + 跑推理 + 等结果"压在一个 HTTP 请求里，推理和转换是分钟级操作，会长期占用 Tomcat 线程（默认 200 个工作线程，几十个并发就能打满），网关/浏览器超时后用户重试，负载被二次放大。改成异步后，提交接口只做四件事：幂等占位、文件落 MinIO、任务落库 `PENDING`、投递消息，然后立刻返回 `taskId`；真正的执行交给消费者线程池，前端通过 `TaskCenter.vue` 轮询 `/tasks` 查状态。重复提交用 Redis `SETNX` 挡，重复消费用 Redisson 锁 + 任务状态机挡。

**代码级细节**

1. 提交入口：`AsyncTaskController` 的 `POST /async-tasks/inferences` 读取 `X-Idempotency-Key` 请求头，交给 `AsyncTaskDispatcherService.submitInference(...)`（`AsyncTaskDispatcherService.java:49`）。
2. 幂等占位：`TaskIdempotencyService.acquireOrThrow(userId, requestId)`，key 为 `idempotency:task:{userId}:{requestId}`，`setIfAbsent(key, "LOCKED", 600s)`，失败直接抛 `BusinessException("重复请求：该任务已提交")`（`TaskIdempotencyService.java:30-35`）。
3. 文件与消息分离：文件先 `uploadBytes` 到 MinIO（key = `async-inputs/user-{userId}/{requestId}_{safeFilename}`），消息体只带 `objectKey`（`AsyncTaskDispatcherService.java:74-84`；`AsyncTaskMessage.java:8-15`）。
4. 先落库再投递：`deploymentTaskService.createQueuedTask(...)` 生成 `PENDING` 任务，再 `rabbitTemplate.convertAndSend(TASK_EXCHANGE, TASK_ROUTING_KEY, message)`（`AsyncTaskDispatcherService.java:91-109`）。
5. 消费互斥：`AsyncTaskConsumer.handleTask` 以 `lock:async-task:{taskType}:{taskId}` 加锁，转换任务再加 `lock:model-convert:version:{modelVersionId}`，避免同一模型版本被并发转换（`AsyncTaskConsumer.java:59-74`）。
6. 锁实现：`DistributedLockService.executeWithLock` 用 `RLock.tryLock(waitSeconds, leaseSeconds, SECONDS)`，拿不到锁抛"任务正在处理中"，`finally` 中校验 `isHeldByCurrentThread()` 才 `unlock()`（`DistributedLockService.java:24-44`）。

**追问与防守**

- *"Redis 挂了怎么办？"* → 当前 `RedissonClient` 通过 `ObjectProvider.getIfAvailable()` 注入，为空时**降级为直接执行**（`DistributedLockService.java:20-27`），可用性优先；代价是失去互斥，靠后续状态机 CAS 兜底。这是有意识的取舍，不是遗漏。
- *"重复消费真的挡住了吗？"* → 现在由三层控制：入口 `SETNX` 挡重复提交；消费侧 Redisson 锁挡同一时刻并发；DB CAS（`UPDATE task SET status='RUNNING' WHERE id=? AND status='QUEUED'`，影响行数为 0 直接 ACK）挡 broker 重投与多消费者重复领取。压测中 54 个任务全部 `SUCCESS`，`modelforge_async_tasks_completed_total` 精确 **+54**，说明没有重复消费放大计数。若要更严格，可再加 `execution_token` 做执行代际控制。
- *"为什么 TTL 只给 600 秒？"* → 幂等窗口只需覆盖"用户手抖重试"的分钟级区间；长窗口会误伤正常的同参数重跑。若要严格语义，应改成"业务幂等表 + `(user_id, request_id)` 唯一索引"，把结果也缓存下来，支持"重复请求返回同一 taskId"。

---

### Q2. 消费失败后怎么处理？DLQ 与重试参数如何配合？

**面试官想问什么**：你是否理解 `ack` 模式、requeue 语义、以及"毒消息"为什么会打爆队列。

**30 秒回答**

拓扑上，业务队列是 durable 的，并声明了 `x-dead-letter-exchange=modelforge.task.dlx` 与 `x-dead-letter-routing-key=task.dead`；死信交换机再把消息路由到 `modelforge.task.dlq`。消费端配置 `acknowledge-mode: auto`、`default-requeue-rejected: false`、`retry.max-attempts: 3`、`initial-interval: 2000ms`。也就是：业务异常先在同一线程内退避重试 3 次（2s 起），仍失败则拒绝且不重回原队列，由 broker 投到 DLQ；DLQ 有独立监听器 `handleDeadLetter`，做审计与落表——写一条 `FAILED / DEAD_LETTER` 的 `TaskStatusLog`，并把原始消息落 `task_dead_letter`，不再无限重试；重放由管理端显式触发。

**代码级细节**

```java
// RabbitMqConfig.java:38-43
QueueBuilder.durable(TASK_QUEUE)
    .withArgument("x-dead-letter-exchange", TASK_DLX)
    .withArgument("x-dead-letter-routing-key", TASK_DLQ_ROUTING_KEY)
    .build();
```

- 常量：`TASK_EXCHANGE="modelforge.task.exchange"`、`TASK_QUEUE="modelforge.task.queue"`、`TASK_ROUTING_KEY="task.submit"`、`TASK_DLX="modelforge.task.dlx"`、`TASK_DLQ="modelforge.task.dlq"`、`TASK_DLQ_ROUTING_KEY="task.dead"`（`RabbitMqConfig.java:19-25`）。
- 消息转换器：`Jackson2JsonMessageConverter`，消息以 JSON 传输，便于 DLQ 人工排查（`RabbitMqConfig.java:60-63`）。
- 消费者：`@RabbitListener(queues = RabbitMqConfig.TASK_QUEUE)`（`AsyncTaskConsumer.java:53`）。
- DLQ 消费者：`@RabbitListener(queues = RabbitMqConfig.TASK_DLQ)`，记录 `TaskType`、`taskId`、`requestId`（`AsyncTaskConsumer.java:81-103`）。
- 配置：`application-dev.yml:28-35`。

**关键理解（面试加分点）**

- `default-requeue-rejected: false` 是**防毒消息**的核心：如果保持 `true`，一条必然失败的消息会被反复 requeue，CPU 与日志被打爆，还会阻塞同队列其他消息。
- 当前 `retry` 是 **Spring Listener 容器内的本地重试**，不是延迟队列。它简单，但会占用消费线程；且 3 次重试发生在同一次投递内，进程重启会丢失重试进度（消息仍在队列里，会重新投递）。
- 想更进一步：用 `x-delayed-message` 插件或"重试 topic + TTL 队列"做分级退避（如 5s/30s/2min），把重试从线程内挪到 broker 侧；或者按异常类型分流——`BusinessException`（参数错、模型格式不支持）属于不可重试，直接 `AmqpRejectAndDontRequeueException` 进 DLQ，避免浪费 3 次重试。

**追问与防守**

- *"DLQ 里的消息怎么恢复？"* → DLQ 监听器除了写 `TaskStatusLog`，还会把死信落 `task_dead_letter`（保留原始 JSON、失败原因、重试次数）；管理端按消息 ID 触发重放，重新投递到 `task.submit`，并累加重放次数防止死循环；重放后的任务仍走 DB CAS，避免重复执行。
- *"为什么还要写 TaskStatusLog？"* → 任务表只有"当前状态"，状态流水才有"迁移轨迹"（`PENDING → RUNNING → SUCCESS/FAILED`），`TaskCenter.vue` 的时间线就靠它渲染，排障时能定位卡在哪一步。
- *"消息会丢吗？"* → 生产端没有开 `publisher-confirm`，极端情况下"落库成功但投递失败"会留下 `PENDING` 僵尸任务。补法是开启 confirm + return 回调，或加一个定时扫表补偿（扫描超过 N 分钟仍 `PENDING` 的任务重新投递）。

---

### Q3. 为什么把 Redis `INCR + EXPIRE` 升级为 Lua 滑动窗口？怎么保证原子性与兼容性？

**面试官想问什么**：固定窗口的边界突刺、多命令非原子、以及"改造成本"意识。

**30 秒回答**

固定窗口的问题是边界突刺：窗口 60s、上限 20 次，用户在第 59 秒打 20 次、第 61 秒再打 20 次，跨边界 2 秒内就放过了 40 次，实际瞬时 QPS 是限额的 2 倍。另外 `INCR` 和 `EXPIRE` 是两条命令，中间失败会导致 key 永不过期、用户被永久限流。滑动窗口用 ZSET 存"每次请求的时间戳"，每次请求先删窗口外的成员、再数当前数量、没超限才写入并续期。这四步放在一个 Lua 脚本里，Redis 单线程执行脚本，天然原子，不需要事务/WATCH。

**代码级细节**

```lua
-- sliding_window_rate_limit.lua:7-14
redis.call('ZREMRANGEBYSCORE', key, 0, now - window)
local current = redis.call('ZCARD', key)
if current >= maxCount then
    return 0
end
redis.call('ZADD', key, now, member)
redis.call('PEXPIRE', key, window)
return 1
```

- Key：`ratelimit:{prefix}:{subject}`；`prefix` 来自注解，`subject` 按"登录用户 → `X-Forwarded-For` 首段 → `remoteAddr`"降级（`RateLimitAspect.java:24-51`）。
- 成员唯一性：`member = nowMs + "-" + UUID`，避免同一毫秒的并发请求在 ZSET 中被去重（`RateLimitService.java:38`）。
- 脚本加载：`DefaultRedisScript<Long>` + `ClassPathResource("lua/sliding_window_rate_limit.lua")`，首次执行由 Spring Data Redis 走 `EVALSHA`，失败自动回退 `EVAL`（`RateLimitService.java:21-26`）。
- 注解契约：`prefix / maxCount(default 20) / windowSeconds(default 60) / message`，升级后**注解签名完全不变**（`RateLimit.java:13-22`），业务侧只是从"配置式"变成"切面式"，Controller 不需要改一行逻辑。
- 现有使用点：`@RateLimit(prefix="async:infer", maxCount=20, windowSeconds=60)`、`@RateLimit(prefix="async:convert", maxCount=10, windowSeconds=60)`（`AsyncTaskController.java:34,52`）。

**原子性与兼容性怎么讲清楚**

- **原子性**：Lua 脚本在 Redis 中作为一个整体执行，期间不会插入其他命令；`ZREMRANGEBYSCORE + ZCARD + ZADD + PEXPIRE` 不可能被并发打断，也不存在"数完发现没超限、写入前被别人插队"的竞态。
- **兼容性**：① 注解字段与语义保持向后兼容；② 旧的 `ratelimit:*` key 结构沿用，仅内部数据结构从 String 变成 ZSet，滚动发布期间新旧实例可能短暂混用，因此建议加版本前缀（如 `ratelimit:v2:`）双写一个发布周期；③ 脚本返回值统一为 `0/1`，调用方只判断"放行/拒绝"，不依赖内部结构。
- **内存**：ZSET 成员数上界是 `maxCount`（每次先裁剪再判断），`PEXPIRE` 保证冷 key 自动回收，不会无限增长。

**追问与防守**

- *"为什么不用令牌桶？"* → 令牌桶允许短时突发，更适合"允许 burst"的 API；本项目要的是"任意 60 秒窗口内严格不超过 N 次"，滑动窗口语义更贴合"提交类接口防刷"。
- *"多实例时钟不一致怎么办？"* → 当前 `now` 取自应用侧 `System.currentTimeMillis()`，多节点存在毫秒级漂移。更严谨的做法是脚本内用 `redis.call('TIME')` 取 Redis 时间，让所有节点共享同一时钟源。
- *"Lua 脚本会不会阻塞 Redis？"* → 脚本是 O(log N + M)，M 为被裁剪的过期成员数，量级很小；要避免在脚本里做全量 `ZRANGE` 或循环，否则才会阻塞。

---

### Q4. 没有 NPU 硬件，怎么做出真实端到端闭环？又如何解耦？

**面试官想问什么**：面对"环境不具备"时，你是写死假数据，还是做可替换架构。

**30 秒回答**

把"算力执行"抽象成 SPI，上层只依赖 `InferenceRuntimeExecutor` 接口，不依赖具体实现。`RuntimeExecutorRegistry` 在启动时把所有实现按 `RuntimeType` 注册进 `EnumMap`，运行时按"请求指定 → 配置默认 → 模拟集群"解析；如果目标引擎 `isAvailable()` 为 false 且允许降级，就自动回退到模拟集群并打 WARN 日志。这样开发/CI 用模拟集群跑通全链路，生产配好板端 IP 就切到 SSH 引擎，业务代码零改动。

**代码级细节**

- 接口：`getType / getDisplayName / getDescription / getNodes / isAvailable / healthCheck / inferSingle / inferBatch / convertModel`（`InferenceRuntimeExecutor.java:9-35`）。
- 注册：构造函数注入 `List<InferenceRuntimeExecutor>`，Spring 会把所有实现收集进来，再 `executors.put(executor.getType(), executor)`（`RuntimeExecutorRegistry.java:23-31`）。
- 解析与降级（`RuntimeExecutorRegistry.java:37-62`）：

```java
RuntimeType targetType = RuntimeType.fromNullable(requestedMode);
if (targetType == null) targetType = RuntimeType.fromNullable(properties.getDefaultMode());
if (targetType == null) targetType = RuntimeType.SIMULATED_CLUSTER;

InferenceRuntimeExecutor executor = executors.get(targetType);
if (!executor.isAvailable()) {
    if (properties.isAllowFallbackToSimulated()
            && targetType != RuntimeType.SIMULATED_CLUSTER
            && executors.containsKey(RuntimeType.SIMULATED_CLUSTER)) {
        log.warn("Requested runtime {} is unavailable, falling back to SIMULATED_CLUSTER", targetType);
        return executors.get(RuntimeType.SIMULATED_CLUSTER);
    }
    throw new BusinessException("算力执行引擎不可用：" + targetType.name());
}
```

- 两种实现的差异：
  - `SimulatedClusterRuntimeExecutor`：`AtomicInteger` 轮询多节点（`npu-sim-node-01/02`、`cpu-worker-01`），按 `model + image` 的 SHA-256 做**确定性**打分，保证同样输入多次运行结果一致（便于断言），并通过 `sim-failure-rate` 注入失败以压测重试/DLQ（`SimulatedClusterRuntimeExecutor.java:85-137`）。
  - `SshEdgeNpuRuntimeExecutor`：`isAvailable()` 判断 host 非空、非占位符 `your-board-ip`、username 非空；`healthCheck()` 执行 `pwd && uname -a` 并返回真实延迟（`SshEdgeNpuRuntimeExecutor.java:52-103`）。注意它的 `inferSingle/inferBatch` 直接抛异常，真实板端链路走 `RemoteBoardClient`，这是"能力边界"而非 bug。
- 配置：`compute.runtime.default-mode=SIMULATED_CLUSTER`、`allow-fallback-to-simulated=true`、`sim-min-latency-ms=8`、`sim-max-latency-ms=28`、`sim-failure-rate=0.0`（`application-dev.yml:65-75`）。

**追问与防守**

- *"降级会不会掩盖真实故障？"* → 会，所以降级必须配 WARN 日志和 `RuntimeHealthVO.status=DOWN` 的可见性；生产更稳的做法是"降级开关默认关闭"，只在开发/演练环境开启。
- *"怎么保证模拟结果有意义？"* → 模拟器解决的是**工程链路**（调度/锁/重试/存储/可观测），不是模型精度。简历和面试都要明确这个边界，避免被追问"你的准确率多少"时翻车。
- *"新增一个引擎要改什么？"* → 只加一个 `@Component implements InferenceRuntimeExecutor` 并补一个 `RuntimeType` 枚举值，注册表自动收录；若不想改枚举，可把 `RuntimeType` 换成字符串路由。这是策略模式 + 注册表的收益。

---

### Q5. MinIO 如何替代本地磁盘？秒传与安全下载怎么实现？

**面试官想问什么**：你是否理解"容器无状态"、对象存储的寻址方式、以及"不要把 bucket 直接暴露成公开读"。

**30 秒回答**

本地磁盘的问题是：多副本不共享、Pod 重建即丢、扩容要迁移数据。改成 MinIO 后，文件以 `objectKey` 寻址，业务表只存 key，不存绝对路径。上传时计算 SHA-256 作为内容指纹（服务端按内容寻址去重），自动确保 bucket 存在，下载时返回**预签名 URL**（默认 3600s），前端直连对象存储，流量不经过 Java 服务，也避免 bucket 被设为公开读。

**代码级细节**

- 上传：`uploadBytes(objectKey, data, contentType)` → `sha256Hex` → `ensureBucketExists` → `putObject` → `getPresignedUrl`（`MinioStorageService.java:37-73`）。
- 下载：服务端内部用 `downloadBytes(objectKey)` 取字节流，供消费者读取输入图片（`MinioStorageService.java:75-91`）；对外给前端的是预签名 URL（`MinioStorageService.java:93-113`）。
- 指纹：`sha256Hex` 用 `MessageDigest.getInstance("SHA-256")`，输出 64 位小写 hex（`MinioStorageService.java:166-178`）。
- 客户端：双重检查锁 + `volatile` 缓存 `MinioClient`，避免每次请求重建（`MinioStorageService.java:140-155`）。
- 开关：`minio.enabled`；未启用时 `uploadBytes` 返回空 URL，`AsyncTaskDispatcherService` 回退写入 `local://` 临时目录（`AsyncTaskDispatcherService.java:74-84`，消费者侧 `AsyncTaskConsumer.loadInputBytes` 解析 `local://` 前缀，`AsyncTaskConsumer.java:105-118`）。
- 配置：`bucket=modelforge-assets`、`presign-expiry-seconds=3600`（`application-dev.yml:126-132`）。

**"秒传 / 去重"要讲准确**

当前实现已经是**服务端内容寻址去重**：上传即算 SHA-256，对象 key 为 `models/sha256/{sha256}.pth`；写入前先 `StatObject`，命中则直接复用已有对象并跳过 `putObject`，未命中才真实上传。压测实测（S6）：10 次 × 2MB `.pth` 上传，逻辑 20MB → 物理 **2MB（节省 90%）**，冷写 **172.73ms** → 命中均值 **82.88ms**（P95 **89.11ms**），`modelforge_minio_uploads_total` **+10**、`modelforge_minio_dedup_hits_total` **+9**。

更进一步是**客户端秒传**，需要三步：
1. 客户端先算文件 hash 并调"预检"接口；
2. 服务端 `statObject(bucket, "models/sha256/" + hash)`，命中则直接返回已有 objectKey（零上传）；
3. 未命中才发预签名 PUT 让客户端直传，服务端只落元数据。

这样省掉的是**客户端上传带宽**，而当前已实现的是**服务端物理存储去重**。面试时把这两层分清，比笼统说"已支持秒传"更准确。

**追问与防守**

- *"预签名 URL 泄露怎么办？"* → TTL 短、按对象签发、可加 IP/Referer 限制；bucket 保持 private，只通过后端签发，不配置匿名读策略。
- *"大文件上传会 OOM 吗？"* → 当前 `file.getBytes()` 会把整个文件读进内存，配合 `max-file-size: 50MB` 是可控的；更大文件应改成流式 `putObject`（`stream(in, size, partSize)` 分片），或直接用预签名 PUT 让客户端直传。
- *"对象删了数据库还有记录怎么办？"* → 需要"元数据为准 + 异步对账"：定时任务比对 DB 的 objectKey 与 MinIO 列表，清理孤儿对象；删除走"先删 DB（软删）→ 异步删对象"，避免误删不可恢复。

---

### Q6. 热点模型详情缓存怎么解决穿透、击穿、雪崩与一致性？

**面试官想问什么**：三个"雪"（穿透/击穿/雪崩）是不是只会背概念，能不能对上代码。

**30 秒回答**

`ModelAssetService.getModelDetail` 用 Cache-Aside：先查 Redis，命中直接反序列化返回；未命中查 MySQL，查到写缓存，查不到写空值哨兵。防穿透靠 `"__NULL__"` 哨兵（TTL 60s），让"查不存在的 id"也走缓存，不打 DB；防雪崩靠基础 TTL 600s 加 0~59s 随机抖动，避免同一批 key 同时过期；一致性用"先更新 DB，再删除缓存"。击穿目前**没有**加互斥重建锁，这是已知缺口，正确补法是 rebuild 时用 `SETNX` 短锁或逻辑过期 + 异步刷新。

**代码级细节**

```java
// ModelAssetService.java:119-147
String cacheKey = buildDetailCacheKey(userId, modelId);   // cache:model:detail:{userId}:{modelId}
String cached = stringRedisTemplate.opsForValue().get(cacheKey);
if (NULL_CACHE_SENTINEL.equals(cached)) throw new BusinessException("模型不存在");
if (cached != null && !cached.isBlank()) return objectMapper.readValue(cached, ModelVO.class);
// ...查库、鉴权、回填
```

- 常量：`NULL_CACHE_SENTINEL="__NULL__"`、`NULL_CACHE_TTL_SECONDS=60`、`BASE_CACHE_TTL_SECONDS=600`（`ModelAssetService.java:38-40`）。
- 空值回填：模型不存在、或不属于当前用户，都写哨兵并抛业务异常，避免"越权探测"反复打 DB（`ModelAssetService.java:135-143,197-206`）。
- 抖动：`ThreadLocalRandom.current().nextLong(60L)`，TTL ∈ `[600, 659]` 秒（`ModelAssetService.java:208-219`）。
- 失效：`updateModel` 先 `updateById` 再 `evictDetailCache`（`ModelAssetService.java:153-166`）；`deleteModel` 同样在删除后失效（`ModelAssetService.java:174-191`）。
- 容错：所有 Redis 操作都 `try/catch(ignored)`，缓存故障不影响主流程（降级为直查 DB）。

**四个问题的完整答法**

| 问题 | 现象 | 本项目做法 | 还能怎么升级 |
| --- | --- | --- | --- |
| 穿透 | 查不存在的 id，每次都打 DB | `"__NULL__"` 哨兵 + 60s TTL | 布隆过滤器前置拦截；接口参数合法性校验 |
| 击穿 | 热点 key 过期瞬间大量并发回源 | **未实现**，仅靠短 TTL 抖动缓解 | `SETNX` 互斥重建；逻辑过期 + 后台线程刷新 |
| 雪崩 | 大批 key 同时过期 / Redis 宕机 | 随机 TTL 抖动；Redis 异常降级直查 DB | 多级缓存（Caffeine + Redis）；Redis 集群/哨兵 |
| 一致性 | DB 更新后缓存仍是旧值 | 先写 DB 再删缓存 | 延迟双删（500ms 后再删一次）；binlog(Canal) 异步失效 |

**追问与防守**

- *"为什么是删缓存而不是更新缓存？"* → 更新缓存在并发写时可能写入旧值（A 写 DB 旧值、B 写 DB 新值、B 先更新缓存、A 后更新缓存覆盖）。删除让下一次读自然回源，逻辑更简单。
- *"先删缓存再写 DB 不行吗？"* → 会有"删完缓存、写 DB 前，读请求把旧值回填"的窗口，所以选择"先写 DB 再删"。即便如此仍有极小窗口（读请求在删之前拿到旧值并回填），所以生产级要配延迟双删或订阅 binlog。
- *"缓存 key 为什么带 userId？"* → 详情接口按用户鉴权，key 不带 userId 会导致 A 用户读到 B 用户的模型；代价是缓存命中率下降。另一种做法是 key 只带 modelId，命中后再校验归属，命中率更高但要接受"越权数据在缓存里"的风险。

---

### Q7. JWT + RBAC 鉴权与 AOP 切面如何协同？

**面试官想问什么**：认证与授权的边界、JWT 无状态的代价、以及"为什么用 AOP 而不是在每个方法里写 if"。

**30 秒回答**

认证和授权分成两层：`LoginInterceptor` 负责认证，解析 `Authorization: Bearer <token>`，先查 Redis 黑名单（`token:blacklist:{token}`）实现登出即失效，再验签解析出 `sub=userId` 和 `role`，把 `currentUserId/currentUserRole` 放进 request attribute；`RoleAuthorizationAspect` 负责授权，拦截 `@RequireRole({"ADMIN"})` 标注的方法，从 request attribute 取角色做忽略大小写匹配，不匹配抛业务异常。这样 Controller 只声明"需要什么角色"，不写鉴权代码。

**代码级细节**

- Token 生成：`JwtUtil.generateToken(userId, name, role)`，`subject=userId`、`claim("role", normalizedRole)`、有效期 `2h`、HS256 签名（`JwtUtil.java:19-35`）。
- 解析：`parseToken` 用 `verifyWith(secretKey)` + `parseSignedClaims`，验签失败抛异常（`JwtUtil.java:36-42`）。
- 剩余有效期：`getRemainingSeconds`，用于把 token 放入黑名单时设置"与 token 同寿"的 TTL（`JwtUtil.java:58-71`）。
- 认证拦截：`preHandle` 中先判空 → 去 `Bearer ` 前缀 → 查黑名单 → 解析 claims → `request.setAttribute(...)` → `return true`（`LoginInterceptor.java:28-59`）；失败统一写 `401 + Result.fail(401, msg)` JSON（`LoginInterceptor.java:66-73`）。
- 拦截范围：`addPathPatterns("/**")`，排除 `/auth/register`、`/auth/login`、`/captcha/**`、`/actuator/**`、swagger 相关（`WebConfig.java:19-31`）。
- 授权切面：`@Before("@annotation(requireRole)")`，`Arrays.stream(allowed).anyMatch(a -> a.equalsIgnoreCase(currentRole))`，否则抛"权限不足，需要角色：ADMIN"（`RoleAuthorizationAspect.java:20-29`）。
- 注解：`@Target({METHOD, TYPE}) @Retention(RUNTIME) String[] value()`（`RequireRole.java:11-14`）。
- 使用点：`UserController` 的用户列表/删除/改角色标注 `@RequireRole({"ADMIN"})`（`UserController.java:33,38,60`）。

**追问与防守**

- *"JWT 无状态，怎么登出？"* → 纯 JWT 无法主动失效，所以加了 Redis 黑名单：登出时把 token 写入 `token:blacklist:{token}`，TTL 取 `getRemainingSeconds`，token 自然过期后黑名单也自动清理。代价是每次请求多一次 Redis 查询，可用本地缓存（Caffeine，短 TTL）缓解。
- *"role 改了要等 2 小时才生效？"* → 是的，role 编在 JWT 里，改角色后旧 token 仍带旧 role。解决方案：① 改角色时把该用户所有 token 拉黑（需要维护用户维度索引）；② token 里只放 userId，role 每次从 Redis/DB 查（牺牲无状态换实时性）；③ 缩短 access token 有效期 + refresh token。
- *"为什么用 AOP 不用 Spring Security？"* → 项目规模小、要的是"轻量 + 可解释"，手写拦截器 + 切面链路清晰、便于教学与排障；Spring Security 的 filter chain 更标准，但学习曲线和配置复杂度更高。面试时承认"生产级更倾向 Spring Security"，是成熟的表现。
- *"切面拿不到 request 怎么办？"* → `RequestContextHolder.getRequestAttributes()` 为空时返回空角色 `""`，直接判定无权限（`RoleAuthorizationAspect.java:31-39`），不会误放行。

---

### Q8. 全局 traceId 如何贯穿 HTTP 与日志排查？

**面试官想问什么**：可观测性不是"打个日志"，而是"能不能把一个请求的所有日志串起来"。

**30 秒回答**

`TraceIdFilter` 继承 `OncePerRequestFilter` 并标 `@Order(Ordered.HIGHEST_PRECEDENCE)`，保证在业务逻辑之前执行。它优先复用上游传入的 `X-Trace-Id`（网关/前端已生成），没有就生成 16 位 UUID；`MDC.put("traceId", ...)` 后 `filterChain.doFilter`，`finally` 里 `MDC.remove` 防止线程复用导致串号；同时把 traceId 回写到响应头，前端报错时可以带走这个 id。日志 pattern 用 `%X{traceId:-no-trace}`，没有 traceId 时显示 `no-trace`。

**代码级细节**

```java
// TraceIdFilter.java:30-41
String incoming = request.getHeader("X-Trace-Id");
String traceId = (incoming != null && !incoming.isBlank())
        ? incoming.trim()
        : UUID.randomUUID().toString().replace("-", "").substring(0, 16);
MDC.put(MDC_TRACE_ID_KEY, traceId);
response.setHeader(TRACE_ID_HEADER, traceId);
try { filterChain.doFilter(request, response); }
finally { MDC.remove(MDC_TRACE_ID_KEY); }
```

- 常量：`TRACE_ID_HEADER="X-Trace-Id"`、`MDC_TRACE_ID_KEY="traceId"`（`TraceIdFilter.java:23-24`）。
- 日志格式：`"%d{...} [%thread] %-5level [%X{traceId:-no-trace}] %logger{36} - %msg%n"`（`application-dev.yml:151-153`）。
- 为什么 `finally` 必须 remove：Tomcat 线程池复用线程，MDC 是 `ThreadLocal`，不清会污染下一个请求的日志。

**必须主动说的缺口（这是加分项）**

MDC 只覆盖 HTTP 请求线程。消息进入 RabbitMQ 后，`AsyncTaskConsumer` 在**另一个线程**执行，MDC 上下文已丢失，日志里的 traceId 会变成 `no-trace`。当前用 `AsyncTaskMessage.requestId` 作为业务侧的关联 id（DLQ 日志就打印了 `requestId`，`AsyncTaskConsumer.java:86-87`）。工程化补法：
1. 生产端用 `MessagePostProcessor` 把 `MDC.get("traceId")` 写入 message header；
2. 消费端在 `@RabbitListener` 方法入口把 header 取出重新 `MDC.put`，`finally` 清理；
3. 或者用 Micrometer Tracing / OpenTelemetry 自动透传（Baggage + span）。

**追问与防守**

- *"traceId 会不会被恶意伪造？"* → 会，上游可传任意值。可做格式校验（如 16 位 hex），或只信任网关注入的值，外部请求一律重生成。
- *"为什么用 16 位而不是完整 UUID？"* → 日志可读性与存储成本；16 位 hex 碰撞概率在单系统日志量级下可接受，跨系统全局唯一应使用 32 位或雪花 ID。
- *"和 SkyWalking / Zipkin 什么关系？"* → 这是"最小可用的日志串联"，成本极低；链路追踪还需要 span、采样、上报，属于下一步演进，不冲突。

---

### Q9. 模型文件很大、批量任务并发高，为什么不能把文件放进 MQ 消息体？

**面试官想问什么**：消息中间件的使用边界，以及"控制面/数据面分离"的设计直觉。

**30 秒回答**

RabbitMQ 是消息总线，不是文件传输通道。把几十 MB 的模型/图片塞进消息体有四个问题：① 消息体积受 `max-message-size` 与内存流控限制，大消息会触发 `connection.blocked`，拖垮整个 broker；② 消息在 broker 内存/磁盘中各存一份，重投递还要再复制，带宽和存储被放大；③ 消费者必须整包反序列化，JVM 堆压力大，GC 抖动；④ 消息一旦进 DLQ，几 MB 的无效负载会长期占空间。所以正确做法是"文件进对象存储，消息只带 objectKey"。

**代码级细节**

- 消息体只有轻量字段：`taskType / taskId / userId / modelVersionId / runtimeMode / objectKey / originalFilename / requestId`（`AsyncTaskMessage.java:8-15`）。
- 投递前先上传：`minioStorageService.uploadBytes(key, bytes, contentType)` 返回 `StoredObjectVO.objectKey()`（`AsyncTaskDispatcherService.java:71-84`）。
- 消费时按 key 拉取：`loadInputBytes(objectKey)` → MinIO `downloadBytes`，或本地 `local://` 前缀走 `Files.readAllBytes`（`AsyncTaskConsumer.java:105-118`）。
- 文件大小上限：`spring.servlet.multipart.max-file-size: 50MB`、`max-request-size: 500MB`（`application-dev.yml:9-11`）。
- 批量场景：`BatchInferenceService` 把多张图片作为 `List<BatchInputImage>` 在**进程内**处理，不经过 MQ；异步链路一次只投递一个任务，避免"一条消息带 N 个文件"。

**追问与防守**

- *"那消息丢了，文件不就成了孤儿？"* → 会。需要"对象生命周期管理"：上传后若投递失败，补偿任务删除对象；或给对象打 `pending` 标签，任务成功后转 `committed`，定时清理超时 `pending`。
- *"为什么不把 objectKey 换成预签名 URL 放进消息？"* → URL 会过期（默认 3600s），消息积压超过 TTL 就失效；objectKey 是稳定标识，消费时再签发 URL 或直接 `downloadBytes` 更可靠。
- *"大文件走 HTTP 上传不会打爆内存吗？"* → 当前 `MultipartFile.getBytes()` 是内存拷贝，50MB 上限内可接受；更大文件应改流式上传 + 分片，或客户端直传预签名 PUT。

---

### Q10. 面试官追问"模拟集群 vs 真实板端/ONNX Runtime"，怎么讲架构演进故事？

**面试官想问什么**：你的架构是"为了演示"，还是"真的能演进"。这题答好了，前面所有设计的可信度都会提升。

**30 秒回答（演进叙事，四阶段）**

**阶段一：能跑通（无硬件）** —— 用 `SimulatedClusterRuntimeExecutor` 提供确定性输出、多节点轮询和故障注入，把调度、锁、重试、DLQ、存储、可观测全部跑通。目标不是"像真的"，而是"让工程链路可测试、可压测、可复现故障"。

**阶段二：接真实硬件** —— 新增 `SshEdgeNpuRuntimeExecutor`，通过 SSH/SFTP 把模型和输入推到板端，执行 `main_sar_json.elf`，回读 `out.json`；`isAvailable()` 用配置校验（host 非占位符、username 非空），`healthCheck()` 用 `pwd && uname -a` 探活。业务层完全无感，因为只依赖 SPI。

**阶段三：本地推理运行时** —— 板端资源有限、SSH 串行执行吞吐上不去时，引入 ONNX Runtime / Triton Inference Server，把"进程级调用"换成"服务级调用"；SPI 再加一个 `OnnxRuntimeExecutor`，`RuntimeType` 增加枚举值，注册表自动收录；此时可以把 `inferBatch` 做成真正的 batch 聚合（攒批 + 超时刷出），提升 GPU/NPU 利用率。

**阶段四：平台化调度** —— 任务量再大，就把"执行"下沉到 K8s Job 或自建调度器：MQ 只负责"任务分发"，K8s 负责"资源编排与隔离"，执行器变成"提交 Job + 轮询状态"。Java 服务回归"控制面"，算力变成"数据面"，这也是大多数 AI 平台的标准形态。

**用真实代码支撑这个故事**

- 抽象稳定：接口 `InferenceRuntimeExecutor` 从第一天就定义了 `inferSingle / inferBatch / convertModel / healthCheck`（`InferenceRuntimeExecutor.java:23-35`），后续加引擎不改接口。
- 注册表可扩展：`RuntimeExecutorRegistry` 用 `List<Injection>` + `EnumMap`，新增实现零配置（`RuntimeExecutorRegistry.java:23-31`）。
- 降级可控：`allow-fallback-to-simulated` 是配置项而非硬编码（`application-dev.yml:68`），生产可关闭。
- 能力边界清晰：`SshEdgeNpuRuntimeExecutor.inferSingle` 抛"需通过原板端直连链路执行"（`SshEdgeNpuRuntimeExecutor.java:105-118`），说明作者知道"SPI 统一"与"历史链路并存"的取舍，而不是假装一切已统一。
- 健康检查统一：`RuntimeExecutorRegistry.healthCheck(mode)` 返回 `RuntimeHealthVO`（`RuntimeExecutorRegistry.java:82-92`），前端/运维可用同一套模型看不同引擎状态。

**追问与防守**

- *"模拟集群的意义是什么？是不是自欺欺人？"* → 它验证的是**平台工程能力**：任务状态机、幂等、锁、重试、DLQ、存储、可观测。模型精度不在它的职责范围内，这点必须说清楚。
- *"为什么不一开始就用 ONNX Runtime？"* → 目标硬件是 NPU 板端（HXNN 格式），ONNX 只是中间格式；先用模拟器把平台跑通，再接真实链路，是资源受限下的合理排序。
- *"迁移到 K8s 后，你的 Redisson 锁还需要吗？"* → 需要，但语义变化：锁从"防止同一任务并发执行"变成"防止同一任务被多个 Job 重复领取"；也可以改用 K8s Lease 或数据库 CAS，取决于一致性要求。
- *"你怎么证明这套架构真的可演进？"* → 拿"新增引擎只加一个类 + 一个枚举"作为证据；再补一句"我在文档里记录了每个引擎的能力边界和未实现项"，体现工程诚实度。

---

## 附录 A：面试前 10 分钟速查表

| 主题 | 一句话记忆点 | 关键类 |
| --- | --- | --- |
| 异步链路 | 落库 PENDING → 投 MQ → 消费加锁 → 状态机推进 | `AsyncTaskDispatcherService` / `AsyncTaskConsumer` |
| 幂等 | `SETNX idempotency:task:{userId}:{requestId}`，TTL 600s | `TaskIdempotencyService` |
| 分布式锁 | Redisson `tryLock(3s, 60s)`，无客户端则降级直执行 | `DistributedLockService` |
| DLQ | 队列绑 `x-dead-letter-exchange`，重试 3 次后 `requeue=false` | `RabbitMqConfig` |
| 限流 | ZSET 滑动窗口，Lua 四步原子执行 | `RateLimitService` / `sliding_window_rate_limit.lua` |
| 算力 SPI | `EnumMap` 注册 + 请求/默认/模拟三级解析 + 可用性降级 | `RuntimeExecutorRegistry` |
| 对象存储 | objectKey 入消息，文件入 MinIO，预签名 URL 下发 | `MinioStorageService` |
| 缓存三防 | 空值哨兵 60s + TTL 抖动 600~659s + 先写 DB 再删缓存 | `ModelAssetService` |
| 鉴权 | JWT role claim + 拦截器认证 + `@RequireRole` 授权 | `JwtUtil` / `LoginInterceptor` / `RoleAuthorizationAspect` |
| 可观测 | `X-Trace-Id` → MDC → 日志 pattern，MQ 侧用 requestId 补位 | `TraceIdFilter` |

## 附录 B：量化数据怎么测（避免编造）

| 指标 | 测量方式 | 建议表述 |
| --- | --- | --- |
| 提交接口 P99 | `scripts/benchmark/run_benchmarks.mjs`（Node Keep-Alive）压 `/async-tasks/inferences`，Prometheus `http_server_requests_seconds` | 实测 **304.32ms**（54 任务 / c=18，80.26 QPS；4 消费者并发排空 2020.95ms） |
| 线程占用 | `tomcat_threads_busy_threads` before/after | "长耗时任务不再占用请求线程"（本轮报告未单独采集该指标，不补数字） |
| 重复提交拦截 | 并发脚本带同一 `X-Idempotency-Key`，统计 409/业务异常比例 | 实测同 Key 30 并发：**1 放行 / 29 拦截**，重复执行 **0%** |
| 限流准确性 | 固定窗口 vs 滑动窗口，在窗口边界打点对比放行数 | 实测 40 并发抢 20 配额：**20 放行 / 20 拦截**，超放 **0%** |
| 缓存命中率 | Caffeine L1 + Redis L2 热点读与哨兵实测 | 实测热点读 **7031.62 QPS / P99 61.98ms**、穿透拦截 **9151.35 QPS**、命中零回源 MySQL |
| DLQ 恢复 | 注入 `sim-failure-rate=1.0`，观察 `modelforge.task.dlq` 与 `task_dead_letter` 记录 | "故障注入下任务进入 DLQ，死信落表后可审计、可重放" |

> 原则：**先有测量，再有数字**。面试官追问"怎么测的"时，能说出工具、指标名和口径，比数字本身更重要。本仓库已完成一轮真实实测，原始数据见 `docs/benchmark/BENCHMARK_REPORT.md` 与 `docs/benchmark/benchmark_results.json`，可直接复用的汇总与 STAR 写法见上文《高并发压测实测数据与简历 STAR 写法》。

## 附录 C：这套项目最容易被问倒的 3 个点（提前准备）

1. **"消费侧重复执行怎么办？"**
   → 入口 `SETNX` 只管提交；消费侧用 DB CAS 抢占（`UPDATE ... WHERE id=? AND status='QUEUED'`，影响行数 0 直接 ACK）把重复消息变成空操作，再配 Redisson 锁与 `task_dead_letter` 重放审计。压测 **54/54 SUCCESS** 且 Prometheus 计数 **+54**，可作为"未被重复消费放大"的证据。
2. **"缓存击穿你没做吧？"**
   → 直接承认，说明"随机 TTL 只能缓解雪崩，击穿需要互斥重建或逻辑过期"，并给出 `SETNX` 重建锁的具体 key 设计与超时时间。
3. **"LLM/Agent 部分是你写的吗？"**
   → 本项目确实包含 `agent/` 包（LangGraph4j 编排、工具调用、trace），但简历主打 Java 工程；如果被问到 AI 部分，简要说明"Agent 是平台的一个消费方，我的重点是让它跑在可靠的异步/算力底座上"，把话题拉回自己熟悉的领域。
