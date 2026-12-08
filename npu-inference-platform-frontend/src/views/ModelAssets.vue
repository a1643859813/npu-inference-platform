<template>
  <div class="page">
    <h2 class="ph">模型资产</h2>

    <section class="card">
      <div class="section-header">
        <h3>模型列表</h3>
        <el-button type="primary" @click="openCreate">新建模型</el-button>
      </div>
      <el-table v-loading="loadingModels" :data="models" row-key="id" stripe empty-text="暂无模型">
        <el-table-column prop="name" label="模型名称" min-width="160" />
        <el-table-column label="任务类型" min-width="155">
          <template #default="{ row }">{{ modelTypes[row.taskType] ?? row.taskType }}</template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button type="primary" link @click="selectModel(row)">
              {{ selectedModel?.id === row.id ? '刷新版本' : '查看版本' }}
            </el-button>
            <el-button type="danger" link :loading="deletingId === row.id"
              :disabled="deletingId !== null || saving" @click="removeModel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <section v-if="selectedModel" class="card">
      <div class="section-header">
        <h3>{{ selectedModel.name }} · 模型版本</h3>
        <el-button type="primary" :disabled="deletingId !== null" @click="openUpload">上传版本</el-button>
      </div>
      <section class="delivery-pipeline surface-card" aria-labelledby="delivery-title">
        <div class="section-header">
          <h4 id="delivery-title">模型交付演进流水线</h4>
          <el-button type="primary" plain @click="$router.push('/readiness')">前往就绪性评估</el-button>
        </div>
        <div class="pipeline-scroll">
          <el-steps align-center>
            <el-step v-for="stage in deliveryStages" :key="stage.title"
              :title="stage.title" :description="stage.description" :status="stage.status" />
          </el-steps>
        </div>
      </section>
      <el-table v-loading="loadingVersions" :data="versions" row-key="id" stripe empty-text="暂无版本">
        <el-table-column prop="versionName" label="版本名称" min-width="140" />
        <el-table-column prop="format" label="格式" width="115" />
        <el-table-column prop="originalFilename" label="文件名" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">{{ versionStatuses[row.status] ?? row.status ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="SHA-256" width="115">
          <template #default="{ row }">
            <el-tooltip v-if="row.fileSha256" :content="row.fileSha256" placement="top">
              <el-tag size="small" type="info" tabindex="0">{{ row.fileSha256.slice(0, 8) }}...</el-tag>
            </el-tooltip>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="存储" width="150">
          <template #default="{ row }">
            <el-tag v-if="row.storageObjectKey" size="small" type="success">MinIO 已去重落盘</el-tag>
            <el-tag v-else size="small" type="info">本地存储 (LEGACY)</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{ row }">
            <el-button type="primary" link :disabled="!conversionTypes[row.format] || deletingId !== null"
              @click="openConversion(row)">模型转换</el-button>
            <el-button type="primary" link :loading="downloadingIds.has(row.id)" :disabled="deletingId !== null"
              @click="downloadVersion(row)">下载</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="createVisible" title="新建模型" width="min(480px, 92vw)" :before-close="closeDialog">
      <el-form label-position="top" :disabled="saving" @submit.prevent="submitModel">
        <el-form-item label="模型名称" required>
          <el-input v-model.trim="modelForm.name" maxlength="128" />
        </el-form-item>
        <el-form-item label="任务类型" required>
          <el-select v-model="modelForm.taskType" placeholder="选择任务类型">
            <el-option v-for="(label, value) in modelTypes" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model.trim="modelForm.description" type="textarea" maxlength="1000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitModel">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="uploadVisible" title="上传模型版本" width="min(480px, 92vw)"
      destroy-on-close :before-close="closeDialog">
      <el-form label-position="top" :disabled="saving" @submit.prevent="submitVersion">
        <el-form-item label="版本名称" required>
          <el-input v-model.trim="versionForm.versionName" maxlength="100" />
        </el-form-item>
        <el-form-item label="格式" required>
          <el-select v-model="versionForm.format" placeholder="选择模型格式">
            <el-option v-for="format in formats" :key="format" :label="format" :value="format" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model.trim="versionForm.description" type="textarea" maxlength="1000" />
        </el-form-item>
        <el-form-item label="模型文件" required>
          <input type="file" aria-label="模型文件" :disabled="saving"
            @change="versionFile = $event.target.files[0] ?? null" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitVersion">上传</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="conversionVisible" title="模型转换" width="min(480px, 92vw)" :before-close="closeDialog">
      <el-form label-position="top" :disabled="saving" @submit.prevent="submitConversion()">
        <el-form-item label="转换类型">
          <el-input :model-value="conversionLabels[conversionForm.conversionType]" readonly />
        </el-form-item>
        <el-form-item label="目标版本名称" required>
          <el-input v-model.trim="conversionForm.targetVersionName" maxlength="100" />
        </el-form-item>
        <el-form-item label="输出文件名" required>
          <el-input v-model.trim="conversionForm.outputFilename" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="conversion-actions">
          <el-button :disabled="saving" @click="conversionVisible = false">取消</el-button>
          <el-button :disabled="saving" @click="submitConversion(true)">异步队列转换 (RabbitMQ)</el-button>
          <el-button type="primary" :disabled="saving" @click="submitConversion()">发起转换</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createConversionTask, createModel, deleteModel, getVersionDownloadUrl, listModels, listModelVersions,
  submitAsyncConversion, uploadModelVersion
} from '@/api/model'

const modelTypes = {
  SAR_CLASSIFICATION: 'SAR 图像分类',
  IR_CLASSIFICATION: '红外图像分类',
  FUSION_DETECTION: '融合目标检测'
}
const formats = ['PTH', 'ONNX', 'HXNN', 'PRUNED', 'QUANTIZED']
const versionStatuses = { UPLOADED: '已上传', CONVERTED: '已转换', DEPLOYED: '已部署', FAILED: '失败' }
const conversionTypes = { PTH: 'PTH_TO_ONNX', ONNX: 'ONNX_TO_HXNN' }
const conversionLabels = { PTH_TO_ONNX: 'PTH → ONNX', ONNX_TO_HXNN: 'ONNX → HXNN' }
const deliveryFormats = [
  { format: 'PTH', title: '原始模型 PTH' },
  { format: 'ONNX', title: '标准中间表示 ONNX' },
  { format: 'HXNN', title: '板端格式 HXNN' }
]

const models = ref([])
const versions = ref([])
const selectedModel = ref(null)
const loadingModels = ref(false)
const loadingVersions = ref(false)
const downloadingIds = reactive(new Set())
const deletingId = ref(null)
const saving = ref(false)
let versionRequest = 0

const deliveryStages = computed(() => {
  const counts = { PTH: 0, ONNX: 0, HXNN: 0 }
  for (const version of versions.value) {
    if (version.status !== 'FAILED' && Object.hasOwn(counts, version.format)) counts[version.format]++
  }
  const stages = deliveryFormats.map(({ format, title }) => {
    const count = counts[format]
    return {
      title,
      description: count ? `已有 ${count} 个版本` : loadingVersions.value ? '正在加载版本…' : '暂无可用版本',
      status: count ? 'success' : 'wait'
    }
  })
  return [...stages, {
    title: '上线就绪评估',
    description: counts.HXNN ? '可前往评估' : '待提供 HXNN 版本',
    status: counts.HXNN ? 'process' : 'wait'
  }]
})

const createVisible = ref(false)
const modelForm = reactive({ name: '', taskType: '', description: '' })
const uploadVisible = ref(false)
const versionForm = reactive({ modelId: null, versionName: '', format: '', description: '' })
const versionFile = ref(null)
const conversionVisible = ref(false)
const conversionForm = reactive({
  sourceModelVersionId: null, conversionType: '', targetVersionName: '', outputFilename: ''
})

async function loadModels() {
  loadingModels.value = true
  try {
    const response = await listModels()
    models.value = response.data.data ?? []
  } catch {
    // The shared API client displays request errors.
  } finally {
    loadingModels.value = false
  }
}

async function selectModel(model) {
  const request = ++versionRequest
  if (selectedModel.value?.id !== model.id) versions.value = []
  selectedModel.value = model
  loadingVersions.value = true
  try {
    const response = await listModelVersions(model.id)
    if (request === versionRequest) versions.value = response.data.data ?? []
  } catch {
  } finally {
    if (request === versionRequest) loadingVersions.value = false
  }
}

async function downloadVersion(version) {
  if (downloadingIds.has(version.id)) return
  if (!version.storageObjectKey) {
    ElMessage.warning('此版本仅保存在本地（LEGACY）。请将模型文件上传为 MinIO 版本后再下载。')
    return
  }

  downloadingIds.add(version.id)
  try {
    const { data: { data } } = await getVersionDownloadUrl(version.id)
    const url = typeof data === 'string' ? data : (data?.url ?? data?.downloadUrl ?? data?.presignedUrl)
    if (typeof url !== 'string' || !/^https?:\/\//i.test(url)) {
      ElMessage.error('未获取到有效的 MinIO 下载链接，请重试。')
      return
    }

    const link = document.createElement('a')
    link.href = url
    link.download = version.originalFilename || ''
    link.target = '_blank'
    link.rel = 'noopener noreferrer'
    link.hidden = true
    document.body.appendChild(link)
    link.click()
    link.remove()
  } catch {
    // The shared API client displays request errors.
  } finally {
    downloadingIds.delete(version.id)
  }
}

function openCreate() {
  Object.assign(modelForm, { name: '', taskType: 'SAR_CLASSIFICATION', description: '' })
  createVisible.value = true
}

function openUpload() {
  Object.assign(versionForm, { modelId: selectedModel.value.id, versionName: '', format: '', description: '' })
  versionFile.value = null
  uploadVisible.value = true
}

function openConversion(version) {
  const extension = version.format === 'PTH' ? 'onnx' : 'hxnn'
  const targetVersionName = `${version.versionName}-${extension}`
  Object.assign(conversionForm, {
    sourceModelVersionId: version.id,
    conversionType: conversionTypes[version.format],
    targetVersionName,
    outputFilename: `${targetVersionName}.${extension}`
  })
  conversionVisible.value = true
}

function closeDialog(done) {
  if (!saving.value) done()
}

async function save(request, dialog, message, refresh) {
  if (saving.value) return
  saving.value = true
  try {
    const response = await request()
    dialog.value = false
    ElMessage.success(typeof message === 'function' ? message(response.data.data) : message)
    await refresh?.()
  } catch {
  } finally {
    saving.value = false
  }
}

async function submitModel() {
  if (!modelForm.name || !modelForm.taskType) return ElMessage.warning('请填写模型名称和任务类型')
  await save(() => createModel({ ...modelForm }), createVisible, '模型已创建', loadModels)
}

async function submitVersion() {
  if (!versionForm.versionName || !versionForm.format || !versionFile.value) {
    return ElMessage.warning('请填写版本名称、选择格式并添加模型文件')
  }
  const modelId = versionForm.modelId
  const data = new FormData()
  for (const [key, value] of Object.entries(versionForm)) data.append(key, value)
  data.append('file', versionFile.value)
  await save(() => uploadModelVersion(modelId, data), uploadVisible, '模型版本已上传', () => {
    if (selectedModel.value?.id === modelId) return selectModel(selectedModel.value)
  })
}

async function submitConversion(useQueue = false) {
  if (!conversionForm.targetVersionName || !conversionForm.outputFilename) {
    return ElMessage.warning('请填写目标版本名称和输出文件名')
  }
  const data = { ...conversionForm }
  if (useQueue) {
    await save(
      () => submitAsyncConversion(data, crypto.getRandomValues(new Uint32Array(4)).join('-')),
      conversionVisible,
      (receipt) => `转换任务 #${receipt.taskId} · ${receipt.status}`
    )
    return
  }
  await save(() => createConversionTask(data), conversionVisible, '转换任务已创建')
}

async function removeModel(model) {
  if (deletingId.value !== null) return
  deletingId.value = model.id
  try {
    await ElMessageBox.confirm(`确定删除模型「${model.name}」吗？`, '删除模型', {
      type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
    })
    await deleteModel(model.id)
    if (selectedModel.value?.id === model.id) {
      versionRequest++
      selectedModel.value = null
      versions.value = []
      loadingVersions.value = false
    }
    ElMessage.success('模型已删除')
    await loadModels()
  } catch {
  } finally {
    deletingId.value = null
  }
}

onMounted(loadModels)
</script>

<style scoped>
.page { max-width: 1100px; }
.ph { font-size: 22px; font-weight: 700; margin-bottom: 20px; }
.card {
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 24px;
  margin-bottom: 20px;
}
.section-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 16px; }
.section-header h3 { font-size: 16px; font-weight: 600; }
.delivery-pipeline { padding: 16px; margin-bottom: 16px; background: var(--bg-raised); box-shadow: none; }
.delivery-pipeline .section-header { flex-wrap: wrap; }
.delivery-pipeline h4 { font-size: 14px; }
.pipeline-scroll { overflow-x: auto; padding-bottom: 4px; }
.pipeline-scroll .el-steps { min-width: 540px; }
.pipeline-scroll :deep(.el-step__icon) { background: var(--bg-raised); }
.pipeline-scroll :deep(.el-step__title) { font-size: 14px; }
.pipeline-scroll :deep(.el-step__description.is-wait), .pipeline-scroll :deep(.el-step__title.is-wait) { color: var(--text-muted); }
.el-select { width: 100%; }
.conversion-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 8px; }
.conversion-actions .el-button { margin-left: 0; }
input[type="file"] { max-width: 100%; }
</style>
