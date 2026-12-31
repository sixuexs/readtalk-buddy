<template>
  <view class="profile-page">
    <!-- 顶部头像区域 -->
    <view class="avatar-section">
      <view class="avatar-wrapper" @click="handleAvatarClick">
        <!-- emoji 头像（已保存过名片时） -->
        <view
          v-if="userInfo.avatar"
          class="avatar-emoji-wrap"
          :style="{ backgroundColor: avatarBgColor }"
        >
          <text class="avatar-emoji">{{ userInfo.avatar }}</text>
        </view>
        <image v-else class="avatar" src="/static/logo.png" mode="aspectFill" />
      </view>
      <text class="user-name">{{ userInfo.name }}</text>
    </view>

    <!-- 功能菜单列表 -->
    <view class="menu-section">
      <view
        class="menu-item"
        v-for="item in menuList"
        :key="item.title"
        hover-class="menu-item--hover"
        @click="handleMenuClick(item)"
      >
        <text class="menu-title">{{ item.title }}</text>
        <text v-if="item.key === 'messages' && unread > 0" class="menu-badge">{{ unread > 99 ? '99+' : unread }}</text>
      </view>
    </view>

    <CustomTabBar />
    <FloatingActionButton />
  </view>
</template>

<script setup lang="ts">
import { reactive, computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import CustomTabBar from '@/components/CustomTabBar.vue'
import FloatingActionButton from '@/components/FloatingActionButton.vue'
import { getUserProfile } from '@/api/user'
import { getUnreadNotificationCount } from '@/api/notification'
import { getAuthUser, clearAuthUser } from '@/utils/auth'
import { logoutApi } from '@/api/auth'

// 名片页 emoji 头像的配色（与 namecard.vue 保持一致）
const AVATAR_EMOJIS = [
  '🐱', '🐶', '🦊', '🐻', '🐼', '🐨', '🦁', '🐰',
  '🐯', '🐸', '🐵', '🦄', '🐷', '🐮', '🐹', '🐔',
  '🐙', '🦋', '🐢', '🐬',
]
const AVATAR_BG = [
  '#FDE68A', '#BFDBFE', '#FBCFE8', '#C7D2FE', '#A7F3D0', '#FECACA',
  '#FED7AA', '#E9D5FF', '#FCA5A5', '#A5F3FC', '#FDE047', '#F0ABFC',
  '#FDBA74', '#BAE6FD', '#BBF7D0', '#F9A8D4', '#99F6E4', '#C4B5FD',
  '#86EFAC', '#93C5FD',
]

// 用户信息：优先用登录态昵称，再由用户画像覆盖（未保存过名片时用默认值）
const authUser = getAuthUser()
const userInfo = reactive({
  avatar: authUser?.avatar || '',
  name: authUser?.nickname || '用户名',
})

const avatarBgColor = computed(() => {
  const idx = AVATAR_EMOJIS.indexOf(userInfo.avatar)
  return AVATAR_BG[idx >= 0 ? idx : 0]
})

// 加载已保存的名片信息
async function loadProfile() {
  try {
    const res = await getUserProfile()
    if (res.code === 0 && res.data) {
      if (res.data.displayName) userInfo.name = res.data.displayName
      if (res.data.avatar) userInfo.avatar = res.data.avatar
    }
  } catch {
    // 接口不可用时保持默认
  }
}

// 功能菜单列表，key 用于区分菜单项点击逻辑
const menuList = [
  { title: '个人名片', key: 'business-card' },
  { title: '提升计划', key: 'plan' },
  { title: '破冰分析', key: 'icebreak' },
  { title: '社交记录', key: 'social-record' },
  { title: '消息中心', key: 'messages' },
  { title: '退出登录', key: 'logout' },
]

/** 未读消息数（消息中心菜单角标） */
const unread = ref(0)

async function loadUnread() {
  try {
    const res = await getUnreadNotificationCount()
    unread.value = res.code === 0 ? res.data.unread : 0
  } catch {
    unread.value = 0
  }
}

// 头像点击：跳转名片页（头像/昵称在名片页维护）
function handleAvatarClick() {
  uni.navigateTo({ url: '/pages/namecard/namecard' })
}

// 菜单项点击：跳转对应功能页；退出登录弹确认框
function handleMenuClick(item: { title: string; key: string }) {
  if (item.key === 'business-card') {
    uni.navigateTo({ url: '/pages/namecard/namecard' })
    return
  }
  if (item.key === 'plan') {
    uni.navigateTo({ url: '/pages/plan/plan' })
    return
  }
  if (item.key === 'icebreak') {
    uni.navigateTo({ url: '/pages/icebreak/icebreak' })
    return
  }
  if (item.key === 'social-record') {
    uni.switchTab({ url: '/pages/social/social' })
    return
  }
  if (item.key === 'messages') {
    uni.navigateTo({ url: '/pages/messages/messages' })
    return
  }
  if (item.key === 'logout') {
    uni.showModal({
      title: '提示',
      content: '确定要退出登录吗？',
      success: async (res) => {
        if (res.confirm) {
          // 通知后端吊销 token；即使后端不可用也继续清理本地登录态
          try {
            await logoutApi()
          } catch {
            // ignore
          }
          clearAuthUser()
          uni.showToast({ title: '已退出', icon: 'none' })
          setTimeout(() => {
            uni.reLaunch({ url: '/pages/login/login' })
          }, 300)
        }
      },
    })
    return
  }
  uni.showToast({ title: item.title, icon: 'none' })
}

onShow(() => {
  loadProfile()
  loadUnread()
})

</script>

<style scoped>
.profile-page {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 140rpx;
}

/* ========== 头像区域 ========== */
.avatar-section {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 80rpx 0 60rpx;
  background-color: #ffffff;
}

.avatar-wrapper {
  width: 140rpx;
  height: 140rpx;
  border-radius: 50%;
  overflow: hidden;
  margin-bottom: 24rpx;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.08);
}

.avatar {
  width: 100%;
  height: 100%;
}

.avatar-emoji-wrap {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.avatar-emoji {
  font-size: 76rpx;
  line-height: 1;
}

.user-name {
  font-size: 32rpx;
  font-weight: 600;
  color: #333333;
}

/* ========== 菜单列表 ========== */
.menu-section {
  margin-top: 20rpx;
  background-color: #ffffff;
}

.menu-item {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100rpx;
  position: relative;
}

.menu-item + .menu-item::before {
  content: '';
  position: absolute;
  top: 0;
  left: 30rpx;
  right: 30rpx;
  height: 1rpx;
  background-color: #f0f0f0;
}

.menu-item--hover {
  background-color: #f5f5f5;
}

.menu-title {
  font-size: 30rpx;
  color: #333333;
}

.menu-badge {
  position: absolute;
  right: 40rpx;
  top: 50%;
  transform: translateY(-50%);
  min-width: 34rpx;
  height: 34rpx;
  padding: 0 10rpx;
  border-radius: 17rpx;
  background: #ff5a5f;
  color: #ffffff;
  font-size: 22rpx;
  line-height: 34rpx;
  text-align: center;
  box-sizing: border-box;
}

</style>
