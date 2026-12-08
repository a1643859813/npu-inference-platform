import request from './index'

export function chatWithAgent(data) { return request.post('/agent/chat', data) }
export function getAgentTraces() { return request.get('/agent/traces') }
export function getAgentToolLogs() { return request.get('/agent/tool-logs') }

export function getPendingConfirmations() {
  return request.get('/agent/confirmations/pending')
}

export function confirmAgentAction(confirmToken) {
  return request.post('/agent/confirm', { confirmToken })
}

export function cancelAgentAction(confirmToken) {
  return request.post('/agent/confirm/cancel', { confirmToken })
}
