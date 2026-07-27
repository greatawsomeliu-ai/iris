<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  approveTicketReview,
  getTicket,
  getTicketReview,
  listTicketLogs,
  rejectTicketReview,
} from '@/api/review'
import { getFileDetail } from '@/api/file'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import ImageSimpleViewer from '@/components/ImageSimpleViewer.vue'
import type { FileUploadResult, TicketItem, TicketLog, TicketReviewTask } from '@/types/biz'
import {
  resolvePreviewKind,
  renderMarkdownFromUrl,
  type PreviewKind,
} from '@/utils/docPreview'
import {
  formatBytes,
  formatReviewRemark,
  formatTime,
  labelReviewAction,
  labelTaskStatus,
  labelTicketStatus,
  reviewActionTone,
} from '@/utils/format'
import { runWithBusyMessage } from '@/utils/busyMessage'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    reviewId?: number | null
    ticketId?: number | null
    forceReadonly?: boolean
  }>(),
  {
    reviewId: null,
    ticketId: null,
    forceReadonly: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  'update:reviewId': [value: number | null]
  done: []
}>()

const loading = ref(false)
const submitting = ref(false)
const review = ref<TicketReviewTask | null>(null)
const attachmentFiles = ref<FileUploadResult[]>([])
const activeFileIndex = ref(0)
const fileDetail = ref<FileUploadResult | null>(null)
const logs = ref<TicketLog[]>([])
const textPreview = ref('')
const markdownHtml = ref('')
const previewKind = ref<PreviewKind>('other')
const comment = ref('')
const activeReviewId = ref<number | null>(null)

function isFirstPending(status?: string) {
  return status === 'FIRST_PENDING' || status === 'PENDING'
}

function isSecondPending(status?: string) {
  return status === 'SECOND_PENDING'
}

function isPending(status?: string) {
  return isFirstPending(status) || isSecondPending(status)
}

function resolveFileIds(item?: { fileIds?: number[]; fileId?: number } | null): number[] {
  if (!item) return []
  if (item.fileIds?.length) {
    return item.fileIds.filter((id) => Number.isFinite(id) && id > 0)
  }
  if (item.fileId && item.fileId > 0) return [item.fileId]
  return []
}

const readonly = computed(
  () => props.forceReadonly || !isPending(review.value?.status),
)
const stageLabel = computed(() =>
  isSecondPending(review.value?.status) ? '复审' : '初审',
)

const dialogTitle = computed(() => {
  const title = review.value?.ticketTitle?.trim()
  if (title) return title
  if (props.forceReadonly) return '查看工单'
  return stageLabel.value === '复审' ? '工单复审' : '工单初审'
})

const statusDisplay = computed(() => {
  const item = review.value
  if (!item) return '-'
  if (item.id > 0) return labelTaskStatus(item.status)
  return labelTicketStatus(item.ticketStatus || item.status)
})

const ticketTypeLabel: Record<string, string> = {
  GENERAL: '通用',
  CHANGE: '变更',
  ISSUE: '问题',
}

const priorityLabel: Record<string, string> = {
  LOW: '低',
  MEDIUM: '中',
  HIGH: '高',
}

const PROGRESS_STEPS = ['提交', '初审', '复审', '归档'] as const

/** 当前步下标：0 提交 … 3 归档；4 表示已全部完成 */
const progressActive = computed(() => {
  const item = review.value
  if (!item) return 0
  const ticketStatus = item.ticketStatus
  if (ticketStatus === 'DRAFT') return 0
  const archived =
    ticketStatus === 'ARCHIVED' ||
    ticketStatus === 'CLOSED' ||
    item.status === 'APPROVED'
  if (archived) return 4
  if (ticketStatus === 'REJECTED' || item.status === 'REJECTED') return 1
  if (isSecondPending(item.status)) return 2
  if (isFirstPending(item.status)) return 1
  if (ticketStatus === 'IN_REVIEW') return 1
  return 0
})

const progressPercent = computed(() => {
  const a = progressActive.value
  if (a >= 4) return 100
  return Math.round((a / PROGRESS_STEPS.length) * 100)
})

const progressStatus = computed(() => {
  const item = review.value
  const s = item?.status
  if (s === 'REJECTED' || s === 'CANCELLED' || item?.ticketStatus === 'REJECTED') {
    return 'exception' as const
  }
  if (progressActive.value >= 4) return 'success' as const
  return undefined
})

const progressCurrentLabel = computed(() => {
  const a = progressActive.value
  if (a >= 4) return '已归档'
  return PROGRESS_STEPS[a] || '提交'
})

function closeDialog() {
  emit('update:modelValue', false)
}

function finishAndClose() {
  closeDialog()
  emit('done')
}

function ticketToViewModel(ticket: TicketItem): TicketReviewTask {
  const fileIds = resolveFileIds(ticket)
  return {
    id: 0,
    reviewNo: '-',
    ticketId: ticket.id,
    ticketNo: ticket.ticketNo,
    ticketTitle: ticket.title,
    content: ticket.content,
    ticketType: ticket.ticketType,
    priority: ticket.priority,
    ticketStatus: ticket.status,
    fileId: fileIds[0],
    fileIds,
    applicantId: ticket.applicantId,
    applicantName: ticket.applicantName,
    status: ticket.status,
    submitterId: ticket.applicantId,
    submitterName: ticket.applicantName,
    submitTime: ticket.createTime,
  }
}

async function loadPreview(file: FileUploadResult) {
  fileDetail.value = file
  previewKind.value = resolvePreviewKind(file)
  textPreview.value = ''
  markdownHtml.value = ''

  if (previewKind.value === 'text' && file.accessUrl) {
    try {
      const resp = await fetch(file.accessUrl)
      textPreview.value = await resp.text()
    } catch {
      previewKind.value = 'download'
      ElMessage.warning('预览失败')
    }
  } else if (previewKind.value === 'markdown' && file.accessUrl) {
    try {
      markdownHtml.value = await renderMarkdownFromUrl(file.accessUrl)
    } catch {
      previewKind.value = 'download'
      ElMessage.warning('预览失败')
    }
  }
}

async function selectAttachment(index: number) {
  if (index < 0 || index >= attachmentFiles.value.length) return
  activeFileIndex.value = index
  await loadPreview(attachmentFiles.value[index])
}

async function applyDetail(detail: TicketReviewTask) {
  review.value = detail
  activeReviewId.value = detail.id > 0 ? detail.id : null
  comment.value = ''
  activeFileIndex.value = 0
  attachmentFiles.value = []
  fileDetail.value = null
  previewKind.value = 'other'

  const ids = resolveFileIds(detail)
  const [files, history] = await Promise.all([
    ids.length
      ? Promise.all(ids.map((id) => getFileDetail(id).catch(() => null)))
      : Promise.resolve([] as (FileUploadResult | null)[]),
    listTicketLogs(detail.ticketId).catch(() => [] as TicketLog[]),
  ])
  logs.value = history
  attachmentFiles.value = files.filter((f): f is FileUploadResult => !!f)
  if (attachmentFiles.value.length) {
    await selectAttachment(0)
  }
}

async function loadReview(id: number) {
  if (!Number.isFinite(id) || id <= 0) {
    ElMessage.error('无效的审核单')
    return
  }
  loading.value = true
  try {
    const detail = await getTicketReview(id)
    await applyDetail(detail)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function loadTicket(id: number) {
  if (!Number.isFinite(id) || id <= 0) {
    ElMessage.error('无效的工单')
    return
  }
  loading.value = true
  try {
    const ticket = await getTicket(id)
    if (ticket.currentReviewId) {
      const detail = await getTicketReview(ticket.currentReviewId)
      await applyDetail(detail)
    } else {
      await applyDetail(ticketToViewModel(ticket))
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function resetState() {
  review.value = null
  attachmentFiles.value = []
  activeFileIndex.value = 0
  fileDetail.value = null
  logs.value = []
  textPreview.value = ''
  markdownHtml.value = ''
  previewKind.value = 'other'
  comment.value = ''
  activeReviewId.value = null
}

watch(
  () => [props.modelValue, props.reviewId, props.ticketId] as const,
  ([open, reviewId, ticketId]) => {
    if (open && reviewId != null && reviewId > 0) {
      activeReviewId.value = reviewId
      void loadReview(reviewId)
      return
    }
    if (open && ticketId != null && ticketId > 0) {
      void loadTicket(ticketId)
      return
    }
    if (!open) {
      resetState()
    }
  },
)

function downloadFile() {
  if (!fileDetail.value?.accessUrl) return
  const link = document.createElement('a')
  link.href = fileDetail.value.accessUrl
  link.download = fileDetail.value.originalName || 'attachment'
  link.target = '_blank'
  link.rel = 'noopener'
  document.body.appendChild(link)
  link.click()
  link.remove()
}

async function switchToReview(nextId: number) {
  activeReviewId.value = nextId
  emit('update:reviewId', nextId)
  await loadReview(nextId)
  emit('done')
}

async function onApprove() {
  if (!review.value || props.forceReadonly || submitting.value) return
  submitting.value = true
  try {
    const current = review.value
    const pending = `${stageLabel.value}通过中…`
    const result = await runWithBusyMessage(pending, () =>
      approveTicketReview(current.id, comment.value.trim() || undefined),
    )
    if (isSecondPending(current.status)) {
      ElMessage.success('复审已通过')
      finishAndClose()
    } else {
      ElMessage.success('初审已通过')
      if (result?.id) {
        await switchToReview(result.id)
      } else {
        finishAndClose()
      }
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}

async function onReject() {
  if (!review.value || props.forceReadonly || submitting.value) return
  const reason = comment.value.trim()
  if (!reason) {
    ElMessage.warning('请填写驳回理由')
    return
  }
  submitting.value = true
  try {
    await runWithBusyMessage(`${stageLabel.value}驳回中…`, () =>
      rejectTicketReview(review.value!.id, reason),
    )
    ElMessage.success(`${stageLabel.value}已驳回`)
    finishAndClose()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="dialogTitle"
    width="92%"
    align-center
    destroy-on-close
    class="doc-view-dialog ticket-review-dialog"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading" class="doc-view-body">
      <section class="doc-view-main ticket-review-main">
        <header class="panel-head">
          <strong>申请描述</strong>
        </header>
        <p class="ticket-content ticket-review-desc">{{ review?.content || '无描述' }}</p>

        <header class="panel-head sub">
          <strong>附件列表</strong>
        </header>
        <ul v-if="attachmentFiles.length" class="ticket-attach-rows">
          <li
            v-for="(item, index) in attachmentFiles"
            :key="item.fileId"
          >
            <button
              type="button"
              class="ticket-attach-row"
              :class="{ active: index === activeFileIndex }"
              @click="selectAttachment(index)"
            >
              <span class="name">{{ item.originalName || `附件 ${index + 1}` }}</span>
            </button>
          </li>
        </ul>
        <p v-else class="muted">暂无附件</p>

        <header class="panel-head sub">
          <strong>附件预览</strong>
          <el-button
            v-if="fileDetail?.accessUrl"
            size="small"
            text
            type="primary"
            @click="downloadFile"
          >
            下载
          </el-button>
        </header>

        <div class="ticket-review-preview">
          <div v-if="!fileDetail" class="preview-empty">暂无附件</div>
          <PdfSimpleViewer
            v-else-if="previewKind === 'pdf' && fileDetail.accessUrl"
            :src="fileDetail.accessUrl"
            height="100%"
          />
          <ImageSimpleViewer
            v-else-if="previewKind === 'image' && fileDetail.accessUrl"
            :src="fileDetail.accessUrl"
            :alt="fileDetail.originalName || '图片预览'"
            height="100%"
          />
          <pre v-else-if="previewKind === 'text'" class="upload-dialog-text">{{ textPreview || '（空文件）' }}</pre>
          <div
            v-else-if="previewKind === 'markdown'"
            class="upload-dialog-markdown"
            v-html="markdownHtml"
          />
          <div v-else class="preview-empty preview-unsupported">
            <p>
              {{ fileDetail?.originalName || '附件' }}
              <span v-if="fileDetail"> · {{ formatBytes(fileDetail.fileSize) }}</span>
            </p>
            <p>该类型暂不支持在线预览，请下载后查看。</p>
            <button
              v-if="fileDetail?.accessUrl"
              type="button"
              class="preview-download-link"
              @click="downloadFile"
            >
              下载文档
            </button>
          </div>
        </div>
      </section>

      <aside class="doc-view-side">
        <header class="panel-head">
          <strong>工单信息</strong>
        </header>
        <dl v-if="review" class="info-grid">
          <div class="info-row">
            <dt>工单编号</dt>
            <dd>{{ review.ticketNo || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>发起人</dt>
            <dd>{{ review.applicantName || review.submitterName || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>工单类型</dt>
            <dd>{{ ticketTypeLabel[review.ticketType || ''] || review.ticketType || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>优先级</dt>
            <dd>{{ priorityLabel[review.priority || ''] || review.priority || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>提交时间</dt>
            <dd>{{ formatTime(review.submitTime) }}</dd>
          </div>
          <div class="info-row">
            <dt>审核编号</dt>
            <dd>{{ review.reviewNo || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>工单状态</dt>
            <dd>{{ statusDisplay }}</dd>
          </div>
          <div class="info-row">
            <dt>附件数量</dt>
            <dd>{{ attachmentFiles.length || 0 }}</dd>
          </div>
        </dl>

        <header class="panel-head sub">
          <strong>审批进度</strong>
          <span class="ticket-progress-current">当前：{{ progressCurrentLabel }}</span>
        </header>
        <div class="ticket-progress-compact">
          <el-progress
            :percentage="progressPercent"
            :stroke-width="8"
            :status="progressStatus"
          />
          <div class="ticket-progress-labels" aria-hidden="true">
            <span
              v-for="(label, index) in PROGRESS_STEPS"
              :key="label"
              :class="{
                done: progressActive > index,
                current: progressActive === index,
              }"
            >
              {{ label }}
            </span>
          </div>
        </div>

        <header class="panel-head sub">
          <strong>{{ readonly ? '审核意见' : `${stageLabel}意见` }}</strong>
        </header>
        <template v-if="readonly">
          <p class="ticket-content">{{ review?.comment || '无意见' }}</p>
        </template>
        <template v-else>
          <el-input
            v-model="comment"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            :placeholder="'通过可填意见，驳回必填理由'"
          />
        </template>

        <header class="panel-head sub">
          <strong>审核日志</strong>
        </header>
        <ul v-if="logs.length" class="log-list">
          <li
            v-for="item in logs"
            :key="item.id"
            class="log-item"
            :class="`is-${reviewActionTone(item.action)}`"
          >
            <div class="log-meta">
              <span>{{ labelReviewAction(item.action) }} · {{ item.operatorName || '-' }}</span>
              <span>{{ formatTime(item.createTime) }}</span>
            </div>
            <p class="log-remark" v-html="formatReviewRemark(item.remark || '无备注')" />
          </li>
        </ul>
        <p v-else class="muted">暂无审核日志</p>
      </aside>
    </div>

    <template #footer>
      <template v-if="!readonly">
        <el-button type="primary" :disabled="submitting" @click="onApprove">
          {{ stageLabel }}通过
        </el-button>
        <el-button type="danger" :disabled="submitting" @click="onReject">
          {{ stageLabel }}驳回
        </el-button>
      </template>
      <el-button @click="closeDialog">关闭</el-button>
    </template>
  </el-dialog>
</template>