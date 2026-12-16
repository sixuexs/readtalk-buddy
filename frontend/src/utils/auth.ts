/**
 * 登录态（纯前端）。
 *
 * 当前版本不接后端：账号密码不做真实校验，登录成功只把用户信息写入本地存储，
 * 用于页面展示与「退出登录」流程闭环。后续接入后端时，只需把 login.vue 里的
 * mockLogin() 换成真实接口调用，本文件的读写接口可保持不变。
 */

export interface AuthUser {
  /** 登录账号（手机号 / 用户名） */
  account: string
  /** 展示昵称 */
  nickname: string
  /** emoji 头像 */
  avatar: string
  /** 登录方式：password | code | wechat | guest */
  method: string
  /** 登录时间戳 */
  loginAt: number
}

const STORAGE_KEY = 'readtalk_auth_user'

/** 读取本地登录态；无登录态或数据损坏时返回 null */
export function getAuthUser(): AuthUser | null {
  try {
    const raw = uni.getStorageSync(STORAGE_KEY)
    if (!raw) return null
    const user = typeof raw === 'string' ? (JSON.parse(raw) as AuthUser) : (raw as AuthUser)
    return user && user.account ? user : null
  } catch {
    return null
  }
}

/** 是否已登录 */
export function isLoggedIn(): boolean {
  return !!getAuthUser()
}

/** 写入登录态 */
export function saveAuthUser(user: AuthUser): void {
  uni.setStorageSync(STORAGE_KEY, JSON.stringify(user))
}

/** 清除登录态 */
export function clearAuthUser(): void {
  uni.removeStorageSync(STORAGE_KEY)
}

/** 手机号脱敏：138****8888 */
export function maskAccount(account: string): string {
  if (!account) return ''
  if (/^\d{11}$/.test(account)) {
    return `${account.slice(0, 3)}****${account.slice(7)}`
  }
  if (account.length > 4) {
    return `${account.slice(0, 2)}***${account.slice(-2)}`
  }
  return account
}
