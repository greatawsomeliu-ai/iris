<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import type { UploadFile } from 'element-plus'
import {
  deleteFileAsAdmin,
  getUploadPolicy,
  pageFiles,
  uploadFileWithProgress,
} from '@/api/file'
import { usePermission } from '@/composables/usePermission'
import type { FileUploadResult } from '@/types/biz'
import { formatBytes, formatTime } from '@/utils/format'
import { runWithBusyMessage } from '@/utils/busyMessage'

const { isAdmin } = usePermission()

const loading = ref(false)
const uploading = ref(false)
const uploadPercent = ref(0)
const uploadAccept = ref(
  '.pdf,.txt,.md,.png,.jpg,.jpeg,.webp,.bmp,.doc,.docx,.wps,.xls,.xlsx,.ppt,.pptx',
)
const rows = ref<FileUploadResult[]>([])
const total = ref(0)

const query = reactive({
  originalName: '',
  uploaderName: '',
  pageNo: 1,
  pageSize: 10,
})

async function loadPolicy() {
  try {
    const policy = await getUploadPolicy()
    if (policy.accept) uploadAccept.value = policy.accept
  } catch {
    /* keep default */
  }
}

async function load() {
  if (!isAdmin.value) {
    rows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const page = await pageFiles({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      originalName: query.originalName.trim() || undefined,
      uploaderName: query.uploaderName.trim() || undefined,
    })
    rows.value = page.list || []
    total.value = page.total || 0
  } catch (error) {
    rows.value = []
    total.value = 0
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.pageNo = 1
  void load()
}

function onReset() {
  query.originalName = ''
  query.uploaderName = ''
  query.pageNo = 1
  void load()
}

async function onUploadChange(file: UploadFile) {
  const raw = file.raw
  if (!raw || !isAdmin.value || uploading.value) return
  uploading.value = true
  uploadPercent.value = 0
  try {
    await runWithBusyMessage('上传中…', () =>
      uploadFileWithProgress(raw, (p) => {
        uploadPercent.value = p
      }),
    )
    ElMessage.success('上传成功')
    query.pageNo = 1
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '上传失败')
  } finally {
    uploading.value = false
    uploadPercent.value = 0
  }
}

async function onDelete(row: FileUploadResult) {
  if (!isAdmin.value) return
  try {
    await ElMessageBox.confirm(`确认删除文件「${row.originalName}」？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    await runWithBusyMessage('删除中…', () => deleteFileAsAdmin(row.fileId))
    ElMessage.success('已删除')
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '删除失败')
  }
}

onMounted(async () => {
  await loadPolicy()
  await load()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>文件</strong>
          <span class="muted">仅管理员可上传、删除</span>
        </div>
        <div class="panel-actions">
          <el-upload
            :show-file-list="false"
            :auto-upload="false"
            :accept="uploadAccept"
            :disabled="!isAdmin || uploading"
            :on-change="onUploadChange"
          >
            <el-button type="primary" :disabled="!isAdmin || uploading">
              <el-icon class="el-icon--left"><UploadFilled /></el-icon>
              上传文件
            </el-button>
          </el-upload>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.originalName"
          clearable
          placeholder="文件名"
          style="width: 200px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.uploaderName"
          clearable
          placeholder="上传人"
          style="width: 160px"
          @keyup.enter="onSearch"
        />
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无文件">
        <el-table-column prop="fileId" label="ID" width="80" />
        <el-table-column prop="originalName" label="文件名" min-width="220" show-overflow-tooltip />
        <el-table-column label="大小" width="110">
          <template #default="{ row }">{{ formatBytes(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="uploaderName" label="上传人" width="120" show-overflow-tooltip />
        <el-table-column label="上传时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button type="danger" link :disabled="!isAdmin" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNo"
          v-model:page-size="query.pageSize"
          background
          layout="total, prev, pager, next"
          :total="total"
          @current-change="load"
          @size-change="load"
        />
      </div>
    </section>
  </div>
</template>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>