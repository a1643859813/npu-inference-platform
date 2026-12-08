# ModelForge

**企业级 NPU / 异构算力模型推理与运维平台**

ModelForge 把"模型资产"当作一等公民来管理：从模型入库、格式转换、量化压缩，到批量推理、效果对比、上线就绪性评估，再到 Agent 驱动的自动化运维与 RAG 知识问答，形成一条可追踪、可回放的完整链路。平台内置**零硬件依赖的双运行时**设计，没有 NPU 板卡也能跑通全流程；接上真实板卡后只切换运行时模式，业务代码零改动。

---

## 目录

- [核心特性](#核心特性)
- [界面预览](#界面预览)
- [系统架构](#系统架构)
- [模块矩阵](#模块矩阵)
- [技术栈](#技术栈)
- [双运行时模式](#双运行时模式)
- [核心业务闭环](#核心业务闭环)
- [Docker Compose 快速启动](#docker-compose-快速启动)
- [可观测入口](#可观测入口)
- [企业级收官特性](#企业级收官特性)
- [性能压测基准](#性能压测基准)
- [CI 持续集成](#ci-持续集成)
- [本地开发](#本地开发)
- [项目结构](#项目结构)
- [常见问题](#常见问题)
- [架构与场景说明](docs/ARCHITECTURE_AND_SCENARIOS.md)
- [性能压测报告](docs/benchmark/BENCHMARK_REPORT.md)

---

## 核心特性

| 能力域 | 说明 |
| --- | --- |
| 模型资产管理 | 模型 / 版本两级建模，上传即计算 **SHA-256** 指纹，内容寻址去重后写入本地磁盘与 MinIO |
| 异步任务编排 | RabbitMQ 任务队列 + 幂等键 + Redisson 分布式锁，转换、批量推理、部署任务全异步执行 |
| 模型转换与压缩 | PyTorch → ONNX → HXNN 转换流水线，压缩实验记录精度 / 体积 / 延迟三维对比 |
| 批量推理 | 单图 / 目录批量推理，产物归档与逐条结果回放，支持断点与状态追踪 |
| 上线就绪性评估 | 成功率、平均延迟、平均置信度、精度跌幅、HXNN 版本等多维阈值自动裁决 |
| Agent Ops | 意图识别 → 参数抽取 → 白名单工具调用 → 风险确认 → 执行链路追踪，高风险操作强制人工确认 |
| RAG 知识库 | 文档解析、分块、向量化、检索问答，支持多轮会话与引用溯源 |
| 可观测性 | Actuator + Prometheus 指标、统一任务状态日志、Agent Trace 全链路留痕 |

---

## 界面预览

| 企业级分栏登录页 | 暗黑主题 NPU 算力运维大盘 |
| --- | --- |
| ![企业级分栏登录页与一键体验账号](docs/screenshots/login.png) | ![暗黑主题 ECharts NPU 算力运维大盘](docs/screenshots/dashboard-dark.png) |

| 模型资产与演进流水线 | 三角色 RBAC 与审计日志 |
| --- | --- |
| ![模型资产与 PTH→ONNX→HXNN→就绪门禁演进流水线](docs/screenshots/models-pipeline.png) | ![三角色 RBAC 与操作审计日志控制台](docs/screenshots/audit-logs.png) |

---

## 系统架构

```mermaid
flowchart TB
    subgraph Client["接入层"]
        FE["Vue 3 + Element Plus<br/>控制台 / 任务中心 / 模型工作台"]
    end

    subgraph API["应用层 · Spring Boot 3.5 / Java 17"]
        AUTH["认证与鉴权<br/>JWT + 验证码 + 拦截器"]
        BIZ["业务服务<br/>模型资产 / 版本 / 转换 / 推理 / 部署"]
        AGENT["Agent 编排<br/>意图 → 参数 → 工具 → 确认 → Trace"]
        RAG["RAG 引擎<br/>解析 / 分块 / 向量检索"]
        RT["运行时抽象层<br/>RuntimeExecutorRegistry"]
    end

    subgraph Async["异步与协同"]
        MQ["RabbitMQ<br/>任务队列 / 重试 / 死信"]
        LOCK["Redisson<br/>分布式锁 / 幂等"]
        WD["任务看门狗<br/>stale task recovery"]
    end

    subgraph Data["数据与存储"]
        MYSQL[("MySQL 8.0<br/>业务 / 任务 / 评估")]
        REDIS[("Redis 7<br/>会话 / 缓存 / 锁")]
        MINIO[("MinIO 兼容对象存储<br/>SHA-256 内容寻址")]
        FS[("本地运行时卷<br/>model-files / conversion-work")]
    end

    subgraph Runtime["算力运行时"]
        SIM["SIMULATED_CLUSTER<br/>零硬件模拟集群"]
        EDGE["SSH_EDGE_NPU<br/>SSH 驱动真实板卡"]
    end

    FE --> API
    API --> MYSQL
    AUTH --> REDIS
    BIZ --> MQ
    BIZ --> LOCK
    MQ --> WD
    WD --> BIZ
    BIZ --> RT
    RT --> SIM
    RT --> EDGE
    BIZ --> MINIO
    BIZ --> FS
    AGENT --> BIZ
    AGENT --> RAG
    RAG --> MINIO
    EDGE -->|推理结果 JSON| RT
```

**一次请求的完整路径**：前端发起请求 → 认证层校验 JWT → 业务服务或 Agent 编排层处理 → 需要落盘的走 MinIO / 本地卷，需要排队的投递 RabbitMQ → 运行时抽象层选择执行器（模拟集群或 SSH 板卡）→ 结果回写统一任务表 → 前端或 Agent 汇总返回。部署、删除等高风险动作在 Agent 链路上必须经过风险确认。

---

## 模块矩阵

| 模块 | 关键控制器 | 职责 |
| --- | --- | --- |
| 身份与权限 | `AuthController`、`CaptchaController`、`UserController` | 注册登录、验证码、JWT 签发与校验、用户管理 |
| 模型资产 | `ModelAssetController`、`ModelVersionController` | 模型与版本 CRUD、文件上传、SHA-256 指纹、去重上传 |
| 存储 | `StorageController` | MinIO 预签名 URL、对象列举、内容寻址访问 |
| 模型转换 | `ModelConversionTaskController`、`CompressionExperimentController` | 转换任务调度、压缩实验与量化对比 |
| 推理 | `InferController`、`BatchInferenceController`、`ModelAnalysisController` | 单图推理、批量推理、结果分析与性能指标 |
| 部署 | `DeploymentTaskController` | 板卡部署任务、产物下发、状态追踪 |
| 就绪性评估 | `DeploymentReadiness` 服务族 | 多维阈值裁决、评估报告生成 |
| 运行时 | `ComputeRuntimeController`、`RuntimeExecutorRegistry` | 运行时枚举、可用性探测、降级到模拟集群 |
| 异步与可靠性 | `AsyncTaskController`、`UnifiedTaskController` | 幂等异步任务、统一任务视图、看门狗回收 |
| Agent Ops | `AgentController`、`AgentTraceController` | 工具编排、风险确认、执行链路追踪 |
| RAG | `RagController`、`RagIndexController`、`RagConversationController`、`DocumentController` | 索引构建、检索问答、多轮会话、文档管理 |
| AI 网关 | `AiController` | LLM 调用统一入口（OpenAI 兼容 / DeepSeek） |

---

## 技术栈

**后端**

- Spring Boot 3.5 + Java 17，Maven 构建
- MyBatis-Plus 持久层，MySQL 8.0
- RabbitMQ 3.13 异步任务队列（自动 ack、有限重试、拒绝不重回队列）
- Redisson 分布式锁与幂等控制（`modelforge.lock` / `modelforge.async`）
- MinIO 兼容对象存储，SHA-256 内容寻址去重（`models/sha256` 前缀）
- Spring AI（OpenAI 兼容协议）+ DeepSeek，LangGraph4j 风格 Agent 编排
- Spring Boot Actuator + Micrometer Prometheus 指标
- springdoc-openapi / Swagger UI

**前端**

- Vue 3 + Vue Router 4 + Vite 6
- Element Plus 2.9 + `@element-plus/icons-vue`
- Axios 请求封装、`marked` 渲染 Agent / RAG 回答

**基础设施**

- Docker Compose 全量编排：MySQL、Redis、RabbitMQ、MinIO、后端、前端
- GitHub Actions：后端单测 + 前端构建双 Job

---

## 双运行时模式

平台把"算力"抽象成可插拔执行器，由 `RuntimeExecutorRegistry` 统一选择：

| 模式 | 说明 | 依赖 |
| --- | --- | --- |
| `SIMULATED_CLUSTER` | 模拟多节点 NPU 集群，返回带延迟与置信度的结构化推理结果，用于开发、演示与 CI | **无硬件** |
| `SSH_EDGE_NPU` | 通过 SSH 登录边缘 NPU 板卡，上传 ELF 与运行时资产，执行真实推理命令并回传 JSON | 可访问的板卡 + 运行时库 |

```yaml
npu:
  runtime:
    default-mode: SIMULATED_CLUSTER   # 或 SSH_EDGE_NPU
    fallback-to-simulated: true       # 目标运行时不可用时自动降级
  task:
    watchdog-enabled: true            # 卡死任务回收
    watchdog-interval-ms: 60000
    stale-timeout-minutes: 10
```

- 当请求的运行时不可用（如板卡连不上）且 `fallback-to-simulated: true`，注册表会**自动降级**到 `SIMULATED_CLUSTER` 并输出告警日志，保证业务链路不中断。
- 看门狗（`StaleTaskRecoveryScheduler`）周期性扫描超时未收敛的任务，将其标记失败并释放资源，避免队列积压。

---

## 核心业务闭环

```mermaid
flowchart LR
    A["① 模型资产入库<br/>SHA-256 指纹 · 去重"] --> B["② 异步转换<br/>PyTorch → ONNX → HXNN"]
    B --> C["③ 批量推理<br/>目录级 · 结果归档"]
    C --> D["④ 量化对比<br/>精度 / 体积 / 延迟"]
    D --> E["⑤ 上线就绪性评估<br/>多维阈值裁决"]
    E --> F["⑥ Agent Ops + RAG<br/>自动化运维与知识问答"]
    F -.反馈优化.-> A
```

1. **模型资产入库**
   上传即计算 SHA-256，命中相同指纹则复用已有对象；文件同时落本地卷与 MinIO（`models/sha256/...`），返回预签名访问地址。

2. **异步转换**
   转换任务投递 RabbitMQ，带幂等键与分布式锁，工作节点执行 `PTH_TO_ONNX_COMMAND_TEMPLATE`、`ONNX_TO_HXNN_COMMAND_TEMPLATE` 模板命令，全程写入任务状态日志。

3. **批量推理**
   以目录为单位组织输入，逐条产出结果 JSON，支持进度查询与失败重试；批量链路只对 `SSH_EDGE_NPU` 做真实下发，模拟模式直接生成结构化结果。

4. **量化对比**
   压缩实验记录原始 / 量化后的精度、模型体积、平均延迟，形成可横向对比的实验矩阵。

5. **上线就绪性评估**
   按 `deployment-readiness` 阈值自动裁决：成功率 ≥ 0.95、平均延迟 ≤ 20ms、平均置信度 ≥ 0.80、精度跌幅 ≤ 0.03，并要求存在 HXNN 版本与成功的批量推理记录。任一不满足则判定"不就绪"并给出缺失项。

6. **Agent Ops + RAG**
   Agent 通过白名单工具读取上述业务数据，生成诊断建议；高风险操作（部署、删除）进入待确认队列，由人工确认后执行，全过程记录 Trace。RAG 知识库为问答提供企业内部文档依据。

---

## Docker Compose 快速启动

### 前置条件

- Docker Engine 20.10+ / Docker Desktop
- Docker Compose v2（`docker compose` 子命令）

### 1. 准备环境变量

```bash
cd npu-inference-platform-backend
cp .env.example .env
```

至少填写以下两项（compose 中标记为必填，缺失会直接报错退出）：

```dotenv
MYSQL_ROOT_PASSWORD=your-root-password
MYSQL_PASSWORD=your-app-password
```

其余可选变量（不填则使用默认值）：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_DATABASE` | `springboot_demo` | 业务库名 |
| `MYSQL_USER` | `modelforge` | 业务库账号 |
| `NPU_RUNTIME_MODE` | `SIMULATED_CLUSTER` | 运行时模式 |
| `NPU_HOST` / `NPU_PORT` | `your-board-ip` / `22` | SSH 板卡地址（仅 `SSH_EDGE_NPU` 需要） |
| `OPENAI_API_KEY` / `DEEPSEEK_API_KEY` | 空 | LLM 与 Embedding 密钥 |

### 2. 启动全栈

```bash
docker compose -f docker-compose.full.yml --env-file .env up --build -d
```

首次启动时 MySQL 会自动执行 `docs/sql/V1__init_schema.sql`（只读挂载到 `docker-entrypoint-initdb.d/01-init.sql`）完成建表。

### 3. 访问服务

| 服务 | 地址 | 说明 |
| --- | --- | --- |
| 前端控制台 | http://localhost:3000 | Nginx 托管的 Vue 3 应用 |
| 后端 API | http://localhost:8080 | Spring Boot 服务 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html | 需 `SWAGGER_UI_ENABLED=true` |
| RabbitMQ 管理台 | http://localhost:15672 | `modelforge` / `modelforge123` |
| MinIO 控制台 | http://localhost:9001 | `modelforge` / `modelforge123` |
| Prometheus 指标 | http://localhost:8080/actuator/prometheus | 抓取端点 |
| 健康检查 | http://localhost:8080/actuator/health | 含依赖组件明细 |

### 4. 停止与清理

```bash
# 停止但保留数据卷
docker compose -f docker-compose.full.yml down

# 停止并清除数据（数据库、对象存储、队列全部重置）
docker compose -f docker-compose.full.yml down -v
```

### 服务拓扑与数据卷

| 容器名 | 镜像 | 端口 | 数据卷 |
| --- | --- | --- | --- |
| `modelforge-full-mysql` | `mysql:8.0` | `3306` | `mysql_data` |
| `modelforge-full-redis` | `redis:7` | `6379` | `redis_data` |
| `modelforge-full-rabbitmq` | `rabbitmq:3.13-management` | `5672` / `15672` | `rabbitmq_data` |
| `modelforge-full-minio` | `pgsty/silo:latest` | `9000` / `9001` | `minio_data` |
| `modelforge-full-backend` | 本地构建 `Dockerfile.backend` | `8080` | 挂载 `runtime/` 四个目录 |
| `modelforge-full-frontend` | 本地构建前端 `Dockerfile` | `3000` | — |
| `modelforge-full-prometheus` | `prom/prometheus:v2.54.1` | `9090` | 只读挂载 `docker/prometheus.yml` |
| `modelforge-full-grafana` | `grafana/grafana:10.4.2` | `3001` | `grafana_data` + 只读大盘 JSON |

启动顺序由健康检查驱动：`backend` 等待 MySQL、Redis、RabbitMQ 全部 `healthy`、MinIO 启动完成后才拉起。Prometheus 与 Grafana 属于 `monitoring` profile，仅在显式传入 `--profile monitoring` 时启动。

---

## 可观测入口

| 入口 | 路径 | 用途 |
| --- | --- | --- |
| Prometheus 指标 | `/actuator/prometheus` | JVM、HTTP、连接池、自定义业务计数 |
| 健康检查 | `/actuator/health` | 数据库 / Redis / 队列 / 存储连通性（`show-details: always`） |
| Metrics 目录 | `/actuator/metrics` | 指标名与维度枚举 |
| RabbitMQ 管理台 | `http://localhost:15672` | 队列深度、消费者、消息速率、死信排查 |
| MinIO 控制台 | `http://localhost:9001` | `modelforge-assets` 桶、对象浏览、去重效果核验 |
| Swagger UI | `/swagger-ui/index.html` | 接口调试与契约查看（默认关闭，按需开启） |
| Prometheus | `http://localhost:9090` | 指标抓取与 PromQL 查询（`--profile monitoring`） |
| Grafana | `http://localhost:3001` | NPU 算力运维大盘（`--profile monitoring`） |

日志格式已统一注入 `traceId`，可与 Agent Trace、任务状态日志对照定位：

```text
%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level [%X{traceId}] %logger{36} - %msg%n
```

---

## 企业级收官特性

| 特性 | 落地方式 |
| --- | --- |
| **Transactional Outbox** | 业务写库与消息记录在同一本地事务内落入 Outbox 本地消息表，由后台投递器异步发往 RabbitMQ，失败重试直至消费成功，保证「数据库已提交但消息丢失」场景下的最终一致性 |
| **Flyway 数据库版本演进** | `V1__init_schema.sql` → `V2` → `V3` 增量脚本纳入 Flyway 管理，启动即自动迁移并校验 checksum，环境间表结构可追溯、可回放 |
| **Access + Refresh 双 Token** | 短时效 Access Token 承载接口鉴权，Refresh Token 走独立续期端点，前端拦截 401 后静默换票重放，实现登录态无感续期 |
| **Micrometer Histogram 分位直方图** | HTTP 与业务指标开启 `percentiles-histogram`，Prometheus 侧直接以 `_bucket` 计算 P50 / P95 / P99，避免客户端预计算分位带来的聚合失真 |
| **可选监控编排** | `docker-compose.full.yml` 内置 `monitoring` profile，一条命令拉起 Prometheus + Grafana，不启动时主栈完全不受影响 |

```bash
# 仅启动主栈（默认，不含监控）
docker compose -f docker-compose.full.yml --env-file .env up -d

# 主栈 + 监控：Prometheus 9090 / Grafana 3001
docker compose -f docker-compose.full.yml --env-file .env --profile monitoring up -d
```

Grafana 管理员账号由 `GRAFANA_USER` / `GRAFANA_PASSWORD` 控制（默认 `admin` / `admin`），预置大盘挂载自 `docker/grafana-dashboard.json`，数据源指向 `http://prometheus:9090`。

**延伸阅读**

- [架构与场景说明](docs/ARCHITECTURE_AND_SCENARIOS.md)：模块边界、关键链路时序、双运行时与故障降级场景推演
- [性能压测报告](docs/benchmark/BENCHMARK_REPORT.md)：测试环境、场景口径、Prometheus 指标增量核验与调优建议

---

## 性能压测基准

> 实测时间 **2026-12-08**；环境 AMD Ryzen 7 5800H（16 逻辑核）/ 15.9 GB；被测服务为本机单实例 Spring Boot 3.5.0 + Java 17 + L1 Caffeine + L2 Redis + Redisson + MySQL 8.0 + RabbitMQ 3.13 + MinIO；压测客户端为 Node.js v24.14.0 × 4 `worker_threads` HTTP Keep-Alive（并发 160 / JVM C2 JIT 预热 2,000 req）。数字用于工程验证与简历量化，不等同于生产 SLA。

| 压测场景 | 请求量 / 并发 | QPS | P95 (ms) | P99 (ms) | 实测结论 |
| --- | --- | --- | --- | --- | --- |
| L1+L2 多级缓存热点读 `GET /models/{id}` | 10,000 / c=160 | **7031.62** | 40.81 | **61.98** | 10,000/10,000 成功；L1 Caffeine + L2 Redis 零回源 MySQL（对比无缓存列表 3049.71 QPS 提升 **2.31x**） |
| 多级缓存空值哨兵穿透防护 `GET /models/99999999` | 10,000 / c=160 | **9151.35** | 26.21 | **39.91** | 0 HTTP 5xx / 网络错误，L1 + Redis `"__NULL__"` 哨兵拦截空洞穿透 |
| Redis Lua 滑动窗口限流（20 req/60s） | 40 瞬时 / c=40 | 79.63 | 491.62 | 496.54 | **20 放行 / 20 拦截**，超放率 **0%** |
| Redis SETNX 同 Key 幂等 | 30 瞬时 / c=30 | 156.48 | 83.42 | 191.55 | **1 放行 / 29 拦截**，重复执行率 **0%** |
| RabbitMQ + DB CAS 异步链路 | 54 任务 / c=18 | 80.26（提交） | 303.83 | 304.32 | **54/54（100%）SUCCESS**，端到端排空 **2020.95ms**（26.72 jobs/s） |
| MinIO SHA-256 内容寻址去重 | 10 次 × 2MB `.pth` | — | 105.15（命中） | — | 逻辑 20MB → 物理 **2MB（节省 90%）**；去重命中 **9/10**；冷写 235.8ms，命中均值 **87.72ms** |

**一键复现**

```bash
node scripts/benchmark/run_benchmarks.mjs
```

脚本位于 [`scripts/benchmark/run_benchmarks.mjs`](scripts/benchmark/run_benchmarks.mjs)，默认压测 `http://127.0.0.1:8080`；运行前请先启动后端及 MySQL / Redis / RabbitMQ / MinIO（见上文 [Docker Compose 快速启动](#docker-compose-快速启动)）。完整测试环境、场景口径、Prometheus 指标增量核验与调优建议见 [`docs/benchmark/BENCHMARK_REPORT.md`](docs/benchmark/BENCHMARK_REPORT.md)，原始数据见 [`docs/benchmark/benchmark_results.json`](docs/benchmark/benchmark_results.json)。

---

## CI 持续集成

`.github/workflows/ci.yml` 在 `push` / `pull_request` 到 `main` 时触发，两个 Job 并行执行：

| Job | 运行环境 | 关键步骤 |
| --- | --- | --- |
| `backend-test` | `ubuntu-latest` + Temurin JDK 17 | `actions/setup-java@v4`（Maven 缓存）→ 定向执行 `RuntimeExecutorRegistryTest`、`Phase2CoreUnitTest`、`Phase3EnterpriseUnitTest`、`Sprint1ReliabilityUnitTest`、`Sprint2EnterpriseUnitTest`、`Sprint4AuditRbacUnitTest`、`Sprint5EnterpriseIntegrationTest`、`Sprint6FinalPolishUnitTest`、`AiServiceStreamTest`、`MultiLevelCacheOptimizationTest` |
| `frontend-build` | `ubuntu-latest` + Node 20 | `actions/setup-node@v4`（npm 缓存）→ `npm ci` → `npm run build` |

同一分支的旧工作流会被自动取消（`concurrency`），避免重复排队。

---

## 本地开发

### 启动依赖服务

```bash
cd npu-inference-platform-backend
docker compose -f docker-compose.dev.yml --env-file .env up -d
```

仅启动 MySQL 与 Redis，后端在 IDE 中以 `dev` profile 运行，热加载更快。

### 启动后端

```bash
cd npu-inference-platform-backend
./mvnw spring-boot:run
```

或在 IDEA 中以 JDK 17 运行 `com.example.demo.DemoApplication`，默认端口 `8080`。

### 启动前端

```bash
cd npu-inference-platform-frontend
npm install
npm run dev
```

Vite 开发服务会把 `/api` 代理到 `http://localhost:8080`。

### 配置项分组速查

| 配置前缀 | 作用 |
| --- | --- |
| `npu.runtime` | 运行时默认模式与降级开关 |
| `npu.task` | 看门狗开关、扫描间隔、超时阈值 |
| `npu.remote` | SSH 板卡地址、远程目录、推理命令模板 |
| `model.conversion` | 转换工作目录与命令模板 |
| `minio` | 对象存储端点、密钥、桶名、预签名有效期 |
| `agent` | Agent 只读模式、Trace、工具结果截断长度 |
| `deployment-readiness` | 就绪性评估各阈值 |
| `modelforge.lock` / `modelforge.async` | 分布式锁与幂等 TTL |

---

## 项目结构

```text
.
├── .github/workflows/ci.yml                    # 后端单测 + 前端构建
├── npu-inference-platform-backend/
│   ├── docker-compose.dev.yml                  # 本地依赖（MySQL + Redis）
│   ├── docker-compose.full.yml                 # 全栈编排（含 MQ / MinIO）
│   ├── Dockerfile.backend
│   ├── docs/sql/                               # 建表脚本与增量 DDL
│   └── src/main/
│       ├── java/com/example/demo/
│       │   ├── controller/                     # REST 接口
│       │   ├── service/                        # 业务服务
│       │   ├── runtime/                        # 双运行时执行器
│       │   ├── mq/                             # 任务队列与看门狗
│       │   ├── agent/                          # Agent 编排与工具
│       │   └── rag/                            # 知识库与检索
│       └── resources/
│           ├── application.yml
│           ├── application-dev.yml
│           └── application-docker.yml          # 容器内 profile
└── npu-inference-platform-frontend/
    ├── Dockerfile
    ├── package.json
    └── src/                                    # 页面、组件、请求封装
```

> 后端 Java 包名仍为 `com.example.demo`，以保持现有 IDE 配置与源码引用兼容；项目目录与 Maven 构件名已统一为 ModelForge / npu-inference-platform。

---

## 常见问题

**Q：没有 NPU 板卡能跑通全部功能吗？**
可以。默认 `NPU_RUNTIME_MODE=SIMULATED_CLUSTER`，转换、批量推理、就绪性评估、Agent 与 RAG 均可在纯 CPU 环境完成。切换到 `SSH_EDGE_NPU` 只需配置 `NPU_HOST` / `NPU_USERNAME` / `NPU_PASSWORD`。

**Q：启动时 backend 一直不健康？**
按依赖顺序排查：`docker compose ps` 查看 MySQL / Redis / RabbitMQ 是否 `healthy`；RabbitMQ 首次启动初始化较慢，健康检查间隔为 15s、重试 10 次。

**Q：上传同一个模型为什么没有产生新对象？**
这是 SHA-256 内容寻址去重的预期行为——指纹一致即复用已有对象，只有在版本记录层面新增引用。

**Q：MinIO 控制台登录失败？**
容器内账号密码来自环境变量 `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD`（默认 `modelforge` / `modelforge123`），后端使用的 `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` 必须与之保持一致。

**Q：Swagger UI 打不开？**
`application-docker.yml` 中默认 `SWAGGER_UI_ENABLED=false`，需要显式设置为 `true` 并重启后端。

---

## 安全说明

- 所有密钥（数据库、LLM、NPU、MinIO）均通过环境变量注入，仓库内不保存真实凭据。
- Agent 默认 `readonly-mode: true`，写操作必须显式放开并经过风险确认。
- `target/`、`node_modules/`、`dist/`、`runtime/` 下的模型文件与日志不纳入版本控制。
