<template>
  <view class="msg-page">
    <view class="msg-head">
      <view class="msg-head__left">
        <text class="msg-head__title">消息中心</text>
        <text class="msg-head__sub">{{ unread > 0 ? `${unread} 条未读` : '全部已读' }}</text>
      </view>
      <view v-if="unread > 0" class="msg-head__btn" :class="{ 'msg-head__btn--disabled': readingAll }" @tap="handleReadAll">
        <text class="msg-head__btn-text">{{ readingAll ? '处理中…' : '全部已读' }}</text>
      </view>
    </view>

    <view v-if="error" class="msg-error" @tap="load">
      <text class="msg-error__text">{{ error }}（点击重试）</text>
    </view>

    <view v-if="loading && !items.length" class="msg-state">
      <text class="msg-state__text">加载中…</text>
    </view>

    <view v-else-if="!items.length" class="msg-state">
      <text class="msg-state__icon">📭</text>
      <text class="msg-state__title">暂无消息</text>
      <text class="msg-state__hint">完成训练、生成周报或解锁徽章后，会在这里收到提醒</text>
    </view>

    <view v-else class="msg-list">
      <view
        v-for="item in items"
        :key="item.id"
        class="msg-card"
        :class="{ 'msg-card--read': item.read }"
        @tap="handleOpen(item)"
      >
        <view class="msg-card__icon" :class="`msg-card__icon--${item.type}`">
          <text class="msg-card__icon-text">{{ typeIcon(item.type) }}</text>
        </view>
        <view class="msg-card__body">
          <view class="msg-card__title-row">
            <text class="msg-card__title">{{ item.title }}</text>
            <view v-if="!item.read" class="msg-card__dot" />
          </view>
          <text class="msg-card__content">{{ item.content }}</text>
          <text class="msg-card__time">{{ formatRelative(item.createdAt) }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import {
  getNotifications,
  markNotificationRead,
  markAllNotificationsRead,
} from '@/api/notification'
import type { NotificationItem } from '@/types/notification'

/** tabBar 页面只能 switchTab（且不能带 query） */
const TAB_PAGES = [
  '/pages/home/home',
  '/pages/social/social',
  '/pages/relation/graph',
  '/pages/simulation/simulation',
  '/pages/profile/profile',
]

const items = ref<NotificationItem[]>([])
const unread = ref(0)
const loading = ref(false)
const error = ref('')
const readingAll = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const res = await getNotifications(50)
    if (res.code === 0) {
      items.value = res.data.items || []
      unread.value = res.data.unread ?? 0
    } else {
      error.value = (res.data as unknown as { message?: string })?.message || '加载消息失败'
    }
  } catch {
    error.value = '加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

onShow(() => {
  load()
})

onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})

function typeIcon(type: string): string {
  if (type === 'weekly_report') return '📊'
  if (type === 'streak') return '🔥'
  if (type === 'badge') return '🏅'
  return '🔔'
}

function formatRelative(iso: string): string {
  if (!iso) return ''
  const t = Date.parse(iso)
  if (Number.isNaN(t)) return iso
  const d = new Date(t)
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  const hm = `${pad(d.getHours())}:${pad(d.getMinutes())}`
  const sameDay =
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate()
  if (sameDay) return `今天 ${hm}`
  const md = `${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
  if (d.getFullYear() === now.getFullYear()) return `${md} ${hm}`
  return `${d.getFullYear()}-${md} ${hm}`
}

async function handleOpen(item: NotificationItem) {
  if (!item.read) {
    try {
      const res = await markNotificationRead(item.id)
      if (res.code === 0) {
        item.read = true
        unread.value = res.data.unread ?? Math.max(0, unread.value - 1)
      }
    } catch {
      // 标记失败不阻断跳转
    }
  }
  const link = item.link || ''
  if (!link) return
  const path = link.split('?')[0]
  if (TAB_PAGES.includes(path)) {
    uni.switchTab({ url: path })
    return
  }
  uni.navigateTo({
    url: link,
    fail: () => {
      uni.switchTab({ url: '/pages/home/home' })
    },
  })
}

async function handleReadAll() {
  if (readingAll.value || unread.value <= 0) return
  readingAll.value = true
  try {
    const res = await markAllNotificationsRead()
    if (res.code === 0) {
      items.value = items.value.map((it) => ({ ...it, read: true }))
      unread.value = res.data.unread ?? 0
      uni.showToast({ title: '已全部标记为已读', icon: 'none' })
    } else {
      uni.showToast({ title: '操作失败，请重试', icon: 'none' })
    }
  } catch {
    uni.showToast({ title: '网络异常，请重试', icon: 'none' })
  } finally {
    readingAll.value = false
  }
}
</script>

<style scoped>
.msg-page {
  min-height: 100vh;
  background: #f5f6f8;
  padding: 24rpx 24rpx 60rpx;
  box-sizing: border-box;
}

.msg-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8rpx 8rpx 24rpx;
}

.msg-head__left {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}

.msg-head__title {
  font-size: 36rpx;
  font-weight: 700;
  color: #222b3a;
}

.msg-head__sub {
  font-size: 24rpx;
  color: #8a94a6;
}

.msg-head__btn {
  padding: 12rpx 28rpx;
  border-radius: 32rpx;
  background: #ffffff;
  border: 2rpx solid #dbe6ff;
}

.msg-head__btn--disabled {
  opacity: 0.6;
}

.msg-head__btn-text {
  font-size: 24rpx;
  color: #3b6fd4;
  font-weight: 600;
}

.msg-error {
  margin-bottom: 20rpx;
  padding: 18rpx 24rpx;
  border-radius: 16rpx;
  background: #fff2f0;
}

.msg-error__text {
  font-size: 24rpx;
  color: #c45656;
}

.msg-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 160rpx 60rpx 0;
  gap: 14rpx;
}

.msg-state__icon {
  font-size: 84rpx;
}

.msg-state__title {
  font-size: 30rpx;
  font-weight: 600;
  color: #3d4a63;
}

.msg-state__text {
  font-size: 26rpx;
  color: #8a94a6;
}

.msg-state__hint {
  font-size: 24rpx;
  color: #a3adbd;
  text-align: center;
  line-height: 1.6;
}

.msg-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.msg-card {
  display: flex;
  align-items: flex-start;
  gap: 20rpx;
  padding: 26rpx 24rpx;
  background: #ffffff;
  border-radius: 20rpx;
  box-shadow: 0 4rpx 16rpx rgba(36, 60, 110, 0.06);
}

.msg-card:active {
  background: #f7f9ff;
}

.msg-card--read {
  opacity: 0.78;
}

.msg-card__icon {
  width: 76rpx;
  height: 76rpx;
  border-radius: 22rpx;
  background: #eef4ff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.msg-card__icon--weekly_report {
  background: #eaf6ff;
}

.msg-card__icon--streak {
  background: #fff3e6;
}

.msg-card__icon--badge {
  background: #fdf0ff;
}

.msg-card__icon-text {
  font-size: 38rpx;
  line-height: 1;
}

.msg-card__body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.msg-card__title-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.msg-card__title {
  font-size: 30rpx;
  font-weight: 600;
  color: #222b3a;
  flex: 1;
}

.msg-card__dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: #ff5a5f;
  flex-shrink: 0;
}

.msg-card__content {
  font-size: 25rpx;
  color: #5a6579;
  line-height: 1.6;
}

.msg-card__time {
  font-size: 22rpx;
  color: #a3adbd;
}
</style>
