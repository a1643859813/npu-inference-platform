import api from './index'

export function assessModelReadiness(modelId) {
  return api.post(`/deployment-readiness/assess/model/${modelId}`)
}

export function assessVersionReadiness(modelVersionId) {
  return api.post(`/deployment-readiness/assess/version/${modelVersionId}`)
}

export function listReadinessReports(modelId) {
  return api.get('/deployment-readiness/reports', { params: { modelId } })
}

export function getReadinessReportDetail(assessmentId) {
  return api.get(`/deployment-readiness/reports/${assessmentId}`)
}

export function listCompressionExperiments(params) {
  return api.get('/compression-experiments', { params })
}

export function createCompressionExperiment(data) {
  return api.post('/compression-experiments', data)
}

export function recalculateCompressionExperiment(id) {
  return api.post(`/compression-experiments/${id}/recalculate`)
}

export function compareModelVersions(baseVersionId, compareVersionId) {
  return api.get('/model-analysis/compare', { params: { baseVersionId, compareVersionId } })
}
