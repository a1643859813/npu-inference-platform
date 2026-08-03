<template>
  <div class="dash">
    <h2 class="ph">仪表盘</h2>
    <div class="kpis">
      <div class="kpi"><div class="kpi-icon" style="background:linear-gradient(135deg,#6366f1,#818cf8)"><el-icon :size="24" color="#fff"><User /></el-icon></div><div class="kpi-info"><span class="kpi-val">{{stats.users}}</span><span class="kpi-label">用户总数</span></div></div>
      <div class="kpi"><div class="kpi-icon" style="background:linear-gradient(135deg,#06b6d4,#22d3ee)"><el-icon :size="24" color="#fff"><FolderOpened /></el-icon></div><div class="kpi-info"><span class="kpi-val">{{stats.docs}}</span><span class="kpi-label">知识文档</span></div></div>
      <div class="kpi"><div class="kpi-icon" style="background:linear-gradient(135deg,#10b981,#34d399)"><el-icon :size="24" color="#fff"><ChatDotRound /></el-icon></div><div class="kpi-info"><span class="kpi-val">{{stats.chats}}</span><span class="kpi-label">AI 对话</span></div></div>
      <div class="kpi"><div class="kpi-icon" style="background:linear-gradient(135deg,#f59e0b,#fbbf24)"><el-icon :size="24" color="#fff"><Connection /></el-icon></div><div class="kpi-info"><span class="kpi-val">{{stats.rag}}</span><span class="kpi-label">RAG 会话</span></div></div>
    </div>
    <div class="card">
      <h3>快速入口</h3>
      <div class="quick-links">
        <el-button type="primary" @click="$router.push('/ai-chat')">AI 对话</el-button>
        <el-button @click="$router.push('/rag-chat')">知识库问答</el-button>
        <el-button @click="$router.push('/knowledge')">上传文档</el-button>
        <el-button @click="$router.push('/users')">用户管理</el-button>
      </div>
    </div>
    <div class="card">
      <h3>欢迎使用 Nova Admin</h3>
      <p style="color:#64748b;margin-top:8px">现代后台管理系统，集成了 AI 对话、知识库 RAG 问答、用户管理、Redis 测试等功能。</p>
    </div>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import { User, FolderOpened, ChatDotRound, Connection } from '@element-plus/icons-vue'
import { listUsers } from '@/api/user'
import { listDocuments } from '@/api/document'
import { history } from '@/api/ai'
const stats = reactive({ users:'-', docs:'-', chats:'-', rag:'-' })
onMounted(async () => {
  try { const r = await listUsers({ page:1, size:1 }); stats.users = r.data?.data?.total ?? '-' } catch {}
  try { const r = await listDocuments({ page:1, size:1 }); stats.docs = r.data?.data?.total ?? '-' } catch {}
  try { const r = await history(); stats.chats = Array.isArray(r.data?.data) ? r.data.data.length : '-' } catch {}
})
</script>

<style scoped>
.dash { max-width:1100px; }
.ph { font-size:22px; font-weight:700; margin-bottom:24px; color:#1e293b; }
.kpis { display:grid; grid-template-columns:repeat(4,1fr); gap:18px; margin-bottom:24px; }
.kpi { display:flex; align-items:center; gap:16px; padding:20px; background:#fff; border-radius:12px; border:1px solid #e2e8f0; box-shadow:0 1px 3px rgba(0,0,0,.05); transition:.2s; }
.kpi:hover { box-shadow:0 4px 6px -1px rgba(0,0,0,.08); }
.kpi-icon { width:48px; height:48px; border-radius:12px; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.kpi-info { display:flex; flex-direction:column; }
.kpi-val { font-size:26px; font-weight:700; color:#1e293b; line-height:1.2; }
.kpi-label { font-size:13px; color:#64748b; margin-top:2px; }
.card { background:#fff; border-radius:12px; border:1px solid #e2e8f0; box-shadow:0 1px 3px rgba(0,0,0,.05); padding:24px; margin-bottom:20px; }
.card h3 { font-size:16px; font-weight:600; color:#1e293b; margin-bottom:0; }
.quick-links { display:flex; gap:12px; flex-wrap:wrap; margin-top:16px; }
@media(max-width:900px){.kpis{grid-template-columns:repeat(2,1fr)}}
@media(max-width:500px){.kpis{grid-template-columns:1fr}}
</style>