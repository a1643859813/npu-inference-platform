# ModelForge 高并发压测与企业级基准报告

> 实测采集时间：2026-12-08T06:48:05.644Z  
> 压测脚本：`scripts/benchmark/run_benchmarks.mjs`（Node.js v24.14.0 4 Worker Threads Keep-Alive 并发客户端，JVM C2 JIT 预热后采集）  
> 目标服务：`http://127.0.0.1:8080`（Spring Boot 3.5.0 / Java 17 / L1 Caffeine + L2 Redis 3.2.100 + Redisson / MySQL 8.0 / RabbitMQ 3.13 / MinIO）

---

## 1. 测试环境与性能优化架构

| 维度 | 实测配置 |
| --- | --- |
| 操作系统 | Windows_NT 10.0.26200 (x64) |
| CPU | AMD Ryzen 7 5800H with Radeon Graphics          (16 逻辑核) |
| 系统内存 | 15.9 GB |
| 压测客户端 | Node.js v24.14.0 × 4 `worker_threads` HTTP Keep-Alive（总并发 160 / JIT 预热 2,000 req） |
| 后端热路径优化 | L1 Caffeine（详情 10s TTL + 鉴权 3s TTL 即时驱逐）+ L2 Redis `MGET` 单 RTT + 静态 `JwtParser` + `ThreadLocalRandom` TraceId + Tomcat 256 线程 + 禁用阻塞 STDOUT SQL 日志 |

---

## 2. 核心压测指标总览

| 压测场景 | 请求总量 / 并发 | 关键实测结果 | QPS | Avg (ms) | P95 (ms) | P99 (ms) | 验收结论 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **S1. L1+L2 多级缓存热点读取** (`GET /models/{id}`) | 10,000 / c=160 | 10,000/10,000 成功（冷读 7.55 ms）；L1+L2 命中零回源 MySQL（对比无缓存列表提升 **2.31x**） | **7031.62** | 21.26 | 40.81 | 61.98 | **PASS** |
| **S1 对照. 无缓存模型列表** (`GET /models`) | 1,000 / c=40 | 1,000/1,000 成功（直查本地 InnoDB） | 3049.71 | 11.69 | 34.53 | 70.46 | PASS |
| **S2. 多级缓存穿透哨兵防护** (`GET /models/99999999`) | 10,000 / c=160 | 0 次 HTTP 5xx / 网络错误（L1 + Redis `"__NULL__"` 哨兵拦截空洞穿透） | **9151.35** | 16.71 | 26.21 | 39.91 | **PASS** |
| **S3. Redis Lua 滑动窗口限流** (`20 req/60s`) | 40 / c=40 瞬时并发 | 精确放行 **20**、限流拦截 **20**（超放率 **0%**） | 79.63 | 283.19 | 491.62 | 496.54 | **PASS** |
| **S4. Redis SETNX 幂等防重** (同 Key 突发) | 30 / c=30 瞬时并发 | 精确放行 **1**、幂等拦截 **29**（重复执行率 **0%**） | 156.48 | 79.14 | 83.42 | 191.55 | **PASS** |
| **S5. RabbitMQ + DB CAS 异步推理链路** | 54 任务 / c=18 | **54/54 (100%)** `SUCCESS`；提交 QPS **80.26**；端到端排空耗时 **2020.95 ms**（26.72 jobs/s） | 80.26 | 197.76 | 303.83 | 304.32 | **PASS** |
| **S6. MinIO SHA-256 内容寻址去重** (10×2MB) | 10 次 × 2 MB `.pth` | 逻辑 20 MB → 物理 **2 MB**（节省 **90%**）；冷写 235.8 ms → 命中均值 **87.72 ms**（Prometheus 去重命中增量 **9**） | - | 87.72 | 105.15 | - | **PASS** |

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

## 4. 关键工程结论与调优验证

1. **L1 Caffeine + L2 Redis 多级缓存与鉴权热路径优化显著放大读吞吐**：通过 `LoginInterceptor` 短时 L1 鉴权缓存（结合登出与改角即时主动驱逐）、单 RTT Redis `MGET` 兜底、静态复用 `JwtParser`、无锁 `ThreadLocalRandom` TraceId、`ModelAssetService` L1+L2 缓存以及关闭阻塞式控制台 SQL 日志，160 并发下热点详情读达到 **7031.62 QPS**（P95=40.81 ms / P99=61.98 ms），相对无缓存 InnoDB 列表查询（3049.71 QPS）实测提升 **2.31x**；空值穿透防护在 160 并发、10,000 次突发下达到 **9151.35 QPS** 且 0 报错。
2. **Redis Lua 与 SETNX 在高并发瞬时竞争下实现零误差控制**：在 40 并发抢占 20 配额与 30 并发同 Key 幂等请求测试中，未出现一次超放（20/20 与 1/29），证明 Lua 滑动窗口脚本与 Redis `SETNX` 前置校验在并发竞争窗口下具有强原子性。
3. **异步可靠性链路全量闭环**：54 个异步推理请求在 `@Transactional + afterCommit` 投递、Transactional Outbox 兜底、Redisson 锁保护、MyBatis-Plus 数据库 CAS 抢占（`QUEUED -> RUNNING`）与 4 线程消费并发下实现 100% 消费成功，Prometheus 计数与业务状态严格对齐。
4. **MinIO 内容寻址去重大幅削减冷存储成本与传输耗时**：重复上传 2 MB 模型权重时，服务端经 `StatObject` 命中即跳过 `putObject`，物理存储空间由 20 MB 降至 2 MB（**节省 90%**），且单次命中响应均值从冷写 235.8 ms 降至 **87.72 ms**。
