import { getJson, postJson, putJson } from './http'
import type { CaptchaPayload, LoginForm, LoginResponse, LoginUser, RegisterForm } from '@/types/auth'

export function fetchCaptcha() {
  return getJson<CaptchaPayload>('/auth/captcha')
}

export function login(data: LoginForm) {
  return postJson<LoginResponse>('/auth/login', data)
}

export function register(data: RegisterForm) {
  return postJson<LoginResponse>('/auth/register', data)
}

export function refresh(refreshToken: string) {
  return postJson<LoginResponse>('/auth/refresh', { refreshToken })
}

export function logout(refreshToken: string, accessToken?: string) {
  return postJson<void>('/auth/logout', { refreshToken, accessToken })
}

export function getCurrentUser() {
  return getJson<LoginUser>('/system/auth/me')
}

export interface ProfileUpdatePayload {
  nickname?: string
  phone?: string
  email?: string
  avatarFileId?: number | null
  updateAvatar?: boolean
}

export function updateProfile(data: ProfileUpdatePayload) {
  return putJson<LoginUser>('/system/auth/me', data)
}