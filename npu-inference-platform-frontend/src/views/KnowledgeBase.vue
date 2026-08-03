<template>
  <div class="page">
    <h2 class="ph">知识库管理</h2>
    <div class="toolbar"><el-upload :show-file-list="false" :before-upload="doUpload" accept=".txt,.md,.pdf,.docx"><el-button type="primary">上传文档</el-button></el-upload></div>
    <el-table :data="documents" stripe style="width:100%;margin-top:16px">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="fileName" label="文件名" />
      <el-table-column prop="fileType" label="类型" width="100" />
      <el-table-column label="大小" width="120"><template #default="{row}">{{ formatSize(row.fileSize) }}</template></el-table-column>
      <el-table-column label="上传时间" width="180"><template #default="{row}">{{ row.createTime?.replace('T',' ') }}</template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{row}"><el-button type="danger" link @click="del(row.id)">删除</el-button></template></el-table-column>
    </el-table>
    <el-pagination v-if="total>size" :page-size="size" :total="total" layout="prev,pager,next" @current-change="load" style="margin-top:16px;justify-content:flex-end" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { listDocuments, uploadDocument, deleteDocument } from '@/api/document'
import { ElMessage } from 'element-plus'
const documents = ref([]), total = ref(0), page = ref(1), size = 12
const formatSize = (b) => b < 1024 ? b+'B' : b < 1048576 ? (b/1024).toFixed(1)+'KB' : (b/1048576).toFixed(1)+'MB'
async function load(p) { page.value = p||1; const r = await listDocuments({ page: page.value, size }); const d = r.data?.data; documents.value = d?.records||d?.list||[]; total.value = d?.total||0 }
async function doUpload(file) { const fd = new FormData(); fd.append('file', file); await uploadDocument(fd); ElMessage.success('上传成功'); load() }
async function del(id) { await deleteDocument(id); ElMessage.success('已删除'); load() }
onMounted(load)
</script>

<style scoped>
.page { max-width:1100px; }
.ph { font-size:22px; font-weight:700; margin-bottom:20px; color:#1e293b; }
.toolbar { display:flex; gap:12px; }
</style>