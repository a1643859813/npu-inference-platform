import request from './index'

export function ragChat(data) { return request.post('/rag/chat', data) }
export function reindex() { return request.post('/rag/reindex') }
