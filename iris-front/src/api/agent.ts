import { request } from './http'
import { handleAuthFailureIfNeeded } from '@/utils/authSession'

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/iris').replace(/\/$/, '')

export interface ChatReply {
  sessionId: string
  reply: string
  title?: string
}

export interface ChatSessionItem {
  sessionId: string
  lastActiveAt: number
  /** Session title */
  preview: string
}

export interface ChatHistoryFile {
  fileId: number
  originalName: string
  contentType?: string
  fileSize?: number
  accessUrl?: string
}

export interface ChatHistoryMessage {
  role: 'user' | 'assistant' | 'system'
  content: string
  file?: ChatHistoryFile | null
  files?: ChatHistoryFile[] | null
}

export type ChatStreamHandlers = {
  onMeta?: (sessionId: string) => void
  onDelta?: (content: string) => void
  onDone?: (payload: { sessionId: string; title?: string }) => void
  onError?: (message: string) => void
}

export function chatWithAgent(
  message: string,
  sessionId?: string,
  file?: ChatHistoryFile,
  files?: ChatHistoryFile[],
) {
  return request<ChatReply>('/agent/chat', {
    method: 'POST',
    body: JSON.stringify({ message, sessionId, file, files }),
  })
}

/** SSE streaming chat; abort via AbortSignal (stop button). */
export async function streamChatWithAgent(
  message: string,
  sessionId: string | undefined,
  handlers: ChatStreamHandlers,
  signal?: AbortSignal,
  file?: ChatHistoryFile,
  displayContent?: string,
  files?: ChatHistoryFile[],
) {
  const token = localStorage.getItem('iris_access_token')
  const res = await fetch(`${API_BASE_URL}/agent/chat/stream`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ message, sessionId, file, files, displayContent }),
    credentials: 'include',
    signal,
  })

  if (!res.ok) {
    let msg = `请求失败 (${res.status})`
    let bizCode: number | undefined
    try {
      const payload = await res.json()
      msg = payload?.message || msg
      if (payload?.code != null) bizCode = Number(payload.code)
    } catch {
      // ignore
    }
    await handleAuthFailureIfNeeded({
      httpStatus: res.status,
      bizCode,
      message: msg,
      path: '/agent/chat/stream',
    })
    throw new Error(msg)
  }

  if (!res.body) {
    throw new Error('浏览器不支持流式响应')
  }

  const reader = res.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const consumeEvent = (raw: string) => {
    const dataLines = raw
      .split('\n')
      .filter((line) => line.startsWith('data:'))
      .map((line) => line.slice(5).trimStart())
    if (!dataLines.length) return
    const data = dataLines.join('\n')
    if (!data || data === '[DONE]') return
    let evt: any
    try {
      evt = JSON.parse(data)
    } catch {
      return
    }
    if (evt.type === 'meta' && evt.sessionId) handlers.onMeta?.(evt.sessionId)
    else if (evt.type === 'delta' && evt.content) handlers.onDelta?.(evt.content)
    else if (evt.type === 'done') handlers.onDone?.({ sessionId: evt.sessionId, title: evt.title })
    else if (evt.type === 'error') handlers.onError?.(evt.message || '流式输出失败')
  }

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    buffer = buffer.replace(/\r\n/g, '\n')
    let idx
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      const chunk = buffer.slice(0, idx)
      buffer = buffer.slice(idx + 2)
      consumeEvent(chunk)
    }
  }
  if (buffer.trim()) consumeEvent(buffer)
}

export function listAgentSessions() {
  return request<ChatSessionItem[]>('/agent/chat/sessions')
}

export function loadAgentSessionMessages(sessionId: string) {
  return request<ChatHistoryMessage[]>(`/agent/chat/sessions/${encodeURIComponent(sessionId)}/messages`)
}

export function clearAgentChat(sessionId: string) {
  return request<string>('/agent/chat/clear', {
    method: 'POST',
    body: JSON.stringify({ sessionId }),
  })
}
