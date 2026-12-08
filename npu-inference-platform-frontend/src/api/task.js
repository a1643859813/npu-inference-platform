import api from './index'

const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }
const inferenceRequest = { ...multipart, timeout: 360000 }

export function listRuntimes() {
  return api.get('/runtimes')
}

export function checkRuntimeHealth(type) {
  return api.get(`/runtimes/${type}/health`)
}

export function listUnifiedTasks({ taskType, status, limit } = {}, config) {
  return api.get('/tasks', { ...config, params: { taskType, status, limit } })
}

export function getTaskStatusLogs(taskType, taskId) {
  return api.get(`/tasks/${taskType}/${taskId}/status-logs`)
}

export function checkStorageHealth() {
  return api.get('/storage/health')
}

export function submitAsyncInference(formData, idempotencyKey) {
  return api.post('/async-tasks/inferences', formData, {
    headers: { ...multipart.headers, 'X-Idempotency-Key': idempotencyKey }
  })
}

export function runSingleInference(formData) {
  return api.post('/deployments/sar/remote', formData, inferenceRequest)
}

export function runBatchInference(formData) {
  return api.post('/batch-inferences/sar/remote', formData, inferenceRequest)
}

export function getDlqTasks() {
  return api.get('/async-tasks/dlq')
}

export function replayDlqTask(id) {
  return api.post(`/async-tasks/dlq/${id}/replay`)
}

export function getBatchInferences(config) {
  return api.get('/batch-inferences', config)
}

export function getBatchInferenceDetail(id) {
  return api.get(`/batch-inferences/${id}`)
}
