import request from './index'

export function chat(data) { return request.post('/ai/chat', data) }
export function history() { return request.get('/ai/history') }

export async function streamChat(data, onChunk, onDone, onError) {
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
      const events = buffer.split('\n\n')
      buffer = events.pop() || ''

      for (const event of events) {
        const lines = event.split('\n')
        for (const line of lines) {
          if (line.startsWith('data:')) {
            const chunk = line.slice(5).trimStart()
            if (chunk && chunk !== '[DONE]') onChunk?.(chunk)
          }
        }
      }
    }

    if (buffer.includes('data:')) {
      const chunk = buffer.split('data:').pop()?.trim()
      if (chunk && chunk !== '[DONE]') onChunk?.(chunk)
    }
    onDone?.()
  } catch (error) {
    onError?.(error)
  }
}
