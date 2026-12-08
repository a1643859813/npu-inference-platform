<template>
  <div class="page">
    <h2 class="ph">NPU 运维知识库</h2>
    <div class="toolbar">
      <el-upload :show-file-list="false" :before-upload="doUpload" accept=".txt,.md,.pdf,.docx">
        <el-button type="primary" :loading="uploading">上传运维文档</el-button>
      </el-upload>
      <el-button :loading="reindexing" @click="doReindex">重建向量索引</el-button>
    </div>
    <el-table v-loading="loading" :data="documents" stripe empty-text="暂无运维文档，可上传模型转换指南、板端部署排查手册或上线就绪性评估 SOP" style="width:100%;margin-top:16px">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="title" label="文档标题" min-width="220" show-overflow-tooltip />
      <el-table-column prop="chunkCount" label="切片数" width="100" />
      <el-table-column label="上传时间" width="190">
        <template #default="{row}">{{ formatTime(row.createdTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100">
        <template #default="{row}">
          <el-button type="danger" link @click="del(row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listDocuments, uploadDocument, deleteDocument } from '@/api/document'
import { reindex } from '@/api/rag'
import { ElMessage } from 'element-plus'

const documents = ref([])
const loading = ref(false)
const uploading = ref(false)
const reindexing = ref(false)

const formatTime = (t) => t ? String(t).replace('T', ' ').slice(0, 19) : '—'

async function load() {
  loading.value = true
  try {
    const r = await listDocuments()
    const d = r.data?.data
    documents.value = Array.isArray(d) ? d : (d?.records || d?.list || [])
  } finally {
    loading.value = false
  }
}

async function doUpload(file) {
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    await uploadDocument(fd)
    ElMessage.success('上传并向量化成功')
    await load()
  } finally {
    uploading.value = false
  }
  return false
}

async function doReindex() {
  reindexing.value = true
  try {
    const r = await reindex()
    ElMessage.success(`向量索引重建完成，共处理 ${r.data?.data ?? 0} 个切片`)
  } finally {
    reindexing.value = false
  }
}

async function del(id) {
  await deleteDocument(id)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.page { max-width:1100px; }
.ph { font-size:22px; font-weight:700; margin-bottom:20px; color:#1e293b; }
.toolbar { display:flex; gap:12px; }
</style>
