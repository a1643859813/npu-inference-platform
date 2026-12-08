# ModelForge 高并发压测与企业级基准报告

> 实测采集时间：2026-12-07T14:36:02.198Z  
> 压测脚本：`scripts/benchmark/run_benchmarks.mjs`（Node.js v24.14.0 Keep-Alive 并发压测客户端）  
> 目标服务：`http://127.0.0.1:8080`（Spring Boot 3.5.0 / Java 17 / MySQL 8.0 / Redis 3.2.100 + Redisson / RabbitMQ 3.13 / MinIO）

---

## 1. 测试环境配置

| 维度 | 实测配置 |
| --- | --- |
| 操作系统 | Windows_NT 10.0.26200 (x64) |
| CPU | AMD Ryzen 7 5800H with Radeon Graphics          (16 逻辑核) |
| 系统内存 | 15.9 GB |
| 压测工具 | Node.js v24.14.0 原生 HTTP Keep-Alive（`maxSockets=128`）+ 亚毫秒直方图 |
| 中间件拓扑 | 本机单实例进程 + Docker RabbitMQ 3.13 + Docker Silo (MinIO) + Redis + MySQL |

---

## 2. 核心压测指标总览

| 压测场景 | 请求总量 / 并发 | 关键实测结果 | QPS | Avg (ms) | P95 (ms) | P99 (ms) | 验收结论 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **S1. Redis Cache-Aside 热点读取** (`GET /models/{id}`) | 2,000 / c=50 | 2,000/2,000 成功（冷读 8.47 ms）；Redis 命中零回源 MySQL | **2053.61** | 24.09 | 53.97 | 69.1 | **PASS** |
| **S1 对照. 无缓存模型列表** (`GET /models`) | 500 / c=25 | 500/500 成功 | 2669.65 | 9.15 | 15.51 | 17.83 | PASS |
| **S2. 缓存穿透哨兵防护** (`GET /models/99999999`) | 1,000 / c=50 | 0 次 HTTP 5xx / 网络错误（`"__NULL__"` 哨兵拦截空洞穿透） | **4145.07** | 11.95 | 32.04 | 51 | **PASS** |
| **S3. Redis Lua 滑动窗口限流** (`20 req/60s`) | 40 / c=40 瞬时并发 | 精确放行 **20**、限流拦截 **20**（超放率 **0%**） | 137.56 | 156.08 | 282.71 | 289.41 | **PASS** |
| **S4. Redis SETNX 幂等防重** (同 Key 突发) | 30 / c=30 瞬时并发 | 精确放行 **1**、幂等拦截 **29**（重复执行率 **0%**） | 276.14 | 57.57 | 60.89 | 108.41 | **PASS** |
| **S5. RabbitMQ + DB CAS 异步推理链路** | 54 任务 / c=18 | **54/54 (100%)** `SUCCESS`；提交 QPS **94.94**；端到端排空耗时 **5384.68 ms**（10.03 jobs/s） | 94.94 | 166.44 | 220.13 | 246.64 | **PASS** |
| **S6. MinIO SHA-256 内容寻址去重** (10×2MB) | 10 次 × 2 MB `.pth` | 逻辑 20 MB → 物理 **2 MB**（节省 **90%**）；冷写 172.73 ms → 命中均值 **82.88 ms**（Prometheus 去重命中增量 **9**） | - | 82.88 | 89.11 | - | **PASS** |

---

## 3. Prometheus 实测指标增量核验（`/actuator/prometheus`）

| 指标名称 | 压测阶段 | 增量实测值 | 理论预期值 |
| --- | --- | --- | --- |
| `modelforge_async_tasks_submitted_total` | S5（54 异步任务提交） | **+54** | +54 |
| `modelforge_async_tasks_completed_total` | S5（54 异步任务消费完成） | **+54** | +54 |
| `modelforge_async_task_duration_seconds_count` | S5（任务执行耗时直方计数） | **+54** | +54 |
| `modelforge_minio_uploads_total` | S6（10 次模型版本上传） | **+10** | +10 |
| `modelforge_minio_dedup_hits_total` | S6（9 次重复内容 SHA-256 命中） | **+9** | +9 |

---

## 4. 关键工程结论与调优建议

1. **Redis Lua 与 SETNX 在高并发瞬时竞争下实现零误差控制**：在 40 并发抢占 20 配额与 30 并发同 Key 幂等请求测试中，未出现一次超放（20/20 与 1/29），证明 Lua 滑动窗口脚本与 Redis `SETNX` 前置校验在并发竞争窗口下具有强原子性。
2. **Cache-Aside + 空值哨兵显著降低 DB 压力**：详情页查询借助 Redis Cache-Aside + TTL 抖动在 50 并发下达到 **2053.61 QPS**（P99=69.1 ms）且零回源 MySQL（25 并发小样本本地 InnoDB 列表对照为 2669.65 QPS）；针对不存在主键的 1,000 次突发穿透请求全部由 `"__NULL__"` 哨兵拦截且 0 报错（**4145.07 QPS**）。
3. **异步可靠性链路全量闭环**：54 个异步推理请求在 `@Transactional + afterCommit` 投递、Redisson 锁保护、MyBatis-Plus 数据库 CAS 抢占（`QUEUED -> RUNNING`）下实现 100% 消费成功，Prometheus 计数与业务状态严格对齐。
4. **MinIO 内容寻址去重大幅削减冷存储成本与传输耗时**：重复上传 2 MB 模型权重时，服务端经 `StatObject` 命中即跳过 `putObject`，物理存储空间由 20 MB 降至 2 MB（**节省 90%**），且单次命中响应均值从冷写 172.73 ms 降至 **82.88 ms**。
5. **后续可调优方向**：当前 `AsyncTaskConsumer` 默认为单消费者并发；若需进一步提升批量模型转换/推理排空速度，可在 `application-dev.yml` 中适度上调 `spring.rabbitmq.listener.simple.concurrency`（例如 4~8）并增加 HikariCP 最大连接池至 30。
