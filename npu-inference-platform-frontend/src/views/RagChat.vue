<template>
  <div class="page">
    <h2 class="ph">知识库问答</h2>
    <div class="chat-card">
      <div class="msg-list" ref="list">
        <div v-for="(msg,i) in msgs" :key="i" :class="['msg', msg.role==='user'?'msg-r':'msg-l']">
          <div class="msg-avatar"><el-avatar :size="32">{{ msg.role==='user'?'我':'KB' }}</el-avatar></div>
          <div class="msg-bubble" :class="msg.role==='user'?'bubble-r':'bubble-l'">
            <div class="bubble-text" v-html="md(msg.content)"></div>
            <div v-if="msg.sources" class="bubble-sources"><span class="src-label">参考来源：</span><span v-for="(s,i) in msg.sources" :key="i" class="src-tag">{{s.fileName||s}}</span></div>
          </div>
        </div>
      </div>
      <div class="chat-input-area">
        <el-input v-model="input" placeholder="基于知识库提问..." @keyup.enter="send" :disabled="sending">
          <template #append><el-button @click="send" :disabled="sending||!input.trim()" :icon="Promotion" /></template>
        </el-input>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick } from 'vue'
import { ragChat } from '@/api/rag'
import { Promotion } from '@element-plus/icons-vue'
import { marked } from 'marked'
const msgs = ref([]), input = ref(''), sending = ref(false), list = ref(null)
const md = (t) => t ? marked(t, { breaks: true }) : ''
const scroll = () => nextTick(() => { const e = list.value; if (e) e.scrollTop = e.scrollHeight })
async function send() {
  if (!input.value.trim() || sending.value) return
  const q = input.value.trim(); msgs.value.push({ role:'user', content:q }); input.value = ''; sending.value = true; scroll()
  try {
    const r = await ragChat({ question: q, conversationId: cid.value })
    const d = r.data?.data || r.data
    msgs.value.push({ role:'assistant', content:d?.answer||d?.content||'无回答', sources:d?.sources })
    if (d?.conversationId) cid.value = d.conversationId
  } catch { msgs.value.push({ role:'assistant', content:'请求失败，请确保知识库中有文档。' }) }
  sending.value = false; scroll()
}
const cid = ref(null)
</script>

<style scoped>
.page { max-width:900px; height:calc(100vh - 130px); display:flex; flex-direction:column; }
.ph { font-size:22px; font-weight:700; margin-bottom:20px; color:#1e293b; flex-shrink:0; }
.chat-card { flex:1; display:flex; flex-direction:column; background:#fff; border-radius:12px; border:1px solid #e2e8f0; box-shadow:0 1px 3px rgba(0,0,0,.05); overflow:hidden; }
.msg-list { flex:1; overflow-y:auto; padding:20px; display:flex; flex-direction:column; gap:16px; }
.msg { display:flex; gap:10px; }
.msg-r { flex-direction:row-reverse; }
.msg-avatar { flex-shrink:0; }
.msg-bubble { max-width:75%; }
.bubble-l { background:#f1f5f9; color:#1e293b; border-radius:0 12px 12px 12px; }
.bubble-r { background:linear-gradient(135deg,#6366f1,#06b6d4); color:#fff; border-radius:12px 0 12px 12px; }
.bubble-text { padding:12px 16px; font-size:14px; line-height:1.6; word-break:break-word; }
.bubble-sources { padding:8px 16px 12px; border-top:1px solid rgba(0,0,0,.06); }
.src-label { font-size:12px; color:#94a3b8; }
.src-tag { display:inline-block; font-size:11px; background:#e2e8f0; color:#475569; padding:2px 8px; border-radius:4px; margin:2px 4px; }
.chat-input-area { padding:16px 20px; border-top:1px solid #e2e8f0; }
:deep(.bubble-text p){margin:0}
</style>