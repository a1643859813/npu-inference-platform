<template>
  <div class="auth-page">
    <div class="auth-bg"><div class="bg-shape s1"></div><div class="bg-shape s2"></div><div class="bg-shape s3"></div></div>
    <div class="auth-card fade-in-up">
      <div class="auth-header">
        <svg viewBox="0 0 32 32" width="36" height="36" style="margin-bottom:12px"><defs><linearGradient id="rl" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#6366f1"/><stop offset="100%" stop-color="#06b6d4"/></linearGradient></defs><rect x="2" y="2" width="12" height="12" rx="3" fill="url(#rl)" opacity=".9"/><rect x="18" y="2" width="12" height="12" rx="3" fill="url(#rl)" opacity=".6"/><rect x="2" y="18" width="12" height="12" rx="3" fill="url(#rl)" opacity=".6"/><rect x="18" y="18" width="12" height="12" rx="3" fill="url(#rl)" opacity=".9"/></svg>
        <h1>创建账号</h1><p>加入 ModelForge</p>
      </div>
      <el-form ref="f" :model="m" :rules="r">
        <el-form-item prop="name"><el-input v-model="m.name" placeholder="用户名" size="large" :prefix-icon="User" /></el-form-item>
        <el-form-item prop="email"><el-input v-model="m.email" placeholder="邮箱" size="large" :prefix-icon="Message" @blur="autoSend" /></el-form-item>
        <el-form-item prop="captchaCode">
          <el-input v-model="m.captchaCode" placeholder="验证码" size="large" :prefix-icon="Key" maxlength="6">
            <template #append><el-button :disabled="cd>0" @click="send" class="cap-btn">{{cd>0?cd+'s':'获取验证码'}}</el-button></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="password"><el-input v-model="m.password" type="password" placeholder="密码（至少6位）" size="large" :prefix-icon="Lock" show-password /></el-form-item>
        <el-form-item prop="cpwd"><el-input v-model="m.cpwd" type="password" placeholder="确认密码" size="large" :prefix-icon="Lock" show-password /></el-form-item>
        <el-form-item><el-button type="primary" size="large" :loading="loading" @click="go" class="submit-btn">{{loading?'注册中...':'注 册'}}</el-button></el-form-item>
      </el-form>
      <div class="auth-footer">已有账号？<router-link to="/login">立即登录</router-link></div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '@/api/auth'
import { sendCaptcha, verifyCaptcha } from '@/api/captcha'
import { ElMessage } from 'element-plus'
import { User, Lock, Message, Key } from '@element-plus/icons-vue'
const router = useRouter()
const f = ref(null), loading = ref(false), cd = ref(0)
const m = reactive({ name: '', email: '', password: '', cpwd: '', captchaCode: '' })
const r = {
  name: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  email: [{ required: true, message: '请输入邮箱', trigger: 'blur' }, { type: 'email', message: '格式不正确', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }, { min: 6, message: '至少6位', trigger: 'blur' }],
  cpwd: [{ required: true, message: '请确认密码', trigger: 'blur' }, { validator: (_, v, cb) => v === m.password ? cb() : cb('两次密码不一致'), trigger: 'blur' }]
}
let t = null
function startCd() { cd.value = 60; t = setInterval(() => { cd.value--; if (cd.value <= 0) clearInterval(t) }, 1000) }
async function send() { if (!m.email) { ElMessage.warning('请先输入邮箱'); return }; try { await sendCaptcha(m.email); ElMessage.success('验证码已发送'); startCd() } catch {} }
function autoSend() { if (m.email && cd.value === 0) send() }
async function go() { const v = await f.value.validate().catch(() => false); if (!v) return; loading.value = true; try { await verifyCaptcha(m.email, m.captchaCode); await register({ name: m.name, email: m.email, password: m.password }); ElMessage.success('注册成功'); router.push('/login') } finally { loading.value = false } }
</script>

<style scoped>
.auth-page { height:100vh; display:flex; align-items:center; justify-content:center; position:relative; overflow:hidden; background:linear-gradient(135deg,#f0f4ff,#e8f5ff 30%,#f5f0ff 60%,#fff5f0); }
.auth-bg { position:absolute; inset:0; }
.bg-shape { position:absolute; border-radius:50%; filter:blur(80px); opacity:.3; animation:float 20s ease-in-out infinite; }
.s1 { width:600px; height:600px; background:linear-gradient(135deg,#6366f1,#818cf8); top:-200px; right:-100px; }
.s2 { width:400px; height:400px; background:linear-gradient(135deg,#06b6d4,#22d3ee); bottom:-100px; left:-50px; animation-delay:-7s; }
.s3 { width:300px; height:300px; background:linear-gradient(135deg,#a78bfa,#c4b5fd); top:50%; left:50%; animation-delay:-14s; }
@keyframes float { 0%,100%{transform:translate(0,0) scale(1)} 33%{transform:translate(30px,-30px) scale(1.05)} 66%{transform:translate(-20px,20px) scale(.95)} }
.auth-card { position:relative; z-index:1; width:440px; padding:36px 40px 28px; background:rgba(255,255,255,.85); backdrop-filter:blur(20px); border-radius:16px; border:1px solid rgba(255,255,255,.5); box-shadow:0 20px 25px -5px rgba(0,0,0,.1); }
.auth-header { text-align:center; margin-bottom:28px; }
.auth-header h1 { font-size:24px; font-weight:700; color:#1e293b; }
.auth-header p { font-size:14px; color:#64748b; margin-top:4px; }
.submit-btn { width:100%; height:44px; font-size:15px; font-weight:600; border-radius:8px; background:linear-gradient(135deg,#6366f1,#06b6d4); border:none; transition:.3s; }
.submit-btn:hover { transform:translateY(-1px); box-shadow:0 4px 15px rgba(99,102,241,.4); }
.auth-footer { text-align:center; font-size:13px; color:#64748b; padding-top:4px; }
.cap-btn { font-size:13px; color:#6366f1; font-weight:500; border:none; background:transparent; min-width:90px; }
@keyframes fadeInUp { from{opacity:0;transform:translateY(12px)} to{opacity:1;transform:translateY(0)} }
.fade-in-up { animation:fadeInUp .4s ease forwards; }
:deep(.el-form-item) { margin-bottom:14px; }
</style>