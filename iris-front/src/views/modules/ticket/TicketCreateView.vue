<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Close, Plus } from '@element-plus/icons-vue'
import { createTicket, submitTicket } from '@/api/review'
import { deleteFile, uploadFileWithProgress } from '@/api/file'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import type { FileUploadResult } from '@/types/biz'
import { localFileKey } from '@/utils/fileDedup'
import { runWithBusyMessage } from '@/utils/busyMessage'
import type {
  UploadFile,
  UploadInstance,
  UploadProps,
  UploadRequestOptions,
  UploadUserFile,
} from 'element-plus'

const MAX_FILES = 10

const router = useRouter()
const creating = ref(false)
const removing = ref(false)
const uploadRef = ref<UploadInstance>()
const fileList = ref<UploadUserFile[]>([])
/** uid → 后端文件结果，避免 picture-card 自定义槽位丢失 response */
const uploadedByUid = ref<Record<number, FileUploadResult>>({})
const dialogVisible = ref(false)
const dialogKind = ref<'image' | 'pdf'>('image')
const dialogUrl = ref('')
const dialogTitle = ref('预览')

const form = reactive({
  title: '',
  content: '',
  ticketType: 'GENERAL',
  priority: 'MEDIUM',
})

const uploadedCount = computed(() => Object.keys(uploadedByUid.value).length)

function fileExt(name?: string) {
  if (!name) return 'FILE'
  const i = name.lastIndexOf('.')
  if (i >= 0 && i < name.length - 1) return name.slice(i + 1).toUpperCase()
  return 'FILE'
}

function isImageFile(file: UploadFile | UploadUserFile) {
  const name = file.name || ''
  if (/\.(png|jpe?g|gif|webp|bmp|svg)$/i.test(name)) return true
  const raw = 'raw' in file ? file.raw : undefined
  return !!raw?.type?.startsWith('image/')
}

function isPdfFile(file: UploadFile | UploadUserFile) {
  const name = file.name || ''
  if (/\.pdf$/i.test(name)) return true
  const raw = 'raw' in file ? file.raw : undefined
  const type = raw?.type || fileResult(file)?.contentType || ''
  return type.includes('pdf')
}

function fileResult(file: UploadFile | UploadUserFile): FileUploadResult | undefined {
  const fromResponse = file.response as FileUploadResult | undefined
  if (fromResponse?.fileId != null) return fromResponse
  return uploadedByUid.value[file.uid]
}

function fileUrl(file: UploadFile | UploadUserFile) {
  return file.url || fileResult(file)?.accessUrl || ''
}

function collectedFileIds() {
  const ids: number[] = []
  const seen = new Set<number>()
  for (const f of Object.values(uploadedByUid.value)) {
    if (typeof f.fileId !== 'number' || seen.has(f.fileId)) continue
    seen.add(f.fileId)
    ids.push(f.fileId)
  }
  return ids
}

function isDuplicateLocalFile(raw: File) {
  const key = localFileKey(raw)
  return fileList.value.some((f) => {
    if (f.raw && localFileKey(f.raw) === key) return true
    const res = fileResult(f)
    if (!res) return false
    return (
      (res.originalName || '').trim().toLowerCase() === (raw.name || '').trim().toLowerCase() &&
      Number(res.fileSize) === Number(raw.size)
    )
  })
}

const beforeUpload: UploadProps['beforeUpload'] = (raw) => {
  if (isDuplicateLocalFile(raw)) {
    ElMessage.warning('文件已存在')
    return false
  }
  return true
}

async function httpRequest(options: UploadRequestOptions) {
  try {
    const res = await uploadFileWithProgress(options.file)
    options.onSuccess(res)
  } catch (error) {
    const err = error instanceof Error ? error : new Error('上传失败')
    options.onError(err as Parameters<UploadRequestOptions['onError']>[0])
  }
}

const onSuccess: UploadProps['onSuccess'] = (response, uploadFile) => {
  const res = response as FileUploadResult
  // Backend 秒传 / 重复文件：同一 fileId 只保留一条
  const dupUid = Object.entries(uploadedByUid.value).find(
    ([uid, f]) => f.fileId === res.fileId && Number(uid) !== uploadFile.uid,
  )
  if (dupUid) {
    fileList.value = fileList.value.filter((f) => f.uid !== uploadFile.uid)
    ElMessage.info('已去重')
    return
  }
  uploadFile.response = res
  uploadFile.url = res.accessUrl
  uploadFile.name = res.originalName || uploadFile.name
  uploadedByUid.value = { ...uploadedByUid.value, [uploadFile.uid]: res }
  ElMessage.success(res.reused ? '已复用' : '已上传')
}

const onError: UploadProps['onError'] = (error) => {
  ElMessage.error(error?.message || '上传失败')
}

const onExceed: UploadProps['onExceed'] = () => {
  ElMessage.warning(`最多 ${MAX_FILES} 个附件`)
}

/** Element Plus 列表删除（含键盘 Delete）会走这里 */
const beforeRemove: UploadProps['beforeRemove'] = async (uploadFile) => {
  const res = fileResult(uploadFile)
  if (res?.fileId == null) return true
  if (removing.value) return false
  removing.value = true
  try {
    await deleteFile(res.fileId)
    const next = { ...uploadedByUid.value }
    delete next[uploadFile.uid]
    uploadedByUid.value = next
    ElMessage.success('已移除')
    return true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '移除失败')
    return false
  } finally {
    removing.value = false
  }
}

function handlePictureCardPreview(file: UploadFile) {
  const url = fileUrl(file)
  if (!url) {
    ElMessage.warning('无法预览')
    return
  }
  dialogTitle.value = file.name || '预览'
  if (isImageFile(file)) {
    dialogKind.value = 'image'
    dialogUrl.value = url
    dialogVisible.value = true
    return
  }
  if (isPdfFile(file)) {
    dialogKind.value = 'pdf'
    dialogUrl.value = url
    dialogVisible.value = true
    return
  }
  window.open(url, '_blank', 'noopener,noreferrer')
}

/** 自定义缩略图删除：走 EP handleRemove → beforeRemove → DELETE /upload/:id */
function handleCardRemove(file: UploadFile) {
  if (removing.value) return
  const current = fileList.value.find((f) => f.uid === file.uid) ?? file
  uploadRef.value?.handleRemove(current)
}

async function onCreate(submitAfter: boolean) {
  if (creating.value) return
  if (!form.title.trim()) {
    ElMessage.warning('请填写工单标题')
    return
  }
  creating.value = true
  try {
    await runWithBusyMessage(submitAfter ? '提交中…' : '保存中…', async () => {
      const fileIds = collectedFileIds()
      const ticket = await createTicket({
        title: form.title.trim(),
        content: form.content.trim() || undefined,
        ticketType: form.ticketType,
        priority: form.priority,
        fileIds: fileIds.length ? fileIds : undefined,
        fileId: fileIds[0],
      })
      if (submitAfter) {
        await submitTicket(ticket.id)
      }
    })
    ElMessage.success(submitAfter ? '已提交' : '已保存')
    form.title = ''
    form.content = ''
    fileList.value = []
    uploadedByUid.value = {}
    await router.push({ name: 'ticket-manage' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '创建失败')
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="ticket-create-page">
    <section class="panel-block">
      <header class="panel-head">
        <strong>新建工单</strong>
        <span class="muted">描述需求或问题，可直接提交审核</span>
      </header>

      <el-form label-position="top" class="create-form">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="120" placeholder="工单标题" />
        </el-form-item>
        <el-form-item label="申请描述">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="2000"
            placeholder="补充说明（可选）"
          />
        </el-form-item>
        <div class="ticket-create-row">
          <el-form-item label="类型" class="ticket-create-half">
            <el-select v-model="form.ticketType" style="width: 100%">
              <el-option label="通用" value="GENERAL" />
              <el-option label="变更" value="CHANGE" />
              <el-option label="问题" value="ISSUE" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级" class="ticket-create-half">
            <el-select v-model="form.priority" style="width: 100%">
              <el-option label="低" value="LOW" />
              <el-option label="中" value="MEDIUM" />
              <el-option label="高" value="HIGH" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item :label="`附件（最多 ${MAX_FILES} 个）`">
          <el-upload
            ref="uploadRef"
            v-model:file-list="fileList"
            class="ticket-picture-upload"
            action="#"
            list-type="picture-card"
            :auto-upload="true"
            :limit="MAX_FILES"
            :http-request="httpRequest"
            :before-upload="beforeUpload"
            :on-success="onSuccess"
            :on-error="onError"
            :on-exceed="onExceed"
            :before-remove="beforeRemove"
          >
            <el-icon><Plus /></el-icon>

            <template #file="{ file }">
              <div
                class="ticket-picture-card"
                role="button"
                tabindex="0"
                @click="handlePictureCardPreview(file)"
                @keydown.enter.prevent="handlePictureCardPreview(file)"
              >
                <button
                  type="button"
                  class="ticket-picture-card__close"
                  title="移除"
                  aria-label="移除"
                  @click.stop="handleCardRemove(file)"
                >
                  <el-icon :size="12"><Close /></el-icon>
                </button>
                <img
                  v-if="isImageFile(file) && fileUrl(file)"
                  class="el-upload-list__item-thumbnail"
                  :src="fileUrl(file)"
                  alt=""
                />
                <div v-else class="ticket-picture-card__file">
                  <span class="ext">{{ fileExt(file.name) }}</span>
                  <span class="name" :title="file.name">{{ file.name }}</span>
                </div>
              </div>
            </template>

            <template #tip>
              <div class="el-upload__tip">
                已上传 {{ uploadedCount }}/{{ MAX_FILES }}，附件可选
              </div>
            </template>
          </el-upload>
        </el-form-item>
        <div class="create-actions">
          <el-button :disabled="creating" @click="onCreate(false)">存草稿</el-button>
          <el-button type="primary" :disabled="creating" @click="onCreate(true)">提交</el-button>
        </div>
      </el-form>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      :width="dialogKind === 'pdf' ? '960px' : '720px'"
      top="4vh"
      append-to-body
      destroy-on-close
    >
      <PdfSimpleViewer
        v-if="dialogKind === 'pdf' && dialogUrl"
        :src="dialogUrl"
        height="72vh"
      />
      <img
        v-else-if="dialogKind === 'image' && dialogUrl"
        class="ticket-picture-preview"
        :src="dialogUrl"
        alt="Preview"
      />
    </el-dialog>
  </div>
</template>
