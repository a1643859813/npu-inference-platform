import request from './index'

export function chat(data) { return request.post('/ai/chat', data) }
export function history() { return request.get('/ai/history') }

function parseSseBlock(block, onChunk, onError) {
  let eventName = 'message'
  const dataLines = []

  for (const line of block.split(/\r?\n/)) {
    if (!line || line.startsWith(':')) continue
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      const value = line.slice(5)
      dataLines.push(value.startsWith(' ') ? value.slice(1) : value)
    }
  }

  if (!dataLines.length) return { done: false, failed: false }

  const payload = dataLines.join('\n')
  if (eventName === 'done' || payload.trim() === '[DONE]') {
    return { done: true, failed: false }
  }
  if (eventName === 'error') {
    onError?.(new Error(payload || 'AI 流式调用失败'))
    return { done: true, failed: true }
  }

  let text = payload
  try {
    const parsed = JSON.parse(payload)
    if (parsed && typeof parsed === 'object' && typeof parsed.content === 'string') {
      text = parsed.content
    }
  } catch {
    // Plain-text fallback for non-JSON payloads
  }

  if (text.length > 0) {
    onChunk?.(text)
  }
  return { done: false, failed: false }
}

export async function streamChat(data, onChunk, onDone, onError) {
  let notifiedError = false
  const reportError = (error) => {
    if (notifiedError) return
    notifiedError = true
    onError?.(error)
  }

  try {
    const token = localStorage.getItem('token')
    const response = await fetch('/api/ai/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {})
      },
      body: JSON.stringify(data)
    })

    if (!response.ok || !response.body) {
      throw new Error(`HTTP ${response.status}`)
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      const events = buffer.split(/\r?\n\r?\n/)
      buffer = events.pop() || ''

      for (const event of events) {
        const result = parseSseBlock(event, onChunk, reportError)
        if (result.failed) return
        if (result.done) {
          onDone?.()
          return
        }
      }
    }

    if (buffer.trim()) {
      const result = parseSseBlock(buffer, onChunk, reportError)
      if (result.failed) return
    }
    onDone?.()
  } catch (error) {
    reportError(error)
  }
}
