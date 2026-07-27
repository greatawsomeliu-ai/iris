import type { ApiResponse } from '@/types/auth'
import { handleAuthFailureIfNeeded } from '@/utils/authSession'

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/iris').replace(/\/$/, '')

export async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = localStorage.getItem('iris_access_token')
  const headers = new Headers(options.headers || {})
  const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData

  if (!isFormData && !headers.has('Content-Type') && options.body) {
    headers.set('Content-Type', 'application/json')
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }

  const url = path.startsWith('http') ? path : `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`
  const response = await fetch(url, {
    ...options,
    headers,
    credentials: 'include',
  })

  const contentType = response.headers.get('content-type') || ''
  const payload = contentType.includes('application/json')
    ? await response.json().catch(() => null)
    : await response.text()

  const bizCode =
    payload && typeof payload === 'object' && 'code' in payload
      ? Number((payload as ApiResponse<unknown>).code)
      : undefined
  const message =
    typeof payload === 'string'
      ? payload
      : payload && typeof payload === 'object'
        ? String((payload as { message?: string }).message || '')
        : ''

  if (
    await handleAuthFailureIfNeeded({
      httpStatus: response.status,
      bizCode: Number.isFinite(bizCode) ? bizCode : undefined,
      message,
      path,
    })
  ) {
    throw new Error(message || '登录已失效，请重新登录')
  }

  if (!response.ok) {
    throw new Error(message || `请求失败 (${response.status})`)
  }

  if (payload && typeof payload === 'object' && 'code' in payload) {
    const result = payload as ApiResponse<T>
    if (result.code !== 0) {
      throw new Error(result.message || '业务处理失败')
    }
    return result.data
  }

  return payload as T
}

export function postJson<T>(path: string, body?: unknown) {
  return request<T>(path, {
    method: 'POST',
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

export function putJson<T>(path: string, body?: unknown) {
  return request<T>(path, {
    method: 'PUT',
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

export function getJson<T>(path: string, query?: Record<string, unknown>) {
  let url = path
  if (query) {
    const params = new URLSearchParams()
    Object.entries(query).forEach(([key, value]) => {
      if (value === undefined || value === null || value === '') return
      params.set(key, String(value))
    })
    const qs = params.toString()
    if (qs) url += (url.includes('?') ? '&' : '?') + qs
  }
  return request<T>(url, { method: 'GET' })
}
