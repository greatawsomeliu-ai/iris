<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { usePermission } from '@/composables/usePermission'
import { listMyDocuments, pageDocumentTodo } from '@/api/document'
import { listMyTickets, listTicketTodo } from '@/api/review'

const auth = useAuthStore()
const { hasPermission, isAdmin } = usePermission()
const router = useRouter()
const username = computed(() => auth.user?.nickname || auth.user?.username || '用户')
const canDocumentReview = computed(() => hasPermission('document:review'))
const canTicketReview = computed(() => hasPermission('ticket:review'))

const stats = ref({
  docs: 0,
  docTodo: 0,
  tickets: 0,
  ticketTodo: 0,
})

onMounted(async () => {
  const [docs, docTodoPage, tickets, ticketTodo] = await Promise.all([
    listMyDocuments().catch(() => []),
    canDocumentReview.value
      ? pageDocumentTodo({ pageNo: 1, pageSize: 1 }).catch(() => ({ total: 0 }))
      : Promise.resolve({ total: 0 }),
    listMyTickets().catch(() => []),
    canTicketReview.value
      ? listTicketTodo().catch(() => [])
      : Promise.resolve([]),
  ])
  stats.value = {
    docs: docs.length,
    docTodo: docTodoPage.total || 0,
    tickets: tickets.length,
    ticketTodo: ticketTodo.length,
  }
})

const allShortcuts = [
  { title: '文档助手', desc: '对话创建、提交与查询文档', path: '/agent', tone: 'a' },
  { title: '创建文档', desc: '上传附件并新建文档', path: '/document/create', tone: 'a' },
  { title: '我的文档', desc: '查看并提交我的文档', path: '/document/manage', tone: 'a' },
  {
    title: '文档管理',
    desc: '查询全部文档',
    path: '/document/admin',
    tone: 'a',
    adminOnly: true,
  },
  {
    title: '文档审核',
    desc: '处理文档审核待办',
    path: '/document/review',
    tone: 'a',
    permission: 'document:review',
  },
  { title: '创建工单', desc: '新建业务工单', path: '/ticket/create', tone: 'b' },
  { title: '我的工单', desc: '查看并提交我的工单', path: '/ticket/manage', tone: 'b' },
  {
    title: '工单管理',
    desc: '查询全部工单',
    path: '/ticket/admin',
    tone: 'b',
    adminOnly: true,
  },
  {
    title: '工单审核',
    desc: '处理工单审核待办',
    path: '/ticket/review',
    tone: 'b',
    permission: 'ticket:review',
  },
]

const shortcuts = computed(() =>
  allShortcuts.filter((item) => {
    if (item.adminOnly && !isAdmin.value) return false
    if (item.permission && !hasPermission(item.permission)) return false
    return true
  }),
)
</script>

<template>
  <div class="module-page">
    <section class="hero-welcome">
      <div>
        <p class="eyebrow">工作台</p>
        <h2>你好，{{ username }}</h2>
        <p>从这里进入文档与工单流程，统一经 Gateway 的 /iris 前缀转发。</p>
      </div>
      <div class="role-pill">
        {{ auth.user?.roles?.join(' · ') || '已登录' }}
      </div>
    </section>

    <section class="metric-row">
      <article class="metric">
        <p>我的文档</p>
        <strong>{{ stats.docs }}</strong>
      </article>
      <article v-if="canDocumentReview" class="metric">
        <p>文档待审</p>
        <strong>{{ stats.docTodo }}</strong>
      </article>
      <article class="metric">
        <p>我的工单</p>
        <strong>{{ stats.tickets }}</strong>
      </article>
      <article v-if="canTicketReview" class="metric">
        <p>工单待审</p>
        <strong>{{ stats.ticketTodo }}</strong>
      </article>
    </section>

    <section class="shortcut-row">
      <button
        v-for="item in shortcuts"
        :key="item.path"
        class="shortcut"
        :class="`tone-${item.tone}`"
        type="button"
        @click="router.push(item.path)"
      >
        <h3>{{ item.title }}</h3>
        <p>{{ item.desc }}</p>
        <span>进入 →</span>
      </button>
    </section>
  </div>
</template>