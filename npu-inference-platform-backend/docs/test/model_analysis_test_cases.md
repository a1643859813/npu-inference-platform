# Model Analysis Test Cases

## 1. 对比模型版本 3 和 4

接口：

```http
GET /model-analysis/compare?baseVersionId=3&compareVersionId=4
```

预期：

- 返回 `baseVersionMetrics`
- 返回 `compareVersionMetrics`
- 返回 `sizeReductionRate`
- 返回 `latencyReductionRate`
- 返回 `confidenceDrop`
- 返回 `successRateDiff`
- 返回 `conclusion`

## 2. 分析模型 2 的整体部署效果

接口：

```http
GET /model-analysis/report?modelId=2
```

预期：

- 返回模型基本信息
- 返回版本指标列表
- 返回最近转换、部署、批量推理、压缩实验数据
- 返回 `recommendedVersion`
- 返回自然语言 `conclusion`

## 3. 对比最近两次批量推理任务

接口：

```http
GET /model-analysis/batch-compare?baseBatchTaskId=1&compareBatchTaskId=2
```

预期：

- 返回 `baseBatchMetrics`
- 返回 `compareBatchMetrics`
- 返回 `latencyDiff`
- 返回 `successRateDiff`
- 返回 `avgConfidenceDiff`
- 返回 `targetDistributionDiff`

## 4. 问 Agent：模型 2 当前哪个版本最适合部署？

请求：

```text
模型 2 当前哪个版本最适合部署？
```

预期：

- 触发工具 `analyzeModelPerformance`
- 工具入参：`{"modelId": 2}`
- 返回模型分析报告和推荐版本

## 5. 问 Agent：对比一下原始模型和压缩模型的推理延迟

第一版工具需要明确两个模型版本 ID。建议请求：

```text
对比一下模型版本 3 和模型版本 4 的推理延迟
```

预期：

- 触发工具 `compareModelVersions`
- 工具入参：`{"baseVersionId": 3, "compareVersionId": 4}`
- 返回延迟变化、置信度变化、成功率变化和结论
