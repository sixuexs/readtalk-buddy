<template>
  <div class="login-page">
    <div class="blob blob-pink" />
    <div class="blob blob-blue" />
    <div class="blob blob-mint" />

    <div class="login-card">
      <div class="brand">
        <span class="brand-mark">阅</span>
        <h2 class="title">阅谈智伴</h2>
        <p class="subtitle">管理后台 · 运营控制台</p>
      </div>
      <el-form :model="form" @keyup.enter="submit">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" size="large" class="candy-input">
            <template #prefix><span class="input-emoji">👤</span></template>
          </el-input>
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            size="large"
            show-password
            class="candy-input"
          >
            <template #prefix><span class="input-emoji">🔒</span></template>
          </el-input>
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          登 录
        </el-button>
      </el-form>
      <p class="footnote">🍬 基于多智能体的社交能力提升平台</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const form = reactive({ username: '', password: '' })
const loading = ref(false)

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名与密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch {
    // http 拦截器已提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
}
.blob {
  position: absolute;
  border-radius: 50%;
  filter: blur(70px);
  opacity: 0.55;
  animation: float 9s ease-in-out infinite;
}
.blob-pink {
  width: 380px;
  height: 380px;
  background: #ffc4dd;
  top: -90px;
  left: -70px;
}
.blob-blue {
  width: 420px;
  height: 420px;
  background: #b3d9ff;
  bottom: -120px;
  right: -80px;
  animation-delay: -3s;
}
.blob-mint {
  width: 300px;
  height: 300px;
  background: #b8f2dd;
  top: 40%;
  left: 58%;
  animation-delay: -6s;
}
@keyframes float {
  0%,
  100% {
    transform: translateY(0) scale(1);
  }
  50% {
    transform: translateY(-26px) scale(1.06);
  }
}
.login-card {
  position: relative;
  z-index: 1;
  width: 400px;
  padding: 38px 36px 26px;
  border-radius: 24px;
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(16px);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 20px 60px rgba(59, 158, 255, 0.18), 0 8px 28px rgba(255, 126, 179, 0.14);
}
.brand {
  text-align: center;
  margin-bottom: 28px;
}
.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  font-size: 28px;
  font-weight: 700;
  color: #fff;
  border-radius: 18px;
  background: linear-gradient(145deg, #6bb8ff, #2196f3 55%, #ff7eb3 130%);
  box-shadow: 0 10px 24px rgba(59, 158, 255, 0.42);
}
.title {
  margin: 14px 0 4px;
  font-size: 22px;
  font-weight: 700;
  color: var(--rt-text);
}
.subtitle {
  margin: 0;
  font-size: 13px;
  color: var(--rt-text-muted);
  letter-spacing: 1px;
}
.candy-input :deep(.el-input__wrapper) {
  border-radius: 12px;
  padding: 4px 14px;
  box-shadow: 0 0 0 1px var(--rt-border) inset;
  background: #fff;
}
.candy-input :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--rt-primary) inset, 0 0 0 4px rgba(59, 158, 255, 0.12);
}
.input-emoji {
  font-size: 14px;
}
.submit {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 6px;
  border-radius: 12px;
}
.footnote {
  margin: 22px 0 0;
  text-align: center;
  font-size: 12px;
  color: var(--rt-text-muted);
}
</style>
