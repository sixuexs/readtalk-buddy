import type { AuthLoginData } from '@/utils/auth'
import { request } from '@/utils/request'

/** 后端错误体：{ code: 4xx, data: { message } } */
export interface AuthErrorData {
  message: string
}

/** /api/auth/login|register 响应：code=0 为成功，否则 data 为错误信息 */
export interface AuthResultRes {
  code: number
  data: AuthLoginData | AuthErrorData
}

/** 判断响应 data 是否为成功登录数据 */
export function isAuthLoginData(data: unknown): data is AuthLoginData {
  return !!data && typeof data === 'object' && typeof (data as AuthLoginData).token === 'string'
}

/** 从错误响应中提取提示文案 */
export function authErrorOf(res: AuthResultRes, fallback: string): string {
  const data = res.data as AuthErrorData | undefined
  return data && typeof data.message === 'string' && data.message ? data.message : fallback
}

/** POST /api/auth/login — 账号密码登录（不附带 token，401 不触发会话过期跳转） */
export function loginApi(username: string, password: string): Promise<AuthResultRes> {
  return request<AuthResultRes>({
    url: '/api/auth/login',
    method: 'POST',
    data: { username, password },
    auth: false,
  })
}

/** POST /api/auth/register — 注册并自动登录（不附带 token） */
export function registerApi(username: string, password: string, nickname?: string): Promise<AuthResultRes> {
  return request<AuthResultRes>({
    url: '/api/auth/register',
    method: 'POST',
    data: { username, password, nickname: nickname || '' },
    auth: false,
  })
}

/** POST /api/auth/logout — 服务端吊销当前用户全部 token（tokenVersion 自增） */
export function logoutApi(): Promise<{ code: number; data: { loggedOut: boolean } | AuthErrorData }> {
  return request({
    url: '/api/auth/logout',
    method: 'POST',
  })
}
