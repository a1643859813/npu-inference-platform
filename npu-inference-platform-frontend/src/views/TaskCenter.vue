<template>
  <div class="page">
    <h2 class="ph">算力与任务中心</h2>

    <section class="runtime-section" v-loading="loadingRuntimes">
      <div class="section-header">
        <h3>算力引擎</h3>
        <el-button @click="loadRuntimes" :disabled="loadingRuntimes">刷新列表</el-button>
      </div>
      <div class="runtime-grid">
        <article v-for="runtime in runtimes" :key="runtime.runtimeType" class="card runtime">
          <div class="runtime-heading">
            <h4>{{ runtime.displayName || runtime.runtimeType }}</h4>
            <el-tag :type="runtime.available ? 'success' : 'danger'">{{ runtime.available ? '可用' : '不可用' }}</el-tag>
            <el-tag v-if="runtime.isDefault" effect="plain">默认</el-tag>
          </div>
          <p v-if="runtime.description" class="muted">{{ runtime.description }}</p>
          <div class="nodes">
            <span class="muted">节点</span>
            <el-tag v-for="node in runtime.nodes" :key="node" type="info" effect="plain"
              :class="{ 'active-node': runtime.activeNode === node }">{{ node }}</el-tag>
            <span v-if="!runtime.nodes?.length" class="muted">暂无节点</span>
          </div>
          <p v-if="runtime.healthMessage" class="muted">{{ runtime.healthMessage }}</p>
          <el-button type="primary" link :loading="checking[runtime.runtimeType]"
            @click="refreshHealth(runtime)">刷新健康状态</el-button>
        </article>
        <article class="card runtime storage">
          <div class="runtime-heading">
            <h4>MinIO 对象存储</h4>
            <el-tag v-if="storageHealth.status" :type="storageStatusTags[storageHealth.status] ?? 'info'">
              {{ storageHealth.status }}
            </el-tag>
          </div>
          <p class="muted">Endpoint {{ storageHealth.endpoint || '—' }}</p>
          <p class="muted">Bucket {{ storageHealth.bucket || '—' }}</p>
          <el-button type="primary" link :loading="checkingStorage"
            @click="refreshStorageHealth">刷新健康状态</el-button>
        </article>
      </div>
      <el-empty v-if="!runtimes.length && !loadingRuntimes" description="暂无算力引擎" :image-size="64" />
    </section>

    <el-tabs v-model="activeTab" @tab-change="changeTab">
      <el-tab-pane v-for="pane in inferencePanes" :key="pane.name" :name="pane.name" :label="pane.label"
        :disabled="Boolean(submitting) && activeTab !== pane.name">
        <section v-if="activeTab === pane.name" class="card">
          <el-form :disabled="Boolean(submitting)" label-position="top" @submit.prevent="submitInference()">
            <div class="form-grid">
              <el-form-item label="模型" required>
                <el-select v-model="modelId" :loading="loadingModels" filterable placeholder="选择模型" @change="loadVersions">
                  <el-option v-for="model in models" :key="model.id" :label="model.name" :value="model.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="模型版本" required>
                <el-select v-model="versionId" :disabled="modelId == null" :loading="loadingVersions"
                  filterable placeholder="选择模型版本" no-data-text="该模型暂无版本">
                  <el-option v-for="version in versions" :key="version.id" :value="version.id"
                    :label="`${version.versionName}（${version.format}）`" />
                </el-select>
              </el-form-item>
              <el-form-item label="算力引擎">
                <el-select v-model="runtimeMode" clearable placeholder="使用默认引擎">
                  <el-option v-for="runtime in runtimes" :key="runtime.runtimeType" :value="runtime.runtimeType"
                    :label="runtime.displayName || runtime.runtimeType" :disabled="!runtime.available" />
                </el-select>
              </el-form-item>
              <el-form-item v-if="isBatch" label="任务名称" required>
                <el-input v-model.trim="taskName" maxlength="255" placeholder="输入批量推理任务名称" />
              </el-form-item>
            </div>
            <el-form-item :label="isBatch ? '推理图片（可多选）' : '推理图片'" required>
              <input :key="fileInputKey" type="file" :multiple="isBatch" :disabled="Boolean(submitting)"
                aria-label="推理图片" accept=".jpg,.jpeg,.png,.bmp,image/jpeg,image/png,image/bmp"
                @change="files = Array.from($event.target.files)" />
            </el-form-item>
            <el-button type="primary" native-type="submit" :loading="submitting === 'direct'">开始推理</el-button>
            <el-button v-if="!isBatch" :loading="submitting === 'queue'"
              @click="submitInference(true)">RabbitMQ 异步入队</el-button>
          </el-form>

          <div v-if="result" class="result" aria-live="polite">
            <template v-if="result.receipt">
              <h4>异步推理回执</h4>
              <p>
                <el-tag :type="statusTag(result.receipt.status)">{{ result.receipt.status }}</el-tag>
                <span>任务 #{{ result.receipt.taskId }}</span>
              </p>
              <p class="receipt-details">Request ID {{ result.receipt.requestId || '—' }}</p>
              <p class="receipt-details">Object Key {{ result.receipt.objectKey || '—' }}</p>
              <p v-if="result.receipt.message">{{ result.receipt.message }}</p>
            </template>
            <template v-else>
              <h4>推理结果</h4>
              <p>
                <el-tag :type="statusTag(result.task.status)">{{ statusLabel(result.task.status) }}</el-tag>
                <span v-if="result.task.id != null">任务 #{{ result.task.id }}</span>
                <span v-if="result.task.target">识别结果 {{ result.task.target }}</span>
                <span v-if="result.task.confidence != null">置信度 {{ result.task.confidence }}</span>
                <span v-if="result.task.latencyMs != null">耗时 {{ result.task.latencyMs }} 毫秒</span>
                <span v-if="result.task.totalCount != null">
                  成功 {{ result.task.successCount }} / {{ result.task.totalCount }} 张
                </span>
              </p>
              <el-alert v-if="result.task.errorMessage" :title="result.task.errorMessage" type="error" :closable="false" />
              <el-table v-if="result.items.length" :data="result.items" stripe>
                <el-table-column prop="inputFilename" label="图片" min-width="130" show-overflow-tooltip />
                <el-table-column prop="target" label="识别结果" min-width="110" />
                <el-table-column prop="confidence" label="置信度" width="100" />
                <el-table-column label="状态" width="105">
                  <template #default="{ row }">{{ statusLabel(row.status) }}</template>
                </el-table-column>
                <el-table-column prop="errorMessage" label="错误信息" min-width="150" show-overflow-tooltip />
              </el-table>
            </template>
          </div>
        </section>
        <section v-if="pane.name === 'batch'" class="card">
          <div class="section-header">
            <h3>批量推理任务</h3>
            <el-button :loading="loadingBatchTasks" @click="loadBatchTasks">刷新任务</el-button>
          </div>
          <el-table v-loading="loadingBatchTasks" :data="batchTasks" stripe empty-text="暂无批量推理任务">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="taskName" label="任务名称" min-width="150" show-overflow-tooltip />
            <el-table-column prop="totalCount" label="总数" width="75" />
            <el-table-column prop="successCount" label="成功数" width="85" />
            <el-table-column prop="avgLatencyMs" label="平均耗时 (ms)" min-width="120" />
            <el-table-column prop="p95LatencyMs" label="P95 耗时 (ms)" min-width="120" />
            <el-table-column label="状态" min-width="100">
              <template #default="{ row }"><el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }"><el-button link type="primary" @click="openBatchDetail(row.id)">查看详情</el-button></template>
            </el-table-column>
          </el-table>
        </section>
      </el-tab-pane>
      <el-tab-pane label="死信队列 (DLQ)" name="dlq" :disabled="Boolean(submitting)">
        <section class="card">
          <div class="section-header">
            <h3>死信任务</h3>
            <el-button :loading="loadingDlq" @click="loadDlq">刷新队列</el-button>
          </div>
          <el-table v-loading="loadingDlq" :data="dlqTasks" stripe empty-text="暂无死信任务">
            <el-table-column prop="id" label="ID" width="75" />
            <el-table-column prop="taskType" label="任务类型" min-width="120" />
            <el-table-column prop="taskId" label="任务 ID" min-width="90" />
            <el-table-column label="状态" min-width="105">
              <template #default="{ row }">
                <el-tag :type="row.status === 'REPLAYED' ? 'success' : 'warning'">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="replayCount" label="投递次数" width="95" />
            <el-table-column prop="errorMessage" label="错误信息" min-width="180" show-overflow-tooltip />
            <el-table-column label="创建时间" min-width="165">
              <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="row.status !== 'PENDING'"
                  :loading="replaying[row.id]" @click="replay(row)">重新投递</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="batchDetailVisible" title="批量推理详情" size="min(760px, 100vw)">
      <div class="log-content" v-loading="loadingBatchDetail">
        <template v-if="batchDetail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="任务名称">{{ batchDetail.task.taskName ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="状态">{{ statusLabel(batchDetail.task.status) }}</el-descriptions-item>
            <el-descriptions-item label="成功数 / 总数">{{ batchDetail.task.successCount ?? '—' }} / {{ batchDetail.task.totalCount ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="平均耗时 (ms)">{{ batchDetail.task.avgLatencyMs ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="P95 耗时 (ms)">{{ batchDetail.task.p95LatencyMs ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="模型版本 ID">{{ batchDetail.task.modelVersionId ?? '—' }}</el-descriptions-item>
          </el-descriptions>
          <el-alert v-if="batchDetail.task.errorMessage" :title="batchDetail.task.errorMessage" type="error" :closable="false" />
          <el-table :data="batchDetail.items" stripe empty-text="暂无图片明细">
            <el-table-column prop="inputFilename" label="图片" min-width="130" show-overflow-tooltip />
            <el-table-column prop="target" label="识别结果" min-width="100" />
            <el-table-column prop="confidence" label="置信度" width="85" />
            <el-table-column prop="latencyMs" label="耗时 (ms)" width="100" />
            <el-table-column label="状态" width="105">
              <template #default="{ row }">{{ statusLabel(row.status) }}</template>
            </el-table-column>
            <el-table-column prop="errorMessage" label="错误信息" min-width="130" show-overflow-tooltip />
          </el-table>
        </template>
        <el-empty v-else-if="!loadingBatchDetail" description="暂无任务详情" />
      </div>
    </el-drawer>

    <section class="card">
      <div class="section-header">
        <h3>统一任务中心</h3>
        <el-button @click="loadTasks">刷新任务</el-button>
      </div>
      <el-form inline class="filters" @submit.prevent>
        <el-form-item label="任务类型">
          <el-select v-model="filters.taskType" clearable placeholder="全部类型" @change="loadTasks">
            <el-option v-for="(label, value) in taskTypes" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务状态">
          <el-select v-model="filters.status" clearable placeholder="全部状态" @change="loadTasks">
            <el-option v-for="status in filterStatuses" :key="status" :label="statusLabel(status)" :value="status" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-table v-loading="loadingTasks" :data="tasks" stripe empty-text="暂无任务">
        <el-table-column prop="taskId" label="ID" width="80" />
        <el-table-column prop="taskName" label="任务名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="类型" min-width="110">
          <template #default="{ row }">{{ taskTypes[row.taskType] ?? row.taskType }}</template>
        </el-table-column>
        <el-table-column label="状态" min-width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(taskStatus(row))">
              {{ statusLabel(taskStatus(row)) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="165">
          <template #default="{ row }">{{ formatTime(row.createdTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button type="primary" link @click="openLogs(row)">流转日志</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-drawer v-model="logsVisible" :title="logsTitle" size="min(490px, 100vw)">
      <div v-loading="loadingLogs" class="log-content">
        <el-timeline v-if="logs.length">
          <el-timeline-item v-for="log in logs" :key="log.id" :timestamp="formatTime(log.createdTime)"
            :type="statusTag(log.toStatus)">
            <strong>{{ log.fromStatus ? `${statusLabel(log.fromStatus)} → ` : '' }}{{ statusLabel(log.toStatus) }}</strong>
            <p v-if="log.message" class="log-message">{{ log.message }}</p>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!loadingLogs" description="暂无流转日志" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listModels, listModelVersions } from '@/api/model'
import {
  checkRuntimeHealth, checkStorageHealth, getBatchInferenceDetail, getBatchInferences, getDlqTasks,
  getTaskStatusLogs, listRuntimes, listUnifiedTasks, replayDlqTask, runBatchInference, runSingleInference,
  submitAsyncInference
} from '@/api/task'

const taskTypes = {
  CONVERSION: '模型转换', DEPLOYMENT: '单图推理', BATCH_INFERENCE: '批量推理', COMPRESSION: '模型压缩'
}
const statuses = {
  CREATED: '已创建', PENDING: '待处理', QUEUED: '已入队', RUNNING: '运行中', SUCCESS: '成功', FAILED: '失败',
  PARTIAL_SUCCESS: '部分成功', COMPLETED: '已完成', CANCELED: '已取消', CANCELLED: '已取消'
}
const filterStatuses = ['PENDING', 'RUNNING', 'SUCCESS', 'FAILED', 'CANCELED']
const statusTags = { QUEUED: 'warning', RUNNING: 'primary', SUCCESS: 'success', FAILED: 'danger', PARTIAL_SUCCESS: 'warning' }
const storageStatusTags = { UP: 'success', DOWN: 'danger', DISABLED: 'info' }

const runtimes = ref([])
const loadingRuntimes = ref(false)
const checking = reactive({})
const storageHealth = ref({})
const checkingStorage = ref(false)
const models = ref([])
const loadingModels = ref(false)
const modelId = ref(null)
const versions = ref([])
const loadingVersions = ref(false)
const versionId = ref(null)
const runtimeMode = ref('')
const inferencePanes = [
  { name: 'single', label: '单图推理' },
  { name: 'batch', label: '批量推理压测' }
]
const activeTab = ref('single')
const isBatch = computed(() => activeTab.value === 'batch')
const taskName = ref('')
const fileInputKey = ref(0)
const files = ref([])
const submitting = ref('')
const result = ref(null)
const dlqTasks = ref([])
const loadingDlq = ref(false)
const replaying = reactive({})
const batchTasks = ref([])
const loadingBatchTasks = ref(false)
const batchDetailVisible = ref(false)
const loadingBatchDetail = ref(false)
const batchDetail = ref(null)

const filters = reactive({ taskType: '', status: '' })
const tasks = ref([])
const loadingTasks = ref(false)
const logsVisible = ref(false)
const logsTitle = ref('流转日志')
const logs = ref([])
const loadingLogs = ref(false)
let versionRequest = 0
let taskRequest = 0
let logRequest = 0
let dlqRequest = 0
let batchListRequest = 0
let batchDetailRequest = 0
let taskRefreshTimer
let unmounted = false

const formatTime = (time) => time?.replace('T', ' ') ?? '—'
const statusLabel = (status) => statuses[status] ?? status ?? '—'
const statusTag = (status) => statusTags[status] ?? 'info'
const records = (data) => Array.isArray(data) ? data : (data?.records ?? data?.list ?? [])
const taskStatus = (task) => ['PARTIAL_SUCCESS', 'QUEUED'].includes(task.rawStatus)
  ? task.rawStatus
  : task.normalizedStatus ?? task.status

async function loadRuntimes() {
  loadingRuntimes.value = true
  try {
    const response = await listRuntimes()
    runtimes.value = response.data.data ?? []
    if (!runtimes.value.some((runtime) => runtime.runtimeType === runtimeMode.value && runtime.available)) {
      runtimeMode.value = ''
    }
  } catch {
    // The shared API client displays request errors.
  } finally {
    loadingRuntimes.value = false
  }
}

async function refreshHealth(runtime) {
  const type = runtime.runtimeType
  checking[type] = true
  try {
    const response = await checkRuntimeHealth(type)
    const { available, activeNode, message } = response.data.data
    runtimes.value = runtimes.value.map((item) => item.runtimeType === type
      ? { ...item, available, activeNode, healthMessage: message }
      : item)
    if (!available && runtimeMode.value === type) runtimeMode.value = ''
  } catch {
  } finally {
    delete checking[type]
  }
}

async function refreshStorageHealth() {
  if (checkingStorage.value) return
  checkingStorage.value = true
  try {
    const response = await checkStorageHealth()
    storageHealth.value = response.data.data ?? { status: 'DOWN' }
  } catch {
    storageHealth.value = { ...storageHealth.value, status: 'DOWN' }
  } finally {
    checkingStorage.value = false
  }
}

async function loadModels() {
  loadingModels.value = true
  try {
    const response = await listModels()
    models.value = response.data.data ?? []
  } catch {
  } finally {
    loadingModels.value = false
  }
}

async function loadVersions(id) {
  const request = ++versionRequest
  versionId.value = null
  versions.value = []
  loadingVersions.value = true
  try {
    const response = await listModelVersions(id)
    if (request === versionRequest) versions.value = response.data.data ?? []
  } catch {
  } finally {
    if (request === versionRequest) loadingVersions.value = false
  }
}

function resetFiles() {
  files.value = []
  fileInputKey.value++
}

function changeTab(tab) {
  resetFiles()
  result.value = null
  if (tab === 'dlq') loadDlq()
  if (tab === 'batch') loadBatchTasks()
}

async function loadDlq() {
  const request = ++dlqRequest
  loadingDlq.value = true
  try {
    const response = await getDlqTasks()
    if (request === dlqRequest) dlqTasks.value = records(response.data.data)
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === dlqRequest) loadingDlq.value = false
  }
}

async function replay(row) {
  if (row.status !== 'PENDING' || replaying[row.id]) return
  replaying[row.id] = true
  try {
    await replayDlqTask(row.id)
    dlqTasks.value = dlqTasks.value.map((task) =>
      task.id === row.id ? { ...task, status: 'REPLAYED' } : task)
    ElMessage.success('死信任务已重新投递')
    await Promise.all([loadDlq(), loadTasks()])
  } catch {
    // The shared API client displays request errors.
  } finally {
    delete replaying[row.id]
  }
}

async function loadBatchTasks() {
  const request = ++batchListRequest
  loadingBatchTasks.value = true
  try {
    const response = await getBatchInferences()
    if (request === batchListRequest) batchTasks.value = records(response.data.data)
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === batchListRequest) loadingBatchTasks.value = false
  }
}

async function openBatchDetail(id) {
  const request = ++batchDetailRequest
  batchDetailVisible.value = true
  loadingBatchDetail.value = true
  batchDetail.value = null
  try {
    const response = await getBatchInferenceDetail(id)
    const data = response.data.data
    if (request === batchDetailRequest && data) {
      batchDetail.value = { task: data.task ?? data, items: data.items ?? [] }
    }
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === batchDetailRequest) loadingBatchDetail.value = false
  }
}

async function submitInference(useQueue = false) {
  if (submitting.value) return
  if (versionId.value == null || !files.value.length || (isBatch.value && !taskName.value)) {
    return ElMessage.warning(isBatch.value ? '请选择模型版本和图片，并填写任务名称' : '请选择模型版本和图片')
  }

  const formData = new FormData()
  const batch = isBatch.value
  formData.append('modelVersionId', versionId.value)
  if (runtimeMode.value) formData.append('runtimeMode', runtimeMode.value)
  if (batch) {
    formData.append('taskName', taskName.value)
    for (const file of files.value) formData.append('files', file)
  } else {
    formData.append('file', files.value[0])
  }

  submitting.value = useQueue ? 'queue' : 'direct'
  result.value = null
  try {
    if (useQueue) {
      const idempotencyKey = crypto.getRandomValues(new Uint32Array(4)).join('-')
      const response = await submitAsyncInference(formData, idempotencyKey)
      if (response.data.data) result.value = { receipt: response.data.data }
      if (!unmounted) {
        clearTimeout(taskRefreshTimer)
        taskRefreshTimer = setTimeout(loadTasks, 1500)
      }
    } else {
      const response = await (batch ? runBatchInference(formData) : runSingleInference(formData))
      const data = response.data.data
      if (data) result.value = { task: data.task ?? data, items: data.items ?? [] }
    }
    resetFiles()
  } catch {
  } finally {
    submitting.value = ''
    if (!useQueue && !unmounted) {
      await Promise.all([loadTasks(), ...(batch ? [loadBatchTasks()] : [])])
    }
  }
}

async function loadTasks() {
  const request = ++taskRequest
  loadingTasks.value = true
  try {
    const response = await listUnifiedTasks({
      taskType: filters.taskType || undefined, status: filters.status || undefined, limit: 50
    })
    if (request === taskRequest) tasks.value = response.data.data ?? []
  } catch {
    if (request === taskRequest) tasks.value = []
  } finally {
    if (request === taskRequest) loadingTasks.value = false
  }
}

async function openLogs(task) {
  const request = ++logRequest
  logsTitle.value = task.taskName ? `${task.taskName} · 流转日志` : '流转日志'
  logsVisible.value = true
  logs.value = []
  loadingLogs.value = true
  try {
    const response = await getTaskStatusLogs(task.taskType, task.taskId)
    if (request === logRequest) logs.value = response.data.data ?? []
  } catch {
  } finally {
    if (request === logRequest) loadingLogs.value = false
  }
}

onMounted(() => {
  loadRuntimes()
  refreshStorageHealth()
  loadModels()
  loadTasks()
})

onUnmounted(() => {
  unmounted = true
  clearTimeout(taskRefreshTimer)
})
</script>

<style scoped>
.page { max-width: 1100px; }
.ph { font-size: 22px; font-weight: 700; margin-bottom: 20px; }
.runtime-section, .card { margin-bottom: 20px; }
.card {
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: 24px;
}
.section-header, .runtime-heading { display: flex; align-items: center; gap: 10px; }
.section-header { justify-content: space-between; margin-bottom: 16px; }
.section-header h3 { font-size: 16px; font-weight: 600; }
.runtime-heading { flex-wrap: wrap; }
.runtime-heading h4 { margin-right: auto; }
.runtime-grid, .form-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 230px), 1fr)); gap: 16px; }
.runtime { margin: 0; display: flex; flex-direction: column; align-items: flex-start; gap: 10px; }
.runtime-heading { width: 100%; }
.storage .muted, .receipt-details { overflow-wrap: anywhere; }
.muted { color: var(--text-secondary); font-size: 13px; }
.nodes { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.active-node { color: var(--primary-dark); border-color: var(--primary-light); }
.form-grid { gap: 0 16px; }
.form-grid .el-select { width: 100%; }
.filters .el-select { width: 148px; }
.result { margin-top: 20px; padding-top: 16px; border-top: 1px solid var(--border); }
.result p { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin: 8px 0; }
.log-content { min-height: 120px; }
.log-message { white-space: pre-wrap; overflow-wrap: anywhere; color: var(--text-secondary); }
input[type="file"] { max-width: 100%; }
</style>
