<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { updateProfile } from '@/api/auth'
import { getFileDetail, uploadFile } from '@/api/file'
import { useAuthStore } from '@/stores/auth'
import { runWithBusyMessage } from '@/utils/busyMessage'

const auth = useAuthStore()
const saving = ref(false)
const uploading = ref(false)
const editVisible = ref(false)
const avatarUrl = ref('')
const editAvatarUrl = ref('')

const form = reactive({
  nickname: '',
  phone: '',
  email: '',
  avatarFileId: null as number | null,
})

const display = computed(() => ({
  username: auth.user?.username || '-',
  nickname: auth.user?.nickname || '-',
  phone: auth.user?.phone || '-',
  email: auth.user?.email || '-',
  letter: (auth.user?.nickname || auth.user?.username || '?').slice(0, 1).toUpperCase(),
}))

async function resolveAvatar(fileId?: number | null, target: 'view' | 'edit' = 'view') {
  if (!fileId) {
    if (target === 'view') avatarUrl.value = ''
    else editAvatarUrl.value = ''
    return
  }
  try {
    const detail = await getFileDetail(fileId)
    const url = detail.accessUrl || ''
    if (target === 'view') avatarUrl.value = url
    else editAvatarUrl.value = url
  } catch {
    if (target === 'view') avatarUrl.value = ''
    else editAvatarUrl.value = ''
  }
}

function syncViewAvatar() {
  void resolveAvatar(auth.user?.avatarFileId ?? null, 'view')
}

watch(
  () => auth.user?.avatarFileId,
  () => syncViewAvatar(),
  { immediate: true },
)

function openEdit() {
  form.nickname = auth.user?.nickname || ''
  form.phone = auth.user?.phone || ''
  form.email = auth.user?.email || ''
  form.avatarFileId = auth.user?.avatarFileId ?? null
  editAvatarUrl.value = avatarUrl.value
  editVisible.value = true
}

async function onAvatarChange(fileItem: { raw?: File }) {
  const file = fileItem.raw
  if (!file) return
  if (
    !/^image\/(png|jpe?g|webp|bmp|gif)$/i.test(file.type) &&
    !/\.(png|jpe?g|webp|bmp|gif)$/i.test(file.name)
  ) {
    ElMessage.warning('请上传图片')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('头像过大')
    return
  }
  uploading.value = true
  try {
    const result = await uploadFile(file)
    form.avatarFileId = result.fileId
    editAvatarUrl.value = result.accessUrl || ''
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '上传失败')
  } finally {
    uploading.value = false
  }
}

function clearAvatar() {
  form.avatarFileId = null
  editAvatarUrl.value = ''
}

async function onSave() {
  if (saving.value || uploading.value) return
  if (!form.nickname.trim()) {
    ElMessage.warning('请填写昵称')
    return
  }
  saving.value = true
  try {
    const updated = await runWithBusyMessage('保存中…', () =>
      updateProfile({
        nickname: form.nickname.trim(),
        phone: form.phone.trim(),
        email: form.email.trim(),
        avatarFileId: form.avatarFileId,
        updateAvatar: true,
      }),
    )
    auth.user = updated
    editVisible.value = false
    ElMessage.success('已保存')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  syncViewAvatar()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block profile-panel">
      <div class="profile-hero">
        <img v-if="avatarUrl" class="profile-avatar" :src="avatarUrl" alt="" />
        <span v-else class="profile-avatar profile-avatar--letter">{{ display.letter }}</span>
        <div class="profile-hero-main">
          <strong>{{ display.nickname }}</strong>
          <p class="muted">@{{ display.username }}</p>
        </div>
        <el-button type="primary" @click="openEdit">编辑</el-button>
      </div>

      <dl class="profile-grid">
        <div>
          <dt>用户名</dt>
          <dd>{{ display.username }}</dd>
        </div>
        <div>
          <dt>昵称</dt>
          <dd>{{ display.nickname }}</dd>
        </div>
        <div>
          <dt>手机号</dt>
          <dd>{{ display.phone }}</dd>
        </div>
        <div>
          <dt>邮箱</dt>
          <dd>{{ display.email }}</dd>
        </div>
      </dl>
    </section>

    <el-dialog v-model="editVisible" title="编辑资料" width="520px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="头像">
          <div class="avatar-row">
            <div class="avatar-wrap">
              <el-upload
                class="avatar-uploader"
                :show-file-list="false"
                :auto-upload="false"
                accept="image/png,image/jpeg,image/jpg,image/webp,image/bmp,image/gif"
                :disabled="uploading || saving"
                :on-change="onAvatarChange"
              >
                <img v-if="editAvatarUrl" :src="editAvatarUrl" class="avatar-preview" alt="" />
                <div v-else class="avatar-placeholder">
                  <el-icon><Plus /></el-icon>
                  <span>上传</span>
                </div>
              </el-upload>
              <button
                v-if="form.avatarFileId"
                class="avatar-clear"
                type="button"
                :disabled="uploading || saving"
                aria-label="移除头像"
                @click.stop="clearAvatar"
              >
                ×
              </button>
            </div>
            <p class="muted avatar-tip">支持 png / jpg / webp，不超过 5MB</p>
          </div>
        </el-form-item>
        <el-form-item label="用户名">
          <el-input :model-value="auth.user?.username || ''" disabled />
        </el-form-item>
        <el-form-item label="昵称" required>
          <el-input v-model="form.nickname" maxlength="64" placeholder="显示名称" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" maxlength="20" placeholder="可选" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" maxlength="128" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :disabled="saving || uploading" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.profile-panel {
  max-width: 720px;
}
.profile-hero {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 22px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--iris-line, #ebeef5);
}
.profile-avatar {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
}
.profile-avatar--letter {
  display: grid;
  place-items: center;
  background: var(--iris-accent-soft, #e8eefc);
  color: var(--iris-accent, #2f6fed);
  font-size: 22px;
  font-weight: 700;
}
.profile-hero-main {
  flex: 1;
  min-width: 0;
}
.profile-hero-main strong {
  font-size: 18px;
}
.profile-hero-main .muted {
  margin: 4px 0 0;
}
.profile-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 18px 24px;
  margin: 0;
}
.profile-grid dt {
  color: var(--iris-muted, #909399);
  font-size: 12px;
  margin-bottom: 6px;
}
.profile-grid dd {
  margin: 0;
  word-break: break-all;
  font-size: 14px;
}
.avatar-row {
  display: flex;
  align-items: center;
  gap: 16px;
}
.avatar-wrap {
  position: relative;
  width: 88px;
  height: 88px;
  flex-shrink: 0;
}
.avatar-uploader :deep(.el-upload) {
  border: 1px dashed var(--iris-line, #dcdfe6);
  border-radius: 50%;
  cursor: pointer;
  overflow: hidden;
  width: 88px;
  height: 88px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--iris-surface, #fff);
}
.avatar-preview {
  width: 88px;
  height: 88px;
  object-fit: cover;
  display: block;
}
.avatar-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: var(--iris-muted, #909399);
  font-size: 12px;
}
.avatar-clear {
  position: absolute;
  top: -2px;
  right: -2px;
  z-index: 2;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  padding: 0;
  display: grid;
  place-items: center;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 14px;
  line-height: 1;
  cursor: pointer;
}
.avatar-clear:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.avatar-clear:hover:not(:disabled) {
  background: rgba(0, 0, 0, 0.72);
}
.avatar-tip {
  margin: 0;
}
@media (max-width: 640px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}
</style>
