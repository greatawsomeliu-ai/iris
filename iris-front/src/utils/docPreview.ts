import { marked } from 'marked'
import type { FileUploadResult } from '@/types/biz'

export type PreviewKind = 'pdf' | 'office' | 'text' | 'markdown' | 'image' | 'download' | 'other'

/** Office / 表格依赖公网 Office Online，私有对象存储通常无法嵌入预览，统一走下载。 */
const DOWNLOAD_ONLY_EXT = ['.xls', '.xlsx', '.doc', '.docx', '.wps'] as const
const OFFICE_EXT = ['.doc', '.docx', '.wps'] as const
const IMAGE_EXT = ['.png', '.jpg', '.jpeg', '.webp', '.bmp'] as const

function fileNameOf(file: FileUploadResult) {
  return (file.originalName || '').toLowerCase()
}

function contentTypeOf(file: FileUploadResult) {
  return (file.contentType || '').toLowerCase()
}

export function isOfficePreview(file: FileUploadResult) {
  const name = fileNameOf(file)
  const type = contentTypeOf(file)
  if (OFFICE_EXT.some((ext) => name.endsWith(ext))) return true
  return (
    type.includes('msword') ||
    type.includes('wordprocessingml') ||
    type.includes('wps')
  )
}

export function isDownloadOnlyPreview(file: FileUploadResult) {
  const name = fileNameOf(file)
  const type = contentTypeOf(file)
  if (DOWNLOAD_ONLY_EXT.some((ext) => name.endsWith(ext))) return true
  return type.includes('ms-excel') || type.includes('spreadsheetml')
}

export function isImagePreview(file: FileUploadResult) {
  const name = fileNameOf(file)
  const type = contentTypeOf(file)
  if (name.endsWith('.gif') || type === 'image/gif') return false
  if (IMAGE_EXT.some((ext) => name.endsWith(ext))) return true
  return type.startsWith('image/')
}

export function resolvePreviewKind(file: FileUploadResult): PreviewKind {
  const name = fileNameOf(file)
  const type = contentTypeOf(file)

  if (type.includes('pdf') || name.endsWith('.pdf')) return 'pdf'
  if (isImagePreview(file)) return 'image'
  if (name.endsWith('.md') || name.endsWith('.markdown') || type.includes('markdown')) return 'markdown'
  if (type.startsWith('text/') || name.endsWith('.txt')) return 'text'
  // Word/Excel/WPS：不走 Office Online（内网 URL 无法被微软拉取，只会显示 An error occurred）
  if (isDownloadOnlyPreview(file) || isOfficePreview(file)) return 'download'
  return 'other'
}

export function isOnlinePreviewable(fileName: string, contentType?: string): boolean {
  const kind = resolvePreviewKind({
    fileId: 0,
    fileNo: '',
    originalName: fileName,
    fileSize: 0,
    contentType,
    objectKey: '',
    accessUrl: '',
  })
  return kind === 'pdf' || kind === 'image' || kind === 'text' || kind === 'markdown'
}

export function officePreviewUrl(accessUrl: string) {
  return `https://view.officeapps.live.com/op/embed.aspx?src=${encodeURIComponent(accessUrl)}`
}

export async function renderMarkdownFromUrl(accessUrl: string) {
  const resp = await fetch(accessUrl)
  if (!resp.ok) {
    throw new Error(`下载 Markdown 失败 (${resp.status})`)
  }
  const source = await resp.text()
  return marked.parse(source, { async: false }) as string
}