import { defineStore } from 'pinia';
import { computed, ref } from 'vue';
import type { AdminMe, LoginRequest } from '@admin-zbb/contracts';
import { authApi } from '@/api/auth';
import { getStoredToken, setStoredToken } from '@/api/http';

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(getStoredToken());
  const admin = ref<AdminMe | null>(null);
  const isAuthenticated = computed(() => token.value !== null);

  async function login(payload: LoginRequest): Promise<void> {
    const result = await authApi.login(payload);
    token.value = result.token;
    setStoredToken(result.token);
    admin.value = { username: result.username };
  }

  async function fetchMe(): Promise<void> {
    if (!token.value) {
      return;
    }
    try {
      admin.value = await authApi.me();
    } catch {
      clear();
    }
  }

  /** 退出登录：通知根后端自增 tokenVersion 吊销当前及该账号其他 token，再清理本地登录态。 */
  async function logout(): Promise<void> {
    try {
      await authApi.logout();
    } catch {
      // 后端不可用/已失效时仍清理本地登录态
    }
    clear();
  }

  function clear(): void {
    token.value = null;
    admin.value = null;
    setStoredToken(null);
  }

  return { token, admin, isAuthenticated, login, fetchMe, logout, clear };
});
