import api from './index'

const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }

export function listModels() {
  return api.get('/models')
}

export function createModel(data) {
  return api.post('/models', data)
}

export function deleteModel(id) {
  return api.delete(`/models/${id}`)
}

export function listModelVersions(modelId) {
  return api.get(`/models/${modelId}/versions`)
}

export function getVersionDownloadUrl(versionId) {
  return api.get(`/models/versions/${versionId}/download-url`)
}

export function uploadModelVersion(modelId, formData) {
  if (formData === undefined) {
    formData = modelId
    modelId = formData.get('modelId')
  }
  return api.post(`/models/${modelId}/versions`, formData, multipart)
}

export function createConversionTask(data) {
  return api.post('/model-conversion-tasks', data)
}

export function submitAsyncConversion(data, idempotencyKey) {
  const config = idempotencyKey ? { headers: { 'X-Idempotency-Key': idempotencyKey } } : undefined
  return api.post('/async-tasks/conversions', data, config)
}
