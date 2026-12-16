import { defineStore } from 'pinia'
import { ref } from 'vue'
import { login as loginApi } from '@/api/auth'
import { TOKEN_KEY, USERNAME_KEY } from '@/api/http'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) ?? '')
  const username = ref(localStorage.getItem(USERNAME_KEY) ?? '')

  async function login(u: string, p: string) {
    const res = await loginApi(u, p)
    token.value = res.token
    username.value = res.username
    localStorage.setItem(TOKEN_KEY, res.token)
    localStorage.setItem(USERNAME_KEY, res.username)
  }

  function logout() {
    token.value = ''
    username.value = ''
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USERNAME_KEY)
  }

  return { token, username, login, logout }
})
