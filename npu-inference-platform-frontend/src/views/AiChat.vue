<template>
  <div class="ops-console">
    <header class="console-bar surface-card">
      <div class="console-heading">
        <div class="console-title-row">
          <h2 class="console-title">NPU 智能运维控制台</h2>
          <span class="engine-pill">
            <span class="status-dot is-healthy" aria-hidden="true"></span>
            {{ mode === 'agent' ? 'Ops Agent · 工具编排' : 'SSE 流式引擎' }}
          </span>
        </div>
        <p class="console-subtitle">
          {{
            mode === 'agent'
              ? '自动调度模型资产查询、运行时探测与高危操作二次确认流程'
              : '实时流式解析模型转换、量化剪枝与板端 NPU 部署排障建议'
          }}
        </p>
      </div>

      <div class="console-actions">
        <div class="mode-switch" role="tablist" aria-label="对话模式">
          <button
            type="button"
            role="tab"
            :aria-selected="mode === 'sse'"
            class="mode-btn"
            :class="{ active: mode === 'sse' }"
            :disabled="sending"
            @click="switchMode('sse')"
          >
            <el-icon><ChatDotRound /></el-icon>
            <span>普通对话 (SSE)</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="mode === 'agent'"
            class="mode-btn"
            :class="{ active: mode === 'agent' }"
            :disabled="sending"
            @click="switchMode('agent')"
          >
            <el-icon><Cpu /></el-icon>
            <span>NPU Ops Agent</span>
          </button>
        </div>

        <el-button v-if="msgs.length" plain :disabled="sending" @click="clearConversation">
          清空对话
        </el-button>
        <el-button v-if="mode === 'agent'" plain @click="tracesVisible = true">执行记录</el-button>
        <el-badge
          v-if="mode === 'agent'"
          :value="pendingConfirmations.length"
          :hidden="!pendingConfirmations.length"
        >
          <el-button plain @click="confirmationsVisible = true">待确认操作</el-button>
        </el-badge>
      </div>
    </header>

    <section class="console-body surface-card">
      <div ref="list" class="msg-stream" @click="handleMarkdownClick">
        <div v-if="!msgs.length" class="welcome-stage">
          <div class="welcome-badge">
            <el-icon :size="26"><Cpu /></el-icon>
          </div>
          <h3 class="welcome-title">
            {{ mode === 'agent' ? 'NPU Ops Agent 已就绪' : 'ModelForge AI 运维助手' }}
          </h3>
          <p class="welcome-desc">
            {{
              mode === 'agent'
                ? '可直接执行平台受控工具调用，高风险变更将自动拦截并进入待确认队列。'
                : '支持流式代码输出、结构化排查清单与模型转换链路的工程级诊断。'
            }}
          </p>

          <div class="prompt-grid">
            <button
              v-for="item in starterCards"
              :key="item.prompt"
              type="button"
              class="prompt-card"
              :disabled="sending"
              @click="sendPrompt(item.prompt)"
            >
              <div class="prompt-card-top">
                <span class="prompt-tag">{{ item.tag }}</span>
                <el-icon class="prompt-arrow"><TopRight /></el-icon>
              </div>
              <strong class="prompt-title">{{ item.title }}</strong>
              <span class="prompt-caption">{{ item.desc }}</span>
            </button>
          </div>
        </div>

        <template v-else>
          <article
            v-for="(msg, i) in msgs"
            :key="i"
            class="entry"
            :class="msg.role === 'user' ? 'entry-user' : 'entry-assistant'"
          >
            <div v-if="msg.role === 'user'" class="user-card">
              <div class="user-card-meta">
                <span class="user-time mono">{{ msg.time || '' }}</span>
                <span class="role-badge user-badge">我</span>
              </div>
              <div class="user-text">{{ msg.content }}</div>
            </div>

            <div v-else class="assistant-card">
              <div class="assistant-header">
                <div class="assistant-identity">
                  <span class="assistant-emblem">
                    <el-icon :size="15"><Cpu /></el-icon>
                  </span>
                  <span class="assistant-name">{{ mode === 'agent' ? 'NPU Ops Agent' : 'ModelForge AI' }}</span>
                  <span v-if="msg.time" class="assistant-time mono">{{ msg.time }}</span>
                  <span v-if="msg.streaming" class="stream-pill">
                    <span class="stream-dot"></span>生成中
                  </span>
                </div>
                <button
                  v-if="msg.content"
                  type="button"
                  class="copy-reply-btn"
                  @click="copyReply(msg.content)"
                >
                  <el-icon :size="13"><CopyDocument /></el-icon>
                  <span>复制回复</span>
                </button>
              </div>

              <div v-if="msg.streaming && !msg.content" class="loading-placeholder">
                <span>正在建立推理链路并解析上下文…</span>
              </div>
              <div v-else class="md-body" v-html="renderMarkdown(msg.content)"></div>

              <div v-if="msg.metadata" class="agent-metadata">
                <div v-for="{ key, label } in metadataFields" :key="key" class="meta-chip">
                  <span class="meta-k">{{ label }}</span>
                  <el-tag
                    v-if="key === 'status'"
                    size="small"
                    disable-transitions
                    :type="statusTagType(msg.metadata[key])"
                  >
                    {{ formatMetadata(msg.metadata, key) }}
                  </el-tag>
                  <span v-else class="meta-v mono">{{ formatMetadata(msg.metadata, key) }}</span>
                </div>
              </div>
            </div>
          </article>
        </template>
      </div>

      <footer class="composer-wrap">
        <div v-if="msgs.length && mode === 'agent'" class="quick-strip">
          <button
            v-for="prompt in quickPrompts"
            :key="prompt"
            type="button"
            class="quick-chip"
            :disabled="sending"
            @click="usePrompt(prompt)"
          >
            {{ prompt }}
          </button>
        </div>

        <div class="composer-box">
          <textarea
            ref="messageInput"
            v-model="input"
            rows="2"
            class="composer-input"
            :disabled="sending"
            :placeholder="mode === 'agent' ? '向 NPU Ops Agent 下发指令或查询运行时状态…' : '输入 NPU 运维、模型转换或集群排障问题…'"
            @input="resizeInput"
            @keydown.enter.exact.prevent="send"
          ></textarea>
          <div class="composer-toolbar">
            <span class="composer-hint">Enter 发送 · Shift + Enter 换行</span>
            <el-button
              type="primary"
              :loading="sending"
              :disabled="sending || !input.trim()"
              :icon="Promotion"
              @click="send"
            >
              {{ sending ? '推理中' : '发送' }}
            </el-button>
          </div>
        </div>
      </footer>
    </section>

    <el-drawer v-model="tracesVisible" title="近期 Agent 执行记录" size="min(760px, 100vw)" @open="loadTraces">
      <div class="trace-toolbar">
        <el-button :loading="loadingTraces" @click="loadTraces">刷新记录</el-button>
      </div>
      <el-alert v-if="tracesError" :title="tracesError" type="error" :closable="false" />
      <el-table v-else v-loading="loadingTraces" :data="traces" stripe :empty-text="loadingTraces ? '加载中…' : '暂无执行记录'">
        <el-table-column v-for="{ key, label, width } in metadataFields" :key="key" :label="label"
          :min-width="width" show-overflow-tooltip>
          <template #default="{ row }">{{ formatMetadata(row, key) }}</template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <el-drawer v-model="confirmationsVisible" title="待确认操作" size="min(760px, 100vw)" @open="loadConfirmations">
      <div class="trace-toolbar">
        <el-button :loading="loadingConfirmations" @click="loadConfirmations">刷新操作</el-button>
      </div>
      <el-alert v-if="confirmationsError" title="待确认操作加载失败，请刷新重试。" type="error" :closable="false" />
      <el-table v-loading="loadingConfirmations" :data="pendingConfirmations" stripe empty-text="暂无待确认操作">
        <el-table-column prop="toolName" label="工具" min-width="120" show-overflow-tooltip />
        <el-table-column label="风险等级" min-width="90">
          <template #default="{ row }"><el-tag type="warning" disable-transitions>{{ row.riskLevel ?? '—' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="userMessage" label="操作说明" min-width="150" />
        <el-table-column label="过期时间" min-width="160">
          <template #default="{ row }">{{ row.expireTime?.replace('T', ' ') ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="145">
          <template #default="{ row }">
            <el-button type="danger" link :disabled="!row.confirmToken || Boolean(resolving[row.confirmToken])"
              :loading="resolving[row.confirmToken] === 'confirm'" @click="resolveConfirmation(row, 'confirm')">确认执行</el-button>
            <el-button link :disabled="!row.confirmToken || Boolean(resolving[row.confirmToken])"
              :loading="resolving[row.confirmToken] === 'cancel'" @click="resolveConfirmation(row, 'cancel')">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatDotRound, CopyDocument, Cpu, Promotion, TopRight } from '@element-plus/icons-vue'
import { streamChat } from '@/api/ai'
import { cancelAgentAction, chatWithAgent, confirmAgentAction, getAgentTraces, getPendingConfirmations } from '@/api/agent'
import { handleMarkdownClick, renderMarkdown } from '@/utils/markdown'

const mode = ref('sse')
const conversations = ref({ sse: [], agent: [] })
const msgs = computed(() => conversations.value[mode.value])
const conversationId = ref(null)
const input = ref('')
const sending = ref(false)
const list = ref(null)
const messageInput = ref(null)
const tracesVisible = ref(false)
const traces = ref([])
const loadingTraces = ref(false)
const tracesError = ref('')
const confirmationsVisible = ref(false)
const pendingConfirmations = ref([])
const loadingConfirmations = ref(false)
const confirmationsError = ref(false)
const resolving = reactive({})
let confirmationsRequest = 0

const quickPrompts = [
  '查询我当前的模型资产',
  '检查 NPU 运行时健康状态',
  'PTH 转 ONNX 与板端部署排查规范'
]

const starterCards = [
  {
    tag: '资产清单',
    title: '查询我当前的模型资产',
    desc: '查看已登记模型版本、格式流转与 MinIO SHA-256 去重状态',
    prompt: '查询我当前的模型资产'
  },
  {
    tag: '算力健康',
    title: '检查 NPU 运行时健康状态',
    desc: '实时探测异构集群节点在线状态、执行器类型与服务可用性',
    prompt: '检查 NPU 运行时健康状态'
  },
  {
    tag: '部署排障',
    title: 'PTH 转 ONNX 与板端部署规范',
    desc: '梳理算子兼容性、动态轴固化、HXNN/OM 转换与板端验收步骤',
    prompt: 'PTH 转 ONNX 与板端部署排查规范'
  }
]

const metadataFields = [
  { key: 'intent', label: '意图', width: 125 },
  { key: 'selectedTool', label: '工具', width: 155 },
  { key: 'traceId', label: '追踪 ID', width: 185 },
  { key: 'latencyMs', label: '耗时', width: 85 },
  { key: 'status', label: '状态', width: 105 }
]

const scroll = () => nextTick(() => {
  const el = list.value
  if (el) el.scrollTop = el.scrollHeight
})

function nowLabel() {
  return new Date().toTimeString().slice(0, 8)
}

function resizeInput() {
  const el = messageInput.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 132)}px`
}

function switchMode(nextMode) {
  if (sending.value || mode.value === nextMode) return
  mode.value = nextMode
  scroll()
}

function clearConversation() {
  if (sending.value) return
  conversations.value[mode.value] = []
  if (mode.value === 'agent') conversationId.value = null
}

function statusTagType(status) {
  if (status === 'SUCCESS') return 'success'
  if (status === 'PENDING_CONFIRMATION' || status === 'DENIED') return 'warning'
  if (status === 'FAILED' || status === 'ERROR') return 'danger'
  return 'info'
}

async function copyReply(content) {
  try {
    await navigator.clipboard.writeText(content)
    ElMessage.success('已复制回复内容')
  } catch {
    ElMessage.error('复制失败，请检查剪贴板权限')
  }
}

watch(mode, (value) => {
  if (value === 'agent') loadConfirmations()
  else confirmationsVisible.value = false
})

async function loadConfirmations() {
  const request = ++confirmationsRequest
  loadingConfirmations.value = true
  confirmationsError.value = false
  try {
    const { data: { data } } = await getPendingConfirmations()
    if (request !== confirmationsRequest) return
    const actions = Array.isArray(data) ? data : (data?.records ?? data?.list ?? [])
    pendingConfirmations.value = actions
      .filter((action) => action.status === 'PENDING')
      .map((action) => ({ ...action, confirmToken: action.confirmToken ?? action.token }))
  } catch {
    if (request === confirmationsRequest) confirmationsError.value = true
  } finally {
    if (request === confirmationsRequest) loadingConfirmations.value = false
  }
}

async function resolveConfirmation(action, decision) {
  const token = action.confirmToken
  if (mode.value !== 'agent' || action.status !== 'PENDING' || !token || resolving[token]) return
  const confirmed = decision === 'confirm'
  resolving[token] = decision
  try {
    const submit = confirmed ? confirmAgentAction : cancelAgentAction
    const response = await submit(token)
    const data = response.data.data
    const result = data?.answer ?? data?.executionResult ?? data?.result ?? data?.message ??
      (typeof data === 'string' ? data : '')
    const heading = confirmed ? '已确认执行' : '已取消操作'
    const detail = typeof result === 'object' ? JSON.stringify(result, null, 2) : result
    conversations.value.agent.push({
      role: 'assistant',
      time: nowLabel(),
      content: [`### ${heading} · \`${action.toolName}\``, detail].filter(Boolean).join('\n\n'),
      metadata: data?.status || data?.traceId ? data : undefined
    })
    pendingConfirmations.value = pendingConfirmations.value.filter((item) => item.confirmToken !== token)
    if (mode.value === 'agent') scroll()
  } catch {
    // The shared API client displays request errors.
  } finally {
    await loadConfirmations()
    delete resolving[token]
  }
}

function usePrompt(prompt) {
  input.value = prompt
  nextTick(() => {
    resizeInput()
    messageInput.value?.focus()
  })
}

function sendPrompt(prompt) {
  if (sending.value) return
  input.value = prompt
  send()
}

function formatMetadata(record, key) {
  const value = record[key]
  if (value == null || value === '') return '—'
  return key === 'latencyMs' ? `${value} ms` : value
}

async function loadTraces() {
  if (loadingTraces.value) return
  loadingTraces.value = true
  tracesError.value = ''
  try {
    const { data: { data } } = await getAgentTraces()
    traces.value = Array.isArray(data) ? data : (data?.records ?? data?.list ?? [])
  } catch {
    tracesError.value = '执行记录加载失败，请刷新重试。'
  } finally {
    loadingTraces.value = false
  }
}

async function send() {
  const message = input.value.trim()
  if (!message || sending.value) return
  const isAgent = mode.value === 'agent'
  const ts = nowLabel()
  msgs.value.push(
    { role: 'user', content: message, time: ts },
    { role: 'assistant', content: '', time: ts, streaming: true }
  )
  const ai = msgs.value[msgs.value.length - 1]
  input.value = ''
  nextTick(resizeInput)
  sending.value = true
  scroll()

  try {
    if (isAgent) {
      const { data: { data } } = await chatWithAgent({ conversationId: conversationId.value, message })
      ai.content = data?.answer || 'Agent 未返回回答。'
      ai.metadata = data
      ai.time = nowLabel()
      conversationId.value = data?.conversationId ?? conversationId.value
    } else {
      await streamChat({ message }, (chunk) => {
        ai.content += chunk
        scroll()
      }, () => {
        ai.time = nowLabel()
      }, () => {
        ai.content += (ai.content ? '\n\n' : '') + '> 对话连接失败，请检查后端服务状态后重试。'
      })
    }
  } catch {
    ai.content = isAgent ? 'Agent 请求失败，请稍后重试。' : '对话连接失败，请重试。'
  } finally {
    ai.streaming = false
    sending.value = false
    if (isAgent) loadConfirmations()
    scroll()
  }
}
</script>

<style scoped>
.ops-console {
  max-width: 1180px;
  margin: 0 auto;
  height: calc(100vh - 108px);
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.console-bar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
  padding: 14px 20px;
}

.console-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.console-title {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--text-primary);
}

.console-subtitle {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-muted);
}

.engine-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--bg-raised);
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 500;
}

.console-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.mode-switch {
  display: inline-flex;
  padding: 3px;
  border-radius: var(--radius);
  background: var(--bg-base);
  border: 1px solid var(--border);
  gap: 3px;
}

.mode-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: none;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--text-secondary);
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: background var(--transition), color var(--transition);
}

.mode-btn:hover:not(:disabled) {
  color: var(--text-primary);
}

.mode-btn.active {
  background: var(--bg-card);
  color: var(--primary);
  box-shadow: var(--shadow-sm);
}

.mode-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.console-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.msg-stream {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.welcome-stage {
  margin: auto;
  max-width: 860px;
  width: 100%;
  text-align: center;
  padding: 24px 8px;
}

.welcome-badge {
  width: 52px;
  height: 52px;
  margin: 0 auto 14px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  background: color-mix(in srgb, var(--primary) 14%, var(--bg-raised));
  border: 1px solid color-mix(in srgb, var(--primary) 30%, var(--border));
  color: var(--primary);
}

.welcome-title {
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary);
  letter-spacing: -0.02em;
}

.welcome-desc {
  margin: 6px auto 24px;
  max-width: 560px;
  font-size: 13px;
  color: var(--text-secondary);
}

.prompt-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
  text-align: left;
}

.prompt-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 15px 16px;
  border-radius: var(--radius-lg);
  border: 1px solid var(--border);
  background: var(--bg-raised);
  color: var(--text-primary);
  cursor: pointer;
  transition: border-color var(--transition), transform var(--transition), box-shadow var(--transition);
}

.prompt-card:hover:not(:disabled) {
  border-color: var(--primary);
  transform: translateY(-1px);
  box-shadow: var(--shadow-md);
}

.prompt-card:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.prompt-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.prompt-tag {
  font-size: 11px;
  font-weight: 600;
  color: var(--accent);
}

.prompt-arrow {
  color: var(--text-muted);
  font-size: 14px;
}

.prompt-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.prompt-caption {
  font-size: 12px;
  line-height: 1.5;
  color: var(--text-muted);
}

.entry {
  display: flex;
  width: 100%;
}

.entry-user {
  justify-content: flex-end;
}

.entry-assistant {
  justify-content: flex-start;
}

.user-card {
  max-width: min(680px, 85%);
  padding: 12px 16px;
  border-radius: var(--radius-lg);
  border: 1px solid color-mix(in srgb, var(--primary) 32%, var(--border));
  background: color-mix(in srgb, var(--primary) 12%, var(--bg-raised));
  color: var(--text-primary);
}

.user-card-meta {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-bottom: 4px;
}

.user-time,
.assistant-time {
  font-size: 11px;
  color: var(--text-muted);
}

.role-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 7px;
  border-radius: 999px;
}

.user-badge {
  background: color-mix(in srgb, var(--primary) 20%, transparent);
  color: var(--primary);
}

.user-text {
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

.assistant-card {
  width: 100%;
  border-radius: var(--radius-lg);
  border: 1px solid var(--border);
  background: var(--bg-raised);
  overflow: hidden;
}

.assistant-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 16px;
  border-bottom: 1px solid var(--border-light);
  background: var(--bg-card);
}

.assistant-identity {
  display: flex;
  align-items: center;
  gap: 8px;
}

.assistant-emblem {
  width: 24px;
  height: 24px;
  border-radius: 7px;
  display: grid;
  place-items: center;
  background: color-mix(in srgb, var(--primary) 14%, var(--bg-raised));
  color: var(--primary);
}

.assistant-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.stream-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 1px 8px;
  border-radius: 999px;
  font-size: 11px;
  color: var(--accent);
  background: color-mix(in srgb, var(--accent) 14%, transparent);
}

.stream-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
  animation: pulse-dot 1.2s ease-in-out infinite;
}

@keyframes pulse-dot {
  0%, 100% { opacity: 0.35; }
  50% { opacity: 1; }
}

.copy-reply-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  background: transparent;
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: color var(--transition), border-color var(--transition), background var(--transition);
}

.copy-reply-btn:hover {
  color: var(--primary);
  border-color: var(--primary);
  background: color-mix(in srgb, var(--primary) 8%, transparent);
}

.loading-placeholder {
  padding: 16px 18px;
  font-size: 13px;
  color: var(--text-muted);
}

.md-body {
  padding: 16px 18px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--text-primary);
  word-break: break-word;
}

:deep(.md-body > *:first-child) { margin-top: 0; }
:deep(.md-body > *:last-child) { margin-bottom: 0; }
:deep(.md-body h1),
:deep(.md-body h2),
:deep(.md-body h3),
:deep(.md-body h4) {
  margin: 14px 0 8px;
  font-weight: 700;
  line-height: 1.35;
  color: var(--text-primary);
}
:deep(.md-body h1) { font-size: 18px; }
:deep(.md-body h2) { font-size: 16px; }
:deep(.md-body h3) { font-size: 15px; }
:deep(.md-body h4) { font-size: 14px; }
:deep(.md-body p) { margin: 0 0 10px; }
:deep(.md-body ul) {
  list-style: disc;
  padding-left: 1.5em;
  margin: 0 0 10px;
}
:deep(.md-body ol) {
  list-style: decimal;
  padding-left: 1.5em;
  margin: 0 0 10px;
}
:deep(.md-body li) { margin: 4px 0; }
:deep(.md-body li > ul),
:deep(.md-body li > ol) { margin: 4px 0 4px; }
:deep(.md-body strong) {
  font-weight: 600;
  color: var(--text-primary);
}
:deep(.md-body blockquote) {
  margin: 10px 0;
  padding: 8px 14px;
  border-left: 3px solid var(--primary);
  background: var(--bg-card);
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
  color: var(--text-secondary);
}
:deep(.md-body table) {
  width: 100%;
  border-collapse: collapse;
  margin: 10px 0;
  font-size: 13px;
}
:deep(.md-body th),
:deep(.md-body td) {
  border: 1px solid var(--border);
  padding: 7px 10px;
  text-align: left;
}
:deep(.md-body th) {
  background: var(--bg-card);
  font-weight: 600;
}
:deep(.md-body :not(pre) > code) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--accent);
}
:deep(.md-body .md-code-block) {
  margin: 12px 0;
  border-radius: var(--radius);
  border: 1px solid var(--border);
  background: var(--bg-base);
  overflow: hidden;
}
:deep(.md-body .md-code-header) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 12px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border);
}
:deep(.md-body .md-code-lang) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
  text-transform: uppercase;
  color: var(--text-muted);
}
:deep(.md-body .md-copy-btn) {
  border: 1px solid var(--border);
  background: transparent;
  color: var(--text-secondary);
  border-radius: 4px;
  padding: 2px 8px;
  font-size: 11px;
  cursor: pointer;
}
:deep(.md-body .md-copy-btn:hover),
:deep(.md-body .md-copy-btn.is-copied) {
  color: var(--primary);
  border-color: var(--primary);
}
:deep(.md-body .md-code-block pre) {
  margin: 0;
  padding: 12px 14px;
  overflow-x: auto;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--text-primary);
}

.agent-metadata {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 14px;
  padding: 10px 18px;
  border-top: 1px solid var(--border-light);
  background: var(--bg-card);
}

.meta-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
}

.meta-k {
  color: var(--text-muted);
}

.meta-v {
  color: var(--text-secondary);
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.composer-wrap {
  flex-shrink: 0;
  padding: 12px 20px 16px;
  border-top: 1px solid var(--border-light);
  background: var(--bg-card);
}

.quick-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.quick-chip {
  padding: 4px 10px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--bg-raised);
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: border-color var(--transition), color var(--transition);
}

.quick-chip:hover:not(:disabled) {
  border-color: var(--primary);
  color: var(--primary);
}

.composer-box {
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  background: var(--bg-base);
  padding: 10px 12px;
  transition: border-color var(--transition), box-shadow var(--transition);
}

.composer-box:focus-within {
  border-color: var(--primary);
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--primary) 16%, transparent);
}

.composer-input {
  width: 100%;
  resize: none;
  border: none;
  outline: none;
  background: transparent;
  color: var(--text-primary);
  font-family: inherit;
  font-size: 14px;
  line-height: 1.55;
  max-height: 132px;
}

.composer-input::placeholder {
  color: var(--text-muted);
}

.composer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--border-light);
}

.composer-hint {
  font-size: 12px;
  color: var(--text-muted);
}

.trace-toolbar {
  margin-bottom: 12px;
}
</style>
