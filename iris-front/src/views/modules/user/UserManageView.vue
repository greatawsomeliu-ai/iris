<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createUser,
  deleteUser,
  getUser,
  listEnabledRoles,
  pageUsers,
  updateUser,
  type RoleItem,
  type UserItem,
} from '@/api/system'
import { getFileDetail } from '@/api/file'
import { formatTime } from '@/utils/format'
import { useAuthStore } from '@/stores/auth'
import { usePermission } from '@/composables/usePermission'
import { runWithBusyMessage } from '@/utils/busyMessage'

const auth = useAuthStore()
const { isAdmin } = usePermission()

const loading = ref(false)
const saving = ref(false)
const rows = ref<UserItem[]>([])
const total = ref(0)
const roleOptions = ref<RoleItem[]>([])
const dialogVisible = ref(false)
const viewVisible = ref(false)
const viewLoading = ref(false)
const viewing = ref<UserItem | null>(null)
const editingId = ref<number | null>(null)
const avatarUrlMap = ref<Record<number, string>>({})

const query = reactive({
  username: '',
  nickname: '',
  status: '' as number | '',
  pageNo: 1,
  pageSize: 10,
})

const form = reactive({
  username: '',
  password: '',
  nickname: '',
  phone: '',
  email: '',
  status: 1,
  roleIds: [] as number[],
})

const dialogTitle = computed(() => (editingId.value ? '编辑用户' : '新建用户'))

function avatarLetter(row: UserItem) {
  return (row.nickname || row.username || '?').slice(0, 1).toUpperCase()
}

function avatarSrc(row: UserItem) {
  if (!row.avatarFileId) return ''
  return avatarUrlMap.value[row.avatarFileId] || ''
}

async function resolveAvatars(list: UserItem[]) {
  const ids = [...new Set(list.map((item) => item.avatarFileId).filter((id): id is number => !!id))]
  await Promise.all(
    ids.map(async (fileId) => {
      if (avatarUrlMap.value[fileId]) return
      try {
        const detail = await getFileDetail(fileId)
        if (detail.accessUrl) {
          avatarUrlMap.value = { ...avatarUrlMap.value, [fileId]: detail.accessUrl }
        }
      } catch {
        /* ignore missing avatar */
      }
    }),
  )
}

async function loadRoles() {
  try {
    roleOptions.value = (await listEnabledRoles()) || []
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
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
    const page = await pageUsers({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      username: query.username.trim() || undefined,
      nickname: query.nickname.trim() || undefined,
      status: query.status,
    })
    rows.value = page.list || []
    total.value = page.total || 0
    void resolveAvatars(rows.value)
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
  query.username = ''
  query.nickname = ''
  query.status = ''
  query.pageNo = 1
  void load()
}

function openCreate() {
  editingId.value = null
  form.username = ''
  form.password = ''
  form.nickname = ''
  form.phone = ''
  form.email = ''
  form.status = 1
  form.roleIds = []
  dialogVisible.value = true
}

async function openView(row: UserItem) {
  viewLoading.value = true
  viewVisible.value = true
  viewing.value = row
  try {
    const detail = await getUser(row.id)
    viewing.value = detail
    await resolveAvatars([detail])
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    viewLoading.value = false
  }
}

async function openEdit(row: UserItem) {
  try {
    const detail = await getUser(row.id)
    editingId.value = detail.id
    form.username = detail.username
    form.password = ''
    form.nickname = detail.nickname || ''
    form.phone = detail.phone || ''
    form.email = detail.email || ''
    form.status = detail.status
    form.roleIds = [...(detail.roleIds || [])]
    dialogVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

async function onSave() {
  if (saving.value) return
  if (!form.nickname.trim()) {
    ElMessage.warning('请填写昵称')
    return
  }
  if (!editingId.value) {
    if (!form.username.trim()) {
      ElMessage.warning('请填写用户名')
      return
    }
    if (!form.password.trim()) {
      ElMessage.warning('请填写密码')
      return
    }
  }
  saving.value = true
  try {
    await runWithBusyMessage('保存中…', async () => {
      const payload = {
        username: form.username.trim() || undefined,
        password: form.password.trim() || undefined,
        nickname: form.nickname.trim(),
        phone: form.phone.trim(),
        email: form.email.trim(),
        status: form.status,
        roleIds: form.roleIds,
      }
      if (editingId.value) {
        await updateUser(editingId.value, payload)
      } else {
        await createUser(payload)
      }
    })
    ElMessage.success(editingId.value ? '已更新' : '已创建')
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function onDelete(row: UserItem) {
  if (auth.user?.userId === row.id) {
    ElMessage.warning('不能删除自己')
    return
  }
  try {
    await ElMessageBox.confirm(`确认删除用户「${row.username}」？`, '删除确认', {
      type: 'warning',
    })
    await deleteUser(row.id)
    ElMessage.success('已删除')
    await load()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(error instanceof Error ? error.message : '删除失败')
  }
}

watch(viewVisible, (visible) => {
  if (!visible) viewing.value = null
})

onMounted(async () => {
  if (!isAdmin.value) {
    ElMessage.warning('无权限')
    return
  }
  await loadRoles()
  await load()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>用户管理</strong>
          <span class="muted">账号维护与角色赋予（仅管理员）</span>
        </div>
        <div class="panel-actions">
          <el-button type="primary" :disabled="!isAdmin" @click="openCreate">新建用户</el-button>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.username"
          clearable
          placeholder="用户名"
          style="width: 180px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.nickname"
          clearable
          placeholder="昵称"
          style="width: 180px"
          @keyup.enter="onSearch"
        />
        <el-select v-model="query.status" clearable placeholder="状态" style="width: 140px">
          <el-option label="启用" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无数据">
        <el-table-column label="头像" width="80" align="center">
          <template #default="{ row }">
            <img
              v-if="avatarSrc(row)"
              class="table-avatar"
              :src="avatarSrc(row)"
              alt=""
            />
            <span v-else class="table-avatar table-avatar--letter">{{ avatarLetter(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            {{ (row.roleNames || row.roleCodes || []).join('、') || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">
            {{ formatTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openView(row)">查看</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              :disabled="auth.user?.userId === row.id"
              @click="onDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager-row">
        <el-pagination
          v-model:current-page="query.pageNo"
          v-model:page-size="query.pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="total"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="
            () => {
              query.pageNo = 1
              load()
            }
          "
        />
      </div>
    </section>

    <el-dialog v-model="viewVisible" title="用户详情" width="480px" destroy-on-close>
      <div v-loading="viewLoading" class="user-view">
        <div class="user-view-head">
          <img
            v-if="viewing && avatarSrc(viewing)"
            class="view-avatar"
            :src="avatarSrc(viewing)"
            alt=""
          />
          <span v-else class="view-avatar view-avatar--letter">
            {{ viewing ? avatarLetter(viewing) : '?' }}
          </span>
          <div>
            <strong>{{ viewing?.username || '-' }}</strong>
            <p class="muted">{{ viewing?.nickname || '未设置昵称' }}</p>
          </div>
        </div>
        <dl class="user-view-grid">
          <div>
            <dt>手机号</dt>
            <dd>{{ viewing?.phone || '-' }}</dd>
          </div>
          <div>
            <dt>邮箱</dt>
            <dd>{{ viewing?.email || '-' }}</dd>
          </div>
          <div>
            <dt>状态</dt>
            <dd>
              <el-tag
                v-if="viewing"
                :type="viewing.status === 1 ? 'success' : 'info'"
                effect="plain"
                size="small"
              >
                {{ viewing.status === 1 ? '启用' : '禁用' }}
              </el-tag>
              <template v-else>-</template>
            </dd>
          </div>
          <div>
            <dt>角色</dt>
            <dd>{{ (viewing?.roleNames || viewing?.roleCodes || []).join('、') || '-' }}</dd>
          </div>
          <div>
            <dt>权限</dt>
            <dd>{{ (viewing?.permissions || []).join('、') || '-' }}</dd>
          </div>
          <div>
            <dt>创建时间</dt>
            <dd>{{ formatTime(viewing?.createTime) }}</dd>
          </div>
          <div>
            <dt>更新时间</dt>
            <dd>{{ formatTime(viewing?.updateTime) }}</dd>
          </div>
        </dl>
      </div>
      <template #footer>
        <el-button @click="viewVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :disabled="!viewing"
          @click="
            () => {
              viewVisible = false
              if (viewing) openEdit(viewing)
            }
          "
        >
          编辑
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="用户名" required>
          <el-input
            v-model="form.username"
            :disabled="!!editingId"
            maxlength="64"
            placeholder="登录用户名"
          />
        </el-form-item>
        <el-form-item :label="editingId ? '新密码（留空不改）' : '密码'" :required="!editingId">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            maxlength="64"
            autocomplete="new-password"
            :placeholder="editingId ? '不修改请留空' : '登录密码'"
          />
        </el-form-item>
        <el-form-item label="昵称" required>
          <el-input v-model="form.nickname" maxlength="64" placeholder="显示昵称" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" maxlength="20" placeholder="可选" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" maxlength="128" placeholder="可选" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="form.roleIds"
            multiple
            clearable
            filterable
            placeholder="选择角色"
            style="width: 100%"
          >
            <el-option
              v-for="role in roleOptions"
              :key="role.id"
              :label="`${role.roleName}（${role.roleCode}）`"
              :value="role.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :disabled="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.panel-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.panel-head > div:first-child {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.table-avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  object-fit: cover;
  display: inline-grid;
  place-items: center;
  vertical-align: middle;
}
.table-avatar--letter {
  background: var(--iris-accent-soft, #e8eefc);
  color: var(--iris-accent, #2f6fed);
  font-size: 12px;
  font-weight: 700;
}
.user-view-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}
.user-view-head .muted {
  margin: 4px 0 0;
}
.view-avatar {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
}
.view-avatar--letter {
  display: grid;
  place-items: center;
  background: var(--iris-accent-soft, #e8eefc);
  color: var(--iris-accent, #2f6fed);
  font-weight: 700;
}
.user-view-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px 18px;
  margin: 0;
}
.user-view-grid dt {
  color: var(--iris-muted, #909399);
  font-size: 12px;
  margin-bottom: 4px;
}
.user-view-grid dd {
  margin: 0;
  word-break: break-all;
}
</style>
