const DOC_STATUS: Record<string, string> = {
  DRAFT: '草稿',
  IN_REVIEW: '审核中',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  ARCHIVED: '已归档',
}

const TICKET_STATUS: Record<string, string> = {
  DRAFT: '草稿',
  IN_REVIEW: '审核中',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  ARCHIVED: '已归档',
  CLOSED: '已归档',
}

const TASK_STATUS: Record<string, string> = {
  PENDING: '待初审',
  FIRST_PENDING: '待初审',
  SECOND_PENDING: '待复审',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  CANCELLED: '已取消',
}

const REVIEW_ACTION: Record<string, string> = {
  SUBMIT: '提交审核',
  CANCEL: '撤销审核',
  APPROVE: '审核通过',
  REJECT: '审核驳回',
  FIRST_APPROVE: '初审通过',
  FIRST_REJECT: '初审驳回',
  SECOND_APPROVE: '复审通过',
  SECOND_REJECT: '复审驳回',
  ARCHIVE: '归档',
}

const DOC_TYPE: Record<string, string> = {
  GENERAL: '通用',
  CONTRACT: '合同',
  REPORT: '报告',
}

export const DOC_STATUS_FILTERS = [
  { value: '', label: '全部' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'IN_REVIEW', label: '审核中' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'ARCHIVED', label: '已归档' },
] as const

export const TICKET_STATUS_FILTERS = [
  { value: '', label: '全部' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'IN_REVIEW', label: '审核中' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'ARCHIVED', label: '已归档' },
  { value: 'CLOSED', label: '已归档' },
] as const

export function labelDocStatus(status?: string) {
  return (status && DOC_STATUS[status]) || status || '-'
}

export function labelTicketStatus(status?: string) {
  return (status && TICKET_STATUS[status]) || status || '-'
}

export function labelTaskStatus(status?: string) {
  return (status && TASK_STATUS[status]) || status || '-'
}

export function labelReviewAction(action?: string) {
  return (action && REVIEW_ACTION[action]) || action || '-'
}

/** 审核日志边框/时间轴色：对齐 Element Plus type */
export function reviewActionTone(
  action?: string,
): 'primary' | 'success' | 'warning' | 'danger' | 'info' {
  switch (action) {
    case 'SUBMIT':
      return 'primary'
    case 'APPROVE':
    case 'FIRST_APPROVE':
    case 'SECOND_APPROVE':
    case 'ARCHIVE':
      return 'success'
    case 'REJECT':
    case 'FIRST_REJECT':
    case 'SECOND_REJECT':
      return 'danger'
    case 'CANCEL':
    case 'UPDATE':
    case 'EDIT':
    case 'MODIFY':
      return 'warning'
    case 'REASSIGN':
    default:
      return 'info'
  }
}

export function labelDocType(docType?: string) {
  return (docType && DOC_TYPE[docType]) || docType || '-'
}

export function statusTone(status?: string): 'info' | 'warning' | 'success' | 'danger' | 'primary' {
  switch (status) {
    case 'DRAFT':
      return 'info'
    case 'APPROVED':
      return 'success'
    case 'REJECTED':
      return 'danger'
    case 'IN_REVIEW':
    case 'PENDING':
    case 'FIRST_PENDING':
    case 'SECOND_PENDING':
      return 'warning'
    case 'ARCHIVED':
    case 'CLOSED':
    case 'CANCELLED':
      return 'info'
    default:
      return 'info'
  }
}

export function formatBytes(size?: number) {
  if (!size && size !== 0) return '-'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / (1024 * 1024)).toFixed(2)} MB`
}

export function formatTime(value?: string) {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

/** 审核备注展示：严重程度单独换行并加粗；隐藏流水线机器标记 */
export function formatReviewRemark(text?: string | null): string {
  if (!text?.trim()) return '-'
  const normalized = text
    .replace(/^\s*IMMEDIATE_REJECT\s*[:：].*$/gim, '')
    // 旧备注兼容：元数据 → 上传文档
    .replace(/元数据/g, '上传文档')
    // 正文末尾粘着的「严重程度」强制换到下一行
    .replace(/([^\n\r])([ \t]*)(严重程度\s*[:：])/g, '$1\n$3')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  const escaped = normalized
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
  return (
    escaped
      .replace(/(严重程度\s*[:：]\s*[^\n<]+)/g, '<strong>$1</strong>')
      .replace(/\n/g, '<br>')
      .trim() || '-'
  )
}
