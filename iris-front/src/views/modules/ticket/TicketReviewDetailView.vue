<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  approveTicketReview,
  getTicketReview,
  listTicketLogs,
  rejectTicketReview,
} from '@/api/review'
import { getFileDetail } from '@/api/file'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import ImageSimpleViewer from '@/components/ImageSimpleViewer.vue'
import type { FileUploadResult, TicketLog, TicketReviewTask } from '@/types/biz'
import {
  resolvePreviewKind,
  renderMarkdownFromUrl,
  type PreviewKind,
} from '@/utils/docPreview'
import { setWorkspaceCrumbTail } from '@/composables/useWorkspaceCrumb'
import {
  formatBytes,
  formatReviewRemark,
  formatTime,
  labelReviewAction,
  reviewActionTone,
} from '@/utils/format'
import { runWithBusyMessage } from '@/utils/busyMessage'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const review = ref<TicketReviewTask | null>(null)
const attachmentFiles = ref<FileUploadResult[]>([])
const activeFileIndex = ref(-1)
const fileDetail = ref<FileUploadResult | null>(null)
const logs = ref<TicketLog[]>([])
const textPreview = ref('')
const markdownHtml = ref('')
const previewKind = ref<PreviewKind>('other')
const comment = ref('')
const previewLoading = ref(false)
const previewVisible = ref(false)

const reviewId = computed(() => Number(route.params.reviewId))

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

const readonly = computed(() => !isPending(review.value?.status))
const stageLabel = computed(() =>
  isSecondPending(review.value?.status) ? '复审' : '初审',
)

const pageTitle = computed(() => {
  const title = review.value?.ticketTitle?.trim()
  if (title) return title
  return stageLabel.value === '复审' ? '工单复审' : '工单初审'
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

const activeAiReview = computed(() => {
  const fileId = fileDetail.value?.fileId
  const list = review.value?.fileReviews
  if (!fileId || !list?.length) return null
  return list.find((item) => item.fileId === fileId) || null
})

function aiResultLabel(result?: string) {
  if (result === 'PASS') return '通过'
  if (result === 'FAIL') return '不通过'
  if (result === 'SKIP') return '跳过'
  return result || '-'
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

async function openAttachment(index: number) {
  if (index < 0 || index >= attachmentFiles.value.length) return
  activeFileIndex.value = index
  previewVisible.value = true
  previewLoading.value = true
  try {
    await loadPreview(attachmentFiles.value[index])
  } finally {
    previewLoading.value = false
  }
}

async function load() {
  if (!Number.isFinite(reviewId.value) || reviewId.value <= 0) {
    ElMessage.error('无效的审核单')
    return
  }
  loading.value = true
  try {
    const detail = await getTicketReview(reviewId.value)
    review.value = detail
    setWorkspaceCrumbTail(detail.ticketNo || '')
    comment.value = ''
    activeFileIndex.value = -1
    attachmentFiles.value = []
    fileDetail.value = null
    previewKind.value = 'other'
    previewVisible.value = false

    const ids = resolveFileIds(detail)
    const [files, history] = await Promise.all([
      ids.length
        ? Promise.all(ids.map((id) => getFileDetail(id).catch(() => null)))
        : Promise.resolve([] as (FileUploadResult | null)[]),
      listTicketLogs(detail.ticketId).catch(() => [] as TicketLog[]),
    ])
    logs.value = history
    attachmentFiles.value = files.filter((f): f is FileUploadResult => !!f)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

watch(reviewId, () => {
  void load()
})

onMounted(() => {
  void load()
})

onUnmounted(() => {
  setWorkspaceCrumbTail('')
})

function goBack() {
  void router.push({ name: 'ticket-review' })
}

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

async function onApprove() {
  if (!review.value || readonly.value || submitting.value) return
  submitting.value = true
  try {
    const pending = `${stageLabel.value}通过中…`
    const current = review.value
    const result = await runWithBusyMessage(pending, () =>
      approveTicketReview(current.id, comment.value.trim() || undefined),
    )
    if (isSecondPending(current.status)) {
      ElMessage.success('复审已通过')
      goBack()
    } else {
      ElMessage.success('初审已通过')
      if (result?.id) {
        await router.replace({
          name: 'ticket-review-detail',
          params: { reviewId: String(result.id) },
        })
      } else {
        goBack()
      }
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}

async function onReject() {
  if (!review.value || readonly.value || submitting.value) return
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
    goBack()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div v-loading="loading" class="ticket-review-detail">
    <div class="ticket-review-toolbar">
      <el-button text class="ticket-review-back" @click="goBack">← 返回列表</el-button>
    </div>

    <div class="ticket-review-split">
      <section class="panel-block ticket-material-card" aria-label="申请材料">
        <header class="ticket-card-hero">
          <h2 class="ticket-review-hero-title">{{ pageTitle }}</h2>
        </header>

        <dl v-if="review" class="ticket-card-info-grid">
          <div class="info-row">
            <dt>工单编号</dt>
            <dd>{{ review.ticketNo || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>审核编号</dt>
            <dd>{{ review.reviewNo || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>发起人</dt>
            <dd>{{ review.applicantName || review.submitterName || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>优先级</dt>
            <dd>{{ priorityLabel[review.priority || ''] || review.priority || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>工单类型</dt>
            <dd>{{ ticketTypeLabel[review.ticketType || ''] || review.ticketType || '-' }}</dd>
          </div>
          <div class="info-row">
            <dt>提交时间</dt>
            <dd>{{ formatTime(review.submitTime) }}</dd>
          </div>
        </dl>

        <header class="panel-head sub">
          <strong>申请描述</strong>
        </header>
        <p class="ticket-content ticket-review-page-desc">
          {{ review?.content || '无描述' }}
        </p>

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
              :class="{ active: index === activeFileIndex && previewVisible }"
              @click="openAttachment(index)"
            >
              <span class="name">{{ item.originalName || `附件 ${index + 1}` }}</span>
            </button>
          </li>
        </ul>
        <p v-else class="muted">暂无附件</p>
      </section>

      <aside class="panel-block ticket-decision-card" aria-label="审核决策">
        <div class="ticket-decision-sticky">
          <header class="panel-head">
            <strong>{{ readonly ? '审核意见' : `${stageLabel}意见` }}</strong>
          </header>
          <template v-if="readonly">
            <p class="ticket-content">{{ review?.comment || '无意见' }}</p>
          </template>
          <template v-else>
            <el-input
              v-model="comment"
              type="textarea"
              :rows="8"
              maxlength="500"
              show-word-limit
              :placeholder="'通过可填意见，驳回必填理由'"
            />
            <div class="review-actions">
              <el-button type="primary" :disabled="submitting" @click="onApprove">
                {{ stageLabel }}通过
              </el-button>
              <el-button type="danger" :disabled="submitting" @click="onReject">
                {{ stageLabel }}驳回
              </el-button>
            </div>
          </template>
        </div>

        <section class="ticket-log-panel">
          <header class="panel-head sub">
            <strong>审核日志</strong>
          </header>
          <div class="ticket-log-scroll">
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
          </div>
        </section>
      </aside>
    </div>

    <el-dialog
      v-model="previewVisible"
      :title="fileDetail?.originalName || '附件预览'"
      width="92%"
      top="3vh"
      align-center
      destroy-on-close
      append-to-body
      class="ticket-attach-preview-dialog"
    >
      <div
        v-loading="previewLoading"
        class="ticket-attach-preview-layout"
        :class="{ 'has-ai': !!activeAiReview }"
      >
        <div class="ticket-attach-preview-body">
          <div v-if="!fileDetail" class="preview-empty">暂无文件可预览</div>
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
          <pre v-else-if="previewKind === 'text'" class="preview-text">{{ textPreview || '（空文件）' }}</pre>
          <div
            v-else-if="previewKind === 'markdown'"
            class="preview-markdown"
            v-html="markdownHtml"
          />
          <div v-else class="preview-empty preview-unsupported">
            <p>
              {{ fileDetail?.originalName || '附件' }}
              <span v-if="fileDetail"> · {{ formatBytes(fileDetail.fileSize) }}</span>
            </p>
            <p>该类型暂不支持在线预览，请下载后查看。</p>
          </div>
        </div>

        <aside v-if="activeAiReview" class="ticket-attach-ai-pane" aria-label="AI 附件审核意见">
          <header class="ticket-attach-ai-pane__head">
            <strong>AI 附件审核意见</strong>
            <div class="ticket-attach-ai-pane__tags">
              <span
                class="result"
                :class="{
                  'is-pass': activeAiReview.result === 'PASS',
                  'is-fail': activeAiReview.result === 'FAIL',
                  'is-skip': activeAiReview.result === 'SKIP',
                }"
              >
                {{ aiResultLabel(activeAiReview.result) }}
              </span>
              <span
                v-if="activeAiReview.relevanceOk != null"
                class="relevance"
                :class="{ 'is-bad': activeAiReview.relevanceOk === false }"
              >
                {{ activeAiReview.relevanceOk ? '与工单相关' : '与工单无关' }}
              </span>
            </div>
          </header>
          <p class="ticket-attach-ai-pane__opinion">
            {{ activeAiReview.opinion || '无意见' }}
          </p>
        </aside>
      </div>
      <template #footer>
        <el-button v-if="fileDetail?.accessUrl" type="primary" @click="downloadFile">下载</el-button>
        <el-button @click="previewVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>