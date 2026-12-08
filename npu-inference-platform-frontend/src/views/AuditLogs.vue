<template>
  <div class="audit-page">
    <h2 class="page-title">操作审计日志</h2>

    <el-empty v-if="forbidden" description="权限不足，仅管理员或运维角色可查看操作审计日志">
      <el-button :loading="loading" @click="refresh">刷新</el-button>
    </el-empty>

    <template v-else>
      <div v-loading="loading && !summary" class="overview">
        <div class="kpi-grid">
          <el-card v-for="item in metrics" :key="item.key" shadow="never">
            <div class="metric-label">{{ item.label }}</div>
            <strong class="metric-value" :class="item.tone">{{ summary?.[item.key] ?? '—' }}</strong>
          </el-card>
        </div>
        <div v-if="topModules.length" class="module-strip">
          <span>热门模块</span>
          <el-tag v-for="[module, count] in topModules" :key="module" type="info" effect="plain" disable-transitions>
            {{ module }} · {{ count }}
          </el-tag>
        </div>
      </div>

      <el-card shadow="never">
        <el-form class="filters" label-position="top" @submit.prevent="search">
          <el-form-item label="模块">
            <el-select v-model="filters.module" clearable placeholder="全部模块">
              <el-option v-for="module in modules" :key="module" :label="module" :value="module" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.status" clearable placeholder="全部状态">
              <el-option v-for="status in Object.keys(statusTypes)" :key="status" :label="status" :value="status" />
            </el-select>
          </el-form-item>
          <el-form-item label="操作人 ID">
            <el-input v-model.trim="filters.operatorId" clearable placeholder="输入操作人 ID" />
          </el-form-item>
          <el-form-item label="关键词">
            <el-input v-model.trim="filters.keyword" clearable placeholder="输入关键词" />
          </el-form-item>
          <div class="filter-actions">
            <el-button type="primary" native-type="submit" :disabled="loading">搜索</el-button>
            <el-button :disabled="loading" @click="reset">重置</el-button>
            <el-button :disabled="loading" @click="refresh">刷新</el-button>
          </div>
        </el-form>

        <el-table v-loading="loading" :data="records" :empty-text="listError ? '审计日志加载失败，请刷新重试' : '暂无审计记录'" stripe>
          <el-table-column prop="createdTime" label="操作时间" min-width="145" show-overflow-tooltip />
          <el-table-column label="Trace ID" min-width="105" show-overflow-tooltip>
            <template #default="{ row }">
              <el-tag v-if="row.traceId" class="trace-tag" type="info" effect="plain" size="small" disable-transitions>{{ row.traceId }}</el-tag>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作人" min-width="80">
            <template #default="{ row }">
              <div class="cell-stack">
                <span>{{ row.operatorId ?? '—' }}</span>
                <el-tag v-if="row.operatorRole" :type="roleTypes[row.operatorRole] || 'info'" size="small" disable-transitions>{{ row.operatorRole }}</el-tag>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="模块 / 操作" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="cell-stack">
                <span>{{ row.module || '—' }}</span>
                <span class="secondary">{{ row.action || '—' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="请求" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="cell-stack">
                <span>{{ row.httpMethod || '—' }}</span>
                <span class="secondary">{{ row.requestUri || '—' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="clientIp" label="客户端 IP" min-width="95" show-overflow-tooltip />
          <el-table-column label="耗时" width="72" align="right">
            <template #default="{ row }">{{ row.latencyMs == null ? '—' : `${row.latencyMs} ms` }}</template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag v-if="row.status" :type="statusTypes[row.status] || 'info'" size="small" disable-transitions>{{ row.status }}</el-tag>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="详情" width="60" fixed="right">
            <template #default="{ row }">
              <el-button type="primary" link @click="openDetails(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination
          v-if="!listError"
          class="pagination"
          :current-page="current"
          :page-size="size"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          :disabled="loading"
          layout="total, sizes, prev, pager, next"
          @current-change="loadPage"
          @size-change="changePageSize"
        />
      </el-card>
    </template>

    <el-drawer v-model="drawerOpen" title="审计记录详情" size="min(560px, 100vw)" @closed="selectedLog = null">
      <template v-if="selectedLog">
        <h3 class="detail-label">请求摘要</h3>
        <pre class="detail-content">{{ formatDetail(selectedLog.requestSummary) }}</pre>
        <h3 class="detail-label">错误信息</h3>
        <pre class="detail-content">{{ formatDetail(selectedLog.errorMessage) }}</pre>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { getAuditLogs, getAuditSummary } from '@/api/audit'

const modules = ['USER_RBAC', 'MODEL_ASSET', 'ASYNC_DLQ', 'AGENT_SAFETY']
const statusTypes = { SUCCESS: 'success', DENIED: 'warning', FAILED: 'danger' }
const roleTypes = { ADMIN: 'danger', OPS: 'warning', USER: 'info' }
const metrics = [
  { key: 'totalCount', label: '总审计记录' },
  { key: 'successCount', label: '执行成功 SUCCESS', tone: 'success' },
  { key: 'deniedCount', label: '越权拦截 DENIED', tone: 'warning' },
  { key: 'failedCount', label: '执行失败 FAILED', tone: 'danger' }
]

const emptyFilters = { module: '', status: '', operatorId: '', keyword: '' }
const filters = reactive({ ...emptyFilters })
const appliedFilters = ref({})
const summary = ref(null)
const topModules = computed(() => Object.entries(summary.value?.moduleCounts ?? {}).sort((a, b) => b[1] - a[1]))
const records = ref([])
const total = ref(0)
const current = ref(1)
const size = ref(20)
const loading = ref(false)
const listError = ref(false)
const forbidden = ref(false)
const drawerOpen = ref(false)
const selectedLog = ref(null)

function isForbidden(error) {
  return error?.code === 403 || error?.response?.status === 403 || error?.response?.data?.code === 403
}

async function loadPage(pageNum, pageSize = size.value, includeSummary = false) {
  if (loading.value) return
  loading.value = true
  const [pageResult, summaryResult] = await Promise.allSettled([
    getAuditLogs({ pageNum, pageSize, ...appliedFilters.value }),
    includeSummary ? getAuditSummary() : null
  ])

  forbidden.value = isForbidden(pageResult.reason) || isForbidden(summaryResult.reason)
  if (forbidden.value) {
    records.value = []
    total.value = 0
    summary.value = null
    drawerOpen.value = false
    selectedLog.value = null
  } else {
    const page = pageResult.value?.data?.data
    records.value = page?.records ?? []
    total.value = page?.total ?? 0
    current.value = page?.current ?? pageNum
    size.value = page?.size ?? pageSize
    listError.value = pageResult.status === 'rejected'
    if (includeSummary) summary.value = summaryResult.value?.data?.data ?? null
  }
  loading.value = false
}

function search() {
  if (loading.value) return
  appliedFilters.value = Object.fromEntries(Object.entries(filters).filter(([, value]) => value))
  return loadPage(1)
}

function reset() {
  Object.assign(filters, emptyFilters)
  return search()
}

function refresh() {
  return loadPage(current.value, size.value, true)
}

function changePageSize(pageSize) {
  return loadPage(1, pageSize)
}

function openDetails(row) {
  selectedLog.value = row
  drawerOpen.value = true
}

function formatDetail(value) {
  if (value == null || value === '') return '—'
  if (typeof value !== 'string') return JSON.stringify(value, null, 2)
  try {
    const parsed = JSON.parse(value)
    return parsed !== null && typeof parsed === 'object' ? JSON.stringify(parsed, null, 2) : value
  } catch {
    return value
  }
}

onMounted(refresh)
</script>

<style scoped>
.audit-page { display: grid; gap: 16px; }
.page-title { font-size: 22px; font-weight: 700; color: var(--el-text-color-primary); }
.overview { display: grid; gap: 12px; }
.kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(170px, 100%), 1fr)); gap: 12px; }
.metric-label, .secondary { color: var(--el-text-color-secondary); font-size: 13px; }
.metric-value { display: block; margin-top: 6px; font-size: 26px; font-variant-numeric: tabular-nums; }
.metric-value.success { color: var(--el-color-success); }
.metric-value.warning { color: var(--el-color-warning); }
.metric-value.danger { color: var(--el-color-danger); }
.module-strip { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; font-size: 13px; }
.filters { display: flex; align-items: flex-end; flex-wrap: wrap; gap: 12px; margin-bottom: 16px; }
.filters .el-form-item { flex: 1 1 150px; margin-bottom: 0; }
.filter-actions { display: flex; }
.cell-stack { display: grid; justify-items: start; gap: 2px; min-width: 0; }
.cell-stack > span { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.trace-tag, .detail-content { font-family: ui-monospace, Consolas, monospace; }
.pagination { margin-top: 16px; justify-content: flex-end; flex-wrap: wrap; }
.detail-label { font-size: 14px; font-weight: 600; }
.detail-content { margin: 8px 0 20px; padding: 12px; border-radius: 6px; background: var(--el-fill-color-light); white-space: pre-wrap; overflow-wrap: anywhere; }
</style>
