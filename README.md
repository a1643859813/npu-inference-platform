# NPU Inference Platform

NPU 推理管理平台，面向模型资产管理、模型转换与压缩、NPU 部署、推理分析和 Agent 工具调用等场景，提供从模型准备到部署验证的统一管理能力。

## 项目结构

```text
.
├── npu-inference-platform-backend/   # Spring Boot 后端
└── npu-inference-platform-frontend/  # Vue 3 前端
```

后端源码仍然使用 Java 包名 `com.example.demo`，这样可以保持现有 IDEA 配置和源码引用兼容；项目目录和 Maven 项目名称已经调整为平台名称。

## 主要功能

- 用户注册、登录、验证码和权限校验
- 模型资产与模型版本管理
- 模型转换、压缩实验和性能分析
- NPU 目标板连接、部署任务和部署就绪性检查
- 单张图片推理、批量推理和推理结果分析
- RAG 知识库、文档管理和检索问答
- Agent 意图识别、工具调用、风险确认和执行链路追踪
- MySQL 业务数据持久化与 Redis 会话管理

## 系统架构

```mermaid
flowchart LR
    U[用户] --> FE[Vue 3 前端\nElement Plus + Axios]
    FE --> API[Spring Boot REST API\n端口 8080]

    API --> AUTH[认证与权限\nJWT + 登录拦截器]
    API --> BIZ[业务服务层\n模型 / 版本 / 任务 / 文档]
    API --> AGENT[Agent 编排层\n意图识别 → 参数抽取 → 工具选择]

    AGENT --> TOOLS[Agent 工具层\n查询 / 转换 / 部署 / 推理 / 分析]
    TOOLS --> BIZ
    AGENT --> TRACE[Trace 与风险确认\n工具日志 / 任务状态 / 人工确认]

    BIZ --> MYSQL[(MySQL\n业务数据与任务记录)]
    AUTH --> REDIS[(Redis\n会话 / 黑名单 / 缓存)]
    AGENT --> LLM[LLM 服务\n意图理解与回答生成]
    BIZ --> RAG[RAG 知识库\n文档解析 / 向量检索]
    RAG --> LLM

    TOOLS --> SSH[SSH / 远程命令]
    SSH --> NPU[NPU 目标板\n模型文件 / ELF / 推理程序]
    NPU -->|推理结果 JSON| TOOLS
```

核心调用链是：用户请求先到达后端 API，Agent 编排层根据意图选择白名单工具，工具通过业务服务访问数据库或调用 NPU 目标板，最后由 Agent 汇总结构化结果并返回给前端。部署、删除等高风险操作会经过风险校验和人工确认，并记录完整执行链路。

## 技术栈

- 后端：Java 17、Spring Boot 3、MyBatis-Plus、MySQL、Redis
- Agent：自研工具编排流程，支持 LangChain4j 和 LangGraph4j 相关能力
- 前端：Vue 3、Vue Router、Element Plus、Axios、Vite
- NPU 连接：SSH 远程命令执行、模型文件上传和推理结果回传

## 本地启动

### 1. 启动依赖服务

进入后端目录，使用 Docker 启动 MySQL 和 Redis：

```bash
cd npu-inference-platform-backend
docker compose -f docker-compose.dev.yml --env-file .env up -d
```

首次使用时，可以参考 `.env.example` 创建 `.env`，并按本机环境填写数据库、Redis、LLM 和 NPU 配置。

### 2. 启动后端

使用 IDEA 打开 `npu-inference-platform-backend`，选择 JDK 17，运行 `com.example.demo.DemoApplication`。默认端口为 `8080`。

也可以使用 Maven：

```bash
./mvnw spring-boot:run
```

### 3. 启动前端

```bash
cd npu-inference-platform-frontend
npm install
npm run dev
```

前端开发服务默认运行在 Vite 提供的本地地址，接口代理指向后端 `8080` 端口。

## Docker 全量启动

后端目录中的 `docker-compose.full.yml` 可以同时启动前端、后端、MySQL 和 Redis：

```bash
cd npu-inference-platform-backend
docker compose -f docker-compose.full.yml --env-file .env up --build -d
```

NPU 板端驱动、模型文件、ELF 推理程序和数据集不打包进镜像，需要通过环境变量和挂载目录单独配置。

## 说明

- `target/`、`node_modules/`、`dist/`、本地配置、日志和模型文件不会提交到 Git。
- 部署或推理功能需要配置可访问的 NPU 目标板及对应运行时环境。
- LLM、Embedding、MySQL 和 Redis 参数请使用本地环境变量，不要把真实密钥提交到仓库。
