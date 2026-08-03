<template>
  <div class="page">
    <h2 class="ph">用户管理</h2>
    <el-table :data="users" stripe style="width:100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="用户名" />
      <el-table-column prop="email" label="邮箱" />
      <el-table-column prop="role" label="角色" width="120">
        <template #default="{row}"><el-tag :type="row.role==='ADMIN'?'danger':'info'" size="small">{{ row.role }}</el-tag></template>
      </el-table-column>
      <el-table-column label="创建时间" width="180"><template #default="{row}">{{ row.createTime?.replace('T',' ') }}</template></el-table-column>
    </el-table>
    <el-pagination v-if="total>size" :page-size="size" :total="total" layout="prev,pager,next" @current-change="load" style="margin-top:16px;justify-content:flex-end" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listUsers } from '@/api/user'
const users = ref([]), total = ref(0), page = ref(1), size = 12
async function load(p) { page.value = p||1; const r = await listUsers({ page: page.value, size }); const d = r.data?.data; users.value = d?.records||d?.list||[]; total.value = d?.total||0 }
onMounted(load)
</script>

<style scoped>
.page { max-width:1100px; }
.ph { font-size:22px; font-weight:700; margin-bottom:20px; color:#1e293b; }
</style>