<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { pageDocumentReviewHistory, pageDocumentTodo } from '@/api/document'
import type { DocReviewTask } from '@/types/biz'
import { formatTime, labelDocType, labelTaskStatus, statusTone } from '@/utils/format'

const router = useRouter()
const activeTab = ref<'todo' | 'history'>('todo')
const loading = ref(false)
const rows = ref<DocReviewTask[]>([])
const total = ref(0)

const query = reactive({
  reviewNo: '',
  documentTitle: '',
  pageNo: 1,
  pageSize: 10,
})

async function load() {
  loading.value = true
  try {
    const params = {
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      reviewNo: query.reviewNo.trim() || undefined,
      documentTitle: query.documentTitle.trim() || undefined,
    }
    const page =
      activeTab.value === 'todo'
        ? await pageDocumentTodo(params)
        : await pageDocumentReviewHistory(params)
    rows.value = page.list || []
    total.value = page.total || 0
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.pageNo = 1
  void load()
}

function onReset() {
  query.reviewNo = ''
  query.documentTitle = ''
  query.pageNo = 1
  void load()
}

watch(activeTab, () => {
  query.pageNo = 1
  void load()
})

onMounted(() => {
  void load()
})

function openRow(row: DocReviewTask) {
  router.push({ name: 'document-review-detail', params: { reviewId: String(row.id) } })
}
</script>

<template>
  <div class="doc-review-list">
    <div class="list-toolbar">
      <div class="segmented" role="tablist">
        <button
          type="button"
          role="tab"
          :aria-selected="activeTab === 'todo'"
          :class="{ active: activeTab === 'todo' }"
          @click="activeTab = 'todo'"
        >
          待审核
        </button>
        <button
          type="button"
          role="tab"
          :aria-selected="activeTab === 'history'"
          :class="{ active: activeTab === 'history' }"
          @click="activeTab = 'history'"
        >
          审核历史
        </button>
      </div>
    </div>

    <div class="search-bar">
      <el-input
        v-model="query.reviewNo"
        clearable
        placeholder="审核编号"
        style="width: 200px"
        @keyup.enter="onSearch"
      />
      <el-input
        v-model="query.documentTitle"
        clearable
        placeholder="文档标题"
        style="width: 220px"
        @keyup.enter="onSearch"
      />
      <el-button type="primary" @click="onSearch">查询</el-button>
      <el-button @click="onReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" stripe empty-text="暂无数据">
      <el-table-column prop="reviewNo" label="审核编号" min-width="140" />
      <el-table-column prop="documentTitle" label="文档标题" min-width="180" show-overflow-tooltip />
      <el-table-column prop="docType" label="类型" width="110">
        <template #default="{ row }">{{ labelDocType(row.docType) }}</template>
      </el-table-column>
      <el-table-column prop="submitterName" label="提交人" width="120">
        <template #default="{ row }">{{ row.submitterName || '-' }}</template>
      </el-table-column>
      <el-table-column v-if="activeTab === 'history'" label="结果" width="110">
        <template #default="{ row }">
          <el-tag :type="statusTone(row.status)" effect="plain">
            {{ labelTaskStatus(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column
        :label="activeTab === 'todo' ? '提交时间' : '完成时间'"
        min-width="170"
      >
        <template #default="{ row }">
          {{ formatTime(activeTab === 'todo' ? row.submitTime : row.finishTime) }}
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openRow(row)">
            {{ activeTab === 'todo' ? '审核' : '查看' }}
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
        @size-change="() => { query.pageNo = 1; load() }"
      />
    </div>
  </div>
</template>
