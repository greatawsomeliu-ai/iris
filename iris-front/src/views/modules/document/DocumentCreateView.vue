<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { createDocument, submitDocument } from '@/api/document'
import { deleteFile, getUploadPolicy, uploadFileWithProgress } from '@/api/file'
import UploadPreviewCard from '@/components/UploadPreviewCard.vue'
import type { FileUploadResult } from '@/types/biz'
import { isOnlinePreviewable } from '@/utils/docPreview'
import { runWithBusyMessage } from '@/utils/busyMessage'

const router = useRouter()
const uploading = ref(false)
const creating = ref(false)
const removing = ref(false)
const uploadAccept = ref('.pdf,.txt,.md,.png,.jpg,.jpeg,.webp,.bmp,.doc,.docx,.wps,.xls,.xlsx')
const uploadedFile = ref<FileUploadResult | null>(null)

const form = reactive({
  title: '',
  docType: 'GENERAL',
  fileId: undefined as number | undefined,
})

onMounted(async () => {
  try {
    const policy = await getUploadPolicy()
    if (policy.accept) uploadAccept.value = policy.accept
  } catch {
    /* keep default accept */
  }
})

async function clearUploaded() {
  const fileId = form.fileId
  removing.value = true
  try {
    if (fileId) {
      await deleteFile(fileId)
    }
    uploadedFile.value = null
    form.fileId = undefined
    form.title = ''
    ElMessage.success('已移除')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '移除失败')
  } finally {
    removing.value = false
  }
}

async function onUploadChange(file: { raw?: File }) {
  if (!file.raw || uploadedFile.value || uploading.value) return
  const raw = file.raw

  if (!isOnlinePreviewable(raw.name, raw.type)) {
    try {
      await ElMessageBox.confirm('该文件无法预览，确认上传吗？', '提示', {
        confirmButtonText: '确认上传',
        cancelButtonText: '取消',
        type: 'warning',
      })
    } catch {
      return
    }
  }

  uploading.value = true
  try {
    const res = await uploadFileWithProgress(raw)
    uploadedFile.value = res
    form.fileId = res.fileId
    form.title = res.originalName.replace(/\.[^.]+$/, '')
    ElMessage.success('已上传')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '上传失败')
  } finally {
    uploading.value = false
    }
}

async function onCreate(submitAfter: boolean) {
  if (creating.value) return
  if (!form.title.trim()) {
    ElMessage.warning('请填写文档标题')
    return
  }
  if (!form.fileId) {
    ElMessage.warning('请先上传文档')
    return
  }
  creating.value = true
  try {
    await runWithBusyMessage(submitAfter ? '提交中…' : '保存中…', async () => {
      const doc = await createDocument({
        title: form.title.trim(),
        fileId: form.fileId!,
        docType: form.docType,
      })
      if (submitAfter) {
        await submitDocument(doc.id)
      }
    })
    ElMessage.success(submitAfter ? '已提交' : '已保存')
    form.title = ''
    form.fileId = undefined
    uploadedFile.value = null
    await router.push({ name: 'document-manage' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '创建失败')
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="doc-create-page">
    <section class="create-panel panel-block">
      <header class="panel-head">
        <strong>新建文档</strong>
        <span class="muted">每次仅上传一个附件，可直接提交审核</span>
      </header>

      <el-form label-position="top" class="create-form">
        <el-form-item label="文档">
          <div
            v-if="uploading || removing"
            v-loading="true"
            class="create-upload-slot create-upload-loading"
            :element-loading-text="uploading ? '上传中..' : '移除中...'"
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
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="120" placeholder="文档标题" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.docType" style="width: 220px">
            <el-option label="通用" value="GENERAL" />
            <el-option label="合同" value="CONTRACT" />
            <el-option label="报告" value="REPORT" />
          </el-select>
        </el-form-item>
        <div class="create-actions">
          <el-button :disabled="creating" @click="onCreate(false)">存草稿</el-button>
          <el-button type="primary" :disabled="creating" @click="onCreate(true)">提交</el-button>
        </div>
      </el-form>
    </section>
  </div>
</template>
