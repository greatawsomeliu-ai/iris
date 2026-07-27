<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  cancelTicket,
  listMyTickets,
  listTicketLogs,
  submitTicket,
} from '@/api/review'
import type { TicketItem, TicketLog } from '@/types/biz'
import {
  TICKET_STATUS_FILTERS,
  formatTime,
  labelReviewAction,
  labelTicketStatus,
  statusTone,
} from '@/utils/format'
import TicketReviewDialog from '@/views/modules/ticket/TicketReviewDialog.vue'

const router = useRouter()
const loading = ref(false)
const tickets = ref<TicketItem[]>([])
const logs = ref<TicketLog[]>([])
const logTicketId = ref<number | null>(null)
const viewVisible = ref(false)
const viewTicketId = ref<number | null>(null)

const query = reactive({
  ticketNo: '',
  title: '',
  status: '',
})

const statusOptions = TICKET_STATUS_FILTERS.filter(
  (item) => item.value && item.value !== 'CLOSED' && item.value !== 'APPROVED',
)

const filteredTickets = computed(() => {
  const ticketNo = query.ticketNo.trim().toLowerCase()
  const title = query.title.trim().toLowerCase()
  return tickets.value.filter((item) => {
    if (query.status) {
      if (query.status === 'ARCHIVED') {
        if (item.status !== 'ARCHIVED' && item.status !== 'CLOSED') return false
      } else if (item.status !== query.status) {
        return false
      }
    }
    if (ticketNo && !item.ticketNo?.toLowerCase().includes(ticketNo)) return false
    if (title && !item.title?.toLowerCase().includes(title)) return false
    return true
  })
})

async function loadMine() {
  loading.value = true
  try {
    tickets.value = await listMyTickets()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onSearch() {
  void loadMine()
}

function onReset() {
  query.ticketNo = ''
  query.title = ''
  query.status = ''
  void loadMine()
}

onMounted(() => {
  void loadMine()
})

async function runAction(action: () => Promise<unknown>, ok: string) {
  try {
    await action()
    ElMessage.success(ok)
    await loadMine()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '操作失败')
  }
}

async function showLogs(ticket: TicketItem) {
  try {
    logTicketId.value = ticket.id
    logs.value = await listTicketLogs(ticket.id)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  }
}

function openView(ticket: TicketItem) {
  viewTicketId.value = ticket.id
  viewVisible.value = true
}

function goCreate() {
  router.push({ name: 'ticket-create' })
}
</script>

<template>
  <div class="ticket-manage-page">
    <section class="panel-block">
      <header class="panel-head">
        <div>
          <strong>我的工单</strong>
          <p class="muted">提交、撤回工单；复审通过后自动归档</p>
        </div>
        <div class="panel-actions">
          <el-button type="primary" @click="goCreate">创建工单</el-button>
        </div>
      </header>

      <div class="search-bar">
        <el-input
          v-model="query.ticketNo"
          clearable
          placeholder="编号"
          style="width: 200px"
          @keyup.enter="onSearch"
        />
        <el-input
          v-model="query.title"
          clearable
          placeholder="标题"
          style="width: 220px"
          @keyup.enter="onSearch"
        />
        <el-select
          v-model="query.status"
          clearable
          placeholder="状态"
          style="width: 160px"
        >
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

      <el-table v-loading="loading" :data="filteredTickets" stripe empty-text="暂无工单">
        <el-table-column prop="ticketNo" label="编号" min-width="140" />
        <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="priority" label="优先级" width="90" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTone(row.status)" effect="plain">
              {{ labelTicketStatus(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.updateTime || row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openView(row)">查看</el-button>
            <el-button
              v-if="row.status === 'DRAFT' || row.status === 'REJECTED'"
              link
              type="primary"
              @click="runAction(() => submitTicket(row.id), '已提交')"
            >
              提交
            </el-button>
            <el-button
              v-if="row.status === 'IN_REVIEW'"
              link
              type="warning"
              @click="runAction(() => cancelTicket(row.id), '已撤回')"
            >
              撤回
            </el-button>
            <el-button link @click="showLogs(row)">日志</el-button>
          </template>
        </el-table-column>
      </el-table>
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