<template>
  <view class="social-page">
    <!-- ==================== 顶部 Hero ==================== -->
    <view class="social-hero">
      <view class="hero-blob hero-blob--pink" />
      <view class="hero-blob hero-blob--blue" />
      <view class="hero-blob hero-blob--mint" />

      <view class="hero-inner">
        <view class="hero-heading">
          <view class="hero-heading__text">
            <text class="hero-title">社交记录</text>
            <text class="hero-subtitle">每一次开口，都在悄悄变好 ✨</text>
          </view>
          <view class="hero-book">
            <text class="hero-book__emoji">📒</text>
          </view>
        </view>

        <!-- 统计条 -->
        <view class="stat-strip">
          <view class="stat-cell">
            <text class="stat-num stat-num--blue">{{ avgScore }}</text>
            <text class="stat-label">平均分</text>
          </view>
          <view class="stat-divider" />
          <view class="stat-cell">
            <text class="stat-num stat-num--pink">{{ sessions.length }}</text>
            <text class="stat-label">对话次数</text>
          </view>
          <view class="stat-divider" />
          <view class="stat-cell">
            <text class="stat-num stat-num--mint">{{ totalMessages }}</text>
            <text class="stat-label">累计消息</text>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 内容区 ==================== -->
    <view class="social-content">
      <!-- 实操复盘入口 -->
      <view class="practice-entry" hover-class="practice-entry--hover" @click="panelVisible = true">
        <view class="practice-entry__glow" />
        <view class="practice-entry__icon">
          <text class="practice-entry__emoji">🎙</text>
        </view>
        <view class="practice-entry__text">
          <view class="practice-entry__title-row">
            <text class="practice-entry__title">实操复盘</text>
            <text class="practice-entry__tag">SenseVoice</text>
          </view>
          <text class="practice-entry__desc">真实社交时录一段音，留下一条社交记录</text>
        </view>
        <view class="practice-entry__go">
          <text class="practice-entry__go-text">开始记录</text>
          <text class="practice-entry__go-arrow">→</text>
        </view>
      </view>

      <!-- 加载骨架屏 -->
      <view v-if="loading" class="record-list">
        <view v-for="n in 3" :key="n" class="record-card record-card--skeleton">
          <view class="skeleton skeleton--ring" />
          <view class="skeleton-lines">
            <view class="skeleton skeleton--line1" />
            <view class="skeleton skeleton--line2" />
          </view>
        </view>
      </view>

      <!-- 空状态 -->
      <view v-else-if="sessions.length === 0" class="empty-state">
        <view class="empty-icon-wrap">
          <text class="empty-emoji">📭</text>
        </view>
        <text class="empty-title">还没有社交记录</text>
        <text class="empty-hint">去「情景模拟」和 AI 角色聊一场，开启你的第一条记录吧</text>
        <view class="empty-btn" @click="goSimulation">
          <text class="empty-btn__text">去情景模拟 →</text>
        </view>
      </view>

      <template v-else>
        <!-- 筛选条 -->
        <view class="filter-row">
          <view
            v-for="f in filterOptions"
            :key="f.key"
            class="filter-chip"
            :class="{ 'filter-chip--active': activeFilter === f.key }"
            @click="activeFilter = f.key"
          >
            <text class="filter-chip__text">{{ f.label }}</text>
            <text class="filter-chip__count">{{ countOf(f.key) }}</text>
          </view>
        </view>

        <!-- 分段为空 -->
        <view v-if="filteredSessions.length === 0" class="empty-state empty-state--filter">
          <view class="empty-icon-wrap">
            <text class="empty-emoji">🌱</text>
          </view>
          <text class="empty-title">这个分段暂时还没有记录</text>
          <text class="empty-hint">换个筛选看看，或者再练一次刷新记录</text>
        </view>

        <!-- 记录列表 -->
        <view v-else class="record-list">
          <view
            v-for="item in filteredSessions"
            :key="item.sessionId"
            class="record-card"
            :class="{ 'record-card--top': scoreOf(item) >= 85 }"
            @click="goChatHistory(item.sessionId, item.score)"
          >
            <!-- 左侧：环形分数 -->
            <view class="score-ring" :style="scoreRingStyle(item.score)">
              <view class="score-ring__inner">
                <text class="score-ring__num" :style="{ color: scoreTextColor(item.score) }">
                  {{ item.score ?? '--' }}
                </text>
                <text class="score-ring__unit">分</text>
              </view>
            </view>

            <!-- 中间：信息 -->
            <view class="record-info">
              <view class="record-head">
                <text class="record-emoji">{{ themeEmoji(item.theme) }}</text>
                <text class="record-theme">{{ item.theme }}</text>
                <text class="record-personality">{{ item.personality }}</text>
                <text v-if="isPractice(item.sessionId)" class="record-source">🎙 实操</text>
                <text v-if="scoreOf(item) >= 85" class="record-best">✨ 高光</text>
              </view>
              <view class="record-meta">
                <text class="record-meta__item">🕐 {{ formatTime(item.lastActivity) }}</text>
                <text class="record-meta__dot">·</text>
                <text class="record-meta__item">💬 {{ item.messageCount }} 条消息</text>
              </view>
            </view>

            <!-- 右侧：箭头 -->
            <view class="record-go">
              <text class="record-go__arrow">›</text>
            </view>
          </view>
        </view>

        <!-- 底部引导 -->
        <view
          class="practice-banner"
          hover-class="practice-banner--hover"
          @click="goSimulation"
        >
          <view class="practice-banner__deco practice-banner__deco--lg" />
          <view class="practice-banner__deco practice-banner__deco--sm" />
          <view class="practice-banner__icon">
            <text class="practice-banner__emoji">🎯</text>
          </view>
          <view class="practice-banner__text">
            <text class="practice-banner__title">想刷新记录？</text>
            <text class="practice-banner__desc">再和 AI 角色聊一场，遇见更好的自己</text>
          </view>
          <view class="practice-banner__go">
            <text class="practice-banner__go-text">去模拟</text>
            <text class="practice-banner__go-arrow">→</text>
          </view>
        </view>
      </template>
    </view>

    <PracticeRecordPanel
      :visible="panelVisible"
      @close="panelVisible = false"
      @saved="onPracticeSaved"
    />

    <CustomTabBar />
  </view>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import CustomTabBar from '@/components/CustomTabBar.vue'
import PracticeRecordPanel from '@/components/social/PracticeRecordPanel.vue'
import { getSessions } from '@/api/simulation'
import type { SessionSummary } from '@/types/simulation'
import { isPracticeSessionId, loadPracticeRecords } from '@/utils/practiceRecords'

type FilterKey = 'all' | 'high' | 'mid' | 'low'
type ScoreTier = 'high' | 'mid' | 'low'

interface FilterOption {
  key: FilterKey
  label: string
}

const remoteSessions = ref<SessionSummary[]>([])
const practiceSessions = ref<SessionSummary[]>([])
const loading = ref(true)
const panelVisible = ref(false)

/** 实操复盘的本地记录 + AI 情景模拟记录，按时间倒序合并 */
const sessions = computed<SessionSummary[]>(() =>
  [...practiceSessions.value, ...remoteSessions.value].sort(
    (a, b) => (b.lastActivity || 0) - (a.lastActivity || 0),
  ),
)

function refreshPracticeRecords() {
  practiceSessions.value = loadPracticeRecords().map((r) => r.session)
}

function isPractice(sessionId: string): boolean {
  return isPracticeSessionId(sessionId)
}

function onPracticeSaved() {
  refreshPracticeRecords()
  activeFilter.value = 'all'
  panelVisible.value = false
}

// ===== 前端示例数据（后端未返回时使用） =====
const mockSessions: SessionSummary[] = [
  {
    sessionId: 'demo-1',
    theme: '初次见面',
    personality: '开朗健谈',
    score: 85,
    messageCount: 6,
    lastActivity: Date.now() - 3600000,
  },
  {
    sessionId: 'demo-2',
    theme: '职场沟通',
    personality: '沉稳内敛',
    score: 72,
    messageCount: 4,
    lastActivity: Date.now() - 86400000,
  },
  {
    sessionId: 'demo-3',
    theme: '冲突化解',
    personality: '直率坦诚',
    score: 91,
    messageCount: 8,
    lastActivity: Date.now() - 172800000,
  },
]

onMounted(async () => {
  refreshPracticeRecords()
  try {
    const res = await getSessions()
    if (res.code === 0 && res.data && res.data.length > 0) {
      remoteSessions.value = res.data.map((s) => ({
        ...s,
        score: s.score ?? 75,
      }))
    } else {
      // 后端无数据，使用示例数据
      remoteSessions.value = mockSessions
    }
  } catch {
    // 加载失败，使用示例数据
    remoteSessions.value = mockSessions
  } finally {
    loading.value = false
  }
})

onShow(() => {
  refreshPracticeRecords()
})

// 跳转到聊天记录（只读）
const goChatHistory = (sessionId: string, score?: number | null) => {
  const scoreParam = score != null ? `&score=${score}` : ''
  uni.navigateTo({ url: `/pages/social/chat-history?sessionId=${sessionId}${scoreParam}` })
}

const goSimulation = () => {
  uni.switchTab({ url: '/pages/simulation/simulation' })
}

/* ==================== 分数 & 主题映射 ==================== */
const scoreColorMap: Record<ScoreTier, { start: string; end: string; text: string }> = {
  high: { start: '#FFB1D3', end: '#FF6B9D', text: '#FF5C9A' },
  mid: { start: '#8CC8FF', end: '#3B9EFF', text: '#2F8BEF' },
  low: { start: '#FFD08A', end: '#FFA11E', text: '#F2990F' },
}

function scoreOf(item: SessionSummary): number {
  return item.score ?? 75
}

function scoreTier(score: number): ScoreTier {
  if (score >= 85) return 'high'
  if (score >= 70) return 'mid'
  return 'low'
}

/** 环形进度：按分数着色，与首页能量环呼应 */
function scoreRingStyle(score: number | null) {
  const s = Math.max(0, Math.min(100, score ?? 75))
  const tier = scoreColorMap[scoreTier(s)]
  return {
    background: `conic-gradient(from 210deg, ${tier.start} 0%, ${tier.end} ${s}%, #EEF3FB ${s}%, #EEF3FB 100%)`,
  }
}

function scoreTextColor(score: number | null): string {
  return scoreColorMap[scoreTier(score ?? 75)].text
}

const themeEmojiMap: Record<string, string> = {
  初次见面: '☕',
  读书交流: '📚',
  读后感分享: '📖',
  面试演练: '💼',
  日常闲聊: '💬',
  职场沟通: '🏢',
  冲突化解: '🤝',
}

function themeEmoji(theme: string): string {
  return themeEmojiMap[theme] ?? '💬'
}

/* ==================== 统计 ==================== */
const avgScore = computed(() => {
  if (!sessions.value.length) return '--'
  const sum = sessions.value.reduce((acc, s) => acc + scoreOf(s), 0)
  return Math.round(sum / sessions.value.length)
})

const totalMessages = computed(() =>
  sessions.value.reduce((acc, s) => acc + (s.messageCount || 0), 0),
)

/* ==================== 筛选 ==================== */
const filterOptions: FilterOption[] = [
  { key: 'all', label: '全部' },
  { key: 'high', label: '高光 85+' },
  { key: 'mid', label: '进阶 70-84' },
  { key: 'low', label: '加油 <70' },
]

const activeFilter = ref<FilterKey>('all')

function matchFilter(item: SessionSummary, key: FilterKey): boolean {
  if (key === 'all') return true
  const s = scoreOf(item)
  if (key === 'high') return s >= 85
  if (key === 'mid') return s >= 70 && s < 85
  return s < 70
}

function countOf(key: FilterKey): number {
  return sessions.value.filter((item) => matchFilter(item, key)).length
}

const filteredSessions = computed(() =>
  sessions.value.filter((item) => matchFilter(item, activeFilter.value)),
)

/* ==================== 时间格式化 ==================== */
function formatTime(ts: number): string {
  if (!ts) return ''
  const d = new Date(ts)
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  const hm = `${pad(d.getHours())}:${pad(d.getMinutes())}`
  const startOfDay = (x: Date) =>
    new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime()
  const diffDays = Math.round((startOfDay(now) - startOfDay(d)) / 86400000)
  if (diffDays === 0) return `今天 ${hm}`
  if (diffDays === 1) return `昨天 ${hm}`
  if (diffDays === 2) return `前天 ${hm}`
  if (d.getFullYear() === now.getFullYear()) {
    return `${d.getMonth() + 1}月${d.getDate()}日 ${hm}`
  }
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日`
}
</script>

<style scoped>
/* ================================================================ */
/*  页面基础                                                         */
/* ================================================================ */
.social-page {
  min-height: 100vh;
  box-sizing: border-box;
  padding-bottom: 220rpx;
  overflow-x: hidden;
  background: linear-gradient(165deg, #FFF0F8 0%, #F0F6FF 45%, #F2FFF8 100%);
}

/* ================================================================ */
/*  顶部 Hero                                                        */
/* ================================================================ */
.social-hero {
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
  background: radial-gradient(circle, #FFD1E8 0%, rgba(255, 209, 232, 0) 70%);
}

.hero-blob--blue {
  width: 300rpx;
  height: 300rpx;
  top: 100rpx;
  left: -110rpx;
  background: radial-gradient(circle, #CBE4FF 0%, rgba(203, 228, 255, 0) 70%);
}

.hero-blob--mint {
  width: 260rpx;
  height: 260rpx;
  bottom: -90rpx;
  right: 150rpx;
  background: radial-gradient(circle, #C9F5E5 0%, rgba(201, 245, 229, 0) 70%);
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

.hero-book {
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

.hero-book__emoji {
  font-size: 46rpx;
  line-height: 1;
}

/* 统计条 */
.stat-strip {
  display: flex;
  align-items: center;
  margin-top: 28rpx;
  padding: 24rpx 8rpx;
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.86);
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 28rpx rgba(59, 158, 255, 0.1);
}

.stat-cell {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
}

.stat-num {
  font-size: 40rpx;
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
  height: 48rpx;
  background: #eef2f7;
}

/* ================================================================ */
/*  内容区                                                           */
/* ================================================================ */
.social-content {
  padding: 28rpx 32rpx 0;
}

/* 实操复盘入口 */
.practice-entry {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 24rpx;
  padding: 24rpx 24rpx;
  border-radius: 32rpx;
  background: linear-gradient(122deg, #eaf4ff 0%, #efeaff 46%, #ffe9f3 100%);
  border: 1rpx solid rgba(107, 150, 255, 0.24);
  box-shadow: 0 10rpx 28rpx rgba(107, 150, 255, 0.16);
  transition: transform 0.15s ease;
}

.practice-entry--hover {
  transform: scale(0.985);
}

.practice-entry__glow {
  position: absolute;
  width: 220rpx;
  height: 220rpx;
  border-radius: 50%;
  top: -110rpx;
  right: 80rpx;
  background: rgba(255, 255, 255, 0.5);
  pointer-events: none;
}

.practice-entry__icon {
  position: relative;
  width: 84rpx;
  height: 84rpx;
  border-radius: 26rpx;
  background: linear-gradient(145deg, #6bb8ff, #8b7dff);
  box-shadow: 0 8rpx 20rpx rgba(107, 150, 255, 0.32);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.practice-entry__emoji {
  font-size: 42rpx;
  line-height: 1;
}

.practice-entry__text {
  position: relative;
  flex: 1;
  min-width: 0;
}

.practice-entry__title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8rpx 10rpx;
}

.practice-entry__title {
  font-size: 30rpx;
  font-weight: 800;
  color: #2a3441;
}

.practice-entry__tag {
  font-size: 18rpx;
  font-weight: 600;
  color: #5b4dd6;
  background: rgba(255, 255, 255, 0.72);
  border: 1rpx solid rgba(139, 125, 255, 0.3);
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  line-height: 1.5;
}

.practice-entry__desc {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #6b7c8d;
  line-height: 1.5;
}

.practice-entry__go {
  position: relative;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 4rpx;
  padding: 14rpx 20rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 6rpx 16rpx rgba(107, 150, 255, 0.3);
}

.practice-entry__go-text {
  font-size: 22rpx;
  font-weight: 600;
  color: #ffffff;
  white-space: nowrap;
}

.practice-entry__go-arrow {
  font-size: 24rpx;
  font-weight: 700;
  color: #ffffff;
  line-height: 1;
}

/* 筛选条 */
.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-bottom: 24rpx;
}

.filter-chip {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 24rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.82);
  border: 1rpx solid #edf1f7;
  transition: all 0.2s ease;
}

.filter-chip:active {
  transform: scale(0.96);
}

.filter-chip__text {
  font-size: 24rpx;
  color: #5c6b7a;
  font-weight: 500;
  white-space: nowrap;
}

.filter-chip__count {
  font-size: 20rpx;
  color: #a8b4c0;
  font-weight: 600;
}

.filter-chip--active {
  background: linear-gradient(135deg, #6bb8ff, #3b9eff);
  border-color: transparent;
  box-shadow: 0 6rpx 16rpx rgba(59, 158, 255, 0.28);
}

.filter-chip--active .filter-chip__text {
  color: #ffffff;
  font-weight: 600;
}

.filter-chip--active .filter-chip__count {
  color: rgba(255, 255, 255, 0.85);
}

/* 记录列表 */
.record-list {
  display: grid;
  grid-template-columns: 1fr;
  gap: 20rpx;
}

.record-card {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 26rpx 24rpx;
  background: #ffffff;
  border-radius: 28rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 10rpx 26rpx rgba(59, 158, 255, 0.08);
  transition: transform 0.16s ease, box-shadow 0.16s ease;
}

.record-card:active {
  transform: scale(0.985);
  box-shadow: 0 4rpx 12rpx rgba(59, 158, 255, 0.08);
}

.record-card--top {
  border-color: rgba(255, 126, 179, 0.35);
  box-shadow: 0 10rpx 26rpx rgba(255, 107, 157, 0.12);
}

/* 左侧：分数环 */
.score-ring {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.score-ring__inner {
  width: 78rpx;
  height: 78rpx;
  border-radius: 50%;
  background: #ffffff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  box-shadow: inset 0 0 0 1rpx rgba(240, 228, 240, 0.6);
}

.score-ring__num {
  font-size: 30rpx;
  font-weight: 800;
  line-height: 1.05;
}

.score-ring__unit {
  font-size: 16rpx;
  color: #a0acb8;
  line-height: 1.2;
}

/* 中间：信息 */
.record-info {
  flex: 1;
  min-width: 0;
}

.record-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8rpx 10rpx;
}

.record-emoji {
  font-size: 28rpx;
  line-height: 1;
}

.record-theme {
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.record-personality {
  font-size: 20rpx;
  color: #3b9eff;
  background: #ebf4ff;
  padding: 4rpx 14rpx;
  border-radius: 10rpx;
  line-height: 1.4;
}

.record-best {
  font-size: 20rpx;
  font-weight: 600;
  color: #e91e8c;
  background: #ffe8f2;
  padding: 4rpx 14rpx;
  border-radius: 10rpx;
  line-height: 1.4;
}

.record-source {
  font-size: 20rpx;
  font-weight: 600;
  color: #6d5ae0;
  background: #efecff;
  padding: 4rpx 14rpx;
  border-radius: 10rpx;
  line-height: 1.4;
}

.record-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
}

.record-meta__item {
  font-size: 21rpx;
  color: #8e9dab;
}

.record-meta__dot {
  font-size: 21rpx;
  color: #c9d4e0;
}

/* 右侧：箭头 */
.record-go {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  background: #f3f8ff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.record-go__arrow {
  font-size: 32rpx;
  font-weight: 600;
  color: #6bb8ff;
  line-height: 1;
  margin-top: -4rpx;
}

.record-card--top .record-go {
  background: #fff1f7;
}

.record-card--top .record-go__arrow {
  color: #ff7eb3;
}

/* 骨架屏 */
.record-card--skeleton {
  pointer-events: none;
}

.skeleton {
  background: linear-gradient(90deg, #f1f4f9 25%, #f8fafd 50%, #f1f4f9 75%);
  background-size: 200% 100%;
  animation: shimmer 1.3s ease-in-out infinite;
}

.skeleton--ring {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  flex-shrink: 0;
}

.skeleton-lines {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.skeleton--line1 {
  height: 30rpx;
  width: 55%;
  border-radius: 12rpx;
}

.skeleton--line2 {
  height: 22rpx;
  width: 80%;
  border-radius: 10rpx;
}

@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

/* 空状态 */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 80rpx 32rpx 40rpx;
}

.empty-state--filter {
  padding-top: 48rpx;
}

.empty-icon-wrap {
  width: 148rpx;
  height: 148rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #ffe8f2, #e8f4ff);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 12rpx 28rpx rgba(255, 126, 179, 0.18);
}

.empty-emoji {
  font-size: 68rpx;
  line-height: 1;
}

.empty-title {
  margin-top: 26rpx;
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.empty-hint {
  margin-top: 10rpx;
  max-width: 480rpx;
  font-size: 22rpx;
  line-height: 1.6;
  color: #8e9dab;
}

.empty-btn {
  margin-top: 28rpx;
  padding: 16rpx 44rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #3b9eff);
  box-shadow: 0 8rpx 20rpx rgba(59, 158, 255, 0.28);
  transition: transform 0.15s ease;
}

.empty-btn:active {
  transform: scale(0.96);
}

.empty-btn__text {
  font-size: 26rpx;
  font-weight: 600;
  color: #ffffff;
}

/* 底部引导条 */
.practice-banner {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 28rpx;
  padding: 24rpx 28rpx;
  border-radius: 32rpx;
  background: linear-gradient(120deg, #e8f4ff 0%, #f0edff 48%, #ffe8f2 100%);
  border: 1rpx solid rgba(59, 158, 255, 0.18);
  box-shadow: 0 8rpx 24rpx rgba(59, 158, 255, 0.12);
  transition: transform 0.15s ease;
}

.practice-banner--hover {
  transform: scale(0.985);
}

.practice-banner__deco {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.45);
  pointer-events: none;
}

.practice-banner__deco--lg {
  width: 180rpx;
  height: 180rpx;
  top: -80rpx;
  right: 60rpx;
}

.practice-banner__deco--sm {
  width: 100rpx;
  height: 100rpx;
  bottom: -46rpx;
  left: 120rpx;
  background: rgba(255, 255, 255, 0.35);
}

.practice-banner__icon {
  position: relative;
  width: 80rpx;
  height: 80rpx;
  border-radius: 24rpx;
  background: linear-gradient(145deg, #8cc8ff, #b8a6ff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 6rpx 16rpx rgba(59, 158, 255, 0.25);
}

.practice-banner__emoji {
  font-size: 40rpx;
  line-height: 1;
}

.practice-banner__text {
  position: relative;
  flex: 1;
  min-width: 0;
}

.practice-banner__title {
  display: block;
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.practice-banner__desc {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #6b7c8d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.practice-banner__go {
  position: relative;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 6rpx;
  padding: 14rpx 22rpx;
  border-radius: 999rpx;
  background: linear-gradient(145deg, #6bb8ff, #3b9eff);
  box-shadow: 0 6rpx 16rpx rgba(59, 158, 255, 0.3);
}

.practice-banner__go-text {
  font-size: 24rpx;
  font-weight: 600;
  color: #ffffff;
  white-space: nowrap;
}

.practice-banner__go-arrow {
  font-size: 26rpx;
  font-weight: 700;
  color: #ffffff;
  line-height: 1;
}

/* ================================================================ */
/*  宽屏适配（≥768px）                                               */
/* ================================================================ */
@media (min-width: 768px) {
  .social-page {
    padding-bottom: 110px;
  }

  .social-hero {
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

  .hero-book {
    width: 56px;
    height: 56px;
    border-radius: 16px;
    border-width: 1px;
  }

  .hero-book__emoji {
    font-size: 28px;
  }

  .stat-strip {
    margin-top: 22px;
    padding: 18px 12px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .stat-cell {
    gap: 4px;
  }

  .stat-num {
    font-size: 26px;
  }

  .stat-label {
    font-size: 12px;
  }

  .stat-divider {
    height: 32px;
  }

  .social-content {
    max-width: 1544px;
    margin: 0 auto;
    padding: 16px 32px 0;
    box-sizing: border-box;
  }

  .practice-entry {
    gap: 14px;
    margin-bottom: 16px;
    padding: 16px 18px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(107, 150, 255, 0.14);
  }

  .practice-entry__glow {
    width: 140px;
    height: 140px;
    top: -72px;
    right: 100px;
  }

  .practice-entry__icon {
    width: 50px;
    height: 50px;
    border-radius: 15px;
    box-shadow: 0 6px 14px rgba(107, 150, 255, 0.28);
  }

  .practice-entry__emoji {
    font-size: 25px;
  }

  .practice-entry__title-row {
    gap: 5px 7px;
  }

  .practice-entry__title {
    font-size: 17px;
  }

  .practice-entry__tag {
    font-size: 10px;
    padding: 1px 8px;
    border-width: 1px;
  }

  .practice-entry__desc {
    margin-top: 3px;
    font-size: 12px;
  }

  .practice-entry__go {
    gap: 3px;
    padding: 9px 14px;
    box-shadow: 0 5px 12px rgba(107, 150, 255, 0.28);
  }

  .practice-entry__go-text {
    font-size: 12px;
  }

  .practice-entry__go-arrow {
    font-size: 13px;
  }

  .filter-row {
    gap: 10px;
    margin-bottom: 16px;
  }

  .filter-chip {
    gap: 6px;
    padding: 8px 15px;
    border-width: 1px;
  }

  .filter-chip__text {
    font-size: 13px;
  }

  .filter-chip__count {
    font-size: 11px;
  }

  .record-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 16px;
  }

  .record-card {
    gap: 14px;
    padding: 18px 16px;
    border-radius: 18px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .record-card--top {
    box-shadow: 0 8px 24px rgba(255, 107, 157, 0.14);
  }

  .score-ring {
    width: 62px;
    height: 62px;
  }

  .score-ring__inner {
    width: 48px;
    height: 48px;
  }

  .score-ring__num {
    font-size: 19px;
  }

  .score-ring__unit {
    font-size: 10px;
  }

  .record-head {
    gap: 5px 7px;
  }

  .record-emoji {
    font-size: 17px;
  }

  .record-theme {
    font-size: 17px;
  }

  .record-personality,
  .record-best,
  .record-source {
    font-size: 12px;
    padding: 2px 8px;
    border-radius: 6px;
  }

  .record-meta {
    gap: 6px;
    margin-top: 8px;
  }

  .record-meta__item,
  .record-meta__dot {
    font-size: 12px;
  }

  .record-go {
    width: 34px;
    height: 34px;
  }

  .record-go__arrow {
    font-size: 20px;
    margin-top: -2px;
  }

  .skeleton--ring {
    width: 62px;
    height: 62px;
  }

  .skeleton-lines {
    gap: 10px;
  }

  .skeleton--line1 {
    height: 18px;
    border-radius: 8px;
  }

  .skeleton--line2 {
    height: 14px;
    border-radius: 7px;
  }

  .empty-state {
    padding: 64px 24px 32px;
  }

  .empty-state--filter {
    padding-top: 32px;
  }

  .empty-icon-wrap {
    width: 92px;
    height: 92px;
  }

  .empty-emoji {
    font-size: 42px;
  }

  .empty-title {
    margin-top: 18px;
    font-size: 18px;
  }

  .empty-hint {
    margin-top: 8px;
    max-width: 420px;
    font-size: 13px;
  }

  .empty-btn {
    margin-top: 20px;
    padding: 10px 28px;
  }

  .empty-btn__text {
    font-size: 14px;
  }

  .practice-banner {
    gap: 16px;
    margin-top: 20px;
    padding: 16px 22px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.1);
  }

  .practice-banner__icon {
    width: 46px;
    height: 46px;
    border-radius: 14px;
  }

  .practice-banner__emoji {
    font-size: 24px;
  }

  .practice-banner__title {
    font-size: 17px;
  }

  .practice-banner__desc {
    margin-top: 3px;
    font-size: 12px;
  }

  .practice-banner__go {
    gap: 4px;
    padding: 9px 16px;
  }

  .practice-banner__go-text {
    font-size: 13px;
  }

  .practice-banner__go-arrow {
    font-size: 14px;
  }

  .practice-banner__deco--lg {
    width: 120px;
    height: 120px;
    top: -56px;
    right: 80px;
  }

  .practice-banner__deco--sm {
    width: 64px;
    height: 64px;
    bottom: -30px;
    left: 140px;
  }
}

/* 超宽屏（≥1400px）：记录三列排布 */
@media (min-width: 1400px) {
  .record-list {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
