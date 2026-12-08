<template>
  <div class="workbench">
    <h2>上线就绪评估</h2>
    <el-tabs v-model="activeTab" @tab-change="openTab">
      <el-tab-pane label="上线就绪性评估" name="readiness">
        <el-card shadow="never">
          <el-form label-position="top" @submit.prevent>
            <div class="field-grid">
              <el-form-item label="模型" required>
                <el-select v-model="modelId" filterable clearable placeholder="选择模型"
                  :loading="loadingModels" :disabled="Boolean(assessmentAction)" @change="selectModel">
                  <el-option v-for="model in models" :key="model.id" :value="model.id" :label="model.name" />
                </el-select>
              </el-form-item>
              <el-form-item label="模型版本（可选）">
                <el-select v-model="versionId" filterable clearable placeholder="选择版本"
                  :disabled="modelId == null || Boolean(assessmentAction)" :loading="loadingVersions">
                  <el-option v-for="version in versionsByModel[modelId]" :key="version.id"
                    :value="version.id" :label="versionLabel(version)" />
                </el-select>
              </el-form-item>
            </div>
            <el-button type="primary" :disabled="modelId == null || Boolean(assessmentAction)"
              :loading="assessmentAction === 'model'" @click="assess('model')">执行模型评估</el-button>
            <el-button :disabled="versionId == null || Boolean(assessmentAction)"
              :loading="assessmentAction === 'version'" @click="assess('version')">按版本评估</el-button>
          </el-form>
        </el-card>

        <el-card v-if="report || loadingReport" ref="reportCard" v-loading="loadingReport" shadow="never" header="评估详情">
          <template v-if="report">
            <div class="summary">
              <el-progress type="dashboard" :percentage="scorePercentage" :format="() => display(reportScore)" />
              <div class="summary-content">
                <div class="toolbar">
                  <strong>综合评分</strong>
                  <el-tag :type="readinessTag(reportStatus)">{{ reportStatus }}</el-tag>
                </div>
                <el-alert v-if="report.conclusion" :title="report.conclusion" :type="readinessTag(reportStatus)"
                  :closable="false" show-icon />
              </div>
            </div>
            <div class="evidence-grid">
              <el-card v-for="card in evidenceCards" :key="card.label" shadow="never" :header="card.label">
                <dl class="metrics">
                  <template v-for="row in card.rows" :key="row.key">
                    <dt>{{ row.label }}</dt><dd>{{ row.value }}</dd>
                  </template>
                </dl>
              </el-card>
            </div>
            <div class="evidence-grid">
              <section v-for="{ key, label } in findingLists" :key="key" class="findings">
                <h3>{{ label }}</h3>
                <ul v-if="report[key]?.length">
                  <li v-for="(item, index) in report[key]" :key="index">{{ findingText(item) }}</li>
                </ul>
                <span v-else class="muted">暂无{{ label }}</span>
              </section>
            </div>
          </template>
        </el-card>

        <el-card shadow="never">
          <template #header>
            <div class="heading"><h3>历史评估</h3><el-button :loading="loadingReports" @click="loadReports">刷新</el-button></div>
          </template>
          <el-table v-loading="loadingReports" :data="reports" stripe empty-text="暂无评估记录">
            <el-table-column label="评估 ID" min-width="95">
              <template #default="{ row }">{{ display(row.assessmentId ?? row.id) }}</template>
            </el-table-column>
            <el-table-column label="模型" min-width="130">
              <template #default="{ row }">{{ display(row.modelName ?? row.modelId) }}</template>
            </el-table-column>
            <el-table-column label="版本" min-width="110">
              <template #default="{ row }">{{ display(row.versionName ?? row.modelVersionId) }}</template>
            </el-table-column>
            <el-table-column label="综合分" width="95">
              <template #default="{ row }">{{ display(row.overallScore ?? row.score) }}</template>
            </el-table-column>
            <el-table-column label="状态" min-width="110">
              <template #default="{ row }">
                <el-tag :type="readinessTag(statusOf(row))">{{ statusOf(row) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="评估时间" min-width="165">
              <template #default="{ row }">{{ formatTime(row.createdTime ?? row.assessedTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="Boolean(assessmentAction) || (row.assessmentId ?? row.id) == null"
                  @click="openReport(row.assessmentId ?? row.id)">查看详情</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="量化压缩与版本对比" name="compression" lazy>
        <el-card shadow="never">
          <template #header>
            <div class="heading">
              <h3>压缩实验</h3>
              <div class="toolbar">
                <el-button :loading="loadingExperiments" @click="loadExperiments">刷新</el-button>
                <el-button type="primary" @click="openExperiment">新建实验</el-button>
              </div>
            </div>
          </template>
          <el-table v-loading="loadingExperiments" :data="experiments" stripe empty-text="暂无压缩实验">
            <el-table-column prop="experimentName" label="实验名称" min-width="145" show-overflow-tooltip />
            <el-table-column label="方法" min-width="115">
              <template #default="{ row }">{{ methods[row.method] ?? display(row.method) }}</template>
            </el-table-column>
            <el-table-column prop="quantType" label="量化类型" width="95" />
            <el-table-column prop="status" label="状态" min-width="100" />
            <el-table-column v-for="metric in compressionMetrics" :key="metric.key" :label="metric.label" min-width="100">
              <template #default="{ row }">{{ display((row.metrics ?? row)[metric.key]) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button link type="primary" :loading="recalculating[row.id]"
                  @click="recalculate(row.id)">重算指标</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>

        <el-card shadow="never" header="模型版本对比">
          <el-form label-position="top" @submit.prevent="compareVersions">
            <div class="field-grid">
              <el-form-item v-for="field in comparisonFields" :key="field.key" :label="field.label" required>
                <el-select v-model="comparisonForm[field.key]" filterable placeholder="选择模型版本"
                  :disabled="comparing" :loading="loadingVersionOptions" @change="comparison = null">
                  <el-option-group v-for="group in versionGroups" :key="group.id" :label="group.name">
                    <el-option v-for="version in group.versions" :key="version.id"
                      :value="version.id" :label="versionLabel(version)" />
                  </el-option-group>
                </el-select>
              </el-form-item>
            </div>
            <el-button type="primary" native-type="submit" :loading="comparing"
              :disabled="comparisonForm.baseVersionId == null || comparisonForm.compareVersionId == null">开始对比</el-button>
          </el-form>
          <el-table v-if="comparison" :data="comparisonRows" class="comparison-table" stripe>
            <el-table-column prop="label" label="指标" min-width="110" />
            <el-table-column prop="base" label="基准版本" min-width="130" />
            <el-table-column prop="compare" label="对比版本" min-width="130" />
            <el-table-column prop="difference" label="变化" min-width="110" />
          </el-table>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="experimentVisible" title="新建压缩实验" width="min(700px, 94vw)"
      :close-on-click-modal="!savingExperiment" :close-on-press-escape="!savingExperiment" :show-close="!savingExperiment">
      <el-form id="compression-form" :disabled="savingExperiment" label-position="top" @submit.prevent="saveExperiment">
        <el-form-item label="实验名称" required>
          <el-input v-model.trim="experimentForm.experimentName" />
        </el-form-item>
        <div class="field-grid">
          <el-form-item label="压缩方法" required>
            <el-select v-model="experimentForm.method" placeholder="选择方法">
              <el-option v-for="(label, method) in methods" :key="method" :value="method" :label="label" />
            </el-select>
          </el-form-item>
          <el-form-item label="量化类型">
            <el-select v-model="experimentForm.quantType" clearable placeholder="选择量化类型">
              <el-option v-for="type in quantTypes" :key="type" :value="type" :label="type" />
            </el-select>
          </el-form-item>
          <el-form-item label="剪枝比例（0–1）">
            <el-input-number v-model="experimentForm.pruneRatio" :min="0" :max="1" :step="0.01" :controls="false" />
          </el-form-item>
          <el-form-item v-for="field in experimentVersionFields" :key="field.key" :label="field.label"
            :required="field.required">
            <el-select v-model="experimentForm[field.key]" :clearable="!field.required" filterable
              placeholder="选择模型版本" :loading="loadingVersionOptions">
              <el-option-group v-for="group in versionGroups" :key="group.id" :label="group.name">
                <el-option v-for="version in group.versions" :key="version.id"
                  :value="version.id" :label="versionLabel(version)" />
              </el-option-group>
            </el-select>
          </el-form-item>
          <el-form-item v-for="field in batchFields" :key="field.key" :label="field.label">
            <el-select v-model="experimentForm[field.key]" clearable filterable placeholder="选择批量推理任务"
              :loading="loadingBatchOptions">
              <el-option v-for="task in batchOptions" :key="task.id" :value="task.id"
                :label="task.taskName ? `${task.taskName} (#${task.id})` : `#${task.id}`" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="实验说明">
          <el-input v-model.trim="experimentForm.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="savingExperiment" @click="experimentVisible = false">取消</el-button>
        <el-button type="primary" native-type="submit" form="compression-form" :loading="savingExperiment">创建实验</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listModels as getModels, listModelVersions as getModelVersions } from '@/api/model'
import { getBatchInferences } from '@/api/task'
import {
  assessModelReadiness, assessVersionReadiness, compareModelVersions, createCompressionExperiment,
  getReadinessReportDetail, listCompressionExperiments, listReadinessReports, recalculateCompressionExperiment
} from '@/api/readiness'

const readinessTags = { READY: 'success', CAUTION: 'warning', NOT_READY: 'danger', UNKNOWN: 'info' }
const findingLists = [
  { key: 'risks', label: '风险' },
  { key: 'missingItems', label: '缺失项' },
  { key: 'recommendations', label: '建议' }
]
const batchMetrics = [
  { key: 'totalCount', label: '总数' },
  { key: 'successRate', label: '成功率' },
  { key: 'avgLatencyMs', label: '平均耗时 (ms)' },
  { key: 'p95LatencyMs', label: 'P95 耗时 (ms)' }
]
const compressionMetrics = [
  { key: 'compressionRate', label: '压缩率' },
  { key: 'accuracyDrop', label: '准确率下降' },
  { key: 'latencySpeedup', label: '推理加速比' }
]
const methods = { QUANTIZATION: '量化', PRUNING: '剪枝', DISTILLATION: '蒸馏', MIXED: '混合', OTHER: '其他' }
const quantTypes = ['INT8', 'FP16', 'FP32', 'INT4', 'NONE']
const experimentVersionFields = [
  { key: 'baseModelVersionId', label: '基准模型版本', required: true },
  { key: 'compressedModelVersionId', label: '压缩后模型版本' }
]
const batchFields = [
  { key: 'beforeBatchTaskId', label: '压缩前批量推理任务' },
  { key: 'afterBatchTaskId', label: '压缩后批量推理任务' }
]
const comparisonFields = [
  { key: 'baseVersionId', label: '基准版本' },
  { key: 'compareVersionId', label: '对比版本' }
]

const activeTab = ref('readiness')
const models = ref([])
const loadingModels = ref(false)
const modelId = ref(null)
const versionId = ref(null)
const versionsByModel = reactive({})
const loadingVersions = ref(false)
const loadingVersionOptions = ref(false)
const versionRequests = new Map()
const versionGroups = computed(() => models.value
  .filter((model) => versionsByModel[model.id]?.length)
  .map((model) => ({ ...model, versions: versionsByModel[model.id] })))

const report = ref(null)
const reportCard = ref(null)
const reports = ref([])
const loadingReports = ref(false)
const loadingReport = ref(false)
const assessmentAction = ref('')
let reportsRequest = 0
let reportRequest = 0

const experiments = ref([])
const loadingExperiments = ref(false)
const recalculating = reactive({})
const experimentVisible = ref(false)
const savingExperiment = ref(false)
const batchOptions = ref([])
const loadingBatchOptions = ref(false)
let experimentsRequest = 0

const newExperiment = () => ({
  experimentName: '', method: '', quantType: '', pruneRatio: null, baseModelVersionId: null,
  compressedModelVersionId: null, beforeBatchTaskId: null, afterBatchTaskId: null, description: ''
})
const experimentForm = reactive(newExperiment())
const comparisonForm = reactive({ baseVersionId: null, compareVersionId: null })
const comparison = ref(null)
const comparing = ref(false)

const display = (value) => value == null || value === '' ? '—' : value
const formatTime = (value) => display(value?.replace('T', ' '))
const readinessTag = (status) => readinessTags[status] ?? 'info'
const statusOf = (data) => data?.readinessStatus ?? data?.status ?? 'UNKNOWN'
const versionLabel = (version) => `${version.versionName ?? `#${version.id}`}${version.format ? `（${version.format}）` : ''}`
const records = (data) => Array.isArray(data) ? data : (data?.records ?? data?.list ?? [])
const reportStatus = computed(() => statusOf(report.value))
const reportScore = computed(() => report.value?.overallScore ?? report.value?.score)
const scorePercentage = computed(() => Math.min(100, Math.max(0, Number(reportScore.value) || 0)))

function findingText(item) {
  return typeof item === 'object' && item !== null
    ? item.message ?? item.description ?? item.title ?? JSON.stringify(item)
    : display(item)
}

function metricRows(data, fields) {
  return fields.map(({ key, label }) => ({ key, label, value: display(data?.[key]) }))
}

const evidenceCards = computed(() => {
  const details = report.value ?? {}
  const evidence = details.evidence ?? {}
  const format = evidence.formatCheck ?? details.formatCheck ?? {}
  const batch = evidence.batchInference ?? details.batchInference ??
    evidence.batchInferenceMetrics ?? details.batchInferenceMetrics ?? evidence.batchMetrics ?? details.batchMetrics
  const compression = evidence.compression ?? details.compression ?? evidence.compressionMetrics ?? details.compressionMetrics
  const hxnn = format.hxnnAvailable ?? evidence.hxnnAvailable ?? details.hxnnAvailable ??
    evidence.hasHxnnVersion ?? details.hasHxnnVersion
  return [
    { label: 'HXNN 与格式检查', rows: [
      { key: 'hxnn', label: 'HXNN', value: typeof hxnn === 'boolean' ? (hxnn ? '可用' : '不可用') : display(hxnn) },
      { key: 'format', label: '模型格式', value: display(format.format ?? evidence.modelFormat ?? details.modelFormat ?? details.format) },
      { key: 'check', label: '检查结果', value: display(format.status ?? evidence.formatStatus ?? details.formatStatus) }
    ] },
    { label: '转换与部署', rows: [
      { key: 'conversion', label: '转换状态', value: display(evidence.conversion?.status ?? evidence.conversionStatus ?? details.conversionStatus) },
      { key: 'deployment', label: '部署状态', value: display(evidence.deployment?.status ?? evidence.deploymentStatus ?? details.deploymentStatus) }
    ] },
    { label: '批量推理', rows: metricRows({ ...details, ...evidence, ...batch }, batchMetrics) },
    { label: '压缩指标', rows: metricRows({ ...details, ...evidence, ...compression }, compressionMetrics) }
  ]
})

const comparisonRows = computed(() => {
  const data = comparison.value ?? {}
  const base = data.baseVersion ?? data.base ?? {}
  const compare = data.compareVersion ?? data.compare ?? {}
  const diff = data.diff ?? data
  const baseSize = base.fileSizeBytes ?? base.sizeBytes ?? base.fileSize ?? data.baseSizeBytes ?? data.baseFileSizeBytes ?? data.baseFileSize
  const compareSize = compare.fileSizeBytes ?? compare.sizeBytes ?? compare.fileSize ?? data.compareSizeBytes ??
    data.compareFileSizeBytes ?? data.compareFileSize
  const baseAccuracy = base.accuracy ?? data.baseAccuracy
  const compareAccuracy = compare.accuracy ?? data.compareAccuracy
  const baseFormat = base.format ?? data.baseFormat
  const compareFormat = compare.format ?? data.compareFormat
  return [
    { label: '文件大小 (B)', base: display(baseSize), compare: display(compareSize),
      difference: display(diff.sizeDiffBytes ?? diff.sizeDeltaBytes ?? diff.sizeDiff ?? difference(baseSize, compareSize)) },
    { label: '准确率', base: display(baseAccuracy), compare: display(compareAccuracy),
      difference: display(diff.accuracyDiff ?? diff.accuracyDelta ?? difference(baseAccuracy, compareAccuracy)) },
    { label: '格式', base: display(baseFormat), compare: display(compareFormat),
      difference: display(diff.formatDiff ?? (baseFormat && compareFormat ? (baseFormat === compareFormat ? '相同' : '不同') : null)) }
  ]
})

function difference(base, compare) {
  if (base == null || compare == null) return null
  const delta = Number(compare) - Number(base)
  return Number.isFinite(delta) ? Number(delta.toPrecision(12)) : null
}

async function loadModels() {
  loadingModels.value = true
  try {
    const response = await getModels()
    models.value = records(response.data.data)
    if (activeTab.value === 'compression') await loadVersionOptions()
  } catch {
    // The shared API client displays request errors.
  } finally {
    loadingModels.value = false
  }
}

function loadModelVersions(id) {
  if (versionsByModel[id]) return Promise.resolve(versionsByModel[id])
  if (!versionRequests.has(id)) {
    const request = getModelVersions(id)
      .then((response) => { versionsByModel[id] = records(response.data.data) })
      .catch(() => { /* The shared API client displays request errors. */ })
      .finally(() => versionRequests.delete(id))
    versionRequests.set(id, request)
  }
  return versionRequests.get(id)
}

async function selectModel() {
  const id = modelId.value
  versionId.value = null
  reportRequest++
  report.value = null
  loadingReport.value = false
  reports.value = []
  loadReports()
  loadingVersions.value = id != null
  if (id != null) {
    await loadModelVersions(id)
    if (id === modelId.value) loadingVersions.value = false
  }
}

async function loadReports() {
  const request = ++reportsRequest
  loadingReports.value = true
  try {
    const response = await listReadinessReports(modelId.value ?? undefined)
    if (request === reportsRequest) reports.value = records(response.data.data)
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === reportsRequest) loadingReports.value = false
  }
}

async function openReport(id) {
  const request = ++reportRequest
  loadingReport.value = true
  report.value = null
  try {
    const response = await getReadinessReportDetail(id)
    if (request === reportRequest) {
      report.value = response.data.data
      await nextTick()
      if (request === reportRequest && activeTab.value === 'readiness') {
        reportCard.value?.$el.scrollIntoView({ block: 'start' })
      }
    }
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === reportRequest) loadingReport.value = false
  }
}

async function assess(scope) {
  if (assessmentAction.value) return
  const byVersion = scope === 'version'
  const id = byVersion ? versionId.value : modelId.value
  if (id == null) return
  reportRequest++
  assessmentAction.value = scope
  loadingReport.value = true
  report.value = null
  try {
    const submit = byVersion ? assessVersionReadiness : assessModelReadiness
    const response = await submit(id)
    const data = response.data.data
    const assessmentId = data?.assessmentId ?? data?.id
    if (assessmentId != null && data.overallScore == null && data.score == null) {
      await openReport(assessmentId)
    } else {
      report.value = data
    }
    await loadReports()
  } catch {
    // The shared API client displays request errors.
  } finally {
    assessmentAction.value = ''
    loadingReport.value = false
  }
}

async function loadVersionOptions() {
  if (loadingVersionOptions.value || !models.value.length) return
  loadingVersionOptions.value = true
  try {
    await Promise.all(models.value.map((model) => loadModelVersions(model.id)))
  } finally {
    loadingVersionOptions.value = false
  }
}

function openTab(tab) {
  if (tab !== 'compression') return
  loadVersionOptions()
  loadExperiments()
}

async function loadExperiments() {
  const request = ++experimentsRequest
  loadingExperiments.value = true
  try {
    const response = await listCompressionExperiments()
    if (request === experimentsRequest) experiments.value = records(response.data.data)
  } catch {
    // The shared API client displays request errors.
  } finally {
    if (request === experimentsRequest) loadingExperiments.value = false
  }
}

async function openExperiment() {
  Object.assign(experimentForm, newExperiment())
  experimentVisible.value = true
  loadVersionOptions()
  if (loadingBatchOptions.value) return
  loadingBatchOptions.value = true
  try {
    const response = await getBatchInferences()
    batchOptions.value = records(response.data.data)
  } catch {
    // The shared API client displays request errors.
  } finally {
    loadingBatchOptions.value = false
  }
}

async function saveExperiment() {
  if (savingExperiment.value || !experimentVisible.value) return
  const { experimentName, method, baseModelVersionId, pruneRatio } = experimentForm
  if (!experimentName || !method || baseModelVersionId == null) {
    ElMessage.warning('请填写实验名称、压缩方法和基准模型版本')
    return
  }
  if (pruneRatio != null && (!Number.isFinite(pruneRatio) || pruneRatio < 0 || pruneRatio > 1)) {
    ElMessage.warning('剪枝比例须在 0–1 之间')
    return
  }
  const payload = Object.fromEntries(Object.entries(experimentForm)
    .filter(([, value]) => value != null && value !== ''))
  savingExperiment.value = true
  try {
    await createCompressionExperiment(payload)
    experimentVisible.value = false
    ElMessage.success('压缩实验已创建')
    await loadExperiments()
  } catch {
    // The shared API client displays request errors.
  } finally {
    savingExperiment.value = false
  }
}

async function recalculate(id) {
  if (id == null || recalculating[id]) return
  recalculating[id] = true
  try {
    await recalculateCompressionExperiment(id)
    ElMessage.success('压缩指标已重算')
    await loadExperiments()
  } catch {
    // The shared API client displays request errors.
  } finally {
    delete recalculating[id]
  }
}

async function compareVersions() {
  const { baseVersionId, compareVersionId } = comparisonForm
  if (comparing.value || baseVersionId == null || compareVersionId == null) return
  if (baseVersionId === compareVersionId) {
    ElMessage.warning('请选择两个不同的模型版本')
    return
  }
  comparing.value = true
  comparison.value = null
  try {
    const response = await compareModelVersions(baseVersionId, compareVersionId)
    comparison.value = response.data.data
  } catch {
    // The shared API client displays request errors.
  } finally {
    comparing.value = false
  }
}

onMounted(() => {
  loadModels()
  loadReports()
})
</script>

<style scoped>
.workbench { max-width: 1200px; }
.workbench h2 { margin: 0 0 16px; font-size: 22px; }
.workbench h3 { margin: 0; font-size: 16px; }
.el-tab-pane > .el-card { margin-bottom: 16px; }
.field-grid, .evidence-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 240px), 1fr)); gap: 16px; }
.field-grid { row-gap: 0; }
.field-grid .el-select, .field-grid .el-input-number { width: 100%; }
.heading, .toolbar, .summary { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.heading { justify-content: space-between; }
.toolbar .el-button { margin-left: 0; }
.summary-content { flex: 1 1 240px; }
.summary-content .el-alert, .evidence-grid, .comparison-table { margin-top: 16px; }
.metrics { display: grid; grid-template-columns: 1fr auto; gap: 8px 16px; margin: 0; }
.metrics dd { margin: 0; overflow-wrap: anywhere; }
.findings { padding: 16px; border: 1px solid var(--el-border-color-light); border-radius: var(--el-border-radius-base); }
.findings ul { margin: 8px 0 0; padding-left: 20px; overflow-wrap: anywhere; }
.findings .muted { display: block; margin-top: 8px; }
.muted { color: var(--el-text-color-secondary); }
</style>
