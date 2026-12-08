<template>
  <div class="dashboard">
    <section class="hero surface-card" aria-labelledby="dashboard-title">
      <div class="hero-copy">
        <p class="hero-label">NPU 算力控制台</p>
        <h1 id="dashboard-title">ModelForge</h1>
        <p class="hero-description">NPU 异构算力推理与运维平台</p>
        <div class="hero-actions">
          <router-link to="/tasks" class="hero-button primary">发起异步推理 <el-icon><ArrowRight /></el-icon></router-link>
          <router-link to="/readiness" class="hero-button">上线就绪评估 <el-icon><ArrowRight /></el-icon></router-link>
        </div>
      </div>
      <dl class="hero-status">
        <div>
          <dt>集群模式</dt>
          <dd class="mono"><span class="status-dot" :class="runtimeTone" aria-hidden="true"></span>{{ activeRuntime?.runtimeType ?? '未知' }}</dd>
        </div>
        <div>
          <dt>在线节点</dt>
          <dd class="mono">{{ onlineNodes }}</dd>
        </div>
        <div>
          <dt>MinIO 对象存储</dt>
          <dd class="mono"><span class="status-dot" :class="storageTone" aria-hidden="true"></span>{{ storageStatus }}</dd>
        </div>
      </dl>
    </section>

    <section class="kpi-grid" aria-label="平台指标">
      <article v-for="metric in metrics" :key="metric.label" class="surface-card kpi" :class="metric.tone">
        <div class="kpi-heading">
          <h2>{{ metric.label }}</h2>
          <span class="kpi-icon"><el-icon :size="18"><component :is="metric.icon" /></el-icon></span>
        </div>
        <div class="kpi-value mono">{{ metric.value }} <small v-if="metric.unit">{{ metric.unit }}</small></div>
        <p>{{ metric.detail }}</p>
      </article>
    </section>

    <div class="chart-grid">
      <section class="surface-card panel">
        <header class="panel-heading">
          <div><h2>任务状态分布</h2><p>最近 {{ tasks.length }} 条调度任务</p></div>
        </header>
        <div class="chart-frame">
          <div ref="statusChartEl" class="chart" :aria-hidden="!hasStatusData"></div>
          <p v-if="!hasStatusData" class="chart-empty">{{ taskEmptyText }}</p>
        </div>
      </section>
      <section class="surface-card panel">
        <header class="panel-heading">
          <div><h2>最近批量推理与任务延迟趋势</h2><p>{{ latencySource }} · 毫秒</p></div>
        </header>
        <div class="chart-frame">
          <div ref="latencyChartEl" class="chart" :aria-hidden="!latencyRows.length"></div>
          <p v-if="!latencyRows.length" class="chart-empty">{{ latencyEmptyText }}</p>
        </div>
      </section>
    </div>

    <div class="bottom-grid">
      <section class="surface-card panel">
        <header class="panel-heading">
          <div><h2>最近任务执行</h2><p>每 30 秒刷新调度任务与批量推理</p></div>
          <router-link to="/tasks" class="text-link">查看全部 <el-icon><ArrowRight /></el-icon></router-link>
        </header>
        <el-table :data="recentTasks" :empty-text="taskEmptyText" @row-click="openTasks" class="task-table">
          <el-table-column label="任务" min-width="145" show-overflow-tooltip>
            <template #default="{ row }">
              <router-link to="/tasks" class="task-link" @click.stop>{{ row.taskName || ('#' + row.taskId) }}</router-link>
            </template>
          </el-table-column>
          <el-table-column label="类型" min-width="96">
            <template #default="{ row }">{{ taskTypes[row.taskType] ?? row.taskType }}</template>
          </el-table-column>
          <el-table-column label="状态" min-width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="taskStates[taskStatus(row)]?.tag ?? 'info'">
                {{ taskStates[taskStatus(row)]?.label ?? taskStatus(row) ?? '未知' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" min-width="166">
            <template #default="{ row }"><span class="mono">{{ formatTime(row.createdTime) }}</span></template>
          </el-table-column>
        </el-table>
      </section>

      <section class="surface-card panel">
        <header class="panel-heading"><h2>快捷入口</h2></header>
        <div class="shortcuts">
          <router-link v-for="shortcut in visibleShortcuts" :key="shortcut.path" :to="shortcut.path" class="shortcut">
            <span class="shortcut-icon"><el-icon :size="17"><component :is="shortcut.icon" /></el-icon></span>
            {{ shortcut.label }}
            <el-icon class="shortcut-arrow"><ArrowRight /></el-icon>
          </router-link>
        </div>
      </section>
    </div>
  </div>
</template>

<script>
import * as echarts from 'echarts/core'
import { PieChart, BarChart, LineChart } from 'echarts/charts'
import { AriaComponent, TooltipComponent, LegendComponent, GridComponent } from 'echarts/components'
import { CanvasRenderer, SVGRenderer } from 'echarts/renderers'

echarts.use([
  PieChart, BarChart, LineChart,
  AriaComponent, TooltipComponent, LegendComponent, GridComponent,
  CanvasRenderer, SVGRenderer
])
</script>

<script setup>
import { computed, inject, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Box, ChatDotRound, Connection, Document, FolderOpened, Operation, Timer, User } from '@element-plus/icons-vue'
import { listModels } from '@/api/model'
import { getBatchInferences, listUnifiedTasks } from '@/api/task'
import { listDocuments } from '@/api/document'
import { history } from '@/api/ai'

const router = useRouter()
const { theme, activeRuntime, runtimeTone, storageStatus, storageTone, canViewSystem } = inject('platformStatus')
const onlineNodes = computed(() => {
  const runtime = activeRuntime.value
  if (!runtime) return '未知'
  if (!runtime.available) return '无'
  if (Array.isArray(runtime.onlineNodes)) return runtime.onlineNodes.join(' · ') || '无'
  return runtime.activeNode || '未知'
})

const taskLimit = 100
const chartLimit = 10
const tasks = ref([])
const batches = ref([])
const taskCount = ref(null)
const modelCount = ref(null)
const documentCount = ref(null)
const conversationCount = ref(null)
const refreshing = ref(false)
const taskRequestFailed = ref(false)
const batchRequestFailed = ref(false)
const taskEmptyText = computed(() => {
  if (refreshing.value) return '正在加载任务…'
  return taskRequestFailed.value ? '暂时无法获取调度任务' : '暂无调度任务'
})
const latencyEmptyText = computed(() => {
  if (refreshing.value) return '正在加载耗时…'
  return batchRequestFailed.value || taskRequestFailed.value ? '暂时无法获取任务耗时' : '暂无可绘制的任务耗时'
})
const displayCount = value => value ?? '—'
const averageLatency = computed(() => {
  const values = batches.value.map(batch => milliseconds(batch.avgLatencyMs)).filter(value => value !== null)
  return values.length ? (values.reduce((sum, value) => sum + value, 0) / values.length).toFixed(1) : '—'
})
const metrics = computed(() => [
  { label: '模型资产', value: displayCount(modelCount.value), unit: '个', detail: '已登记模型', icon: Box, tone: 'indigo' },
  { label: '调度任务总数', value: displayCount(taskCount.value), unit: '条', detail: '统一任务列表 · 最多 100 条', icon: Operation, tone: 'cyan' },
  { label: '批量推理平均耗时', value: averageLatency.value, unit: 'ms', detail: '各批次平均耗时的均值', icon: Timer, tone: 'green' },
  { label: '知识文档与对话', value: displayCount(documentCount.value) + ' / ' + displayCount(conversationCount.value), detail: '文档 / 对话', icon: ChatDotRound, tone: 'amber' }
])

const shortcuts = [
  { path: '/models', label: '模型资产', icon: Box },
  { path: '/tasks', label: '算力与任务中心', icon: Operation },
  { path: '/ai-chat', label: 'NPU 运维对话', icon: ChatDotRound },
  { path: '/rag-chat', label: 'NPU 运维知识库问答', icon: Connection },
  { path: '/knowledge', label: 'NPU 运维知识库', icon: FolderOpened },
  { path: '/users', label: '用户与角色管理', icon: User, system: true },
  { path: '/audit-logs', label: '操作审计日志', icon: Document, system: true }
]
const visibleShortcuts = computed(() => shortcuts.filter(shortcut => !shortcut.system || canViewSystem.value))
const taskTypes = { CONVERSION: '模型转换', DEPLOYMENT: '单图推理', BATCH_INFERENCE: '批量推理', COMPRESSION: '模型压缩' }
const taskStates = {
  SUCCESS: { label: '成功', tag: 'success', token: '--success' },
  RUNNING: { label: '运行中', tag: 'primary', token: '--primary' },
  QUEUED: { label: '待调度', tag: 'warning', token: '--warning' },
  FAILED: { label: '失败', tag: 'danger', token: '--danger' },
  PARTIAL_SUCCESS: { label: '部分成功', tag: 'warning' },
  CANCELED: { label: '已取消', tag: 'info' },
  CANCELLED: { label: '已取消', tag: 'info' }
}
const chartStates = ['SUCCESS', 'RUNNING', 'QUEUED', 'FAILED']
const formatTime = time => time?.replace('T', ' ').slice(0, 19) || '—'
const timestamp = time => Date.parse(time) || 0
const byNewest = (a, b) => timestamp(b.createdTime) - timestamp(a.createdTime)
const records = data => Array.isArray(data) ? data : (data?.records ?? data?.list ?? [])
const count = data => data?.total ?? records(data).length
const openTasks = () => router.push('/tasks')

function taskStatus(task) {
  const status = ['PARTIAL_SUCCESS', 'QUEUED'].includes(task.rawStatus)
    ? task.rawStatus
    : task.normalizedStatus ?? task.status ?? task.rawStatus
  if (['PENDING', 'CREATED'].includes(status)) return 'QUEUED'
  return status === 'COMPLETED' ? 'SUCCESS' : status
}

function milliseconds(value) {
  if (value == null || value === '') return null
  const number = Number(value)
  return Number.isFinite(number) && number >= 0 ? number : null
}

const recentTasks = computed(() => [...tasks.value].sort(byNewest).slice(0, 6))
const statusCounts = computed(() => {
  const counts = { SUCCESS: 0, RUNNING: 0, QUEUED: 0, FAILED: 0 }
  for (const task of tasks.value) {
    const status = taskStatus(task)
    if (Object.hasOwn(counts, status)) counts[status]++
  }
  return counts
})
const hasStatusData = computed(() => Object.values(statusCounts.value).some(Boolean))
const latencySource = computed(() => batches.value.length ? '最近批量推理' : '最近统一任务')
const latencyRows = computed(() => {
  const usingBatches = batches.value.length > 0
  const rows = usingBatches ? batches.value : tasks.value
  return [...rows].sort(byNewest)
    .map(row => ({
      label: '#' + (row.id ?? row.taskId),
      avg: milliseconds(row.avgLatencyMs),
      p95: milliseconds(row.p95LatencyMs),
      duration: usingBatches ? null : milliseconds(row.durationMs ?? row.latencyMs)
    }))
    .filter(row => row.avg !== null || row.p95 !== null || row.duration !== null)
    .slice(0, chartLimit)
    .reverse()
})

async function loadCount(request, target) {
  try {
    const response = await request()
    target.value = count(response.data.data)
  } catch {
    // The shared API client handles request errors.
  }
}

async function refreshTelemetry() {
  if (refreshing.value || document.hidden) return
  refreshing.value = true
  try {
    const [taskResult, batchResult] = await Promise.allSettled([
      listUnifiedTasks({ limit: taskLimit }, { suppressErrorToast: true }),
      getBatchInferences({ suppressErrorToast: true })
    ])
    taskRequestFailed.value = taskResult.status === 'rejected'
    batchRequestFailed.value = batchResult.status === 'rejected'
    if (!taskRequestFailed.value) {
      const data = taskResult.value.data.data
      tasks.value = records(data)
      taskCount.value = data?.total ?? (tasks.value.length === taskLimit ? '≥' + taskLimit : tasks.value.length)
    }
    if (!batchRequestFailed.value) batches.value = records(batchResult.value.data.data)
  } finally {
    refreshing.value = false
  }
}

const statusChartEl = ref(null)
const latencyChartEl = ref(null)
let statusChart
let latencyChart
let resizeObserver
let refreshTimer

function chartPalette() {
  const styles = getComputedStyle(document.documentElement)
  return token => styles.getPropertyValue(token).trim()
}

function chartTooltip(color) {
  return {
    renderMode: 'richText',
    backgroundColor: color('--el-bg-color-overlay'),
    borderColor: color('--border'),
    textStyle: { color: color('--text-primary') }
  }
}

function renderStatusChart(color) {
  if (!hasStatusData.value) {
    statusChart.clear()
    return
  }

  const data = chartStates.map(key => ({
    name: taskStates[key].label,
    value: statusCounts.value[key],
    itemStyle: { color: color(taskStates[key].token) }
  }))
  statusChart.setOption({
    aria: { enabled: true },
    tooltip: { ...chartTooltip(color), trigger: 'item', formatter: '{b}  {c} 条 ({d}%)' },
    legend: { bottom: 6, textStyle: { color: color('--text-secondary') } },
    series: [{
      type: 'pie',
      radius: ['49%', '72%'],
      center: ['50%', '45%'],
      label: { show: false },
      itemStyle: { borderRadius: 5, borderWidth: 2, borderColor: color('--bg-card') },
      data
    }]
  })
}

function renderLatencyChart(color) {
  const rows = latencyRows.value
  if (!rows.length) {
    latencyChart.clear()
    return
  }

  const axisText = { color: color('--text-secondary') }
  const series = [
    { key: 'avg', name: '平均耗时', type: 'bar', color: color('--primary') },
    { key: 'p95', name: 'P95 耗时', type: 'line', color: color('--accent') },
    { key: 'duration', name: '任务耗时', type: 'bar', color: color('--primary') }
  ].filter(metric => rows.some(row => row[metric.key] !== null))
  latencyChart.setOption({
    aria: { enabled: true },
    tooltip: { ...chartTooltip(color), trigger: 'axis', valueFormatter: value => value == null ? '—' : value + ' ms' },
    legend: { bottom: 4, textStyle: axisText },
    grid: { left: 52, right: 18, top: 22, bottom: 60 },
    xAxis: {
      type: 'category',
      data: rows.map(row => row.label),
      axisLabel: { ...axisText, hideOverlap: true },
      axisLine: { lineStyle: { color: color('--border') } }
    },
    yAxis: { type: 'value', axisLabel: axisText, splitLine: { lineStyle: { color: color('--border-light') } } },
    series: series.map(metric => ({
      name: metric.name,
      type: metric.type,
      data: rows.map(row => row[metric.key]),
      barMaxWidth: 32,
      itemStyle: { color: metric.color }
    }))
  }, { replaceMerge: ['series'] })
}

function renderCharts() {
  if (!statusChart || !latencyChart) return
  const color = chartPalette()
  renderStatusChart(color)
  renderLatencyChart(color)
}

function resizeCharts() {
  statusChart?.resize()
  latencyChart?.resize()
}

watch([theme, statusCounts, latencyRows], renderCharts, { flush: 'post' })

onMounted(() => {
  statusChart = echarts.init(statusChartEl.value)
  latencyChart = echarts.init(latencyChartEl.value)
  if (typeof ResizeObserver === 'function') {
    resizeObserver = new ResizeObserver(resizeCharts)
    resizeObserver.observe(statusChartEl.value)
    resizeObserver.observe(latencyChartEl.value)
  } else {
    window.addEventListener('resize', resizeCharts)
  }
  renderCharts()
  loadCount(listModels, modelCount)
  loadCount(listDocuments, documentCount)
  loadCount(history, conversationCount)
  refreshTelemetry()
  refreshTimer = window.setInterval(refreshTelemetry, 30000)
})

onBeforeUnmount(() => {
  window.clearInterval(refreshTimer)
  resizeObserver?.disconnect()
  window.removeEventListener('resize', resizeCharts)
  statusChart?.dispose()
  latencyChart?.dispose()
  statusChart = latencyChart = null
})
</script>

<style scoped>
.dashboard { display:grid; gap:18px; max-width:1480px; margin-inline:auto; }
.hero { position:relative; display:grid; grid-template-columns:minmax(0, 1fr) minmax(225px, .55fr); gap:24px; align-items:center; padding:clamp(24px, 4vw, 44px); overflow:hidden; color:#f1f5ff; background:radial-gradient(ellipse at 90% 8%, #234d79 0%, transparent 60%), linear-gradient(126deg, #101a35, #16284a 75%, #173654); border-color:#30466b; }
.hero::before { content:""; position:absolute; inset:0; background-image:linear-gradient(#abcdff13 1px, transparent 1px), linear-gradient(90deg, #abcdff13 1px, transparent 1px); background-size:30px 30px; mask-image:linear-gradient(90deg, transparent, black); pointer-events:none; }
.hero-copy, .hero-status { position:relative; }
.hero-label { color:#a9dded; font-size:13px; letter-spacing:.08em; }
.hero h1 { font-size:clamp(36px, 5vw, 68px); line-height:1.06; letter-spacing:-.045em; margin:6px 0 10px; overflow-wrap:anywhere; }
.hero-description { color:#c4d2ee; font-size:clamp(14px, 2vw, 17px); }
.hero-actions { display:flex; flex-wrap:wrap; gap:10px; margin-top:24px; }
.hero-button { display:inline-flex; align-items:center; justify-content:center; gap:8px; padding:8px 12px; color:#edf3ff; border:1px solid #6783ad; border-radius:8px; font-weight:600; }
.hero-button:hover { color:#fff; background:#2d4774; }
.hero-button.primary { background:#d0dcff; border-color:#d0dcff; color:#172954; }
.hero-button.primary:hover { background:#fff; }
.hero-status { display:grid; gap:8px; min-width:0; }
.hero-status > div { display:flex; justify-content:space-between; align-items:baseline; flex-wrap:wrap; gap:4px 12px; padding:8px 12px; border:1px solid #7290bd55; border-radius:8px; background:#0e1935b8; }
.hero-status dt { color:#c4d2ee; font-size:12px; }
.hero-status dd { display:flex; align-items:center; gap:8px; min-width:0; color:#f1f5ff; overflow-wrap:anywhere; font-size:12px; }
.hero-status .status-dot { color:#9baccb; }
.hero-status .status-dot.is-healthy { color:#54d9a0; }
.hero-status .status-dot.is-unhealthy { color:#ff8092; }
.kpi-grid { display:grid; grid-template-columns:repeat(4, minmax(0, 1fr)); gap:14px; }
.kpi { padding:16px; min-width:0; }
.kpi-heading { display:flex; justify-content:space-between; align-items:center; gap:8px; }
.kpi h2 { font-size:13px; color:var(--text-secondary); }
.kpi-icon, .shortcut-icon { display:grid; place-items:center; flex-shrink:0; width:32px; height:32px; border-radius:8px; background:var(--bg-raised); color:var(--metric-color, var(--primary)); }
.indigo { --metric-color:var(--primary); }
.cyan { --metric-color:var(--accent); }
.green { --metric-color:var(--success); }
.amber { --metric-color:var(--warning); }
.kpi-value { margin-top:6px; font-size:clamp(21px, 3vw, 32px); font-weight:700; line-height:1.15; overflow-wrap:anywhere; }
.kpi-value small { font-size:13px; font-weight:500; color:var(--text-secondary); }
.kpi p, .panel-heading p { margin-top:4px; font-size:12px; color:var(--text-muted); }
.chart-grid, .bottom-grid { display:grid; gap:14px; grid-template-columns:minmax(0, 1fr) minmax(0, 1.5fr); }
.bottom-grid { grid-template-columns:minmax(0, 1.75fr) minmax(0, 1fr); align-items:start; }
.panel { min-width:0; padding:16px; }
.panel-heading { display:flex; align-items:center; justify-content:space-between; gap:12px; margin-bottom:8px; }
.panel-heading h2 { font-size:16px; }
.chart-frame { position:relative; }
.chart { height:258px; }
.chart-empty { position:absolute; inset:0; display:grid; place-items:center; color:var(--text-muted); pointer-events:none; }
.text-link { display:inline-flex; align-items:center; gap:4px; white-space:nowrap; font-size:13px; }
.task-link { font-weight:600; }
.task-table :deep(.el-table__row) { cursor:pointer; }
.shortcuts { display:grid; gap:8px; }
.shortcut { display:flex; align-items:center; gap:9px; padding:6px 9px; border:1px solid var(--border-light); border-radius:8px; color:var(--text-primary); font-size:13px; }
.shortcut:hover { border-color:var(--primary); color:var(--primary); background:var(--bg-raised); }
.shortcut-arrow { margin-left:auto; flex-shrink:0; color:var(--text-muted); }
@media (max-width:1120px) {
  .kpi-grid { grid-template-columns:repeat(2, minmax(0, 1fr)); }
  .bottom-grid { grid-template-columns:minmax(0, 1fr); }
}
@media (max-width:930px) {
  .hero, .chart-grid { grid-template-columns:minmax(0, 1fr); }
}
@media (max-width:425px) {
  .kpi-grid { grid-template-columns:minmax(0, 1fr); }
  .hero, .panel { padding:13px; }
}
</style>
