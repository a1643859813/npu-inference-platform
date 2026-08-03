import request from './index'

export function uploadDocument(formData) { return request.post('/documents/upload', formData) }
export function listDocuments(params) { return request.get('/documents', { params }) }
export function getDocumentDetail(id) { return request.get(`/documents/${id}`) }
export function deleteDocument(id) { return request.delete(`/documents/${id}`) }
