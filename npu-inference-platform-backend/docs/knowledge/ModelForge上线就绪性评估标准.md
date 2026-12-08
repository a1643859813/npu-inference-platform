# ModelForge 上线就绪性评估标准

> 适用对象：模型工程师、测试工程师、发布负责人
> 适用场景：模型资产上线评审、板端部署前准入、版本复评

## 1. 上线前检查清单

| 序号 | 检查项 | 判定依据 | 不通过后果 |
| --- | --- | --- | --- |
| 1 | 格式完整性 | 模型版本 `format` 为 HXNN（板端）或 ONNX/PTH（模拟集群）；文件可被解析，大小非 0 | 无法进入部署流程 |
| 2 | SHA-256 校验 | 重新计算的摘要与入库指纹一致，且对象已存在于 MinIO `modelforge-assets` 桶 | 视为文件损坏或被篡改，阻断上线 |
| 3 | 对象存储落盘 | `objectKey` 可下载，预签名 URL 可访问（有效期 3600s） | 板端拉取模型失败 |
| 4 | 单图基准延迟 | 单图推理 `SUCCESS`，`latencyMs` 不高于基线 | 记为性能风险 |
| 5 | 批量推理基准 | 批量任务成功率 ≥ 95%，平均延迟 ≤ 20ms，平均置信度 ≥ 0.80 | 触发扣分或阻断 |
| 6 | 精度阈值 | 压缩实验 `accuracyDrop` ≤ 0.03 | 精度回归，阻断上线 |
| 7 | 部署验证 | 存在成功的板端单图部署任务（可配置为必需） | 记为阻断项 |

## 2. 评估分级

平台由 `DeploymentReadinessAssessmentService` 汇总模型版本、转换任务、部署任务、批量推理与压缩实验五类证据，经 `DeploymentReadinessRuleEngine` 打分（满分 100，最低 0 分），输出 `ReadinessAssessment` 结论。

代码中的状态枚举与通用 PASS/WARN/FAIL 语义对应如下：

| 平台状态 | 通用等级 | 触发条件 | 处置 |
| --- | --- | --- | --- |
| `READY` | PASS | 得分 ≥ 80 且不存在 HIGH 风险 | 可进入人工确认与发布流程 |
| `CAUTION` | WARN | 得分 ≥ 60 但 < 80，或存在未消除的中风险 | 允许灰度，须登记风险与回滚方案 |
| `NOT_READY` | FAIL | 得分 < 60，或存在阻断级 HIGH 风险 | 禁止上线，整改后重新评估 |
| `UNKNOWN` | 无法判定 | 模型完全没有版本数据 | 先完成模型上传与转换 |

## 3. 评分规则与阻断项

以下为扣分项，其中 HIGH 风险同时构成阻断项：

- 模型无任何版本数据：直接 `UNKNOWN`，得 0 分；
- 选中版本不是 HXNN（板端不可直接部署）：-25（HIGH）；
- 不存在可部署的 HXNN 版本（`require-hxnn-version=true`）：-25（HIGH）；
- 最近一次模型转换 `FAILED`：-20（HIGH）；
- 无批量推理验证（`require-successful-batch-inference=true`）：-25（HIGH）；
- 批推理成功率低于 0.95：-20（HIGH）；
- 平均延迟高于 20ms：-10（MEDIUM）；
- 平均置信度低于 0.80：-10（MEDIUM）；
- 最近一次部署/推理任务 `FAILED`：-15（HIGH）；
- 无成功部署任务（`require-successful-deployment-task=true`）：-15（HIGH）；
- 压缩实验精度下降超过 0.03：-15（HIGH）。

阈值统一由 `deployment-readiness.*` 配置，禁止在文档或脚本中硬编码；调整阈值必须走配置变更评审。

## 4. 阻断项处理规范

1. **定位**：从评估报告的 `risks` 中筛出 `level=HIGH` 的条目，按 `evidenceRefs` 回溯到具体 `conversionTaskId`、`batchTaskId`、`deploymentTaskId` 或 `experimentId`。
2. **修复**：格式问题重新转换；转换失败检查算子兼容性、输入 shape 与源/目标格式；部署失败检查 `stdout/stderr`、`LD_LIBRARY_PATH`、模型路径与 ELF 权限；精度问题回退量化档位或降低剪枝比例后重新微调。
3. **复评**：修复后必须重新发起评估，生成新的 `assessmentId`；不得复用旧报告或手工修改 `status`、`score`。
4. **留痕**：评估结论、风险清单、建议项与证据 JSON 随 `DeploymentReadinessAssessment` 持久化，作为发布审批附件。
5. **例外**：任何 `CAUTION` 放行必须由发布负责人签字，并明确回滚版本与观察窗口；`NOT_READY` 不允许例外放行。
