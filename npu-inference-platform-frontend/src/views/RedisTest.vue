<template>
  <div class="page">
    <h2 class="ph">Redis 测试</h2>
    <div class="card">
      <h3>连接信息</h3>
      <el-descriptions :column="2" border v-if="info" style="margin-top:12px">
        <el-descriptions-item label="状态"><el-tag :type="info.connected?'success':'danger'">{{ info.connected?'已连接':'未连接' }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="版本">{{ info.version||'-' }}</el-descriptions-item>
      </el-descriptions>
      <el-button @click="fetchInfo" :loading="loading" style="margin-top:12px">刷新状态</el-button>
    </div>
    <div class="card" style="margin-top:20px">
      <h3>Key/Value 操作</h3>
      <div style="display:flex;gap:12px;margin-top:12px;flex-wrap:wrap">
        <el-input v-model="rk" placeholder="Key" style="width:200px" />
        <el-input v-model="rv" placeholder="Value" style="width:300px" />
        <el-button type="primary" @click="setKv" :loading="loading">SET</el-button>
        <el-button @click="getKv" :loading="loading">GET</el-button>
      </div>
      <div v-if="result!==null" style="margin-top:12px;padding:12px;background:#f1f5f9;border-radius:8px;font-family:monospace;font-size:13px">{{ result }}</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getRedisInfo, setKey, getKey } from '@/api/redis'
const info = ref(null), loading = ref(false), rk = ref(''), rv = ref(''), result = ref(null)
async function fetchInfo() { loading.value = true; try { const r = await getRedisInfo(); info.value = r.data?.data||r.data } finally { loading.value = false } }
async function setKv() { if(!rk.value.trim()) return; loading.value = true; try { const r = await setKey(rk.value, rv.value); result.value = JSON.stringify(r.data, null, 2) } finally { loading.value = false } }
async function getKv() { if(!rk.value.trim()) return; loading.value = true; try { const r = await getKey(rk.value); result.value = JSON.stringify(r.data, null, 2) } finally { loading.value = false } }
onMounted(fetchInfo)
</script>

<style scoped>
.page { max-width:900px; }
.ph { font-size:22px; font-weight:700; margin-bottom:20px; color:#1e293b; }
.card { background:#fff; border-radius:12px; border:1px solid #e2e8f0; box-shadow:0 1px 3px rgba(0,0,0,.05); padding:24px; }
.card h3 { font-size:16px; font-weight:600; color:#1e293b; }
</style>