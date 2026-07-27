<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  approveDocumentReview,
  getDocumentReview,
  listDocumentLogs,
  rejectDocumentReview,
} from '@/api/document'
import { getFileDetail } from '@/api/file'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import ImageSimpleViewer from '@/components/ImageSimpleViewer.vue'
import type { DocReviewLog, DocReviewTask, FileUploadResult } from '@/types/biz'
import { resolvePreviewKind, renderMarkdownFromUrl, type PreviewKind } from '@/utils/docPreview'
import {
  formatBytes,
  formatReviewRemark,
  formatTime,
  labelDocType,
  labelReviewAction,
  reviewActionTone,
} from '@/utils/format'
import { runWithBusyMessage } from '@/utils/busyMessage'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const task = ref<DocReviewTask | null>(null)
const fileDetail = ref<FileUploadResult | null>(null)
const logs = ref<DocReviewLog[]>([])
const textPreview = ref('')
const markdownHtml = ref('')
const previewKind = ref<PreviewKind>('other')
const comment = ref('')

const reviewId = computed(() => Number(route.params.reviewId))
const readonly = computed(() => task.value?.status !== 'PENDING')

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

async function load() {
  if (!Number.isFinite(reviewId.value) || reviewId.value <= 0) {
    ElMessage.error('无效的审核单')
    return
  }
  loading.value = true
  try {
    const review = await getDocumentReview(reviewId.value)
    task.value = review
    comment.value = ''

    const [file, history] = await Promise.all([
      review.fileId ? getFileDetail(review.fileId) : Promise.resolve(null),
      listDocumentLogs(review.documentId).catch(() => [] as DocReviewLog[]),
    ])
    logs.value = history
    if (file) await loadPreview(file)
    else {
      fileDetail.value = null
      previewKind.value = 'other'
    }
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

function goBack() {
  router.push({ name: 'document-review' })
}

function downloadFile() {
  if (!fileDetail.value?.accessUrl) return
  const link = document.createElement('a')
  link.href = fileDetail.value.accessUrl
  link.download = fileDetail.value.originalName || 'document'
  link.target = '_blank'
  link.rel = 'noopener'
  document.body.appendChild(link)
  link.click()
  link.remove()
}

async function onApprove() {
  if (!task.value || submitting.value) return
  submitting.value = true
  try {
    await runWithBusyMessage('通过中…', () =>
      approveDocumentReview(task.value!.id, comment.value.trim() || undefined),
    )
    ElMessage.success('已通过')
    goBack()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}

async function onReject() {
  if (!task.value || submitting.value) return
  const reason = comment.value.trim()
  if (!reason) {
    ElMessage.warning('请填写驳回理由')
    return
  }
  submitting.value = true
  try {
    await runWithBusyMessage('驳回中…', () =>
      rejectDocumentReview(task.value!.id, reason),
    )
    ElMessage.success('已驳回')
    goBack()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div v-loading="loading" class="review-workspace">
    <div class="review-toolbar">
      <el-button text @click="goBack">← 返回列表</el-button>
    </div>

    <div class="review-split">
      <section class="review-preview panel-block" aria-label="文件预览">
        <header class="panel-head">
          <strong>文件预览</strong>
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

        <div v-if="!fileDetail" class="preview-empty">暂无文件可预览</div>
        <PdfSimpleViewer
          v-else-if="previewKind === 'pdf' && fileDetail.accessUrl"
          class="preview-pdf-viewer"
          :src="fileDetail.accessUrl"
          height="100%"
        />
        <ImageSimpleViewer
          v-else-if="previewKind === 'image' && fileDetail.accessUrl"
          class="preview-image-viewer"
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
          <p>该类型暂不支持在线预览，请下载后查看。</p>
          <button
            v-if="fileDetail.accessUrl"
            type="button"
            class="preview-download-link"
            @click="downloadFile"
          >
            下载文档
          </button>
        </div>
      </section>

      <aside class="review-side panel-block">
        <header class="panel-head">
          <strong>文档信息</strong>
        </header>

        <dl v-if="task" class="info-grid">
          <div>
            <dt>标题</dt>
            <dd>{{ task.documentTitle || '-' }}</dd>
          </div>
          <div>
            <dt>审核编号</dt>
            <dd>{{ task.reviewNo }}</dd>
          </div>
          <div>
            <dt>类型</dt>
            <dd>{{ labelDocType(task.docType) }}</dd>
          </div>
          <div>
            <dt>提交人</dt>
            <dd>{{ task.submitterName || '-' }}</dd>
          </div>
          <div>
            <dt>提交时间</dt>
            <dd>{{ formatTime(task.submitTime) }}</dd>
          </div>
          <div v-if="readonly && task.finishTime">
            <dt>完成时间</dt>
            <dd>{{ formatTime(task.finishTime) }}</dd>
          </div>
          <div v-if="readonly && task.comment">
            <dt>审核意见</dt>
            <dd>{{ task.comment }}</dd>
          </div>
        </dl>

        <template v-if="readonly">
          <header class="panel-head sub">
            <strong>历史意见</strong>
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
              <p class="log-remark" v-html="formatReviewRemark(item.remark)" />
            </li>
          </ul>
          <p v-else class="muted">暂无历史记录</p>
        </template>

        <template v-else>
          <header class="panel-head sub">
            <strong>审核意见</strong>
          </header>
          <el-input
            v-model="comment"
            type="textarea"
            :rows="5"
            maxlength="500"
            show-word-limit
            placeholder="通过可填意见，驳回必填理由"
          />
          <div class="review-actions">
            <el-button :disabled="submitting" @click="onReject">驳回</el-button>
            <el-button type="primary" :disabled="submitting" @click="onApprove">通过</el-button>
          </div>
        </template>
      </aside>
    </div>
  </div>
</template>