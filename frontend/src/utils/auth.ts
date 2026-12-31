/**
 * 登录态（基于后端 /api/auth/* 签发的 Bearer token）。
 *
 * 存储内容：{ token, expiresAt(毫秒), user:{ id, username, nickname, avatar }, loginAt }
 * - 所有请求通过 getAuthToken() 取 token，由请求层统一加 Authorization 头；
 * - token 过期或本地无 token 时视为未登录，并自动清理本地会话；
 * - 旧版纯前端登录态 readtalk_auth_user 会在保存/清理时一并移除，避免串用。
 */

export interface AuthUser {
  /** 后端用户 ID（user_account.id） */
  id: number
  /** 登录用户名 */
  username: string
  /** 展示昵称 */
  nickname: string
  /** emoji 头像 */
  avatar: string
}

export interface AuthSession {
  /** 用户端 Bearer token */
  token: string
  /** token 过期时间（epoch 毫秒） */
  expiresAt: number
  user: AuthUser
  /** 本次登录时间戳（毫秒） */
  loginAt: number
}

/** 后端 /api/auth/login|register 返回的 data 结构 */
export interface AuthLoginData {
  token: string
  expiresAt: number
  user: AuthUser
}

const SESSION_KEY = 'readtalk_auth_session'
const LEGACY_USER_KEY = 'readtalk_auth_user'
const REMEMBER_KEY = 'readtalk_remember_account'

/** 读取本地会话；无会话、数据损坏或 token 已过期时返回 null */
export function getAuthSession(): AuthSession | null {
  try {
    const raw = uni.getStorageSync(SESSION_KEY)
    if (!raw) return null
    const session = (typeof raw === 'string' ? JSON.parse(raw) : raw) as AuthSession
    if (!session || typeof session.token !== 'string' || !session.token) return null
    if (!session.user || typeof session.user.id !== 'number') return null
    if (typeof session.expiresAt !== 'number' || session.expiresAt <= Date.now()) {
      clearAuthSession()
      return null
    }
    return session
  } catch {
    return null
  }
}

/** 当前有效的 Bearer token；未登录/过期返回空字符串 */
export function getAuthToken(): string {
  return getAuthSession()?.token || ''
}

/** 读取当前登录用户；未登录/过期返回 null */
export function getAuthUser(): AuthUser | null {
  return getAuthSession()?.user || null
}

/** 是否已登录（本地存在未过期的有效会话） */
export function isLoggedIn(): boolean {
  return !!getAuthSession()
}

/** 保存登录结果（登录 / 注册成功后调用） */
export function saveAuthSession(data: AuthLoginData): void {
  try {
    uni.removeStorageSync(LEGACY_USER_KEY)
    const session: AuthSession = {
      token: data.token,
      expiresAt: data.expiresAt,
      user: {
        id: data.user.id,
        username: data.user.username,
        nickname: data.user.nickname || data.user.username,
        avatar: data.user.avatar || '🐱',
      },
      loginAt: Date.now(),
    }
    uni.setStorageSync(SESSION_KEY, JSON.stringify(session))
  } catch {
    // 本地存储失败时不阻断登录流程（后续接口 401 会兜底）
  }
}

/** 更新本地会话里的展示信息（改名片后调用，保持个人中心昵称/头像同步） */
export function updateAuthUser(patch: Partial<Pick<AuthUser, 'nickname' | 'avatar'>>): void {
  const session = getAuthSession()
  if (!session) return
  try {
    const next: AuthSession = {
      ...session,
      user: {
        ...session.user,
        ...(patch.nickname !== undefined && patch.nickname.trim() ? { nickname: patch.nickname.trim() } : {}),
        ...(patch.avatar !== undefined && patch.avatar ? { avatar: patch.avatar } : {}),
      },
    }
    uni.setStorageSync(SESSION_KEY, JSON.stringify(next))
  } catch {
    // ignore
  }
}

/** 清除登录会话（仅本地，不调用后端） */
export function clearAuthSession(): void {
  try {
    uni.removeStorageSync(SESSION_KEY)
  } catch {
    // ignore
  }
}

/**
 * 兼容旧调用方的清理入口（退出登录时使用）。
 * 同时清理旧版纯前端登录态；后续接入后端登出后可替换为调用 /api/auth/logout。
 */
export function clearAuthUser(): void {
  clearAuthSession()
  try {
    uni.removeStorageSync(LEGACY_USER_KEY)
  } catch {
    // ignore
  }
}

/** 读取「记住账号」的用户名 */
export function getRememberedAccount(): string {
  try {
    const v = uni.getStorageSync(REMEMBER_KEY)
    return typeof v === 'string' ? v : ''
  } catch {
    return ''
  }
}

/** 写入 / 清除「记住账号」的用户名；传空字符串表示清除 */
export function saveRememberedAccount(account: string): void {
  try {
    if (account && account.trim()) {
      uni.setStorageSync(REMEMBER_KEY, account.trim())
    } else {
      uni.removeStorageSync(REMEMBER_KEY)
    }
  } catch {
    // ignore
  }
}

/** 账号脱敏展示：138****8888 / 一***二 */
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
