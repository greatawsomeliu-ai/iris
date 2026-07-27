import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { usePermission } from '@/composables/usePermission'
import LoginView from '@/views/LoginView.vue'
import LayoutView from '@/views/LayoutView.vue'
import DashboardView from '@/views/modules/DashboardView.vue'
import DocumentLayout from '@/views/modules/document/DocumentLayout.vue'
import DocumentReviewListView from '@/views/modules/document/DocumentReviewListView.vue'
import DocumentReviewDetailView from '@/views/modules/document/DocumentReviewDetailView.vue'
import DocumentCreateView from '@/views/modules/document/DocumentCreateView.vue'
import DocumentManageView from '@/views/modules/document/DocumentManageView.vue'
import DocumentAdminView from '@/views/modules/document/DocumentAdminView.vue'
import TicketLayout from '@/views/modules/ticket/TicketLayout.vue'
import TicketCreateView from '@/views/modules/ticket/TicketCreateView.vue'
import TicketManageView from '@/views/modules/ticket/TicketManageView.vue'
import TicketAdminView from '@/views/modules/ticket/TicketAdminView.vue'
import TicketReviewListView from '@/views/modules/ticket/TicketReviewListView.vue'
import TicketReviewDetailView from '@/views/modules/ticket/TicketReviewDetailView.vue'
import AgentModuleView from '@/views/modules/AgentModuleView.vue'
import FileManageView from '@/views/modules/file/FileManageView.vue'
import UserLayout from '@/views/modules/user/UserLayout.vue'
import UserManageView from '@/views/modules/user/UserManageView.vue'
import UserProfileView from '@/views/modules/user/UserProfileView.vue'
import PermissionManageView from '@/views/modules/user/PermissionManageView.vue'
import RoleManageView from '@/views/modules/user/RoleManageView.vue'
import NotFoundView from '@/views/NotFoundView.vue'

const notFoundRedirect = { name: 'not-found' as const }

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true, title: '登录' },
    },
    {
      path: '/404',
      name: 'not-found',
      component: NotFoundView,
      meta: { public: true, title: '页面不存在' },
    },
    {
      path: '/',
      component: LayoutView,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'dashboard',
          component: DashboardView,
          meta: { title: '工作台' },
        },
        {
          path: 'agent',
          name: 'agent-chat',
          component: AgentModuleView,
          meta: { title: '文档助手' },
        },
        {
          path: 'document',
          component: DocumentLayout,
          meta: { title: '文档' },
          children: [
            { path: '', redirect: { name: 'document-create' } },
            {
              path: 'create',
              name: 'document-create',
              component: DocumentCreateView,
              meta: { title: '创建文档' },
            },
            {
              path: 'manage',
              name: 'document-manage',
              component: DocumentManageView,
              meta: { title: '我的文档' },
            },
            {
              path: 'admin',
              name: 'document-admin',
              component: DocumentAdminView,
              meta: { title: '文档管理', requiresAdmin: true },
            },
            {
              path: 'review',
              name: 'document-review',
              component: DocumentReviewListView,
              meta: { title: '文档审核', permission: 'document:review' },
            },
            {
              path: 'review/:reviewId',
              name: 'document-review-detail',
              component: DocumentReviewDetailView,
              meta: { title: '文档审核', permission: 'document:review' },
            },
            { path: ':pathMatch(.*)*', redirect: notFoundRedirect },
          ],
        },
        {
          path: 'ticket',
          component: TicketLayout,
          meta: { title: '工单' },
          children: [
            { path: '', redirect: { name: 'ticket-create' } },
            {
              path: 'create',
              name: 'ticket-create',
              component: TicketCreateView,
              meta: { title: '创建工单' },
            },
            {
              path: 'manage',
              name: 'ticket-manage',
              component: TicketManageView,
              meta: { title: '我的工单' },
            },
            {
              path: 'admin',
              name: 'ticket-admin',
              component: TicketAdminView,
              meta: { title: '工单管理', requiresAdmin: true },
            },
            {
              path: 'review',
              name: 'ticket-review',
              component: TicketReviewListView,
              meta: { title: '工单审核', permission: 'ticket:review' },
            },
            {
              path: 'review/:reviewId',
              name: 'ticket-review-detail',
              component: TicketReviewDetailView,
              meta: { title: '工单审核', permission: 'ticket:review' },
            },
            { path: ':pathMatch(.*)*', redirect: notFoundRedirect },
          ],
        },
        {
          path: 'file',
          name: 'file-manage',
          component: FileManageView,
          meta: { title: '文件', requiresAdmin: true },
        },
        {
          path: 'user',
          component: UserLayout,
          meta: { title: '用户' },
          children: [
            { path: '', redirect: { name: 'user-permission' } },
            {
              path: 'profile',
              name: 'user-profile',
              component: UserProfileView,
              meta: { title: '个人资料' },
            },
            {
              path: 'permission',
              name: 'user-permission',
              component: PermissionManageView,
              meta: { title: '权限管理', requiresAdmin: true },
            },
            {
              path: 'role',
              name: 'user-role',
              component: RoleManageView,
              meta: { title: '角色管理', requiresAdmin: true },
            },
            {
              path: 'manage',
              name: 'user-manage',
              component: UserManageView,
              meta: { title: '用户管理', requiresAdmin: true },
            },
            { path: ':pathMatch(.*)*', redirect: notFoundRedirect },
          ],
        },
        {
          path: 'review',
          redirect: { name: 'ticket-create' },
        },
        { path: ':pathMatch(.*)*', redirect: notFoundRedirect },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: notFoundRedirect,
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    if (to.name === 'login' && auth.isLoggedIn) return { name: 'dashboard' }
    return true
  }
  const needsAuth = to.matched.some((r) => r.meta.requiresAuth)
  if (needsAuth && !auth.isLoggedIn) return { name: 'login' }

  if (auth.isLoggedIn) {
    if (!auth.user) {
      try {
        await auth.hydrate()
      } catch {
        return { name: 'login' }
      }
    }
    const { isAdmin, hasPermission } = usePermission()
    const needsAdmin = to.matched.some((r) => r.meta.requiresAdmin)
    if (needsAdmin && !isAdmin.value) return { name: 'dashboard' }
    const permission = [...to.matched]
      .reverse()
      .find((r) => typeof r.meta.permission === 'string')?.meta.permission as string | undefined
    if (permission && !hasPermission(permission)) return { name: 'dashboard' }
  }
  return true
})

export default router
