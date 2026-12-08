<template>
  <div class="layout">
    <aside class="sidebar" :class="{ collapsed }">
      <div class="sidebar-header">
        <div class="logo" @click="$router.push('/dashboard')">
          <div class="logo-icon">
            <svg viewBox="0 0 32 32" width="28" height="28">
              <defs><linearGradient id="lg" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#6366f1"/><stop offset="100%" stop-color="#06b6d4"/></linearGradient></defs>
              <rect x="2" y="2" width="12" height="12" rx="3" fill="url(#lg)" opacity="0.9"/>
              <rect x="18" y="2" width="12" height="12" rx="3" fill="url(#lg)" opacity="0.6"/>
              <rect x="2" y="18" width="12" height="12" rx="3" fill="url(#lg)" opacity="0.6"/>
              <rect x="18" y="18" width="12" height="12" rx="3" fill="url(#lg)" opacity="0.9"/>
            </svg>
          </div>
          <span v-show="!collapsed" class="logo-text">ModelForge</span>
        </div>
        <button class="collapse-btn" :aria-label="collapsed ? '展开导航' : '收起导航'" @click="collapsed=!collapsed">
          <el-icon :size="18"><Fold v-if="!collapsed"/><Expand v-else/></el-icon>
        </button>
      </div>

      <nav class="sidebar-nav">
        <div class="nav-section" v-show="!collapsed">主菜单</div>
        <router-link to="/dashboard" class="nav-item" active-class="active">
          <el-icon :size="20"><Odometer /></el-icon><span v-show="!collapsed">仪表盘</span>
        </router-link>
        <router-link to="/models" class="nav-item" active-class="active">
          <el-icon :size="20"><Box /></el-icon><span v-show="!collapsed">模型资产</span>
        </router-link>
        <router-link to="/tasks" class="nav-item" active-class="active">
          <el-icon :size="20"><Operation /></el-icon><span v-show="!collapsed">算力与任务中心</span>
        </router-link>
        <router-link to="/readiness" class="nav-item" active-class="active" aria-label="上线就绪评估">
          <el-icon :size="20"><CircleCheck /></el-icon><span v-show="!collapsed">上线就绪评估</span>
        </router-link>

        <div class="nav-section" v-show="!collapsed">NPU 智能运维</div>
        <router-link to="/ai-chat" class="nav-item" active-class="active">
          <el-icon :size="20"><ChatDotRound /></el-icon><span v-show="!collapsed">NPU 运维对话</span>
        </router-link>
        <router-link to="/rag-chat" class="nav-item" active-class="active">
          <el-icon :size="20"><Connection /></el-icon><span v-show="!collapsed">NPU 运维知识库问答</span>
        </router-link>
        <router-link to="/knowledge" class="nav-item" active-class="active">
          <el-icon :size="20"><FolderOpened /></el-icon><span v-show="!collapsed">NPU 运维知识库</span>
        </router-link>

        <template v-if="canViewSystem">
          <div class="nav-section" v-show="!collapsed">系统管理</div>
          <router-link to="/users" class="nav-item" active-class="active" aria-label="用户与角色管理">
            <el-icon :size="20"><User /></el-icon><span v-show="!collapsed">用户与角色管理</span>
          </router-link>
          <router-link to="/audit-logs" class="nav-item" active-class="active" aria-label="操作审计日志">
            <el-icon :size="20"><Document /></el-icon><span v-show="!collapsed">操作审计日志</span>
          </router-link>
        </template>
      </nav>

      <div class="sidebar-footer">
        <div class="user-mini" v-show="!collapsed">
          <el-avatar :size="32" class="user-avatar">{{ (userName||'U').charAt(0).toUpperCase() }}</el-avatar>
          <div class="user-meta">
            <span class="uname">{{ userName }}</span>
            <span class="urole">{{ roleLabel }}</span>
          </div>
        </div>
        <button class="logout-btn" @click="handleLogout">
          <el-icon :size="18"><SwitchButton /></el-icon><span v-show="!collapsed">退出</span>
        </button>
      </div>
    </aside>

    <main class="main">
      <header class="topbar">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item :to="{path:'/dashboard'}">首页</el-breadcrumb-item>
          <el-breadcrumb-item v-if="pageTitle">{{ pageTitle }}</el-breadcrumb-item>
        </el-breadcrumb>
        <div class="topbar-actions">
          <span class="health-pill">
            <span class="status-dot" :class="runtimeTone" aria-hidden="true"></span>
            NPU 运行时 <strong class="mono">{{ activeRuntime?.runtimeType ?? '未知' }}</strong>
            <span class="sr-only">{{ activeRuntime?.available ? '可用' : '未确认可用' }}</span>
          </span>
          <span class="health-pill">
            <span class="status-dot" :class="storageTone" aria-hidden="true"></span>
            MinIO 对象存储 <strong class="mono">{{ storageStatus }}</strong>
          </span>
          <button type="button" class="theme-toggle" :aria-pressed="theme === 'dark'" aria-label="深色模式"
            :title="theme === 'dark' ? '切换到浅色模式' : '切换到深色模式'" @click="toggleTheme">
            <el-icon :size="17"><Sunny v-if="theme === 'dark'" /><Moon v-else /></el-icon>
          </button>
          <span class="role-pill">{{ compactRoles[userRole] }} <strong class="mono">{{ userRole }}</strong></span>
        </div>
      </header>
      <div class="main-content"><router-view /></div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, provide } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { logout } from '@/api/auth'
import api, { clearAuth } from '@/api'
import { Fold, Expand, Odometer, Box, Operation, CircleCheck, ChatDotRound, Connection, FolderOpened, User, Document, SwitchButton, Sunny, Moon } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const collapsed = ref(window.matchMedia('(max-width: 760px)').matches)
const userName = computed(() => localStorage.getItem('userName') || '用户')
const compactRoles = { ADMIN: '管理员', OPS: '运维', USER: '用户' }
const userRole = computed(() => {
  const role = localStorage.getItem('userRole')?.toUpperCase()
  return Object.hasOwn(compactRoles, role) ? role : 'USER'
})
const canViewSystem = computed(() => ['ADMIN', 'OPS'].includes(userRole.value))
const roleLabels = { ADMIN: '管理员', OPS: '运维工程师', USER: '普通用户' }
const roleLabel = computed(() => roleLabels[userRole.value])

const theme = ref(localStorage.getItem('mf_theme') === 'dark' ? 'dark' : 'light')
const runtimes = ref([])
const storageStatus = ref('未知')
const activeRuntime = computed(() => runtimes.value.find(runtime => runtime.isDefault)
  ?? runtimes.value.find(runtime => runtime.available) ?? runtimes.value[0])
const runtimeTone = computed(() => {
  if (!activeRuntime.value) return ''
  return activeRuntime.value.available ? 'is-healthy' : 'is-unhealthy'
})
const storageTone = computed(() => ({ UP: 'is-healthy', DOWN: 'is-unhealthy' })[storageStatus.value])
let healthTimer

function toggleTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  document.documentElement.setAttribute('data-theme', theme.value)
  localStorage.setItem('mf_theme', theme.value)
}

async function loadRuntimes() {
  try {
    const response = await api.get('/runtimes', { suppressErrorToast: true })
    const data = response.data.data
    runtimes.value = Array.isArray(data) ? data : []
  } catch {
    runtimes.value = []
  }
}

async function loadStorageHealth() {
  try {
    const response = await api.get('/storage/health', { suppressErrorToast: true })
    storageStatus.value = response.data.data?.status ?? '未知'
  } catch {
    storageStatus.value = '未知'
  }
}

function refreshHealth() {
  return Promise.all([loadRuntimes(), loadStorageHealth()])
}

provide('platformStatus', { theme, activeRuntime, runtimeTone, storageStatus, storageTone, canViewSystem })

onMounted(() => {
  refreshHealth()
  healthTimer = window.setInterval(() => {
    if (!document.hidden) refreshHealth()
  }, 30000)
})
onBeforeUnmount(() => window.clearInterval(healthTimer))

const titles = {
  '/dashboard': '仪表盘', '/ai-chat': 'AI 对话与 NPU Ops Agent', '/rag-chat': 'NPU 运维知识库问答',
  '/knowledge': 'NPU 运维知识库', '/users': '用户与角色管理', '/audit-logs': '操作审计日志',
  '/models': '模型资产', '/tasks': '算力与任务中心', '/readiness': '上线就绪评估'
}
const pageTitle = computed(() => titles[route.path])

async function handleLogout() {
  try { await logout() } catch {}
  clearAuth()
  router.push('/login')
}
</script>

<style scoped>
.layout { display:flex; height:100vh; overflow:hidden; }
.sidebar { width:240px; background:var(--bg-sidebar); display:flex; flex-direction:column; transition:width .25s; flex-shrink:0; }
.sidebar.collapsed { width:68px; }
.sidebar-header { display:flex; align-items:center; justify-content:space-between; padding:16px; border-bottom:1px solid rgba(255,255,255,.06); }
.logo { display:flex; align-items:center; gap:10px; cursor:pointer; overflow:hidden; }
.logo-text { font-size:18px; font-weight:700; color:#fff; }
.collapse-btn { background:rgba(255,255,255,.08); border:none; color:var(--text-light); cursor:pointer; width:30px; height:30px; border-radius:6px; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.collapse-btn:hover { background:rgba(255,255,255,.15); color:#fff; }
.sidebar-nav { flex:1; padding:12px 8px; overflow-y:auto; }
.nav-section { font-size:11px; font-weight:600; color:rgba(255,255,255,.3); text-transform:uppercase; letter-spacing:1px; padding:16px 12px 8px; }
.nav-item { display:flex; align-items:center; gap:10px; padding:10px 12px; border-radius:8px; color:var(--text-light); font-size:14px; font-weight:500; text-decoration:none; transition:all .15s; margin-bottom:2px; overflow:hidden; white-space:nowrap; }
.nav-item:hover { background:var(--bg-sidebar-hover); color:#fff; }
.nav-item.active { background:var(--bg-sidebar-active); color:var(--primary-light); font-weight:600; }
.sidebar-footer { padding:12px 8px; border-top:1px solid rgba(255,255,255,.06); }
.user-mini { display:flex; align-items:center; gap:10px; padding:8px; margin-bottom:8px; border-radius:8px; background:rgba(255,255,255,.04); }
.user-avatar { background:linear-gradient(135deg,var(--primary),var(--accent)); flex-shrink:0; }
.user-meta { overflow:hidden; }
.uname { display:block; font-size:13px; font-weight:600; color:#fff; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
.urole { display:block; font-size:11px; color:var(--text-light); }
.logout-btn { width:100%; display:flex; align-items:center; gap:10px; padding:10px 12px; background:rgba(255,255,255,.05); border:none; border-radius:8px; color:var(--text-light); font-size:14px; cursor:pointer; transition:all .15s; overflow:hidden; white-space:nowrap; }
.logout-btn:hover { background:rgba(239,68,68,.15); color:#fca5a5; }
.main { flex:1; min-width:0; display:flex; flex-direction:column; overflow:hidden; }
.topbar { min-height:60px; display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:8px 20px; padding:10px 24px; background:var(--bg-card); border-bottom:1px solid var(--border); flex-shrink:0; }
.topbar-actions { display:flex; align-items:center; flex-wrap:wrap; gap:8px; margin-left:auto; }
.health-pill, .role-pill { display:inline-flex; align-items:center; gap:7px; padding:4px 9px; border:1px solid var(--border); border-radius:999px; color:var(--text-secondary); background:var(--bg-raised); font-size:11px; white-space:nowrap; }
.health-pill strong { color:var(--text-primary); }
.role-pill { color:var(--primary); }
.theme-toggle { display:grid; place-items:center; width:30px; height:30px; border:1px solid var(--border); border-radius:var(--radius); color:var(--text-secondary); background:var(--bg-card); cursor:pointer; }
.theme-toggle:hover { color:var(--primary); border-color:var(--primary); }
.sr-only { position:absolute; width:1px; height:1px; padding:0; overflow:hidden; clip-path:inset(50%); white-space:nowrap; }
.main-content { flex:1; overflow-y:auto; padding:24px; }
@media (max-width:760px) {
  .topbar { padding:8px 12px; }
  .topbar-actions { margin-left:0; }
  .main-content { padding:12px; }
  .sidebar:not(.collapsed) { position:absolute; inset:0 auto 0 0; z-index:10; }
}
</style>
