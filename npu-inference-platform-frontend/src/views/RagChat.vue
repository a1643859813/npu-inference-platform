<template>
  <div class="ops-console">
    <header class="console-bar surface-card">
      <div class="console-heading">
        <div class="console-title-row">
          <h2 class="console-title">NPU 运维知识库问答</h2>
          <span class="engine-pill">
            <span class="status-dot is-healthy" aria-hidden="true"></span>
            RAG 向量检索 · 运维 SOP
          </span>
        </div>
        <p class="console-subtitle">
          结合平台上传的 NPU 模型转换、量化与集群排障文档检索上下文并生成溯源回答
        </p>
      </div>

      <div class="console-actions">
        <el-button v-if="msgs.length" plain :disabled="sending" @click="clearConversation">
          清空对话
        </el-button>
        <el-button plain :icon="FolderOpened" @click="$router.push('/knowledge')">
          管理知识库
        </el-button>
      </div>
    </header>

    <section class="console-body surface-card">
      <div ref="list" class="msg-stream" @click="handleMarkdownClick">
        <div v-if="!msgs.length" class="welcome-stage">
          <div class="welcome-badge">
            <el-icon :size="26"><Connection /></el-icon>
          </div>
          <h3 class="welcome-title">基于私有运维知识库的 RAG 问答</h3>
          <p class="welcome-desc">
            每次回答均自动检索知识库切片并返回匹配文档来源与相似度评分，避免模型幻觉。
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
                    <el-icon :size="15"><Connection /></el-icon>
                  </span>
                  <span class="assistant-name">RAG 知识库引擎</span>
                  <span v-if="msg.time" class="assistant-time mono">{{ msg.time }}</span>
                  <span v-if="msg.loading" class="stream-pill">
                    <span class="stream-dot"></span>检索生成中
                  </span>
                </div>
                <button
                  v-if="msg.content && !msg.loading"
                  type="button"
                  class="copy-reply-btn"
                  @click="copyReply(msg.content)"
                >
                  <el-icon :size="13"><CopyDocument /></el-icon>
                  <span>复制回复</span>
                </button>
              </div>

              <div v-if="msg.loading" class="loading-placeholder">
                <span>正在检索 NPU 运维知识切片并生成回答…</span>
              </div>
              <div v-else class="md-body" v-html="renderMarkdown(msg.content)"></div>

              <div v-if="msg.sources?.length" class="source-strip">
                <span class="source-label">
                  <el-icon :size="13"><Document /></el-icon>
                  参考来源
                </span>
                <div class="source-chips">
                  <span v-for="(s, idx) in msg.sources" :key="idx" class="source-chip">
                    <span>{{ s.title || s.fileName || '知识文档' }}</span>
                    <strong v-if="s.score != null" class="source-score mono">
                      {{ Math.round(s.score * 100) }}%
                    </strong>
                  </span>
                </div>
              </div>
            </div>
          </article>
        </template>
      </div>

      <footer class="composer-wrap">
        <div class="composer-box">
          <textarea
            ref="messageInput"
            v-model="input"
            rows="2"
            class="composer-input"
            :disabled="sending"
            placeholder="例如：PTH → ONNX → OM 转换后，如何在昇腾/边缘 NPU 板端排查部署问题？"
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
              {{ sending ? '检索中' : '发送' }}
            </el-button>
          </div>
        </div>
      </footer>
    </section>
  </div>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Connection, CopyDocument, Document, FolderOpened, Promotion, TopRight } from '@element-plus/icons-vue'
import { ragChat } from '@/api/rag'
import { handleMarkdownClick, renderMarkdown } from '@/utils/markdown'

const msgs = ref([])
const input = ref('')
const sending = ref(false)
const list = ref(null)
const messageInput = ref(null)
const cid = ref(null)

const starterCards = [
  {
    tag: '模型转换',
    title: 'PTH → ONNX → OM 板端排障',
    desc: '排查动态 Shape 导出、不支持算子替换及 ATC/HXNN 离线编译报错',
    prompt: 'PTH → ONNX → OM 转换后板端部署失败怎么排查？'
  },
  {
    tag: '量化调优',
    title: 'INT8 量化与剪枝精度恢复',
    desc: '针对校准集覆盖不足与敏感层回退混合精度（FP16）的标准 SOP',
    prompt: 'INT8 量化与结构化剪枝后精度下降的调优 SOP'
  },
  {
    tag: '集群运维',
    title: '边缘节点离线与死信重放',
    desc: '处理 SSH 边缘 NPU 断连、Watchdog 兜底恢复与 RabbitMQ 死信队列重放',
    prompt: 'NPU 边缘节点离线、队列积压与死信重放处理流程'
  }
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

function clearConversation() {
  if (sending.value) return
  msgs.value = []
  cid.value = null
}

function sendPrompt(prompt) {
  if (sending.value) return
  input.value = prompt
  send()
}

async function copyReply(content) {
  try {
    await navigator.clipboard.writeText(content)
    ElMessage.success('已复制回复内容')
  } catch {
    ElMessage.error('复制失败，请检查剪贴板权限')
  }
}

async function send() {
  if (!input.value.trim() || sending.value) return
  const q = input.value.trim()
  const ts = nowLabel()
  msgs.value.push(
    { role: 'user', content: q, time: ts },
    { role: 'assistant', content: '', time: ts, loading: true }
  )
  const ai = msgs.value[msgs.value.length - 1]
  input.value = ''
  nextTick(resizeInput)
  sending.value = true
  scroll()

  try {
    const r = await ragChat({ question: q, conversationId: cid.value })
    const d = r.data?.data || r.data
    ai.content = d?.answer || d?.content || '知识库未检索到匹配回答。'
    ai.sources = d?.sources || []
    ai.time = nowLabel()
    if (d?.conversationId) cid.value = d.conversationId
  } catch {
    ai.content = '> 问答请求失败，请确认 NPU 运维知识库已上传并索引相关文档后重试。'
  } finally {
    ai.loading = false
    sending.value = false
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
  background: color-mix(in srgb, var(--accent) 14%, var(--bg-raised));
  border: 1px solid color-mix(in srgb, var(--accent) 30%, var(--border));
  color: var(--accent);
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

.entry-user { justify-content: flex-end; }
.entry-assistant { justify-content: flex-start; }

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
  background: color-mix(in srgb, var(--accent) 14%, var(--bg-raised));
  color: var(--accent);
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

.source-strip {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 18px;
  border-top: 1px solid var(--border-light);
  background: var(--bg-card);
}

.source-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-muted);
}

.source-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.source-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 9px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--bg-raised);
  color: var(--text-secondary);
  font-size: 12px;
}

.source-score {
  color: var(--accent);
  font-size: 11px;
}

.composer-wrap {
  flex-shrink: 0;
  padding: 12px 20px 16px;
  border-top: 1px solid var(--border-light);
  background: var(--bg-card);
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
</style>
