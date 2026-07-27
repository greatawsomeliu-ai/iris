<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listTicketTodo, pageTicketReviewHistory } from '@/api/review'
import type { TicketReviewTask } from '@/types/biz'
import { formatTime, labelTaskStatus, statusTone } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const activeTab = ref<'todo' | 'history'>('todo')
const loading = ref(false)
const rows = ref<TicketReviewTask[]>([])
const total = ref(0)

const query = reactive({
  reviewNo: '',
  ticketTitle: '',
  pageNo: 1,
  pageSize: 10,
})

function stageAction(row: TicketReviewTask) {
  if (row.status === 'SECOND_PENDING') return '复审'
  return '初审'
}

async function load() {
  loading.value = true
  try {
    if (activeTab.value === 'todo') {
      rows.value = await listTicketTodo()
      total.value = rows.value.length
      return
    }
    const page = await pageTicketReviewHistory({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      reviewNo: query.reviewNo.trim() || undefined,
      ticketTitle: query.ticketTitle.trim() || undefined,
    })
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
  query.ticketTitle = ''
  query.pageNo = 1
  void load()
}

function openRow(row: TicketReviewTask) {
  void router.push({
    name: 'ticket-review-detail',
    params: { reviewId: String(row.id) },
  })
}

watch(activeTab, () => {
  query.pageNo = 1
  void load()
})

onMounted(async () => {
  const raw = route.query.reviewId
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  if (Number.isFinite(id) && id > 0) {
    await router.replace({
      name: 'ticket-review-detail',
      params: { reviewId: String(id) },
    })
    return
  }
  await load()
})
</script>

<template>
  <div class="ticket-review-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>{{ activeTab === 'todo' ? '待我审核' : '审核历史' }}</strong>
          <p class="muted">
            {{
              activeTab === 'todo'
                ? 'AI 初审通过后进复审；超时约 2 分钟可人工初审'
                : '仅展示当前账号已处理过的审核单（通过/驳回）'
            }}
          </p>
        </div>
        <el-button text type="primary" @click="load">刷新</el-button>
      </header>

      <div class="list-toolbar">
        <div class="segmented" role="tablist">
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'todo'"
            :class="{ active: activeTab === 'todo' }"
            @click="activeTab = 'todo'"
          >
            待我审核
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

      <div v-if="activeTab === 'history'" class="search-bar">
        <el-input
          v-model="query.reviewNo"
          clearable
          placeholder="审核编号"
          style="width: 200px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.ticketTitle"
          clearable
          placeholder="工单标题"
          style="width: 220px"
          @keyup.enter="onSearch"
        />
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe :empty-text="activeTab === 'todo' ? '暂无待办' : '暂无历史'">
        <el-table-column prop="ticketNo" label="工单编号" min-width="140">
          <template #default="{ row }">{{ row.ticketNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="ticketTitle" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="submitterName" label="发起人" width="120" />
        <el-table-column
          v-if="activeTab === 'todo'"
          label="当前步骤"
          width="110"
        >
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="plain">
              {{ labelTaskStatus(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column
          v-else
          label="结果"
          width="110"
        >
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
              {{ activeTab === 'todo' ? stageAction(row) : '查看' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="activeTab === 'history'" class="pager-row">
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
    </section>
  </div>
</template>
