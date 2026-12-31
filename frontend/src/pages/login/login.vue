<template>
  <view class="login-page">
    <!-- 背景光晕 -->
    <view class="blob blob--pink" />
    <view class="blob blob--blue" />
    <view class="blob blob--mint" />

    <!-- 品牌区 -->
    <view class="brand">
      <view class="logo">
        <text class="logo-emoji">📖</text>
      </view>
      <text class="app-name">阅谈智伴</text>
      <text class="app-slogan">让每一次交谈，都更从容</text>
    </view>

    <!-- 登录 / 注册卡片 -->
    <view class="card">
      <!-- 方式切换 -->
      <view class="tabs">
        <view class="tab" @tap="switchMode('login')">
          <text class="tab-text" :class="{ 'tab-text--active': mode === 'login' }">登录</text>
        </view>
        <view class="tab" @tap="switchMode('register')">
          <text class="tab-text" :class="{ 'tab-text--active': mode === 'register' }">注册</text>
        </view>
        <view class="tab-indicator" :class="{ 'tab-indicator--right': mode === 'register' }" />
      </view>

      <!-- 用户名 -->
      <view class="field">
        <text class="field-icon">👤</text>
        <input
          class="field-input"
          v-model="username"
          type="text"
          :maxlength="20"
          :placeholder="mode === 'login' ? '请输入用户名' : '用户名（3-20位字母/数字/下划线）'"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleSubmit"
        />
        <text v-if="username" class="field-clear" @tap="username = ''">✕</text>
      </view>

      <!-- 昵称（仅注册） -->
      <view v-if="mode === 'register'" class="field">
        <text class="field-icon">🏷</text>
        <input
          class="field-input"
          v-model="nickname"
          type="text"
          :maxlength="20"
          placeholder="昵称（选填，默认同用户名）"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleSubmit"
        />
      </view>

      <!-- 密码 -->
      <view class="field">
        <text class="field-icon">🔒</text>
        <input
          class="field-input"
          v-model="password"
          :password="!showPassword"
          :maxlength="64"
          :placeholder="mode === 'login' ? '请输入密码' : '请设置密码（6-64位）'"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleSubmit"
        />
        <text class="field-eye" @tap="showPassword = !showPassword">{{ showPassword ? '🙈' : '👁' }}</text>
      </view>

      <!-- 确认密码（仅注册） -->
      <view v-if="mode === 'register'" class="field">
        <text class="field-icon">🔐</text>
        <input
          class="field-input"
          v-model="confirmPassword"
          :password="!showPassword"
          :maxlength="64"
          placeholder="请再次输入密码"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleSubmit"
        />
      </view>

      <!-- 记住账号 / 忘记密码（仅登录） -->
      <view v-if="mode === 'login'" class="row-between">
        <view class="remember" @tap="remember = !remember">
          <view class="checkbox" :class="{ 'checkbox--on': remember }">
            <text v-if="remember" class="checkbox-tick">✓</text>
          </view>
          <text class="remember-text">记住账号</text>
        </view>
        <text class="link" @tap="onForgot">忘记密码？</text>
      </view>
      <view v-else class="tip-row">
        <text class="tip-text">注册成功后将自动登录，并为你创建独立的数据空间</text>
      </view>

      <!-- 提交按钮 -->
      <view
        class="submit-btn"
        :class="{ 'submit-btn--disabled': !canSubmit || submitting }"
        @tap="handleSubmit"
      >
        <view v-if="submitting" class="submit-spinner" />
        <text class="submit-text">{{ submitText }}</text>
      </view>

      <!-- 协议勾选 -->
      <view class="agree" @tap="agreed = !agreed">
        <view class="checkbox checkbox--small" :class="{ 'checkbox--on': agreed }">
          <text v-if="agreed" class="checkbox-tick">✓</text>
        </view>
        <text class="agree-text">
          我已阅读并同意
          <text class="agree-link" @tap.stop="onAgreement('用户协议')">《用户协议》</text>
          与
          <text class="agree-link" @tap.stop="onAgreement('隐私政策')">《隐私政策》</text>
        </text>
      </view>
    </view>

    <!-- 切换登录/注册 -->
    <view class="switch-row">
      <text class="switch-text">{{ mode === 'login' ? '还没有账号？' : '已有账号？' }}</text>
      <text class="switch-link" @tap="switchMode(mode === 'login' ? 'register' : 'login')">
        {{ mode === 'login' ? '立即注册' : '去登录' }}
      </text>
    </view>

    <text class="footer-tip">阅谈智伴 · 版本 V1.0</text>
  </view>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { loginApi, registerApi, isAuthLoginData, authErrorOf } from '@/api/auth'
import { saveAuthSession, saveRememberedAccount, getRememberedAccount, isLoggedIn } from '@/utils/auth'

type AuthMode = 'login' | 'register'

const USERNAME_RE = /^[A-Za-z0-9_]{3,20}$/
const PASSWORD_MIN = 6
const PASSWORD_MAX = 64

const mode = ref<AuthMode>('login')
const username = ref('')
const nickname = ref('')
const password = ref('')
const confirmPassword = ref('')
const showPassword = ref(false)
const remember = ref(true)
const agreed = ref(true)
const submitting = ref(false)

onLoad(() => {
  // 已登录（会话未过期）直接进入首页
  if (isLoggedIn()) {
    uni.switchTab({ url: '/pages/home/home' })
    return
  }
  const remembered = getRememberedAccount()
  if (remembered) {
    username.value = remembered
    remember.value = true
  }
})

const usernameValid = computed(() => USERNAME_RE.test(username.value.trim()))
const passwordValid = computed(() => {
  const len = password.value.length
  return len >= PASSWORD_MIN && len <= PASSWORD_MAX
})

const canSubmit = computed(() => {
  if (mode.value === 'login') {
    return username.value.trim().length > 0 && password.value.length > 0
  }
  return usernameValid.value && passwordValid.value && confirmPassword.value === password.value
})

const submitText = computed(() => {
  if (submitting.value) return mode.value === 'login' ? '登录中…' : '注册中…'
  return mode.value === 'login' ? '登 录' : '注册并登录'
})

function toast(title: string) {
  uni.showToast({ title, icon: 'none', duration: 2200 })
}

function switchMode(m: AuthMode) {
  if (mode.value === m || submitting.value) return
  mode.value = m
  password.value = ''
  confirmPassword.value = ''
  showPassword.value = false
}

function onForgot() {
  toast('暂不支持找回密码，请联系管理员')
}

function onAgreement(name: string) {
  toast(`${name}（演示占位）`)
}

async function handleSubmit() {
  if (submitting.value) return
  if (!agreed.value) {
    toast('请先阅读并同意用户协议')
    return
  }
  if (mode.value === 'login') {
    if (!username.value.trim() || !password.value) {
      toast('请输入用户名和密码')
      return
    }
  } else {
    if (!usernameValid.value) {
      toast('用户名需为 3-20 位字母、数字或下划线')
      return
    }
    if (!passwordValid.value) {
      toast(`密码长度需为 ${PASSWORD_MIN}-${PASSWORD_MAX} 位`)
      return
    }
    if (password.value !== confirmPassword.value) {
      toast('两次输入的密码不一致')
      return
    }
  }

  const name = username.value.trim()
  submitting.value = true
  try {
    const res =
      mode.value === 'login'
        ? await loginApi(name, password.value)
        : await registerApi(name, password.value, nickname.value.trim())

    if (res.code === 0 && isAuthLoginData(res.data)) {
      saveAuthSession(res.data)
      saveRememberedAccount(remember.value ? name : '')
      uni.showToast({ title: mode.value === 'login' ? '登录成功' : '注册成功', icon: 'success' })
      setTimeout(() => {
        uni.switchTab({ url: '/pages/home/home' })
      }, 350)
      return
    }
    toast(authErrorOf(res, mode.value === 'login' ? '登录失败，请稍后重试' : '注册失败，请稍后重试'))
  } catch {
    toast('网络异常，请检查后端服务后重试')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  min-height: 100vh;
  padding: 0 48rpx 60rpx;
  box-sizing: border-box;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* ===== 背景光晕 ===== */
.blob {
  position: absolute;
  border-radius: 50%;
  filter: blur(60rpx);
  opacity: 0.55;
  pointer-events: none;
}
.blob--pink {
  width: 420rpx;
  height: 420rpx;
  background: #ffc7e0;
  top: -140rpx;
  right: -120rpx;
}
.blob--blue {
  width: 380rpx;
  height: 380rpx;
  background: #bcd9ff;
  top: 320rpx;
  left: -160rpx;
}
.blob--mint {
  width: 320rpx;
  height: 320rpx;
  background: #b9f3dc;
  bottom: 40rpx;
  right: -100rpx;
}

/* ===== 品牌区 ===== */
.brand {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 140rpx 0 56rpx;
}
.logo {
  width: 148rpx;
  height: 148rpx;
  border-radius: 44rpx;
  background: linear-gradient(135deg, #5b8def, #3b6fd4);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 16rpx 40rpx rgba(59, 111, 212, 0.35);
}
.logo-emoji {
  font-size: 72rpx;
  line-height: 1;
}
.app-name {
  margin-top: 32rpx;
  font-size: 48rpx;
  font-weight: 700;
  color: #2a3441;
  letter-spacing: 6rpx;
}
.app-slogan {
  margin-top: 14rpx;
  font-size: 25rpx;
  color: #8e9dab;
  letter-spacing: 2rpx;
}

/* ===== 登录卡片 ===== */
.card {
  position: relative;
  background: rgba(255, 255, 255, 0.92);
  border-radius: 32rpx;
  padding: 40rpx 36rpx 36rpx;
  box-shadow: 0 16rpx 48rpx rgba(59, 111, 212, 0.12);
  border: 1rpx solid rgba(255, 255, 255, 0.9);
}

/* 方式切换 */
.tabs {
  position: relative;
  display: flex;
  margin-bottom: 36rpx;
  border-bottom: 1rpx solid #eef1f5;
}
.tab {
  flex: 1;
  display: flex;
  justify-content: center;
  padding-bottom: 20rpx;
}
.tab-text {
  font-size: 30rpx;
  color: #9aa7b4;
  transition: all 0.2s ease;
}
.tab-text--active {
  color: #2a3441;
  font-size: 32rpx;
  font-weight: 600;
}
.tab-indicator {
  position: absolute;
  bottom: -1rpx;
  left: 0;
  width: 50%;
  height: 6rpx;
  border-radius: 6rpx;
  background: linear-gradient(90deg, #5b8def, #3b6fd4);
  transition: left 0.25s ease;
}
.tab-indicator--right {
  left: 50%;
}

/* 输入行 */
.field {
  display: flex;
  align-items: center;
  height: 100rpx;
  padding: 0 24rpx;
  margin-bottom: 24rpx;
  background: #f6f8fb;
  border-radius: 20rpx;
  border: 2rpx solid transparent;
  transition: border-color 0.2s ease;
}
.field:focus-within {
  border-color: #bcd3ff;
  background: #fbfdff;
}
.field-icon {
  font-size: 32rpx;
  margin-right: 16rpx;
  line-height: 1;
}
.field-input {
  flex: 1;
  height: 100%;
  font-size: 28rpx;
  color: #2a3441;
}
.field-clear {
  font-size: 24rpx;
  color: #c0c8d2;
  padding: 8rpx 4rpx 8rpx 16rpx;
}
.field-eye {
  font-size: 30rpx;
  padding: 8rpx 0 8rpx 16rpx;
  line-height: 1;
}

/* 记住账号 / 忘记密码 */
.row-between {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 4rpx 0 32rpx;
}
.remember {
  display: flex;
  align-items: center;
}
.checkbox {
  width: 34rpx;
  height: 34rpx;
  border-radius: 10rpx;
  border: 2rpx solid #ccd6e0;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 12rpx;
  transition: all 0.15s ease;
}
.checkbox--small {
  width: 30rpx;
  height: 30rpx;
  border-radius: 8rpx;
  margin-right: 10rpx;
  flex-shrink: 0;
}
.checkbox--on {
  background: linear-gradient(135deg, #5b8def, #3b6fd4);
  border-color: #3b6fd4;
}
.checkbox-tick {
  font-size: 20rpx;
  color: #fff;
  line-height: 1;
  font-weight: 700;
}
.remember-text {
  font-size: 24rpx;
  color: #7b8896;
}
.link {
  font-size: 24rpx;
  color: #3b6fd4;
}
.tip-row {
  margin: 4rpx 0 32rpx;
}
.tip-text {
  font-size: 23rpx;
  color: #8e9dab;
}

/* 提交按钮 */
.submit-btn {
  height: 100rpx;
  border-radius: 50rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #5b8def, #3b6fd4);
  box-shadow: 0 10rpx 28rpx rgba(59, 111, 212, 0.35);
  transition: opacity 0.2s ease;
}
.submit-btn--disabled {
  opacity: 0.45;
  box-shadow: none;
}
.submit-text {
  font-size: 33rpx;
  font-weight: 600;
  color: #fff;
  letter-spacing: 6rpx;
}
.submit-spinner {
  width: 30rpx;
  height: 30rpx;
  margin-right: 14rpx;
  border: 4rpx solid rgba(255, 255, 255, 0.4);
  border-top-color: #fff;
  border-radius: 50%;
  animation: login-spin 0.7s linear infinite;
}
@keyframes login-spin {
  to {
    transform: rotate(360deg);
  }
}

/* 协议 */
.agree {
  display: flex;
  align-items: flex-start;
  margin-top: 26rpx;
}
.agree-text {
  flex: 1;
  font-size: 22rpx;
  color: #9aa7b4;
  line-height: 1.6;
}
.agree-link {
  color: #3b6fd4;
}

/* 切换登录 / 注册 */
.switch-row {
  position: relative;
  margin-top: 44rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
}
.switch-text {
  font-size: 25rpx;
  color: #8e9dab;
}
.switch-link {
  font-size: 26rpx;
  color: #3b6fd4;
  font-weight: 600;
}

/* 底部提示 */
.footer-tip {
  position: relative;
  margin-top: auto;
  padding-top: 48rpx;
  text-align: center;
  font-size: 21rpx;
  color: #aeb9c5;
  letter-spacing: 1rpx;
}
</style>
