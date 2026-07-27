<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getDocument, listDocumentLogs, pageAdminDocuments } from '@/api/document'
import { getFileDetail } from '@/api/file'
import { usePermission } from '@/composables/usePermission'
import type { DocReviewLog, DocumentItem } from '@/types/biz'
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

const { isAdmin } = usePermission()

const loading = ref(false)
const rows = ref<DocumentItem[]>([])
const total = ref(0)
const logs = ref<DocReviewLog[]>([])
const logDocId = ref<number | null>(null)
const viewVisible = ref(false)
const viewDoc = ref<DocumentItem | null>(null)
const viewFileUrl = ref('')

const query = reactive({
  docNo: '',
  title: '',
  status: '',
  ownerName: '',
  pageNo: 1,
  pageSize: 10,
})

async function load() {
  if (!isAdmin.value) {
    rows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const page = await pageAdminDocuments({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      docNo: query.docNo.trim() || undefined,
      title: query.title.trim() || undefined,
      status: query.status || undefined,
      ownerName: query.ownerName.trim() || undefined,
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
  query.docNo = ''
  query.title = ''
  query.status = ''
  query.ownerName = ''
  query.pageNo = 1
  void load()
}

async function openView(row: DocumentItem) {
  try {
    viewDoc.value = await getDocument(row.id)
    viewFileUrl.value = ''
    if (viewDoc.value.fileId) {
      const file = await getFileDetail(viewDoc.value.fileId).catch(() => null)
      viewFileUrl.value = file?.accessUrl || ''
    }
    viewVisible.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

async function showLogs(row: DocumentItem) {
  try {
    logDocId.value = row.id
    logs.value = await listDocumentLogs(row.id)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

function openFile() {
  if (!viewFileUrl.value) return
  window.open(viewFileUrl.value, '_blank', 'noopener,noreferrer')
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="module-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>文档管理</strong>
          <span class="muted">查询全部文档（仅管理员）</span>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.docNo"
          clearable
          placeholder="编号"
          style="width: 160px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.title"
          clearable
          placeholder="标题"
          style="width: 180px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.ownerName"
          clearable
          placeholder="所有者"
          style="width: 140px"
          @keyup.enter="onSearch"
        />
        <el-select v-model="query.status" clearable placeholder="状态" style="width: 140px">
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

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无文档">
        <el-table-column prop="docNo" label="编号" min-width="140" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="ownerName" label="所有者" width="120" show-overflow-tooltip />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ labelDocType(row.docType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="plain">
              {{ labelDocStatus(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.updateTime || row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openView(row)">查看</el-button>
            <el-button link @click="showLogs(row)">日志</el-button>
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

    <el-dialog v-model="viewVisible" :title="viewDoc?.title || '文档详情'" width="520px" destroy-on-close>
      <el-descriptions v-if="viewDoc" :column="1" border>
        <el-descriptions-item label="编号">{{ viewDoc.docNo }}</el-descriptions-item>
        <el-descriptions-item label="所有者">{{ viewDoc.ownerName }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ labelDocType(viewDoc.docType) }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ labelDocStatus(viewDoc.status) }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">
          {{ formatTime(viewDoc.updateTime || viewDoc.createTime) }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button v-if="viewFileUrl" type="primary" @click="openFile">打开文件</el-button>
        <el-button @click="viewVisible = false">关闭</el-button>
      </template>
    </el-dialog>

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
          <p class="log-remark" v-html="formatReviewRemark(item.remark || '无备注')" />
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无日志" />
    </el-drawer>
  </div>
</template>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.log-remark {
  margin: 4px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
</style>
