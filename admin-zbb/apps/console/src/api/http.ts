import axios, { AxiosError, type AxiosRequestConfig } from 'axios';
import { API_PREFIX } from '@admin-zbb/contracts';

const TOKEN_KEY = 'admin_zbb_token';

export class ApiError extends Error {
  constructor(
    public readonly code: number,
    message: string,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function setStoredToken(token: string | null): void {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_KEY);
  }
}

const http = axios.create({
  baseURL: API_PREFIX,
  timeout: 60000,
});

http.interceptors.request.use((config) => {
  const token = getStoredToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (res) => {
    const body = res.data as { code?: number; data?: unknown } | undefined;
    if (body && typeof body.code === 'number') {
      if (body.code === 0) {
        return body.data as never;
      }
      const message = (body.data as { message?: string } | undefined)?.message ?? '请求失败';
      if (body.code === 401 && !String(res.config.url ?? '').includes('/auth/login')) {
        setStoredToken(null);
        window.dispatchEvent(new CustomEvent('admin-zbb:unauthorized'));
      }
      return Promise.reject(new ApiError(body.code, message));
    }
    return Promise.reject(new ApiError(500, '响应格式异常'));
  },
  (error: AxiosError) => {
    const status = error.response?.status ?? 0;
    const message =
      error.code === 'ERR_NETWORK'
        ? '无法连接根后端（默认 http://localhost:8080），请先启动 backend'
        : error.message || '网络请求失败';
    return Promise.reject(new ApiError(status || 500, message));
  },
);

export const request = {
  get<T>(url: string, params?: Record<string, unknown>, config?: AxiosRequestConfig): Promise<T> {
    return http.get(url, { params, ...config }) as unknown as Promise<T>;
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return http.post(url, data, config) as unknown as Promise<T>;
  },
  put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return http.put(url, data, config) as unknown as Promise<T>;
  },
  delete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return http.delete(url, config) as unknown as Promise<T>;
  },
};
