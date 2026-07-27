<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listTicketLogs, pageAdminTickets } from '@/api/review'
import { usePermission } from '@/composables/usePermission'
import type { TicketItem, TicketLog } from '@/types/biz'
import {
  TICKET_STATUS_FILTERS,
  formatTime,
  labelReviewAction,
  labelTicketStatus,
  statusTone,
} from '@/utils/format'
import TicketReviewDialog from '@/views/modules/ticket/TicketReviewDialog.vue'

const { isAdmin } = usePermission()

const loading = ref(false)
const rows = ref<TicketItem[]>([])
const total = ref(0)
const logs = ref<TicketLog[]>([])
const logTicketId = ref<number | null>(null)
const viewVisible = ref(false)
const viewTicketId = ref<number | null>(null)

const query = reactive({
  ticketNo: '',
  title: '',
  status: '',
  applicantName: '',
  pageNo: 1,
  pageSize: 10,
})

const statusOptions = TICKET_STATUS_FILTERS.filter(
  (item) => item.value && item.value !== 'CLOSED',
)

async function load() {
  if (!isAdmin.value) {
    rows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const page = await pageAdminTickets({
      pageNo: query.pageNo,
      pageSize: query.pageSize,
      ticketNo: query.ticketNo.trim() || undefined,
      title: query.title.trim() || undefined,
      status: query.status || undefined,
      applicantName: query.applicantName.trim() || undefined,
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
  query.ticketNo = ''
  query.title = ''
  query.status = ''
  query.applicantName = ''
  query.pageNo = 1
  void load()
}

function openView(ticket: TicketItem) {
  viewTicketId.value = ticket.id
  viewVisible.value = true
}

async function showLogs(ticket: TicketItem) {
  try {
    logTicketId.value = ticket.id
    logs.value = await listTicketLogs(ticket.id)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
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
          <strong>工单管理</strong>
          <span class="muted">查询全部工单（仅管理员）</span>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.ticketNo"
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
          v-model="query.applicantName"
          clearable
          placeholder="申请人"
          style="width: 140px"
          @keyup.enter="onSearch"
        />
        <el-select v-model="query.status" clearable placeholder="状态" style="width: 140px">
          <el-option
            v-for="item in statusOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无工单">
        <el-table-column prop="ticketNo" label="编号" min-width="140" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="applicantName" label="申请人" width="120" show-overflow-tooltip />
        <el-table-column prop="priority" label="优先级" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="plain">
              {{ labelTicketStatus(row.status) }}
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

    <TicketReviewDialog
      v-model="viewVisible"
      :ticket-id="viewTicketId"
      force-readonly
    />

    <el-drawer
      :model-value="!!logTicketId"
      title="工单日志"
      size="420px"
      @close="logTicketId = null"
    >
      <el-timeline v-if="logs.length">
        <el-timeline-item
          v-for="item in logs"
          :key="item.id"
          :timestamp="formatTime(item.createTime)"
        >
          <strong>{{ labelReviewAction(item.action) }}</strong>
          <p>{{ item.operatorName || item.operatorId }} · {{ item.remark || '无备注' }}</p>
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
</style>
