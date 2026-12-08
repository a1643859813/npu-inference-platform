import api from './index'

export function getAuditLogs(params) {
  return api.get('/audit-logs', { params, suppressForbiddenToast: true })
}

export function getAuditSummary() {
  return api.get('/audit-logs/summary', { suppressForbiddenToast: true })
}
