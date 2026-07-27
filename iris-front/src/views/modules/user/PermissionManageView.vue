<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createPermission,
  deletePermission,
  getPermission,
  pagePermissions,
  updatePermission,
  type PermissionItem,
} from '@/api/system'
import { usePermission } from '@/composables/usePermission'
import { runWithBusyMessage } from '@/utils/busyMessage'

const { isAdmin } = usePermission()

const loading = ref(false)
const saving = ref(false)
const rows = ref<PermissionItem[]>([])
const total = ref(0)
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)

const query = reactive({
  permissionCode: '',
  permissionName: '',
  status: '' as number | '',
  pageNo: 1,
  pageSize: 10,
})

const form = reactive({
  permissionCode: '',
  permissionName: '',
  status: 1,
})

const dialogTitle = computed(() => (editingId.value ? '编辑权限' : '新建权限'))

async function load() {
  if (!isAdmin.value) {
    rows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const page = await pagePermissions({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      permissionCode: query.permissionCode.trim() || undefined,
      permissionName: query.permissionName.trim() || undefined,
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
  query.permissionCode = ''
  query.permissionName = ''
  query.status = ''
  query.pageNo = 1
  void load()
}

function openCreate() {
  editingId.value = null
  form.permissionCode = ''
  form.permissionName = ''
  form.status = 1
  dialogVisible.value = true
}

async function openEdit(row: PermissionItem) {
  try {
    const detail = await getPermission(row.id)
    editingId.value = detail.id
    form.permissionCode = detail.permissionCode
    form.permissionName = detail.permissionName
    form.status = detail.status
    dialogVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

async function onSave() {
  if (saving.value) return
  if (!form.permissionName.trim()) {
    ElMessage.warning('请填写权限名称')
    return
  }
  if (!editingId.value && !form.permissionCode.trim()) {
    ElMessage.warning('请填写权限编码')
    return
  }
  saving.value = true
  try {
    await runWithBusyMessage('保存中…', async () => {
      const payload = {
        permissionCode: form.permissionCode.trim() || undefined,
        permissionName: form.permissionName.trim(),
        status: form.status,
      }
      if (editingId.value) {
        await updatePermission(editingId.value, payload)
      } else {
        await createPermission(payload)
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

async function onDelete(row: PermissionItem) {
  try {
    await ElMessageBox.confirm(`确认删除权限「${row.permissionName}」？`, '删除确认', {
      type: 'warning',
    })
    await deletePermission(row.id)
    ElMessage.success('已删除')
    await load()
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    ElMessage.error(error instanceof Error ? error.message : '删除失败')
  }
}

onMounted(() => {
  if (!isAdmin.value) {
    ElMessage.warning('无权限')
    return
  }
  void load()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>权限管理</strong>
          <span class="muted">权限字典维护（仅管理员）</span>
        </div>
        <div class="panel-actions">
          <el-button type="primary" :disabled="!isAdmin" @click="openCreate">新建权限</el-button>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.permissionCode"
          clearable
          placeholder="权限编码"
          style="width: 180px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.permissionName"
          clearable
          placeholder="权限名称"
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
        <el-table-column prop="permissionCode" label="权限编码" min-width="160" />
        <el-table-column prop="permissionName" label="权限名称" min-width="160" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              :disabled="row.permissionCode === '*'"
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="权限编码" required>
          <el-input
            v-model="form.permissionCode"
            :disabled="!!editingId || form.permissionCode === '*'"
            maxlength="128"
            placeholder="如 DOC_REVIEW"
          />
        </el-form-item>
        <el-form-item label="权限名称" required>
          <el-input v-model="form.permissionName" maxlength="128" placeholder="权限显示名称" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="form.status"
            style="width: 100%"
            :disabled="form.permissionCode === '*'"
          >
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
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
</style>
