import type { Router } from 'vue-router'
import { ElMessage } from 'element-plus'

const AUTH_BIZ_CODES = new Set([40101, 40102])
const AUTH_MSG_RE =
  /未登录|登录失效|登陆失效|登录过期|登陆过期|请重新登录|请先登录|token\s*无效|token\s*过期|令牌无效|令牌过期|认证失败|鉴权失败|unauthorized|jwt/i

let handling = false
let routerRef: Router | null = null

export function bindAuthRouter(router: Router) {
  routerRef = router
}

export function isAuthFailure(input: {
  httpStatus?: number
  bizCode?: number
  message?: string
  path?: string
}): boolean {
  const path = input.path || ''
  if (path.includes('/auth/login') || path.includes('/auth/refresh')) {
    return false
  }
  if (input.httpStatus === 401) {
    return true
  }
  if (input.bizCode != null && AUTH_BIZ_CODES.has(input.bizCode)) {
    return true
  }
  const message = input.message || ''
  return AUTH_MSG_RE.test(message)
}

/** Clear local session and jump to login. Safe to call repeatedly. */
export async function forceLogoutToLogin(reason?: string) {
  if (handling) return
  handling = true
  try {
    const { useAuthStore } = await import('@/stores/auth')
    await useAuthStore().clearSession()

    const tip = reason && AUTH_MSG_RE.test(reason) ? reason : '请重新登录'
    ElMessage.warning(tip)

    const router = routerRef || (await import('@/router')).default
    const current = router.currentRoute.value
    if (current.name === 'login') return

    await router.replace({
      name: 'login',
      query: {
        redirect: current.fullPath && current.fullPath !== '/login' ? current.fullPath : undefined,
      },
    })
  } finally {
    // Allow a later failure after user logs in again.
    window.setTimeout(() => {
      handling = false
    }, 800)
  }
}

export async function handleAuthFailureIfNeeded(input: {
  httpStatus?: number
  bizCode?: number
  message?: string
  path?: string
}): Promise<boolean> {
  if (!isAuthFailure(input)) return false
  await forceLogoutToLogin(input.message)
  return true
}