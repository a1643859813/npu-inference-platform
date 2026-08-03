# Agent Trace Test Cases

## 1. 查询我的模型列表

请求：

```text
查询我的模型列表
```

预期：

- 生成一条 `agent_trace`
- `agent_trace.status = SUCCESS`
- 生成 `TOOL` step
- `stepName = queryModelList`
- `/agent/chat` 返回包含 `traceId`

## 2. 帮我生成模型 2 的部署效果报告

请求：

```text
帮我生成模型 2 的部署效果报告
```

预期：

- 生成一条 `agent_trace`
- 生成 `TOOL` step
- `stepName = generateModelReport`
- 当前项目内报告聚合逻辑会在 `generateModelReport` 工具内部查询模型版本、转换任务、部署任务、批量推理和压缩实验数据
- 生成 `FINAL` step

## 3. 最近失败的任务有哪些？

请求：

```text
最近失败的任务有哪些？
```

预期：

- 生成一条 `agent_trace`
- 生成 `TOOL` step
- `stepName = queryUnifiedTaskList`
- 工具入参包含 `status = FAILED`

## 4. 最近一次 Agent 调用了哪些工具？

请求：

```text
最近一次 Agent 调用了哪些工具？
```

预期：

- 调用 `queryAgentTrace`
- 返回最近 Agent Trace 列表
- 返回每条 trace 的 step 摘要，包含 `stepType`、`stepName`、`latencyMs`、`status`

## 5. 查看 traceId 为 xxx 的调用链路

请求：

```text
查看 traceId 为 具体traceId 的调用链路
```

预期：

- 调用 `queryAgentTrace`
- 工具入参包含指定 `traceId`
- 返回 trace 主信息和完整 steps 列表
