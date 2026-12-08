<template>
  <div class="page">
    <div class="page-header">
      <h2 class="ph">用户与角色管理</h2>
      <el-button type="primary" :disabled="!isAdmin || busy" @click="openEditor()">新增用户</el-button>
    </div>
    <el-alert
      v-if="!isAdmin"
      class="readonly-alert"
      title="当前为运维只读视图，仅管理员可修改用户与分配角色"
      type="info"
      show-icon
      :closable="false"
    />
    <el-table v-loading="loading" :data="users" stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="用户名" min-width="140" />
      <el-table-column prop="email" label="邮箱" min-width="180" />
      <el-table-column prop="role" label="角色" width="90">
        <template #default="{ row }">
          <el-tag :type="roleTypes[row.role] || 'info'" size="small">{{ row.role || '—' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="角色分配" width="125">
        <template #default="{ row }">
          <el-select
            :model-value="row.role"
            :aria-label="`为 ${row.name} 分配角色`"
            :disabled="!isAdmin || busy"
            placeholder="选择角色"
            size="small"
            @change="changeRole(row, $event)"
          >
            <el-option v-for="role in Object.keys(roleTypes)" :key="role" :label="role" :value="role" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="125">
        <template #default="{ row }">
          <el-button type="primary" link :disabled="!isAdmin || busy" @click="openEditor(row)">编辑</el-button>
          <el-button type="danger" link :disabled="!isAdmin || busy" @click="removeUser(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      v-if="total > size"
      class="pagination"
      :current-page="page"
      :page-size="size"
      :total="total"
      :disabled="busy"
      layout="prev, pager, next"
      @current-change="load"
    />

    <el-dialog
      v-if="isAdmin"
      v-model="editorOpen"
      :title="editingId == null ? '新增用户' : '编辑用户'"
      width="min(460px, 100vw)"
      :show-close="!saving"
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="saving" label-position="top" @submit.prevent="saveUser">
        <el-form-item label="用户名" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item v-if="editingId == null" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="editorOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { createUser, deleteUser, listUsers, updateUser, updateUserRole } from '@/api/user'
import { ElMessage, ElMessageBox } from 'element-plus'

const isAdmin = (localStorage.getItem('userRole') || 'USER').toUpperCase() === 'ADMIN'
const roleTypes = { ADMIN: 'danger', OPS: 'warning', USER: 'info' }
const users = ref([])
const total = ref(0)
const page = ref(1)
const size = 12
const loading = ref(false)
const saving = ref(false)
const busy = computed(() => loading.value || saving.value)

const editorOpen = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const form = reactive({ name: '', email: '', password: '' })
const rules = {
  name: [{ required: true, whitespace: true, message: '请输入用户名', trigger: 'blur' }],
  email: [{ required: true, type: 'email', message: '请输入有效的邮箱', trigger: 'blur' }],
  password: [{ required: true, min: 6, message: '请输入至少 6 位的初始密码', trigger: 'blur' }]
}

async function load(pageNum = 1) {
  if (loading.value) return
  loading.value = true
  try {
    const res = await listUsers({ page: pageNum, size })
    const data = res.data?.data
    users.value = data?.records || data?.list || []
    total.value = data?.total ?? 0
    page.value = data?.current ?? pageNum
  } catch {
    // The API interceptor displays the error.
  } finally {
    loading.value = false
  }
}

function openEditor(row) {
  if (!isAdmin || busy.value) return
  editingId.value = row?.id ?? null
  Object.assign(form, { name: row?.name ?? '', email: row?.email ?? '', password: '' })
  editorOpen.value = true
}

async function saveUser() {
  if (!isAdmin || busy.value || !formRef.value) return
  saving.value = true
  try {
    await formRef.value.validate()
    const data = { name: form.name.trim(), email: form.email.trim() }
    if (editingId.value == null) {
      await createUser({ ...data, password: form.password, role: 'USER' })
      ElMessage.success('创建成功')
    } else {
      await updateUser(editingId.value, data)
      ElMessage.success('更新成功')
    }
    editorOpen.value = false
    await load(page.value)
  } catch {
    // The form and API interceptor display validation and request errors.
  } finally {
    saving.value = false
  }
}

async function changeRole(row, role) {
  if (!isAdmin || busy.value || row.role === role) return
  saving.value = true
  try {
    await updateUserRole(row.id, role)
    row.role = role
    ElMessage.success('角色已更新')
  } catch {
    // The API interceptor displays the error.
  } finally {
    saving.value = false
  }
}

async function removeUser(row) {
  if (!isAdmin || busy.value) return
  saving.value = true
  try {
    await ElMessageBox.confirm(`确认删除用户「${row.name}」吗？`, '删除用户', { type: 'warning' })
    await deleteUser(row.id)
    ElMessage.success('删除成功')
    const lastPage = Math.max(1, Math.ceil((total.value - 1) / size))
    await load(Math.min(page.value, lastPage))
  } catch {
    // Cancellation requires no action. The API interceptor displays request errors.
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page { max-width: 1100px; }
.page-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 20px; }
.ph { font-size: 22px; font-weight: 700; color: #1e293b; }
.readonly-alert { margin-bottom: 16px; }
.pagination { margin-top: 16px; justify-content: flex-end; }
</style>
