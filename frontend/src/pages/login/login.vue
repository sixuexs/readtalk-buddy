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

    <!-- 登录卡片 -->
    <view class="card">
      <!-- 登录方式切换 -->
      <view class="tabs">
        <view class="tab" @tap="switchMode('password')">
          <text class="tab-text" :class="{ 'tab-text--active': mode === 'password' }">密码登录</text>
        </view>
        <view class="tab" @tap="switchMode('code')">
          <text class="tab-text" :class="{ 'tab-text--active': mode === 'code' }">验证码登录</text>
        </view>
        <view class="tab-indicator" :class="{ 'tab-indicator--right': mode === 'code' }" />
      </view>

      <!-- 账号输入 -->
      <view class="field">
        <text class="field-icon">👤</text>
        <input
          class="field-input"
          v-model="account"
          type="text"
          :maxlength="20"
          placeholder="请输入手机号"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleLogin"
        />
        <text v-if="account" class="field-clear" @tap="account = ''">✕</text>
      </view>

      <!-- 密码输入 -->
      <view v-if="mode === 'password'" class="field">
        <text class="field-icon">🔒</text>
        <input
          class="field-input"
          v-model="password"
          :password="!showPassword"
          :maxlength="20"
          placeholder="请输入密码"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleLogin"
        />
        <text class="field-eye" @tap="showPassword = !showPassword">{{ showPassword ? '🙈' : '👁' }}</text>
      </view>

      <!-- 验证码输入 -->
      <view v-else class="field">
        <text class="field-icon">🔑</text>
        <input
          class="field-input"
          v-model="code"
          type="number"
          :maxlength="6"
          placeholder="请输入验证码"
          placeholder-style="color:#B6C0CB;font-size:27rpx"
          @confirm="handleLogin"
        />
        <text class="code-btn" :class="{ 'code-btn--off': counting > 0 }" @tap="sendCode">
          {{ counting > 0 ? counting + 's 后重发' : '获取验证码' }}
        </text>
      </view>

      <!-- 记住账号 / 忘记密码 -->
      <view class="row-between">
        <view class="remember" @tap="remember = !remember">
          <view class="checkbox" :class="{ 'checkbox--on': remember }">
            <text v-if="remember" class="checkbox-tick">✓</text>
          </view>
          <text class="remember-text">记住账号</text>
        </view>
        <text class="link" @tap="onForgot">忘记密码？</text>
      </view>

      <!-- 登录按钮 -->
      <view
        class="submit-btn"
        :class="{ 'submit-btn--disabled': !canSubmit || submitting }"
        @tap="handleLogin"
      >
        <view v-if="submitting" class="submit-spinner" />
        <text class="submit-text">{{ submitting ? '登录中…' : '登 录' }}</text>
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

    <!-- 其他登录方式 -->
    <view class="other">
      <view class="divider-row">
        <view class="line" />
        <text class="divider-text">其他方式</text>
        <view class="line" />
      </view>
      <view class="other-btns">
        <view class="other-btn" @tap="thirdPartyLogin('微信登录')">
          <text class="other-icon">💬</text>
          <text class="other-text">微信登录</text>
        </view>
        <view class="other-btn" @tap="thirdPartyLogin('游客体验')">
          <text class="other-icon">🚀</text>
          <text class="other-text">游客体验</text>
        </view>
      </view>
    </view>

    <text class="footer-tip">阅谈智伴 · 版本 V1.0</text>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, onUnmounted } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { saveAuthUser, getAuthUser, maskAccount } from '@/utils/auth'

type LoginMode = 'password' | 'code'

const mode = ref<LoginMode>('password')
const account = ref('')
const password = ref('')
const code = ref('')
const showPassword = ref(false)
const remember = ref(true)
const agreed = ref(true)
const submitting = ref(false)

/** 验证码倒计时（秒），0 表示可发送 */
const counting = ref(0)
let timer: ReturnType<typeof setInterval> | null = null

/** 记住的账号回填 */
onLoad(() => {
  const last = getAuthUser()
  if (last?.account) {
    account.value = last.account
  }
})

onUnmounted(() => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})

/** 手机号校验：11 位手机号，或 2 位以上账号（演示版放宽） */
const accountValid = computed(() => {
  const a = account.value.trim()
  if (!a) return false
  if (/^\d+$/.test(a)) return /^1[3-9]\d{9}$/.test(a)
  return a.length >= 2
})

const canSubmit = computed(() => {
  if (!accountValid.value) return false
  return mode.value === 'password' ? password.value.length > 0 : code.value.length >= 4
})

function switchMode(m: LoginMode) {
  if (mode.value === m) return
  mode.value = m
}

function sendCode() {
  if (counting.value > 0) return
  if (!accountValid.value) {
    uni.showToast({ title: '请输入正确的手机号', icon: 'none' })
    return
  }
  // 演示版：不请求后端，直接开始倒计时，任意 4~6 位数字可登录
  counting.value = 60
  timer = setInterval(() => {
    counting.value -= 1
    if (counting.value <= 0 && timer) {
      clearInterval(timer)
      timer = null
    }
  }, 1000)
  uni.showToast({ title: '验证码已发送（演示）', icon: 'none' })
}

function onForgot() {
  uni.showToast({ title: '演示版暂不支持找回密码', icon: 'none' })
}

function onAgreement(name: string) {
  uni.showToast({ title: `${name}（演示占位）`, icon: 'none' })
}

/** 写入登录态并进入首页 */
function finishLogin(nickname: string, method: string, avatar = '🐱') {
  const acc = account.value.trim() || 'guest'
  saveAuthUser({
    account: acc,
    nickname,
    avatar,
    method,
    loginAt: Date.now(),
  })
  uni.showToast({ title: '登录成功', icon: 'success' })
  setTimeout(() => {
    uni.switchTab({ url: '/pages/home/home' })
  }, 400)
}

async function handleLogin() {
  if (submitting.value) return
  if (!accountValid.value) {
    uni.showToast({ title: '请输入正确的手机号', icon: 'none' })
    return
  }
  if (mode.value === 'password' && !password.value) {
    uni.showToast({ title: '请输入密码', icon: 'none' })
    return
  }
  if (mode.value === 'code' && code.value.length < 4) {
    uni.showToast({ title: '请输入验证码', icon: 'none' })
    return
  }
  if (!agreed.value) {
    uni.showToast({ title: '请先阅读并同意用户协议', icon: 'none' })
    return
  }

  submitting.value = true
  // 演示版：本地模拟请求耗时，不做真实校验
  await new Promise((resolve) => setTimeout(resolve, 600))
  submitting.value = false

  const nickname = accountValid.value
    ? `书友${maskAccount(account.value.trim()).slice(-4)}`
    : '书友'
  finishLogin(nickname, mode.value)
}

/** 第三方 / 游客登录：均为本地模拟 */
function thirdPartyLogin(label: string) {
  if (submitting.value) return
  if (!agreed.value) {
    uni.showToast({ title: '请先阅读并同意用户协议', icon: 'none' })
    return
  }
  if (label === '游客体验') {
    account.value = 'guest'
    finishLogin('游客', 'guest', '🚀')
    return
  }
  account.value = 'wechat_user'
  finishLogin('微信书友', 'wechat', '💬')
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
.code-btn {
  font-size: 25rpx;
  color: #3b6fd4;
  font-weight: 600;
  padding-left: 16rpx;
  white-space: nowrap;
}
.code-btn--off {
  color: #b6c0cb;
  font-weight: 400;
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

/* 登录按钮 */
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

/* ===== 其他方式 ===== */
.other {
  position: relative;
  margin-top: 56rpx;
}
.divider-row {
  display: flex;
  align-items: center;
  gap: 20rpx;
}
.line {
  flex: 1;
  height: 1rpx;
  background: #e2e8f0;
}
.divider-text {
  font-size: 22rpx;
  color: #a8b4c0;
}
.other-btns {
  display: flex;
  gap: 24rpx;
  margin-top: 32rpx;
}
.other-btn {
  flex: 1;
  height: 92rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.85);
  border: 1rpx solid #e6ecf4;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  box-shadow: 0 4rpx 16rpx rgba(59, 111, 212, 0.06);
}
.other-btn:active {
  background: #f4f8ff;
}
.other-icon {
  font-size: 30rpx;
  line-height: 1;
}
.other-text {
  font-size: 26rpx;
  color: #5c6b7a;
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
