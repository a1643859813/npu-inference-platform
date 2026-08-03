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
          <span v-show="!collapsed" class="logo-text">Nova Admin</span>
        </div>
        <button class="collapse-btn" @click="collapsed=!collapsed">
          <el-icon :size="18"><Fold v-if="!collapsed"/><Expand v-else/></el-icon>
        </button>
      </div>

      <nav class="sidebar-nav">
        <div class="nav-section" v-show="!collapsed">主菜单</div>
        <router-link to="/dashboard" class="nav-item" active-class="active">
          <el-icon :size="20"><Odometer /></el-icon><span v-show="!collapsed">仪表盘</span>
        </router-link>

        <div class="nav-section" v-show="!collapsed">AI 智能</div>
        <router-link to="/ai-chat" class="nav-item" active-class="active">
          <el-icon :size="20"><ChatDotRound /></el-icon><span v-show="!collapsed">AI 对话</span>
        </router-link>
        <router-link to="/rag-chat" class="nav-item" active-class="active">
          <el-icon :size="20"><Connection /></el-icon><span v-show="!collapsed">知识库问答</span>
        </router-link>
        <router-link to="/knowledge" class="nav-item" active-class="active">
          <el-icon :size="20"><FolderOpened /></el-icon><span v-show="!collapsed">知识库管理</span>
        </router-link>

        <div class="nav-section" v-show="!collapsed">系统</div>
        <router-link to="/users" class="nav-item" active-class="active">
          <el-icon :size="20"><User /></el-icon><span v-show="!collapsed">用户管理</span>
        </router-link>
        <router-link to="/redis" class="nav-item" active-class="active">
          <el-icon :size="20"><Coin /></el-icon><span v-show="!collapsed">Redis 测试</span>
        </router-link>
      </nav>

      <div class="sidebar-footer">
        <div class="user-mini" v-show="!collapsed">
          <el-avatar :size="32" class="user-avatar">{{ (userName||'U').charAt(0).toUpperCase() }}</el-avatar>
          <div class="user-meta">
            <span class="uname">{{ userName }}</span>
            <span class="urole">{{ userRole==='ADMIN'?'管理员':'用户' }}</span>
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
      </header>
      <div class="main-content"><router-view /></div>
    </main>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { logout } from '@/api/auth'
import { ElMessage } from 'element-plus'
import { Fold, Expand, Odometer, ChatDotRound, Connection, FolderOpened, User, Coin, SwitchButton } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const collapsed = ref(false)
const userName = computed(() => localStorage.getItem('userName') || '用户')
const userRole = computed(() => localStorage.getItem('userRole') || 'USER')

const titles = {
  '/dashboard': '仪表盘', '/ai-chat': 'AI 对话', '/rag-chat': '知识库问答',
  '/knowledge': '知识库管理', '/users': '用户管理', '/redis': 'Redis 测试'
}
const pageTitle = computed(() => titles[route.path])

async function handleLogout() {
  try { await logout() } catch {}
  localStorage.clear()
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
.main { flex:1; display:flex; flex-direction:column; overflow:hidden; }
.topbar { height:56px; display:flex; align-items:center; padding:0 24px; background:var(--bg-card); border-bottom:1px solid var(--border); flex-shrink:0; }
.main-content { flex:1; overflow-y:auto; padding:24px; }
</style>