import { getJson, request } from './http'
import type { FileUploadResult } from '@/types/biz'
import { handleAuthFailureIfNeeded } from '@/utils/authSession'

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/iris').replace(/\/$/, '')

export interface FileUploadPolicy {
  maxFileSize: number
  allowedExtensions: string[]
  accept: string
}

export function uploadFile(file: File) {
  return uploadFileWithProgress(file)
}

export function uploadFileWithProgress(
  file: File,
  onProgress?: (percent: number) => void,
): Promise<FileUploadResult> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    const form = new FormData()
    form.append('file', file)

    xhr.open('POST', `${API_BASE_URL}/upload`)
    const token = localStorage.getItem('iris_access_token')
    if (token) {
      xhr.setRequestHeader('Authorization', `Bearer ${token}`)
    }
    xhr.withCredentials = true

    xhr.upload.onprogress = (event) => {
      if (!onProgress || !event.lengthComputable || event.total <= 0) return
      onProgress(Math.min(100, Math.round((event.loaded / event.total) * 100)))
    }

    xhr.onload = () => {
      void (async () => {
        try {
          const payload = JSON.parse(xhr.responseText || '{}') as {
            code?: number
            message?: string
            data?: FileUploadResult
          }
          const message = payload.message || `上传失败 (${xhr.status})`
          if (
            await handleAuthFailureIfNeeded({
              httpStatus: xhr.status,
              bizCode: payload.code,
              message,
              path: '/upload',
            })
          ) {
            reject(new Error(message))
            return
          }
          if (xhr.status >= 200 && xhr.status < 300 && payload.code === 0 && payload.data) {
            onProgress?.(100)
            resolve(payload.data)
            return
          }
          reject(new Error(message))
        } catch {
          if (
            await handleAuthFailureIfNeeded({
              httpStatus: xhr.status,
              message: `上传失败 (${xhr.status})`,
              path: '/upload',
            })
          ) {
            reject(new Error(`上传失败 (${xhr.status})`))
            return
          }
          reject(new Error(`上传失败 (${xhr.status})`))
        }
      })()
    }

    xhr.onerror = () => reject(new Error('网络异常，上传失败'))
    xhr.onabort = () => reject(new Error('上传已取消'))
    xhr.send(form)
  })
}

export function getFileDetail(fileId: number) {
  return getJson<FileUploadResult>(`/upload/${fileId}`)
}

export function deleteFile(fileId: number) {
  return request<null>(`/upload/${fileId}`, { method: 'DELETE' })
}

export function getUploadPolicy() {
  return getJson<FileUploadPolicy>('/upload/policy')
}
export interface FilePageQuery {
  pageNo?: number
  pageSize?: number
  originalName?: string
  uploaderName?: string
}

export function pageFiles(query: FilePageQuery = {}) {
  return getJson<import('@/types/page').PageResult<FileUploadResult>>('/upload/admin/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    originalName: query.originalName || undefined,
    uploaderName: query.uploaderName || undefined,
  })
}

export function deleteFileAsAdmin(fileId: number) {
  return request<null>(`/upload/admin/${fileId}`, { method: 'DELETE' })
}
