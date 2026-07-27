<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createRole,
  deleteRole,
  getRole,
  listEnabledPermissions,
  pageRoles,
  updateRole,
  type PermissionItem,
  type RoleItem,
} from '@/api/system'
import { usePermission } from '@/composables/usePermission'
import { runWithBusyMessage } from '@/utils/busyMessage'

const { isAdmin } = usePermission()

const loading = ref(false)
const saving = ref(false)
const rows = ref<RoleItem[]>([])
const total = ref(0)
const permissions = ref<PermissionItem[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)

const query = reactive({
  roleCode: '',
  roleName: '',
  status: '' as number | '',
  pageNo: 1,
  pageSize: 10,
})

const form = reactive({
  roleCode: '',
  roleName: '',
  status: 1,
  permissionIds: [] as number[],
})

const dialogTitle = computed(() => (editingId.value ? '编辑角色' : '新建角色'))

async function loadPermissions() {
  try {
    permissions.value = (await listEnabledPermissions()) || []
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
    const page = await pageRoles({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      roleCode: query.roleCode.trim() || undefined,
      roleName: query.roleName.trim() || undefined,
      status: query.status,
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
  query.roleCode = ''
  query.roleName = ''
  query.status = ''
  query.pageNo = 1
  void load()
}

function openCreate() {
  editingId.value = null
  form.roleCode = ''
  form.roleName = ''
  form.status = 1
  form.permissionIds = []
  dialogVisible.value = true
}

async function openEdit(row: RoleItem) {
  try {
    const detail = await getRole(row.id)
    editingId.value = detail.id
    form.roleCode = detail.roleCode
    form.roleName = detail.roleName
    form.status = detail.status
    form.permissionIds = [...(detail.permissionIds || [])]
    dialogVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

async function onSave() {
  if (saving.value) return
  if (!form.roleName.trim()) {
    ElMessage.warning('请填写角色名称')
    return
  }
  if (!editingId.value && !form.roleCode.trim()) {
    ElMessage.warning('请填写角色编码')
    return
  }
  saving.value = true
  try {
    await runWithBusyMessage('保存中…', async () => {
      const payload = {
        roleCode: form.roleCode.trim() || undefined,
        roleName: form.roleName.trim(),
        status: form.status,
        permissionIds: form.permissionIds,
      }
      if (editingId.value) {
        await updateRole(editingId.value, payload)
      } else {
        await createRole(payload)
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

async function onDelete(row: RoleItem) {
  try {
    await ElMessageBox.confirm(`确认删除角色「${row.roleName}」？`, '删除确认', {
      type: 'warning',
    })
    await deleteRole(row.id)
    ElMessage.success('已删除')
    await load()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(error instanceof Error ? error.message : '删除失败')
  }
}

onMounted(async () => {
  if (!isAdmin.value) {
    ElMessage.warning('无权限')
    return
  }
  await loadPermissions()
  await load()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>角色管理</strong>
          <span class="muted">角色维护与权限分配（仅管理员）</span>
        </div>
        <div class="panel-actions">
          <el-button type="primary" :disabled="!isAdmin" @click="openCreate">新建角色</el-button>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.roleCode"
          clearable
          placeholder="角色编码"
          style="width: 180px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.roleName"
          clearable
          placeholder="角色名称"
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
        <el-table-column prop="roleCode" label="角色编码" min-width="140" />
        <el-table-column prop="roleName" label="角色名称" min-width="140" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="权限" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ (row.permissionCodes || []).join('、') || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              :disabled="row.roleCode === 'ADMIN'"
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="角色编码">
          <el-input
            v-model="form.roleCode"
            :disabled="!!editingId"
            maxlength="64"
            placeholder="如 REVIEWER"
          />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input v-model="form.roleName" maxlength="64" placeholder="角色显示名称" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="权限">
          <el-checkbox-group v-model="form.permissionIds" class="perm-check-grid">
            <el-checkbox v-for="item in permissions" :key="item.id" :value="item.id">
              {{ item.permissionName }}
              <span class="muted">({{ item.permissionCode }})</span>
            </el-checkbox>
          </el-checkbox-group>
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
.perm-check-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 8px 12px;
  width: 100%;
}
.perm-check-grid :deep(.el-checkbox) {
  margin-right: 0;
  height: auto;
  white-space: normal;
}
</style>
