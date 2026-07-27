<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Close, Document, Picture, View } from '@element-plus/icons-vue'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import ImageSimpleViewer from '@/components/ImageSimpleViewer.vue'
import type { FileUploadResult } from '@/types/biz'
import {
  isOnlinePreviewable,
  renderMarkdownFromUrl,
  resolvePreviewKind,
  type PreviewKind,
} from '@/utils/docPreview'

const props = withDefaults(
  defineProps<{
    file: FileUploadResult | null
    showClear?: boolean
    /** default = create-form card; composer = Gemini-like chip in chat input */
    variant?: 'default' | 'composer'
    /** uploading overlay on composer chip */
    loading?: boolean
    uploadPercent?: number
  }>(),
  { showClear: true, variant: 'default', loading: false, uploadPercent: 0 },
)

const emit = defineEmits<{
  clear: []
}>()

const kind = computed<PreviewKind>(() =>
  props.file ? resolvePreviewKind(props.file) : 'other',
)

const dialogVisible = ref(false)
const textPreview = ref('')
const markdownHtml = ref('')
const clearing = ref(false)

function formatSize(size?: number) {
  if (!size || size <= 0) return ''
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

const sizeLabel = computed(() => formatSize(props.file?.fileSize))

const kindLabel = computed(() => {
  switch (kind.value) {
    case 'pdf':
      return 'PDF'
    case 'image':
      return '图片'
    case 'office':
      return '文档'
    case 'text':
      return '文本'
    case 'markdown':
      return 'Markdown'
    default:
      return '文件'
  }
})

const extLabel = computed(() => {
  const name = props.file?.originalName || ''
  const i = name.lastIndexOf('.')
  if (i >= 0 && i < name.length - 1) return name.slice(i + 1).toUpperCase()
  return kindLabel.value
})

async function openPreview() {
  if (props.loading) return
  if (!props.file?.accessUrl) return
  if (!isOnlinePreviewable(props.file.originalName, props.file.contentType)) {
    ElMessage.warning('文件不支持预览')
    return
  }
  textPreview.value = ''
  markdownHtml.value = ''
  if (kind.value === 'text') {
    try {
      const resp = await fetch(props.file.accessUrl)
      textPreview.value = (await resp.text()).slice(0, 8000)
    } catch {
      textPreview.value = '预览加载失败'
    }
  } else if (kind.value === 'markdown') {
    try {
      markdownHtml.value = await renderMarkdownFromUrl(props.file.accessUrl)
    } catch {
      markdownHtml.value = '<p>预览加载失败</p>'
    }
  }
  dialogVisible.value = true
}

function openInNewTab() {
  if (props.file?.accessUrl) {
    window.open(props.file.accessUrl, '_blank', 'noopener,noreferrer')
  }
}

async function onClear(e?: Event) {
  e?.stopPropagation()
  if (clearing.value) return
  clearing.value = true
  try {
    emit('clear')
  } finally {
    clearing.value = false
  }
}

watch(
  () => props.file?.fileId,
  () => {
    dialogVisible.value = false
  },
)
</script>

<template>
  <div
    v-if="file"
    class="upload-preview-card"
    :class="{ 'is-composer': variant === 'composer' }"
  >
    <!-- composer chip -->
    <template v-if="variant === 'composer'">
      <button
        type="button"
        class="composer-chip"
        :class="{ 'is-loading': loading }"
        @click="openPreview"
      >
        <div class="composer-chip-body" :class="{ 'is-ghost': loading }">
          <span class="composer-chip-ext">{{ extLabel }}</span>
          <span class="composer-chip-name" :title="file.originalName">{{ file.originalName }}</span>
        </div>
        <span
          v-if="showClear && !loading"
          class="composer-chip-close"
          role="button"
          title="移除并删除文件"
          @click.stop.prevent="onClear"
        >
          <el-icon :size="12"><Close /></el-icon>
        </span>
        <div v-if="loading" class="composer-chip-loading-mask">
          <el-progress
            type="circle"
            :percentage="Math.min(100, Math.max(0, uploadPercent || 0))"
            :width="40"
            :stroke-width="3"
          />
        </div>
      </button>
    </template>

    <!-- default card -->
    <template v-else>
      <div class="upload-thumb" role="button" tabindex="0" @click="openPreview" @keyup.enter="openPreview">
        <img
          v-if="kind === 'image' && file.accessUrl"
          class="upload-thumb-image"
          :src="file.accessUrl"
          :alt="file.originalName"
        />
        <div v-else-if="kind === 'pdf'" class="upload-thumb-icon">
          <el-icon :size="36"><Document /></el-icon>
          <span>PDF</span>
        </div>
        <div v-else class="upload-thumb-icon">
          <el-icon :size="36">
            <Picture v-if="kind === 'image'" />
            <Document v-else />
          </el-icon>
          <span>{{ kindLabel }}</span>
        </div>
        <span class="upload-thumb-mask">
          <el-icon><View /></el-icon>
          预览
        </span>
      </div>

      <div class="upload-preview-meta">
        <strong class="upload-preview-name" :title="file.originalName">
          {{ file.originalName }}
        </strong>
        <p class="muted">
          {{ kindLabel }}
          <template v-if="sizeLabel"> · {{ sizeLabel }}</template>
        </p>
        <div v-if="showClear" class="upload-preview-actions">
          <el-button link type="danger" :loading="clearing" @click="onClear">移除</el-button>
        </div>
      </div>
    </template>

    <el-dialog
      v-model="dialogVisible"
      :title="file.originalName"
      width="960px"
      top="4vh"
      destroy-on-close
      append-to-body
      class="upload-preview-dialog"
    >
      <PdfSimpleViewer
        v-if="kind === 'pdf' && file.accessUrl"
        :src="file.accessUrl"
        height="72vh"
      />
      <ImageSimpleViewer
        v-else-if="kind === 'image' && file.accessUrl"
        :src="file.accessUrl"
        :alt="file.originalName"
        height="72vh"
      />
      <pre v-else-if="kind === 'text'" class="upload-dialog-text">{{ textPreview || '（空文件）' }}</pre>
      <div
        v-else-if="kind === 'markdown'"
        class="upload-dialog-markdown"
        v-html="markdownHtml"
      />
      <div v-else class="upload-dialog-empty preview-unsupported">
        <p>该类型暂不支持在线预览，请下载后查看。</p>
        <button
          v-if="file.accessUrl"
          type="button"
          class="preview-download-link"
          @click="openInNewTab"
        >
          下载文档
        </button>
      </div>
      <template #footer>
        <el-button
          v-if="file.accessUrl && (kind === 'pdf' || kind === 'image' || kind === 'text' || kind === 'markdown')"
          type="primary"
          @click="openInNewTab"
        >
          新窗口打开
        </el-button>
        <el-button @click="dialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.upload-preview-card.is-composer {
  width: auto;
  height: auto;
  margin: 0;
  padding: 0;
  background: transparent;
  border: none;
  display: block;
}

.composer-chip {
  position: relative;
  display: inline-flex;
  align-items: flex-start;
  max-width: 260px;
  min-width: 160px;
  min-height: 52px;
  padding: 10px 28px 10px 12px;
  border: 1px solid var(--el-border-color);
  border-radius: 14px;
  background: var(--el-fill-color-light);
  text-align: left;
  cursor: pointer;
  overflow: hidden;
  transition: border-color 0.15s ease, background 0.15s ease;
}
.composer-chip:hover {
  border-color: var(--el-color-primary-light-5);
  background: var(--el-color-primary-light-9);
}
.composer-chip-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.composer-chip-body.is-ghost {
  visibility: hidden;
}
.composer-chip-ext {
  font-size: 11px;
  line-height: 1;
  color: var(--el-text-color-secondary);
  letter-spacing: 0.02em;
}
.composer-chip-name {
  font-size: 13px;
  line-height: 1.35;
  color: var(--el-text-color-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 200px;
}
.composer-chip-close {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  z-index: 2;
}
.composer-chip-close:hover {
  color: var(--el-color-danger);
  border-color: var(--el-color-danger-light-5);
}
.composer-chip.is-loading {
  cursor: default;
  padding-right: 12px;
}
.composer-chip.is-loading:hover {
  border-color: var(--el-border-color);
  background: var(--el-fill-color-light);
}
.composer-chip-loading-mask {
  position: absolute;
  inset: 0;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: inherit;
  background: var(--el-fill-color-light);
  pointer-events: none;
}
.composer-chip-loading-mask :deep(.el-progress__text) {
  font-size: 11px !important;
  min-width: 0;
}
</style>
