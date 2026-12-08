<template>
  <main class="auth-page">
    <section class="showcase" aria-labelledby="showcase-title">
      <div class="showcase-inner">
        <div class="brand"><span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i><i></i></span>ModelForge</div>
        <h1 id="showcase-title">NPU 异构算力<br />运维平台</h1>
        <ul class="architecture">
          <li><el-icon><Cpu /></el-icon><span><strong>异构算力引擎</strong>模拟集群与 SSH 边缘 NPU 推理</span></li>
          <li><el-icon><Box /></el-icon><span><strong>模型资产与制品存储</strong>MinIO 内容去重与 PTH → ONNX → HXNN 转换</span></li>
          <li><el-icon><Operation /></el-icon><span><strong>异步任务调度</strong>RabbitMQ 队列、幂等提交与任务流转审计</span></li>
        </ul>
        <div class="benchmarks" aria-label="实测基准">
          <div v-for="metric in benchmarks" :key="metric.label" class="benchmark">
            <strong class="mono">{{ metric.value }}</strong><span>{{ metric.label }}</span>
          </div>
        </div>
      </div>
    </section>

    <section class="auth-panel" aria-labelledby="login-title">
      <div class="auth-card surface-card">
        <div class="brand auth-brand"><span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i><i></i></span>ModelForge</div>
        <h2 id="login-title">登录控制台</h2>
        <el-form ref="form" :model="credentials" :rules="rules" label-position="top" @submit.prevent="go">
          <el-form-item label="用户名" prop="name">
            <el-input v-model="credentials.name" size="large" :prefix-icon="User" autocomplete="username" :disabled="loading" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="credentials.password" type="password" size="large" :prefix-icon="Lock"
              autocomplete="current-password" show-password :disabled="loading" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" native-type="submit" size="large" :loading="loading" class="submit-btn">
              {{ loading ? '登录中…' : '登录' }}
            </el-button>
          </el-form-item>
        </el-form>
        <div class="demo">
          <h3>演示账号</h3>
          <div class="demo-options">
            <button v-for="account in accounts" :key="account.name" type="button" class="demo-chip"
              :disabled="loading" @click="fillDemo(account)">
              {{ account.label }} <span class="mono">{{ account.name }}</span>
            </button>
          </div>
        </div>
        <p class="auth-footer">还没有账号？ <router-link to="/register">立即注册</router-link></p>
      </div>
    </section>
  </main>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '@/api/auth'
import { ElMessage } from 'element-plus'
import { Box, Cpu, Lock, Operation, User } from '@element-plus/icons-vue'

const benchmarks = [
  { value: '7032 QPS', label: 'L1+L2 Cache-Aside' },
  { value: '9151 QPS', label: 'Sentinel Guard' },
  { value: '90%', label: 'MinIO SHA-256 Dedup' },
  { value: '54/54', label: 'RabbitMQ CAS' }
]
const accounts = [
  { label: '管理员', name: 'mf_admin', password: 'AdminPass123!' },
  { label: '运维', name: 'mf_ops', password: 'OpsPass123!' },
  { label: '普通用户', name: 'mf_e2e_user', password: 'TestPass123!' }
]
const router = useRouter()
const form = ref(null)
const loading = ref(false)
const credentials = reactive({ name: '', password: '' })
const rules = {
  name: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fillDemo({ name, password }) {
  Object.assign(credentials, { name, password })
  form.value?.clearValidate()
}

async function go() {
  if (loading.value) return
  const valid = await form.value.validate().catch(() => false)
  if (!valid || loading.value) return
  loading.value = true
  try {
    const response = await login(credentials)
    const data = response.data?.data || response.data
    localStorage.setItem('token', data.token)
    if (data.refreshToken) localStorage.setItem('refreshToken', data.refreshToken)
    else localStorage.removeItem('refreshToken')
    localStorage.setItem('userName', data.name)
    localStorage.setItem('userId', data.userId)
    localStorage.setItem('userRole', data.role || 'USER')
    ElMessage.success('登录成功')
    await router.push('/dashboard')
  } catch {
    // The shared API client displays request errors.
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-page { min-height:100vh; display:grid; grid-template-columns:1.15fr 1fr; background:var(--bg-base); }
.showcase { position:relative; isolation:isolate; display:grid; align-items:center; padding:clamp(32px, 6vw, 88px); color:#f2f6ff; background:radial-gradient(ellipse at 100% 0%, #245885 0%, transparent 60%), linear-gradient(145deg, #111b35 15%, #162b4d 72%, #153a53); }
.showcase::before { content:""; position:absolute; z-index:-1; inset:0; background-image:linear-gradient(#abceff14 1px, transparent 1px), linear-gradient(90deg, #abceff14 1px, transparent 1px); background-size:34px 34px; mask-image:linear-gradient(135deg, transparent, black); }
.showcase-inner { max-width:590px; width:100%; margin:auto; }
.brand { display:flex; align-items:center; gap:10px; font-size:18px; font-weight:700; }
.brand-mark { display:grid; grid-template-columns:repeat(2, 9px); gap:3px; }
.brand-mark i { width:9px; height:9px; background:#889dff; border-radius:2px; }
.brand-mark i:nth-child(2), .brand-mark i:nth-child(3) { background:#5bcfe9; }
.showcase h1 { margin:30px 0 24px; font-size:clamp(38px, 5.4vw, 72px); line-height:1.12; letter-spacing:-.045em; }
.architecture { display:grid; gap:14px; list-style:none; }
.architecture li { display:flex; align-items:center; gap:12px; color:#c2d1ea; font-size:13px; }
.architecture strong { display:block; color:#eff4ff; font-size:14px; }
.architecture .el-icon { flex-shrink:0; width:34px; height:34px; border:1px solid #7290bd55; border-radius:8px; color:#abdef0; font-size:17px; }
.benchmarks { margin-top:30px; display:grid; grid-template-columns:repeat(2, minmax(0, 1fr)); gap:8px; }
.benchmark { display:flex; flex-direction:column; align-items:flex-start; gap:1px; min-width:0; padding:8px 11px; border:1px solid #7290bd55; border-radius:8px; background:#0e193580; }
.benchmark strong { color:#a8e2f2; font-size:18px; }
.benchmark span { color:#d3dff5; font-size:11px; }
.auth-panel { display:grid; align-items:center; justify-items:center; padding:24px; }
.auth-card { width:min(100%, 460px); padding:clamp(20px, 4vw, 42px); box-shadow:var(--shadow-md); }
.auth-brand { color:var(--primary); }
.auth-card h2 { margin:16px 0 22px; font-size:27px; }
.submit-btn { width:100%; font-weight:600; }
.demo { padding-top:14px; border-top:1px solid var(--border); }
.demo h3 { margin-bottom:8px; font-size:12px; color:var(--text-secondary); }
.demo-options { display:flex; flex-wrap:wrap; gap:6px; }
.demo-chip { padding:5px 8px; border:1px solid var(--border); border-radius:999px; background:var(--bg-raised); color:var(--text-primary); font:inherit; font-size:11px; cursor:pointer; }
.demo-chip:hover:enabled { color:var(--primary); border-color:var(--primary); }
.demo-chip:disabled { opacity:.65; cursor:wait; }
.auth-footer { margin-top:20px; color:var(--text-secondary); font-size:13px; }
@media (width < 860px) {
  .auth-page { grid-template-columns:minmax(0, 1fr); }
  .showcase { display:none; }
}
</style>
