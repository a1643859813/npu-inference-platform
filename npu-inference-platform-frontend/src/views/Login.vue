<template>
  <div class="auth-page">
    <div class="auth-bg"><div class="bg-shape s1"></div><div class="bg-shape s2"></div><div class="bg-shape s3"></div></div>
    <div class="auth-card fade-in-up">
      <div class="auth-header">
        <svg viewBox="0 0 32 32" width="36" height="36" style="margin-bottom:12px"><defs><linearGradient id="al" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#6366f1"/><stop offset="100%" stop-color="#06b6d4"/></linearGradient></defs><rect x="2" y="2" width="12" height="12" rx="3" fill="url(#al)" opacity=".9"/><rect x="18" y="2" width="12" height="12" rx="3" fill="url(#al)" opacity=".6"/><rect x="2" y="18" width="12" height="12" rx="3" fill="url(#al)" opacity=".6"/><rect x="18" y="18" width="12" height="12" rx="3" fill="url(#al)" opacity=".9"/></svg>
        <h1>欢迎回来</h1><p>登录 Nova Admin</p>
      </div>
      <el-form ref="f" :model="m" :rules="r" @keyup.enter="go">
        <el-form-item prop="name"><el-input v-model="m.name" placeholder="用户名" size="large" :prefix-icon="User" /></el-form-item>
        <el-form-item prop="password"><el-input v-model="m.password" type="password" placeholder="密码" size="large" :prefix-icon="Lock" show-password /></el-form-item>
        <el-form-item><el-button type="primary" size="large" :loading="loading" @click="go" class="submit-btn">{{loading?'登录中...':'登 录'}}</el-button></el-form-item>
      </el-form>
      <div class="auth-footer">还没有账号？<router-link to="/register">立即注册</router-link></div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '@/api/auth'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
const router = useRouter()
const f = ref(null)
const loading = ref(false)
const m = reactive({ name: '', password: '' })
const r = { name: [{ required: true, message: '请输入用户名', trigger: 'blur' }], password: [{ required: true, message: '请输入密码', trigger: 'blur' }] }
async function go() { const v = await f.value.validate().catch(() => false); if (!v) return; loading.value = true; try { const res = await login(m); const d = res.data?.data || res.data; localStorage.setItem('token', d.token); localStorage.setItem('userName', d.name); localStorage.setItem('userId', d.userId); ElMessage.success('登录成功'); router.push('/dashboard') } finally { loading.value = false } }
</script>

<style scoped>
.auth-page { height:100vh; display:flex; align-items:center; justify-content:center; position:relative; overflow:hidden; background:linear-gradient(135deg,#f0f4ff,#e8f5ff 30%,#f5f0ff 60%,#fff5f0); }
.auth-bg { position:absolute; inset:0; }
.bg-shape { position:absolute; border-radius:50%; filter:blur(80px); opacity:.3; animation:float 20s ease-in-out infinite; }
.s1 { width:600px; height:600px; background:linear-gradient(135deg,#6366f1,#818cf8); top:-200px; right:-100px; }
.s2 { width:400px; height:400px; background:linear-gradient(135deg,#06b6d4,#22d3ee); bottom:-100px; left:-50px; animation-delay:-7s; }
.s3 { width:300px; height:300px; background:linear-gradient(135deg,#a78bfa,#c4b5fd); top:50%; left:50%; animation-delay:-14s; }
@keyframes float { 0%,100%{transform:translate(0,0) scale(1)} 33%{transform:translate(30px,-30px) scale(1.05)} 66%{transform:translate(-20px,20px) scale(.95)} }
.auth-card { position:relative; z-index:1; width:420px; padding:44px 40px 36px; background:rgba(255,255,255,.85); backdrop-filter:blur(20px); border-radius:16px; border:1px solid rgba(255,255,255,.5); box-shadow:0 20px 25px -5px rgba(0,0,0,.1); }
.auth-header { text-align:center; margin-bottom:36px; }
.auth-header h1 { font-size:24px; font-weight:700; color:#1e293b; }
.auth-header p { font-size:14px; color:#64748b; margin-top:6px; }
.submit-btn { width:100%; height:44px; font-size:15px; font-weight:600; border-radius:8px; background:linear-gradient(135deg,#6366f1,#06b6d4); border:none; transition:.3s; }
.submit-btn:hover { transform:translateY(-1px); box-shadow:0 4px 15px rgba(99,102,241,.4); }
.auth-footer { text-align:center; font-size:13px; color:#64748b; padding-top:8px; }
@keyframes fadeInUp { from{opacity:0;transform:translateY(12px)} to{opacity:1;transform:translateY(0)} }
.fade-in-up { animation:fadeInUp .4s ease forwards; }
:deep(.el-form-item) { margin-bottom:20px; }
</style>