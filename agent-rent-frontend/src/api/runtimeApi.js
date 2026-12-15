import http, { getToken } from './http'

export const runtimeApi = {
  listSessions(agentId) {
    return http.get('/runtime/sessions', { params: agentId ? { agentId } : {} })
  },
  createSession(data) {
    return http.post('/runtime/sessions', data)
  },
  listMessages(sessionId) {
    return http.get(`/runtime/sessions/${sessionId}/messages`)
  },
  deleteSession(sessionId) {
    return http.delete(`/runtime/sessions/${sessionId}`)
  },
  async streamChatMessage({ sessionId, content, signal, onChunk, onDone, onError }) {
    try {
      const response = await fetch('/api/runtime/chat/stream', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${getToken()}`
        },
        body: JSON.stringify({ sessionId, content }),
        signal
      })

      const contentType = response.headers.get('content-type') || ''
      if (!response.ok || contentType.includes('application/json')) {
        const json = await response.json().catch(() => ({}))
        const msg = json.message || `请求失败（HTTP ${response.status}）`
        onError?.(msg)
        return
      }

      if (!response.body) {
        onError?.('浏览器不支持流式读取响应')
        return
      }

      const reader = response.body.getReader()
      const decoder = new TextDecoder('utf-8')
      let buffer = ''
      let currentEvent = 'message'

      while (true) {
        const { value, done } = await reader.read()
        if (done) {
          break
        }
        buffer += decoder.decode(value, { stream: true })
        const lines = buffer.split(/\r?\n/)
        buffer = lines.pop() || ''

        for (const line of lines) {
          if (line.startsWith('event:')) {
            currentEvent = line.slice(6).trim()
          } else if (line.startsWith('data:')) {
            const rawData = line.slice(5).trim()
            if (!rawData) {
              continue
            }
            try {
              const parsed = JSON.parse(rawData)
              if (currentEvent === 'chunk') {
                onChunk?.(parsed.content || '')
              } else if (currentEvent === 'done') {
                onDone?.(parsed)
              } else if (currentEvent === 'error') {
                onError?.(parsed.message || '执行异常')
              }
            } catch {
              // ignore non-json heartbeat
            }
          } else if (line === '') {
            currentEvent = 'message'
          }
        }
      }
    } catch (err) {
      if (err?.name === 'AbortError') {
        return
      }
      onError?.(err?.message || '流式连接中断')
    }
  }
}
