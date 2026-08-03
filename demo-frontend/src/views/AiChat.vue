<template>
  <div class="page">
    <h2 class="ph">AI 对话</h2>
    <div class="chat-card">
      <div class="msg-list" ref="list">
        <div v-for="(msg,i) in msgs" :key="i" :class="['msg', msg.role==='user'?'msg-r':'msg-l']">
          <div class="msg-avatar"><el-avatar :size="32">{{ msg.role==='user'?'我':'AI' }}</el-avatar></div>
          <div class="msg-bubble" :class="msg.role==='user'?'bubble-r':'bubble-l'">
            <div class="bubble-text" v-html="md(msg.content)"></div>
            <div v-if="msg.streaming" class="typing"><span></span><span></span><span></span></div>
          </div>
        </div>
      </div>
      <div class="chat-input-area">
        <el-input v-model="input" placeholder="输入消息..." @keyup.enter="send" :disabled="sending">
          <template #append><el-button @click="send" :disabled="sending||!input.trim()" :icon="Promotion" /></template>
        </el-input>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick } from 'vue'
import { streamChat } from '@/api/ai'
import { Promotion } from '@element-plus/icons-vue'
import { marked } from 'marked'
const msgs = ref([]), input = ref(''), sending = ref(false), list = ref(null)
const md = (t) => t ? marked(t, { breaks: true }) : ''
const scroll = () => nextTick(() => { const e = list.value; if (e) e.scrollTop = e.scrollHeight })
async function send() {
  if (!input.value.trim() || sending.value) return
  const text = input.value.trim(); msgs.value.push({ role: 'user', content: text }); msgs.value.push({ role: 'assistant', content: '', streaming: true })
  input.value = ''; sending.value = true; scroll()
  const ai = msgs.value[msgs.value.length - 1]
  streamChat({ message: text }, (c) => { ai.content += c; scroll() }, () => { ai.streaming = false; sending.value = false }, (e) => { ai.content += '\n\n[错误]'; ai.streaming = false; sending.value = false })
}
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
.typing { display:flex; gap:4px; padding:8px 16px 12px; }
.typing span { width:6px; height:6px; background:#94a3b8; border-radius:50%; animation:typing 1.4s infinite; }
.typing span:nth-child(2){animation-delay:.2s}.typing span:nth-child(3){animation-delay:.4s}
@keyframes typing{0%,60%,100%{opacity:.2}30%{opacity:1}}
.chat-input-area { padding:16px 20px; border-top:1px solid #e2e8f0; }
:deep(.bubble-text p){margin:0}
:deep(.bubble-text pre){background:rgba(0,0,0,.06);padding:10px;border-radius:6px;overflow-x:auto;font-size:13px}
</style>