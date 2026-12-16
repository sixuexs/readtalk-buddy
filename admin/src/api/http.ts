import axios from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'admin_token'
export const USERNAME_KEY = 'admin_username'

const http = axios.create({
  baseURL: '/api/admin',
  // 重评分等 LLM 操作耗时较长
  timeout: 120000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data as { code: number; data: unknown }
    if (body.code === 0) {
      return body.data as never
    }
    if (body.code === 401) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USERNAME_KEY)
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login'
      }
      return Promise.reject(new Error('未登录或登录已过期'))
    }
    const msg = (body.data as { message?: string } | null)?.message ?? '请求失败'
    ElMessage.error(msg)
    return Promise.reject(new Error(msg))
  },
  (error) => {
    ElMessage.error(error?.message ?? '网络错误')
    return Promise.reject(error)
  }
)

/** 类型化请求封装：拦截器已解包 {code,data}，此处直接得到 data。 */
export const api = {
  get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    return http.get(url, { params }) as Promise<T>
  },
  post<T>(url: string, data?: unknown): Promise<T> {
    return http.post(url, data) as Promise<T>
  },
  put<T>(url: string, data?: unknown): Promise<T> {
    return http.put(url, data) as Promise<T>
  },
  delete<T>(url: string): Promise<T> {
    return http.delete(url) as Promise<T>
  }
}

export default http
