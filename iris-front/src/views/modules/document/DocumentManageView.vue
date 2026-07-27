<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import {
  archiveDocument,
  cancelDocument,
  listDocumentLogs,
  getDocument,
  listMyDocuments,
  submitDocument,
  updateDocument,
} from '@/api/document'
import { deleteFile, getFileDetail, getUploadPolicy, uploadFileWithProgress } from '@/api/file'
import UploadPreviewCard from '@/components/UploadPreviewCard.vue'
import PdfSimpleViewer from '@/components/PdfSimpleViewer.vue'
import ImageSimpleViewer from '@/components/ImageSimpleViewer.vue'
import type { DocReviewLog, DocumentItem, FileUploadResult } from '@/types/biz'
import {
  DOC_STATUS_FILTERS,
  formatReviewRemark,
  formatTime,
  labelDocStatus,
  labelDocType,
  labelReviewAction,
  reviewActionTone,
  statusTone,
} from '@/utils/format'
import {
  renderMarkdownFromUrl,
  resolvePreviewKind,
  type PreviewKind,
} from '@/utils/docPreview'
import { runWithBusyMessage } from '@/utils/busyMessage'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const uploading = ref(false)
const removing = ref(false)
const fileLoading = ref(false)
let editDialogSession = 0
const docs = ref<DocumentItem[]>([])
const editVisible = ref(false)
const editing = ref<DocumentItem | null>(null)
const uploadedFile = ref<FileUploadResult | null>(null)
const uploadAccept = ref('.pdf,.txt,.md,.png,.jpg,.jpeg,.webp,.bmp,.doc,.docx,.wps,.xls,.xlsx')
/** 打开编辑时的原文件，保存成功后若被替换再异步删除 */
const originalFileId = ref<number | undefined>()
/** 本次编辑中新上传、尚未保存的文件；取消时需要清理 */
const pendingNewFileId = ref<number | undefined>()

const viewVisible = ref(false)
const viewLoading = ref(false)
const viewDoc = ref<DocumentItem | null>(null)
const viewFile = ref<FileUploadResult | null>(null)
const viewLogs = ref<DocReviewLog[]>([])
const viewPreviewKind = ref<PreviewKind>('other')
const viewTextPreview = ref('')
const viewMarkdownHtml = ref('')

const logs = ref<DocReviewLog[]>([])
const logDocId = ref<number | null>(null)

const query = reactive({
  docNo: '',
  title: '',
  status: '',
})

const pager = reactive({
  pageNo: 1,
  pageSize: 10,
})

const editForm = reactive({
  title: '',
  docType: 'GENERAL',
  fileId: undefined as number | undefined,
})

const filteredDocs = computed(() => {
  const docNo = query.docNo.trim().toLowerCase()
  const title = query.title.trim().toLowerCase()
  return docs.value.filter((item) => {
    if (query.status && item.status !== query.status) return false
    if (docNo && !item.docNo?.toLowerCase().includes(docNo)) return false
    if (title && !item.title?.toLowerCase().includes(title)) return false
    return true
  })
})

const pagedDocs = computed(() => {
  const start = (pager.pageNo - 1) * pager.pageSize
  return filteredDocs.value.slice(start, start + pager.pageSize)
})

watch(filteredDocs, (list) => {
  const maxPage = Math.max(1, Math.ceil(list.length / pager.pageSize) || 1)
  if (pager.pageNo > maxPage) pager.pageNo = maxPage
})

async function loadMine() {
  loading.value = true
  try {
    docs.value = await listMyDocuments()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onSearch() {
  pager.pageNo = 1
  void loadMine()
}

function onReset() {
  query.docNo = ''
  query.title = ''
  query.status = ''
  pager.pageNo = 1
  void loadMine()
}

onMounted(async () => {
  try {
    const policy = await getUploadPolicy()
    if (policy.accept) uploadAccept.value = policy.accept
  } catch {
    /* keep default */
  }
  void loadMine()
})

async function runAction(action: () => Promise<unknown>, ok: string) {
  try {
    await action()
    ElMessage.success(ok)
    await loadMine()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  }
}

async function openView(row: DocumentItem) {
  viewVisible.value = true
  viewLoading.value = true
  viewDoc.value = row
  viewFile.value = null
  viewLogs.value = []
  viewPreviewKind.value = 'other'
  viewTextPreview.value = ''
  viewMarkdownHtml.value = ''
  try {
    const detail = await getDocument(row.id)
    viewDoc.value = detail
    const [file, logs] = await Promise.all([
      detail.fileId ? getFileDetail(detail.fileId) : Promise.resolve(null),
      listDocumentLogs(detail.id).catch(() => [] as DocReviewLog[]),
    ])
    viewFile.value = file
    viewLogs.value = logs
    if (file) {
      const kind = resolvePreviewKind(file)
      viewPreviewKind.value = kind
      if (kind === 'text' && file.accessUrl) {
        try {
          const resp = await fetch(file.accessUrl)
          viewTextPreview.value = (await resp.text()).slice(0, 12000)
        } catch {
          viewPreviewKind.value = 'other'
        }
      } else if (kind === 'markdown' && file.accessUrl) {
        try {
          viewMarkdownHtml.value = await renderMarkdownFromUrl(file.accessUrl)
        } catch {
          viewPreviewKind.value = 'other'
        }
      }
    }
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
    viewVisible.value = false
  } finally {
    viewLoading.value = false
  }
}

function goCreate() {
  router.push({ name: 'document-create' })
}

function canEdit(row: DocumentItem) {
  return row.status === 'DRAFT' || row.status === 'REJECTED'
}

function canCancel(row: DocumentItem) {
  return row.status === 'IN_REVIEW'
}

function canView(row: DocumentItem) {
  return row.status === 'ARCHIVED' || row.status === 'REJECTED'
}

function downloadViewFile() {
  const file = viewFile.value
  if (!file?.accessUrl) {
    ElMessage.warning('暂无下载')
    return
  }
  const link = document.createElement('a')
  link.href = file.accessUrl
  link.target = '_blank'
  link.rel = 'noopener noreferrer'
  link.download = file.originalName || 'document'
  link.click()
}

async function showLogs(row: DocumentItem) {
  try {
    logDocId.value = row.id
    logs.value = await listDocumentLogs(row.id)
  } catch (error) {
    logDocId.value = null
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

function resetEditFileState() {
  uploadedFile.value = null
  originalFileId.value = undefined
  pendingNewFileId.value = undefined
  editForm.fileId = undefined
  uploading.value = false
  removing.value = false
  fileLoading.value = false
}

async function openEdit(row: DocumentItem) {
  // 若上一次关闭回调尚未执行，先接管清理未保存的新文件
  const leftoverPending = pendingNewFileId.value
  const session = ++editDialogSession
  editing.value = row
  editForm.title = row.title
  editForm.docType = row.docType || 'GENERAL'
  editForm.fileId = row.fileId
  uploadedFile.value = null
  originalFileId.value = row.fileId
  pendingNewFileId.value = undefined
  uploading.value = false
  removing.value = false
  fileLoading.value = true
  if (leftoverPending) {
    void deleteFile(leftoverPending).catch(() => undefined)
  }
  editVisible.value = true

  try {
    // 以服务端详情为准，避免上次「仅 UI 移除」残留状态影响展示
    const detail = await getDocument(row.id)
    if (session !== editDialogSession) return
    editForm.title = detail.title
    editForm.docType = detail.docType || 'GENERAL'
    editForm.fileId = detail.fileId
    originalFileId.value = detail.fileId
    editing.value = { ...row, ...detail }

    if (detail.fileId) {
      uploadedFile.value = await getFileDetail(detail.fileId)
    } else {
      uploadedFile.value = null
    }
  } catch (error) {
    if (session !== editDialogSession) return
    uploadedFile.value = null
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    if (session === editDialogSession) {
      fileLoading.value = false
    }
  }
}

/** 仅切换 UI：原文件不删；若清掉的是本次新上传文件，则清理该新文件 */
async function clearUploaded() {
  const currentId = editForm.fileId
  const pendingId = pendingNewFileId.value
  removing.value = true
  try {
    if (pendingId && currentId === pendingId) {
      await deleteFile(pendingId)
      pendingNewFileId.value = undefined
    }
    uploadedFile.value = null
    editForm.fileId = undefined
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '移除失败')
  } finally {
    removing.value = false
  }
}

async function onUploadChange(file: { raw?: File }) {
  if (!file.raw || uploadedFile.value || uploading.value || fileLoading.value) return
  uploading.value = true
  try {
    const prevPending = pendingNewFileId.value
    const res = await uploadFileWithProgress(file.raw)
    if (prevPending) {
      void deleteFile(prevPending).catch(() => undefined)
    }
    pendingNewFileId.value = res.fileId
    editForm.fileId = res.fileId
    uploadedFile.value = res
    if (!editForm.title.trim()) {
      editForm.title = res.originalName.replace(/\.[^.]+$/, '')
    }
    ElMessage.success('已上传')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '上传失败')
  } finally {
    uploading.value = false
  }
}

async function saveEdit() {
  if (!editing.value || saving.value) return
  if (!editForm.title.trim()) {
    ElMessage.warning('请填写文档标题')
    return
  }
  if (!editForm.fileId) {
    ElMessage.warning('请先上传文档')
    return
  }
  saving.value = true
  const oldFileId = originalFileId.value
  const newFileId = editForm.fileId
  try {
    await runWithBusyMessage('保存中…', async () => {
      await updateDocument(editing.value!.id, {
        title: editForm.title.trim(),
        fileId: newFileId,
        docType: editForm.docType,
      })
      if (oldFileId && newFileId !== oldFileId) {
        void deleteFile(oldFileId).catch(() => undefined)
      }
    })
    pendingNewFileId.value = undefined
    ElMessage.success('已保存')
    editVisible.value = false
    await loadMine()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function onEditDialogClosed() {
  const sessionWhenClosed = editDialogSession
  const pendingToClean = pendingNewFileId.value
  if (pendingToClean) {
    pendingNewFileId.value = undefined
    try {
      await deleteFile(pendingToClean)
    } catch (error) {
      console.warn('cleanup pending file failed', error)
    }
  }
  // 已打开更新的编辑会话时，不要重置新会话数据
  if (sessionWhenClosed !== editDialogSession) return
  resetEditFileState()
  editing.value = null
}
</script>

<template>
  <div class="doc-manage-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>我的文档</strong>
          <p class="muted">草稿/驳回可编辑，驳回可查看原因，审核中可撤销，已归档可查看</p>
        </div>
        <div class="panel-actions">
          <el-button type="primary" @click="goCreate">创建文档</el-button>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.docNo"
          clearable
          placeholder="编号"
          style="width: 200px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.title"
          clearable
          placeholder="标题"
          style="width: 220px"
          @keyup.enter="onSearch"
        />
        <el-select
          v-model="query.status"
          clearable
          placeholder="状态"
          style="width: 160px"
        >
          <el-option
            v-for="item in DOC_STATUS_FILTERS.filter((s) => s.value)"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="pagedDocs" stripe empty-text="暂无文档">
        <el-table-column prop="docNo" label="编号" min-width="140" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ labelDocType(row.docType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="plain">
              {{ labelDocStatus(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.updateTime || row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="canCancel(row)"
              link
              type="warning"
              @click="runAction(() => cancelDocument(row.id), '已撤销')"
            >
              撤销
            </el-button>
            <el-button
              v-if="row.status === 'IN_REVIEW'"
              link
              @click="showLogs(row)"
            >
              日志
            </el-button>
            <el-button
              v-if="canView(row)"
              link
              type="primary"
              @click="openView(row)"
            >
              查看
            </el-button>
            <el-button
              v-if="canEdit(row)"
              link
              type="primary"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
              link
              type="primary"
              @click="runAction(() => submitDocument(row.id), '已提交')"
            >
              提交
            </el-button>
            <el-button
              v-if="row.status === 'APPROVED'"
              link
              type="primary"
              @click="runAction(() => archiveDocument(row.id), '已归档')"
            >
              归档
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager-row">
        <el-pagination
          v-model:current-page="pager.pageNo"
          v-model:page-size="pager.pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="filteredDocs.length"
          :page-sizes="[10, 20, 50]"
          @size-change="pager.pageNo = 1"
        />
      </div>
    </section>

    <el-drawer
      :model-value="!!logDocId"
      title="文档日志"
      size="420px"
      @close="logDocId = null"
    >
      <el-timeline v-if="logs.length">
        <el-timeline-item
          v-for="item in logs"
          :key="item.id"
          :type="reviewActionTone(item.action)"
          :timestamp="formatTime(item.createTime)"
        >
          <strong>{{ labelReviewAction(item.action) }}</strong>
          <p
            class="log-remark"
            v-html="formatReviewRemark(item.remark || '无备注')"
          />
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无日志" />
    </el-drawer>

    <el-dialog v-model="editVisible" title="编辑文档" width="560px" destroy-on-close @closed="onEditDialogClosed">
      <el-form label-position="top">
        <el-form-item label="标题">
          <el-input v-model="editForm.title" maxlength="120" placeholder="文档标题" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="editForm.docType" style="width: 100%">
            <el-option label="通用" value="GENERAL" />
            <el-option label="合同" value="CONTRACT" />
            <el-option label="报告" value="REPORT" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档">
          <div
            v-if="uploading || removing || fileLoading"
            v-loading="true"
            class="create-upload-slot create-upload-loading"
            :element-loading-text="fileLoading ? '加载中..' : uploading ? '上传中..' : '移除中...'"
            element-loading-background="rgba(216, 239, 233, 0.55)"
          />
          <el-upload
            v-else-if="!uploadedFile"
            class="create-upload create-upload-slot"
            drag
            :auto-upload="false"
            :show-file-list="false"
            :accept="uploadAccept"
            :disabled="uploading"
            :limit="1"
            :on-change="onUploadChange"
          >
            <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
            <div class="el-upload__text">
              将文件拖到此处，或<em>点击上传</em>
            </div>
            <div class="el-upload__tip">仅支持上传 1 个文件</div>
          </el-upload>
          <UploadPreviewCard
            v-else
            :file="uploadedFile"
            @clear="clearUploaded"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="viewVisible"
      :title="viewDoc?.title || '查看文档'"
      width="92%"
      align-center
      destroy-on-close
      class="doc-view-dialog"
      append-to-body
    >
      <div v-loading="viewLoading" class="doc-view-body">
        <section class="doc-view-main">
          <header class="panel-head">
            <strong>文档内容</strong>
          </header>
          <div v-if="!viewFile" class="preview-empty">暂无文件可预览</div>
          <PdfSimpleViewer
            v-else-if="viewPreviewKind === 'pdf' && viewFile.accessUrl"
            :src="viewFile.accessUrl"
            height="100%"
          />
          <ImageSimpleViewer
            v-else-if="viewPreviewKind === 'image' && viewFile.accessUrl"
            :src="viewFile.accessUrl"
            :alt="viewFile.originalName"
            height="100%"
          />
          <pre v-else-if="viewPreviewKind === 'text'" class="upload-dialog-text">{{ viewTextPreview || '（空文件）' }}</pre>
          <div
            v-else-if="viewPreviewKind === 'markdown'"
            class="upload-dialog-markdown"
            v-html="viewMarkdownHtml"
          />
          <div v-else class="preview-empty preview-unsupported">
            <p>该类型暂不支持在线预览，请下载后查看。</p>
            <button
              v-if="viewFile.accessUrl"
              type="button"
              class="preview-download-link"
              @click="downloadViewFile"
            >
              下载文档
            </button>
            <p v-else class="muted">暂无下载地址</p>
          </div>
        </section>

        <aside class="doc-view-side">
          <header class="panel-head">
            <strong>审核信息</strong>
          </header>
          <dl v-if="viewDoc" class="info-grid">
            <div class="info-row">
              <dt>编号</dt>
              <dd>{{ viewDoc.docNo }}</dd>
            </div>
            <div class="info-row">
              <dt>类型</dt>
              <dd>{{ labelDocType(viewDoc.docType) }}</dd>
            </div>
            <div class="info-row">
              <dt>状态</dt>
              <dd>{{ labelDocStatus(viewDoc.status) }}</dd>
            </div>
            <div class="info-row">
              <dt>创建人</dt>
              <dd>{{ viewDoc.ownerName || '-' }}</dd>
            </div>
            <div class="info-row">
              <dt>创建时间</dt>
              <dd>{{ formatTime(viewDoc.createTime) }}</dd>
            </div>
            <div class="info-row">
              <dt>更新时间</dt>
              <dd>{{ formatTime(viewDoc.updateTime || viewDoc.createTime) }}</dd>
            </div>
          </dl>

          <header class="panel-head sub">
            <strong>审核日志</strong>
          </header>
          <ul v-if="viewLogs.length" class="log-list">
            <li
              v-for="item in viewLogs"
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
          <p v-else class="muted">暂无审核记录</p>
        </aside>
      </div>
      <template #footer>
        <el-button type="primary" @click="viewVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>
