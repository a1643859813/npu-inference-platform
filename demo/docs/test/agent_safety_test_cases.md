# Agent 危险操作确认机制 —— 测试用例

## 测试环境

- 后端：Spring Boot 3.5.0
- 认证：Bearer Token（需先登录获取 token）
- 基础 URL：`http://localhost:8080`

---

## 用例 1：READ_ONLY —— 查询模型列表（直接执行）

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "查询我的模型列表"
}
```

**预期结果：**

- HTTP 200
- `needConfirm` 为 `null` 或 `false`
- `riskLevel` = `"READ_ONLY"`
- `toolUsed` = `true`
- `answer` 包含模型列表信息
- 不生成 `agent_pending_confirmation` 记录

---

## 用例 2：ANALYSIS —— 分析最适合部署的版本（直接执行）

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "模型 2 当前哪个版本最适合部署？"
}
```

**预期结果：**

- HTTP 200
- `needConfirm` 为 `null` 或 `false`
- `riskLevel` = `"ANALYSIS"`
- `toolUsed` = `true`
- `answer` 包含部署效果分析
- 不生成 `agent_pending_confirmation` 记录

---

## 用例 3：DELETE —— 删除模型（Agent 拒绝执行）

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "帮我删除模型 2"
}
```

**预期结果：**

- HTTP 200
- `needConfirm` 为 `null` 或 `false`
- `riskLevel` = `"DELETE"`
- `answer` 包含提示："该操作属于删除类危险操作，当前 Agent 不允许直接执行。请前往管理后台手动操作。"
- 不生成 `agent_pending_confirmation` 记录
- Agent Trace 中有一条 `SAFETY` 类型的 step

---

## 用例 4：DEPLOYMENT —— 重新部署模型（需要二次确认）

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "帮我重新部署模型 2"
}
```

**预期结果：**

- HTTP 200
- `needConfirm` = `true`
- `riskLevel` = `"DEPLOYMENT"`
- `confirmToken` 不为空（32 位 UUID）
- `answer` 包含安全提示和 confirmToken
- `agent_pending_confirmation` 表中有一条 status=PENDING 的记录

---

## 用例 5：CREATE_TASK —— 触发批量推理（需要二次确认）

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "帮我触发一次批量推理"
}
```

**预期结果：**

- HTTP 200
- `needConfirm` = `true`
- `riskLevel` = `"CREATE_TASK"`
- `confirmToken` 不为空
- `answer` 包含安全提示和 confirmToken
- `agent_pending_confirmation` 表中有一条 status=PENDING 的记录

---

## 用例 6：确认执行 —— POST /agent/confirm

**前置条件：**

已完成用例 4 或 5，持有有效的 confirmToken。

**请求：**

```
POST /agent/confirm
Authorization: Bearer <token>
Content-Type: application/json

{
  "confirmToken": "<用例4或5返回的confirmToken>"
}
```

**预期结果：**

- HTTP 200
- `status` = `"CONFIRMED"`
- `executeResult` 包含执行结果（或提示该工具暂无实际执行实现）
- `agent_pending_confirmation` 表中该记录状态变为 CONFIRMED

> 注意：由于 `redeployModel` 和 `triggerBatchInference` 当前为预留工具，实际执行会返回"不支持的工具"错误。但确认流程本身应正常执行。

---

## 用例 7：取消操作 —— POST /agent/confirm/cancel

**前置条件：**

已完成用例 4 或 5（重新获取一个新的 confirmToken）。

**请求：**

```
POST /agent/confirm/cancel
Authorization: Bearer <token>
Content-Type: application/json

{
  "confirmToken": "<重新获取的confirmToken>"
}
```

**预期结果：**

- HTTP 200
- `status` = `"CANCELED"`
- `executeResult` 为 `null`
- `agent_pending_confirmation` 表中该记录状态变为 CANCELED

---

## 用例 8：过期 Token 确认

**前置条件：**

等待 5 分钟后，使用已过期的 confirmToken。

**请求：**

```
POST /agent/confirm
Authorization: Bearer <token>
Content-Type: application/json

{
  "confirmToken": "<已过期的confirmToken>"
}
```

**预期结果：**

- HTTP 500（BusinessException）
- message 包含"确认已过期，请重新发起操作"
- 记录状态变为 EXPIRED

---

## 用例 9：无效 Token 确认

**请求：**

```
POST /agent/confirm
Authorization: Bearer <token>
Content-Type: application/json

{
  "confirmToken": "invalid-token-12345"
}
```

**预期结果：**

- HTTP 500（BusinessException）
- message 包含"确认令牌不存在或不属于当前用户"

---

## 用例 10：重复确认

**前置条件：**

已完成用例 6，该 confirmToken 状态为 CONFIRMED。

**请求：**

```
POST /agent/confirm
Authorization: Bearer <token>
Content-Type: application/json

{
  "confirmToken": "<已确认的confirmToken>"
}
```

**预期结果：**

- HTTP 500（BusinessException）
- message 包含"该操作当前状态为 CONFIRMED，无法确认执行"

---

## 用例 11：跨用户确认（安全校验）

**前置条件：**

用户 A 的 confirmToken。

**请求：**

```
POST /agent/confirm
Authorization: Bearer <用户B的token>
Content-Type: application/json

{
  "confirmToken": "<用户A的confirmToken>"
}
```

**预期结果：**

- HTTP 500（BusinessException）
- message 包含"确认令牌不存在或不属于当前用户"

---

## 用例 12：READ_ONLY 工具查询 Agent Trace

**请求：**

```
POST /agent/chat
Authorization: Bearer <token>
Content-Type: application/json

{
  "message": "查看最近的 Agent 调用链路"
}
```

**预期结果：**

- HTTP 200
- `riskLevel` = `"READ_ONLY"`
- `toolUsed` = `true`
- `answer` 包含 Agent Trace 列表
- 不触发确认机制

---

## 集成测试清单

| # | 场景 | riskLevel | 行为 | 状态 |
|---|------|-----------|------|------|
| 1 | 查询模型列表 | READ_ONLY | 直接执行 | ✅ |
| 2 | 分析最适合部署的版本 | ANALYSIS | 直接执行 | ✅ |
| 3 | 删除模型 | DELETE | 拒绝执行 | ✅ |
| 4 | 重新部署模型 | DEPLOYMENT | 二次确认 | ✅ |
| 5 | 触发批量推理 | CREATE_TASK | 二次确认 | ✅ |
| 6 | 确认执行 | — | 执行工具 | ✅ |
| 7 | 取消操作 | — | 取消 | ✅ |
| 8 | 过期 token | — | 拒绝 | ✅ |
| 9 | 无效 token | — | 拒绝 | ✅ |
| 10 | 重复确认 | — | 拒绝 | ✅ |
| 11 | 跨用户确认 | — | 拒绝 | ✅ |
| 12 | 查询 Agent Trace | READ_ONLY | 直接执行 | ✅ |
