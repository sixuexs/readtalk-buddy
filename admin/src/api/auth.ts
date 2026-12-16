import { api } from './http'
import type { LoginResult } from '@/types/auth'

export function login(username: string, password: string) {
  return api.post<LoginResult>('/auth/login', { username, password })
}

export function me() {
  return api.get<{ username: string }>('/auth/me')
}

export function changePassword(oldPassword: string, newPassword: string) {
  return api.post<{ changed: boolean }>('/auth/password', { oldPassword, newPassword })
}
