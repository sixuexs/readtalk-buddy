/**
 * 统一请求层（uni.request / uni.uploadFile 封装）。
 *
 * 约定：
 * - 自动拼接 BASE_URL、附加 Authorization: Bearer <token>；
 * - 自动解 JSON，返回后端完整响应体 { code, data }（业务错误 code != 0 仍 resolve，由调用方决定提示）；
 * - 仅在「已携带 token 的请求」收到 code=401 时判定为登录失效：清理本地会话、提示并跳登录页；
 *   登录/注册等 auth=false 请求即使返回 401（密码错误）也不触发跳转，原样交给调用方；
 * - 非 2xx、响应格式异常、网络失败（超时等）统一 reject(RequestError)。
 */
import { BASE_URL } from '@/config'
import { getAuthToken, clearAuthUser } from '@/utils/auth'

export interface RequestOptions {
  /** 接口路径，如 /api/user/profile（不含 BASE_URL） */
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: unknown
  /** 额外请求头 */
  header?: Record<string, string>
  /** 超时毫秒，默认 30s */
  timeout?: number
  /** 是否附带用户 token，默认 true；登录/注册传 false */
  auth?: boolean
}

export interface UploadOptions {
  /** 接口路径，如 /api/simulation/assist/transcribe */
  url: string
  filePath: string
  name: string
  formData?: Record<string, unknown>
  header?: Record<string, string>
  timeout?: number
}

/** 请求层异常（网络失败/非 2xx/格式异常/登录失效） */
export class RequestError extends Error {
  code?: number

  constructor(message: string, code?: number) {
    super(message)
    this.name = 'RequestError'
    this.code = code
  }
}

/** 401 跳转去重，避免并发请求重复 reLaunch / 重复 toast */
let redirecting = false

function handleUnauthorized(): void {
  clearAuthUser()
  if (redirecting) return
  redirecting = true
  uni.showToast({ title: '登录已过期，请重新登录', icon: 'none', duration: 2000 })
  setTimeout(() => {
    uni.reLaunch({
      url: '/pages/login/login',
      complete: () => {
        redirecting = false
      },
    })
  }, 300)
}

/** 组装请求头：有 token 时自动加 Authorization */
function buildHeader(extra?: Record<string, string>): { header: Record<string, string>; hadToken: boolean } {
  const header: Record<string, string> = { ...(extra || {}) }
  const token = getAuthToken()
  if (token) {
    header.Authorization = `Bearer ${token}`
  }
  return { header, hadToken: !!token }
}

function networkMessage(err: unknown): string {
  const msg = (err as { errMsg?: string } | undefined)?.errMsg || ''
  if (msg.includes('timeout')) return '请求超时，请稍后重试'
  return '网络异常，请检查网络连接后重试'
}

/** 统一处理 JSON 响应体：校验结构、401 会话失效、返回完整 body */
function settleBody<T>(statusCode: number, raw: unknown, hadToken: boolean, resolve: (v: T) => void, reject: (e: unknown) => void): void {
  if (statusCode < 200 || statusCode >= 300) {
    reject(new RequestError(`请求失败（HTTP ${statusCode}）`, statusCode))
    return
  }
  let body: unknown = raw
  if (typeof raw === 'string') {
    try {
      body = JSON.parse(raw)
    } catch {
      reject(new RequestError('服务响应格式异常'))
      return
    }
  }
  if (!body || typeof body !== 'object' || typeof (body as { code?: unknown }).code !== 'number') {
    reject(new RequestError('服务响应格式异常'))
    return
  }
  const typed = body as { code: number; data?: unknown }
  if (typed.code === 401 && hadToken) {
    handleUnauthorized()
    reject(new RequestError('登录已过期，请重新登录', 401))
    return
  }
  resolve(body as T)
}

/** 通用请求：resolve 后端完整 { code, data } 响应体 */
export function request<T = unknown>(options: RequestOptions): Promise<T> {
  const { header, hadToken } = options.auth === false
    ? { header: { ...(options.header || {}) }, hadToken: false }
    : buildHeader(options.header)

  return new Promise<T>((resolve, reject) => {
    uni.request({
      url: `${BASE_URL}${options.url}`,
      method: options.method || 'GET',
      data: options.data as string | AnyObject | ArrayBuffer | undefined,
      header,
      timeout: options.timeout ?? 30000,
      success: (res) => settleBody<T>(res.statusCode, res.data, hadToken, resolve, reject),
      fail: (err) => reject(new RequestError(networkMessage(err))),
    })
  })
}

/** 文件上传（multipart/form-data）：resolve 后端完整 { code, data } 响应体 */
export function uploadJson<T = unknown>(options: UploadOptions): Promise<T> {
  const { header, hadToken } = buildHeader(options.header)
  return new Promise<T>((resolve, reject) => {
    uni.uploadFile({
      url: `${BASE_URL}${options.url}`,
      filePath: options.filePath,
      name: options.name,
      formData: options.formData as Record<string, string>,
      header,
      timeout: options.timeout ?? 60000,
      success: (res) => settleBody<T>(res.statusCode, res.data, hadToken, resolve, reject),
      fail: (err) => reject(new RequestError(networkMessage(err))),
    })
  })
}
