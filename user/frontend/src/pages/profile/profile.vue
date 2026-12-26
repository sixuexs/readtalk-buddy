<template>
  <view class="profile-page">
    <!-- ==================== 顶部 Hero ==================== -->
    <view class="profile-hero">
      <view class="hero-blob hero-blob--pink" />
      <view class="hero-blob hero-blob--blue" />
      <view class="hero-blob hero-blob--mint" />

      <view class="hero-inner">
        <view class="hero-heading">
          <view class="hero-heading__text">
            <text class="hero-title">个人中心</text>
            <text class="hero-subtitle">你的每一点成长，都值得被看见 ✨</text>
          </view>
          <view class="hero-badge">
            <text class="hero-badge__emoji">🌟</text>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 内容区 ==================== -->
    <view class="profile-content">
      <view class="profile-layout">
        <!-- 个人资料卡 -->
        <view class="profile-card">
          <view class="profile-card__glow profile-card__glow--pink" />
          <view class="profile-card__glow profile-card__glow--blue" />

          <view class="avatar-wrap" hover-class="avatar-wrap--hover" @click="handleAvatarClick">
            <image class="avatar-img" :src="userInfo.avatar" mode="aspectFill" />
            <view class="avatar-edit">
              <text class="avatar-edit__icon">✎</text>
            </view>
          </view>

          <view class="profile-name-row">
            <text class="profile-name">{{ userInfo.name }}</text>
            <view class="level-chip">
              <text class="level-chip__text">{{ userInfo.level }} · Lv.4</text>
            </view>
          </view>
          <text class="profile-sign">愿每一次开口，都更靠近真实的自己</text>

          <view class="companion-chip">
            <text class="companion-chip__text">✨ 陪伴第 {{ userInfo.days }} 天</text>
          </view>

          <!-- 统计条 -->
          <view class="stat-strip">
            <view class="stat-cell">
              <text class="stat-num stat-num--blue">{{ dialogCount }}</text>
              <text class="stat-label">对话记录</text>
            </view>
            <view class="stat-divider" />
            <view class="stat-cell">
              <text class="stat-num stat-num--pink">{{ practiceCount }}</text>
              <text class="stat-label">实操复盘</text>
            </view>
            <view class="stat-divider" />
            <view class="stat-cell">
              <text class="stat-num stat-num--mint">{{ friendCount }}</text>
              <text class="stat-label">星图好友</text>
            </view>
          </view>
        </view>

        <!-- 功能菜单 -->
        <view class="menu-column">
          <view v-for="group in menuGroups" :key="group.title" class="menu-group">
            <text class="menu-group__title">{{ group.title }}</text>
            <view class="menu-card">
              <view
                v-for="item in group.items"
                :key="item.key"
                class="menu-item"
                hover-class="menu-item--hover"
                @click="handleMenuClick(item)"
              >
                <view class="menu-icon" :style="{ background: item.bg }">
                  <text class="menu-icon__emoji">{{ item.emoji }}</text>
                </view>
                <view class="menu-text">
                  <text class="menu-name">{{ item.title }}</text>
                  <text class="menu-desc">{{ item.desc }}</text>
                </view>
                <text class="menu-arrow">›</text>
              </view>
            </view>
          </view>

          <!-- 退出登录 -->
          <view class="logout-btn" hover-class="logout-btn--hover" @click="handleLogout">
            <text class="logout-btn__icon">🚪</text>
            <text class="logout-btn__text">退出登录</text>
          </view>

          <text class="footer-note">阅谈智伴 · 让表达更有温度</text>
        </view>
      </view>
    </view>

    <CustomTabBar />
  </view>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import CustomTabBar from '@/components/CustomTabBar.vue'
import { getSessions } from '@/api/simulation'
import { loadPracticeRecords } from '@/utils/practiceRecords'
import { MOCK_RELATION_CONTACTS } from '@/data/mockRelations'

type MenuKey =
  | 'business-card'
  | 'social-record'
  | 'simulation'
  | 'feedback'
  | 'service'
  | 'settings'

interface MenuItem {
  key: MenuKey
  title: string
  desc: string
  emoji: string
  bg: string
}

interface MenuGroup {
  title: string
  items: MenuItem[]
}

// 用户信息（与首页演示数据保持一致）
const userInfo = reactive({
  avatar: '/static/avatars/self.jpg',
  name: '小满',
  level: '沟通进阶者',
  days: 12,
})

// 功能菜单：我的服务 + 帮助与设置
const menuGroups: MenuGroup[] = [
  {
    title: '我的服务',
    items: [
      {
        key: 'business-card',
        title: '个人名片',
        desc: '展示你的专属社交名片',
        emoji: '🎴',
        bg: 'linear-gradient(145deg, #e3f1ff, #b6d8ff)',
      },
      {
        key: 'social-record',
        title: '社交记录',
        desc: '回顾每一次对话与评分',
        emoji: '📒',
        bg: 'linear-gradient(145deg, #ffe8f2, #ffc2dc)',
      },
      {
        key: 'simulation',
        title: '情景模拟',
        desc: '再和 AI 角色聊一场',
        emoji: '🎭',
        bg: 'linear-gradient(145deg, #e9e4ff, #cdbfff)',
      },
    ],
  },
  {
    title: '帮助与设置',
    items: [
      {
        key: 'feedback',
        title: '匿名反馈',
        desc: '说说你的想法与建议',
        emoji: '💌',
        bg: 'linear-gradient(145deg, #ffeede, #ffd3ad)',
      },
      {
        key: 'service',
        title: '客服',
        desc: '遇到问题，随时找我们',
        emoji: '🎧',
        bg: 'linear-gradient(145deg, #dff8ef, #a8ecd6)',
      },
      {
        key: 'settings',
        title: '设置',
        desc: '偏好与账号管理',
        emoji: '⚙️',
        bg: 'linear-gradient(145deg, #e6f0ff, #c3d6ff)',
      },
    ],
  },
]

/* ==================== 统计 ==================== */
// 与社交记录页保持一致：后端无数据时展示 3 条示例对话
const MOCK_DIALOG_COUNT = 3
const dialogCount = ref(MOCK_DIALOG_COUNT)
const practiceCount = ref(0)
const friendCount = MOCK_RELATION_CONTACTS.length

function refreshPracticeCount() {
  practiceCount.value = loadPracticeRecords().length
}

onMounted(async () => {
  refreshPracticeCount()
  try {
    const res = await getSessions()
    if (res.code === 0 && Array.isArray(res.data) && res.data.length > 0) {
      dialogCount.value = res.data.length
    } else {
      dialogCount.value = MOCK_DIALOG_COUNT
    }
  } catch {
    dialogCount.value = MOCK_DIALOG_COUNT
  }
})

onShow(() => {
  refreshPracticeCount()
})

/* ==================== 交互 ==================== */
function handleAvatarClick() {
  uni.showToast({ title: '更换头像', icon: 'none' })
}

function handleMenuClick(item: MenuItem) {
  if (item.key === 'social-record') {
    uni.switchTab({ url: '/pages/social/social' })
    return
  }
  if (item.key === 'simulation') {
    uni.switchTab({ url: '/pages/simulation/simulation' })
    return
  }
  uni.showToast({ title: item.title, icon: 'none' })
}

function handleLogout() {
  uni.showModal({
    title: '退出登录',
    content: '确定要退出登录吗？',
    confirmText: '退出',
    confirmColor: '#ff6b9d',
    success: (res) => {
      if (res.confirm) {
        uni.showToast({ title: '已退出登录', icon: 'none' })
      }
    },
  })
}
</script>

<style scoped>
/* ================================================================ */
/*  页面基础                                                         */
/* ================================================================ */
.profile-page {
  min-height: 100vh;
  box-sizing: border-box;
  padding-bottom: 220rpx;
  overflow-x: hidden;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
}

/* ================================================================ */
/*  顶部 Hero                                                        */
/* ================================================================ */
.profile-hero {
  position: relative;
  overflow: hidden;
  padding: 44rpx 32rpx 8rpx;
}

.hero-blob {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.hero-blob--pink {
  width: 340rpx;
  height: 340rpx;
  top: -110rpx;
  right: -70rpx;
  background: radial-gradient(circle, #ffd1e8 0%, rgba(255, 209, 232, 0) 70%);
}

.hero-blob--blue {
  width: 300rpx;
  height: 300rpx;
  top: 100rpx;
  left: -110rpx;
  background: radial-gradient(circle, #cbe4ff 0%, rgba(203, 228, 255, 0) 70%);
}

.hero-blob--mint {
  width: 260rpx;
  height: 260rpx;
  bottom: -90rpx;
  right: 150rpx;
  background: radial-gradient(circle, #c9f5e5 0%, rgba(201, 245, 229, 0) 70%);
}

.hero-inner {
  position: relative;
  z-index: 1;
}

.hero-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.hero-heading__text {
  flex: 1;
  min-width: 0;
}

.hero-title {
  display: block;
  font-size: 44rpx;
  font-weight: 800;
  color: #2a3441;
  letter-spacing: 2rpx;
}

.hero-subtitle {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: #6b7c8d;
}

.hero-badge {
  width: 92rpx;
  height: 92rpx;
  border-radius: 28rpx;
  background: linear-gradient(145deg, #ffe8f2, #e8f4ff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  border: 1rpx solid rgba(255, 255, 255, 0.8);
  box-shadow: 0 8rpx 20rpx rgba(255, 126, 179, 0.16);
}

.hero-badge__emoji {
  font-size: 46rpx;
  line-height: 1;
}

/* ================================================================ */
/*  内容区                                                           */
/* ================================================================ */
.profile-content {
  padding: 28rpx 32rpx 0;
}

.profile-layout {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
}

/* ================================================================ */
/*  个人资料卡                                                       */
/* ================================================================ */
.profile-card {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 44rpx 32rpx 30rpx;
  border-radius: 36rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

.profile-card__glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.profile-card__glow--pink {
  width: 320rpx;
  height: 320rpx;
  top: -160rpx;
  right: -90rpx;
  background: radial-gradient(circle, rgba(255, 182, 220, 0.36), rgba(255, 182, 220, 0) 70%);
}

.profile-card__glow--blue {
  width: 300rpx;
  height: 300rpx;
  bottom: -160rpx;
  left: -110rpx;
  background: radial-gradient(circle, rgba(159, 203, 255, 0.3), rgba(159, 203, 255, 0) 70%);
}

.avatar-wrap {
  position: relative;
  width: 160rpx;
  height: 160rpx;
  margin-bottom: 22rpx;
  flex-shrink: 0;
  transition: transform 0.15s ease;
}

.avatar-wrap--hover {
  transform: scale(0.96);
}

.avatar-img {
  width: 100%;
  height: 100%;
  box-sizing: border-box;
  border-radius: 50%;
  border: 6rpx solid #ffffff;
  background: #eef3fb;
  box-shadow: 0 10rpx 26rpx rgba(255, 126, 179, 0.24);
  display: block;
}

.avatar-edit {
  position: absolute;
  right: 0;
  bottom: 4rpx;
  width: 46rpx;
  height: 46rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #ff9ec4, #ff6b9d);
  border: 4rpx solid #ffffff;
  box-shadow: 0 4rpx 10rpx rgba(255, 107, 157, 0.32);
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}

.avatar-edit__icon {
  font-size: 20rpx;
  line-height: 1;
  color: #ffffff;
}

.profile-name-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 12rpx;
}

.profile-name {
  font-size: 40rpx;
  font-weight: 800;
  color: #2a3441;
  line-height: 1.2;
}

.level-chip {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #efeaff, #ffe8f2);
  border: 1rpx solid rgba(139, 125, 255, 0.22);
}

.level-chip__text {
  font-size: 20rpx;
  font-weight: 600;
  color: #7c6cf0;
}

.profile-sign {
  position: relative;
  z-index: 1;
  display: block;
  margin-top: 12rpx;
  font-size: 22rpx;
  color: #8e9dab;
  text-align: center;
}

.companion-chip {
  position: relative;
  z-index: 1;
  margin-top: 18rpx;
  padding: 8rpx 22rpx;
  border-radius: 999rpx;
  background: #fff6e6;
  border: 1rpx solid #ffe1b8;
}

.companion-chip__text {
  font-size: 20rpx;
  color: #d98b00;
}

/* 统计条 */
.stat-strip {
  position: relative;
  z-index: 1;
  width: 100%;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  margin-top: 30rpx;
  padding: 22rpx 8rpx;
  border-radius: 28rpx;
  background: linear-gradient(135deg, #f6faff, #fdf7ff);
  border: 1rpx solid #edf2fb;
}

.stat-cell {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}

.stat-num {
  font-size: 38rpx;
  font-weight: 800;
  line-height: 1.1;
}

.stat-num--blue {
  color: #3b9eff;
}

.stat-num--pink {
  color: #ff6b9d;
}

.stat-num--mint {
  color: #10b981;
}

.stat-label {
  font-size: 20rpx;
  color: #8e9dab;
}

.stat-divider {
  width: 1rpx;
  height: 44rpx;
  background: #e6edf6;
}

/* ================================================================ */
/*  功能菜单                                                         */
/* ================================================================ */
.menu-column {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.menu-group__title {
  display: block;
  margin: 0 8rpx 12rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: #8e9dab;
  letter-spacing: 1rpx;
}

.menu-card {
  overflow: hidden;
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 10rpx 28rpx rgba(59, 158, 255, 0.08);
}

.menu-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 24rpx 26rpx;
  transition: background-color 0.15s ease, transform 0.15s ease;
}

.menu-item + .menu-item::before {
  content: '';
  position: absolute;
  top: 0;
  left: 122rpx;
  right: 26rpx;
  height: 1rpx;
  background: #f2f0f7;
}

.menu-item--hover {
  background-color: #fbf7ff;
}

.menu-icon {
  width: 76rpx;
  height: 76rpx;
  border-radius: 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  border: 1rpx solid rgba(255, 255, 255, 0.75);
  box-shadow: 0 4rpx 10rpx rgba(59, 158, 255, 0.08);
  box-sizing: border-box;
}

.menu-icon__emoji {
  font-size: 36rpx;
  line-height: 1;
}

.menu-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.menu-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #2a3441;
}

.menu-desc {
  font-size: 20rpx;
  color: #9aa8b6;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-arrow {
  font-size: 34rpx;
  line-height: 1;
  color: #c3ccd8;
  flex-shrink: 0;
  margin-left: 4rpx;
}

/* 退出登录 */
.logout-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  padding: 26rpx 24rpx;
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1rpx solid rgba(255, 107, 157, 0.22);
  box-shadow: 0 10rpx 24rpx rgba(255, 107, 157, 0.08);
  transition: background-color 0.15s ease, transform 0.15s ease;
}

.logout-btn--hover {
  background: #fff4f8;
  transform: scale(0.99);
}

.logout-btn__icon {
  font-size: 30rpx;
  line-height: 1;
}

.logout-btn__text {
  font-size: 27rpx;
  font-weight: 600;
  color: #ff6b9d;
}

.footer-note {
  margin-top: 6rpx;
  text-align: center;
  font-size: 20rpx;
  color: #b3bfcb;
}

/* ================================================================ */
/*  宽屏适配（≥768px）                                               */
/* ================================================================ */
@media (min-width: 768px) {
  .profile-page {
    padding-bottom: 110px;
  }

  .profile-hero {
    padding: 28px 32px 8px;
  }

  .hero-blob--pink {
    width: 420px;
    height: 420px;
    top: -150px;
    right: -80px;
  }

  .hero-blob--blue {
    width: 380px;
    height: 380px;
    top: 80px;
    left: -140px;
  }

  .hero-blob--mint {
    width: 320px;
    height: 320px;
    bottom: -100px;
    right: 160px;
  }

  .hero-inner {
    max-width: 1480px;
    margin: 0 auto;
  }

  .hero-heading {
    gap: 12px;
  }

  .hero-title {
    font-size: 30px;
    letter-spacing: 1px;
  }

  .hero-subtitle {
    margin-top: 6px;
    font-size: 14px;
  }

  .hero-badge {
    width: 56px;
    height: 56px;
    border-radius: 16px;
    border-width: 1px;
    box-shadow: 0 6px 16px rgba(255, 126, 179, 0.14);
  }

  .hero-badge__emoji {
    font-size: 28px;
  }

  .profile-content {
    max-width: 1544px;
    margin: 0 auto;
    padding: 16px 32px 0;
    box-sizing: border-box;
  }

  .profile-layout {
    display: grid;
    grid-template-columns: 320px minmax(0, 1fr);
    gap: 20px;
    align-items: start;
  }

  .profile-card {
    padding: 28px 24px 22px;
    border-radius: 24px;
    border-width: 1px;
    box-shadow: 0 8px 28px rgba(59, 158, 255, 0.08);
  }

  .profile-card__glow--pink {
    width: 200px;
    height: 200px;
    top: -100px;
    right: -56px;
  }

  .profile-card__glow--blue {
    width: 190px;
    height: 190px;
    bottom: -100px;
    left: -70px;
  }

  .avatar-wrap {
    width: 100px;
    height: 100px;
    margin-bottom: 14px;
  }

  .avatar-img {
    border-width: 4px;
    box-shadow: 0 6px 18px rgba(255, 126, 179, 0.22);
  }

  .avatar-edit {
    width: 28px;
    height: 28px;
    bottom: 2px;
    border-width: 2px;
    box-shadow: 0 3px 8px rgba(255, 107, 157, 0.28);
  }

  .avatar-edit__icon {
    font-size: 12px;
  }

  .profile-name-row {
    gap: 8px;
  }

  .profile-name {
    font-size: 24px;
  }

  .level-chip {
    padding: 4px 12px;
    border-width: 1px;
  }

  .level-chip__text {
    font-size: 12px;
  }

  .profile-sign {
    margin-top: 8px;
    font-size: 13px;
  }

  .companion-chip {
    margin-top: 10px;
    padding: 5px 14px;
    border-width: 1px;
  }

  .companion-chip__text {
    font-size: 12px;
  }

  .stat-strip {
    margin-top: 20px;
    padding: 14px 8px;
    border-radius: 16px;
    border-width: 1px;
  }

  .stat-cell {
    gap: 3px;
  }

  .stat-num {
    font-size: 24px;
  }

  .stat-label {
    font-size: 12px;
  }

  .stat-divider {
    height: 30px;
  }

  .menu-column {
    gap: 18px;
  }

  .menu-group__title {
    margin: 0 4px 8px;
    font-size: 13px;
  }

  .menu-card {
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .menu-item {
    gap: 12px;
    padding: 15px 18px;
  }

  .menu-item + .menu-item::before {
    left: 76px;
    right: 18px;
  }

  .menu-icon {
    width: 46px;
    height: 46px;
    border-radius: 14px;
    border-width: 1px;
    box-shadow: 0 4px 10px rgba(59, 158, 255, 0.08);
  }

  .menu-icon__emoji {
    font-size: 22px;
  }

  .menu-text {
    gap: 2px;
  }

  .menu-name {
    font-size: 15px;
  }

  .menu-desc {
    font-size: 11px;
  }

  .menu-arrow {
    font-size: 20px;
    margin-left: 2px;
  }

  .logout-btn {
    gap: 8px;
    padding: 16px 18px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 20px rgba(255, 107, 157, 0.08);
  }

  .logout-btn__icon {
    font-size: 17px;
  }

  .logout-btn__text {
    font-size: 15px;
  }

  .footer-note {
    margin-top: 2px;
    font-size: 12px;
  }
}

/* 宽屏菜单卡片化（≥1180px）：两栏布局 + 三列菜单网格 */
@media (min-width: 1180px) {
  .profile-layout {
    grid-template-columns: 360px minmax(0, 1fr);
  }

  .menu-card {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 14px;
    overflow: visible;
    background: transparent;
    border: none;
    border-radius: 0;
    box-shadow: none;
  }

  .menu-item {
    gap: 12px;
    padding: 14px 14px;
    background: rgba(255, 255, 255, 0.92);
    border: 1px solid rgba(240, 228, 240, 0.8);
    border-radius: 18px;
    box-shadow: 0 8px 22px rgba(59, 158, 255, 0.07);
  }

  .menu-item + .menu-item::before {
    display: none;
  }

  .menu-item--hover {
    background-color: #ffffff;
    transform: translateY(-2px);
    box-shadow: 0 12px 26px rgba(59, 158, 255, 0.12);
  }

  .logout-btn {
    border-radius: 18px;
  }
}
</style>
