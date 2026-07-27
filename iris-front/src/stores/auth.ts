import { defineStore } from 'pinia'
import type { LoginForm, LoginUser, RegisterForm, TokenPair } from '@/types/auth'
import {
  getCurrentUser,
  login as loginApi,
  logout as logoutApi,
  register as registerApi,
} from '@/api/auth'

function readTokenPair(): TokenPair | null {
  const accessToken = localStorage.getItem('iris_access_token')
  const refreshToken = localStorage.getItem('iris_refresh_token')
  if (!accessToken || !refreshToken) return null
  return {
    accessToken,
    refreshToken,
    expireAt: Number(localStorage.getItem('iris_expire_at') || 0),
  }
}

interface AuthState {
  tokenPair: TokenPair | null
  user: LoginUser | null
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    tokenPair: readTokenPair(),
    user: null,
  }),
  getters: {
    isLoggedIn: (state) =>
      Boolean(state.tokenPair?.accessToken || localStorage.getItem('iris_access_token')),
  },
  actions: {
    async applySession(res: { tokenPair: TokenPair; userId: number; username: string }) {
      this.tokenPair = res.tokenPair
      localStorage.setItem('iris_access_token', res.tokenPair.accessToken)
      localStorage.setItem('iris_refresh_token', res.tokenPair.refreshToken)
      localStorage.setItem('iris_expire_at', String(res.tokenPair.expireAt || 0))
      this.user = await getCurrentUser().catch(() => ({
        userId: res.userId,
        username: res.username,
        nickname: res.username,
        roles: [],
        permissions: [],
      }))
    },
    async login(form: LoginForm) {
      const res = await loginApi(form)
      await this.applySession(res)
    },
    async register(form: RegisterForm) {
      const res = await registerApi(form)
      await this.applySession(res)
    },
    async hydrate() {
      if (!this.isLoggedIn) return
      if (!this.tokenPair) {
        this.tokenPair = readTokenPair()
      }
      try {
        this.user = await getCurrentUser()
      } catch {
        await this.clearSession()
      }
    },
    async logout() {
      const refreshToken = localStorage.getItem('iris_refresh_token') || ''
      const accessToken = localStorage.getItem('iris_access_token') || undefined
      try {
        if (refreshToken) {
          await logoutApi(refreshToken, accessToken)
        }
      } finally {
        await this.clearSession()
      }
    },
    async clearSession() {
      this.tokenPair = null
      this.user = null
      localStorage.removeItem('iris_access_token')
      localStorage.removeItem('iris_refresh_token')
      localStorage.removeItem('iris_expire_at')
    },
  },
})
