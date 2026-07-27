<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useWorkspaceCrumbTail } from '@/composables/useWorkspaceCrumb'
import { usePermission } from '@/composables/usePermission'
import { useAuthStore } from '@/stores/auth'
import { getFileDetail } from '@/api/file'
import {
  ChatDotRound,
  Checked,
  CirclePlus,
  Document,
  DocumentAdd,
  FolderOpened,
  Management,
  Monitor,
  Paperclip,
  Tickets,
  User,
  Key,
} from '@element-plus/icons-vue'

const auth = useAuthStore()
const { isAdmin, hasPermission } = usePermission()
const route = useRoute()
const router = useRouter()
const crumbTail = useWorkspaceCrumbTail()
const avatarUrl = ref('')

const canDocumentReview = computed(() => hasPermission('document:review'))
const canTicketReview = computed(() => hasPermission('ticket:review'))

const username = computed(() => auth.user?.nickname || auth.user?.username || '用户')
const avatarLetter = computed(() => username.value.slice(0, 1).toUpperCase())

const pageTitle = computed(() => String(route.meta.title || '工作台'))

const crumbText = computed(() => {
  if (crumbTail.value) return `IRIS / ${pageTitle.value} / ${crumbTail.value}`
  return `IRIS / ${pageTitle.value}`
})

const active = computed(() => {
  const path = route.path
  if (path.startsWith('/agent')) return '/agent'
  if (path.startsWith('/file')) return '/file'
  if (path.startsWith('/user/profile')) return '/user/profile'
  if (path.startsWith('/user/permission')) return '/user/permission'
  if (path.startsWith('/user/role')) return '/user/role'
  if (path.startsWith('/user/manage')) return '/user/manage'
  if (path.startsWith('/document/review')) return '/document/review'
  if (path.startsWith('/document/admin')) return '/document/admin'
  if (path.startsWith('/document/manage')) return '/document/manage'
  if (path.startsWith('/document/create')) return '/document/create'
  if (path.startsWith('/ticket/review')) return '/ticket/review'
  if (path.startsWith('/ticket/admin')) return '/ticket/admin'
  if (path.startsWith('/ticket/manage')) return '/ticket/manage'
  if (path.startsWith('/ticket/create')) return '/ticket/create'
  return '/'
})

const opened = computed(() => {
  const keys: string[] = []
  if (route.path.startsWith('/document')) keys.push('document')
  if (route.path.startsWith('/ticket')) keys.push('ticket')
  if (route.path.startsWith('/user')) keys.push('user')
  return keys
})

const openedKey = computed(() => opened.value.join('-') || 'none')

watch(
  () => auth.user?.avatarFileId,
  async (fileId) => {
    if (!fileId) {
      avatarUrl.value = ''
      return
    }
    try {
      const detail = await getFileDetail(fileId)
      avatarUrl.value = detail.accessUrl || ''
    } catch {
      avatarUrl.value = ''
    }
  },
  { immediate: true },
)

function goProfile() {
  void router.push({ name: 'user-profile' })
}

async function onLogout() {
  await auth.logout()
  await router.push('/login')
}
</script>

<template>
  <div class="app-shell">
    <aside class="rail">
      <div class="brand">
        <img class="brand-mark" src="/logo.png" width="42" height="42" alt="iris" />
        <div>
          <strong>IRIS</strong>
          <p>智能文档审核</p>
        </div>
      </div>

      <el-menu
        class="rail-menu"
        :default-active="active"
        :default-openeds="opened"
        :key="openedKey"
        router
      >
        <el-menu-item index="/">
          <el-icon><Monitor /></el-icon>
          <span>工作台</span>
        </el-menu-item>

        <el-menu-item index="/agent">
          <el-icon><ChatDotRound /></el-icon>
          <span>文档助手</span>
        </el-menu-item>

        <el-sub-menu index="document">
          <template #title>
            <el-icon><Document /></el-icon>
            <span>文档</span>
          </template>
          <el-menu-item index="/document/create">
            <el-icon><DocumentAdd /></el-icon>
            <span>创建文档</span>
          </el-menu-item>
          <el-menu-item index="/document/manage">
            <el-icon><FolderOpened /></el-icon>
            <span>我的文档</span>
          </el-menu-item>
          <el-menu-item v-if="isAdmin" index="/document/admin">
            <el-icon><Management /></el-icon>
            <span>文档管理</span>
          </el-menu-item>
          <el-menu-item v-if="canDocumentReview" index="/document/review">
            <el-icon><Checked /></el-icon>
            <span>文档审核</span>
          </el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="ticket">
          <template #title>
            <el-icon><Tickets /></el-icon>
            <span>工单</span>
          </template>
          <el-menu-item index="/ticket/create">
            <el-icon><CirclePlus /></el-icon>
            <span>创建工单</span>
          </el-menu-item>
          <el-menu-item index="/ticket/manage">
            <el-icon><FolderOpened /></el-icon>
            <span>我的工单</span>
          </el-menu-item>
          <el-menu-item v-if="isAdmin" index="/ticket/admin">
            <el-icon><Management /></el-icon>
            <span>工单管理</span>
          </el-menu-item>
          <el-menu-item v-if="canTicketReview" index="/ticket/review">
            <el-icon><Checked /></el-icon>
            <span>工单审核</span>
          </el-menu-item>
        </el-sub-menu>

        <el-menu-item v-if="isAdmin" index="/file">
          <el-icon><Paperclip /></el-icon>
          <span>文件</span>
        </el-menu-item>

        <el-sub-menu v-if="isAdmin" index="user">
          <template #title>
            <el-icon><User /></el-icon>
            <span>用户</span>
          </template>
          <el-menu-item index="/user/permission">
            <el-icon><Key /></el-icon>
            <span>权限管理</span>
          </el-menu-item>
          <el-menu-item index="/user/role">
            <el-icon><User /></el-icon>
            <span>角色管理</span>
          </el-menu-item>
          <el-menu-item index="/user/manage">
            <el-icon><User /></el-icon>
            <span>用户管理</span>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </aside>

    <div class="workspace">
      <header class="topbar" :class="{ 'topbar--agent': route.path.startsWith('/agent') }">
        <div>
          <p class="crumb">{{ crumbText }}</p>
          <h1>{{ pageTitle }}</h1>
        </div>
        <div class="topbar-actions">
          <el-dropdown>
            <button class="user-chip" type="button">
              <img v-if="avatarUrl" class="avatar avatar-img" :src="avatarUrl" alt="" />
              <span v-else class="avatar">{{ avatarLetter }}</span>
              <span>{{ username }}</span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="goProfile">个人资料</el-dropdown-item>
                <el-dropdown-item divided @click="onLogout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main
        class="content"
        :class="{
          'content--flush': route.path.startsWith('/agent') || route.name === 'ticket-review-detail',
          'content--agent': route.path.startsWith('/agent'),
        }"
      >
        <RouterView />
      </main>
    </div>
  </div>
</template>