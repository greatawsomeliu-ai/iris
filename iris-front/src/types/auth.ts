export interface LoginForm {
  username: string
  password: string
  captchaId: string
  captchaCode: string
}

export interface RegisterForm {
  username: string
  password: string
  email: string
  nickname?: string
  captchaId: string
  captchaCode: string
}

export interface CaptchaPayload {
  captchaId: string
  imageBase64: string
}

export interface LoginUser {
  userId: number
  username: string
  nickname: string
  avatarFileId?: number | null
  phone?: string | null
  email?: string | null
  roles: string[]
  permissions: string[]
}

export interface TokenPair {
  accessToken: string
  refreshToken: string
  expireAt: number
}

export interface LoginResponse {
  tokenPair: TokenPair
  userId: number
  username: string
}

export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}