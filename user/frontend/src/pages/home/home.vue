<template>
  <view class="home-page">
    <!-- ==================== 顶部问候区 ==================== -->
    <view class="hero">
      <view class="hero-blob hero-blob--pink" />
      <view class="hero-blob hero-blob--blue" />
      <view class="hero-blob hero-blob--mint" />

      <view class="hero-inner">
        <view class="hero-top">
          <view class="hero-left">
            <view class="greet-line">
              <text class="greet-text">{{ greeting }}，{{ userInfo.name }}</text>
              <text class="greet-emoji">👋</text>
            </view>
            <view class="hero-meta">
              <text class="hero-date">{{ dateText }}</text>
              <view class="hero-chip">
                <text class="hero-chip-text">✨ 陪伴第 {{ userInfo.days }} 天</text>
              </view>
              <view class="hero-chip hero-chip--blue">
                <text class="hero-chip-text">{{ userInfo.level }}</text>
              </view>
            </view>
          </view>

          <view class="avatar-wrap" @click="goProfile">
            <image class="avatar-img" :src="userInfo.avatar" mode="aspectFill" />
            <view class="avatar-tag">
              <text class="avatar-tag-text">Lv.4</text>
            </view>
          </view>
        </view>

        <!-- 心情打卡 -->
        <view class="mood-card">
          <view class="mood-head">
            <text class="mood-title">今天心情怎么样？</text>
            <text class="mood-status">{{ currentMood ? `已打卡 · ${currentMood.label}` : '点一下记录心情' }}</text>
          </view>
          <view class="mood-list">
            <view
              v-for="m in moodOptions"
              :key="m.key"
              class="mood-item"
              :class="{ 'mood-item--active': selectedMood === m.key }"
              @click="selectMood(m.key)"
            >
              <view
                class="mood-emoji-box"
                :style="{ backgroundColor: selectedMood === m.key ? m.bg : 'transparent' }"
              >
                <text class="mood-emoji">{{ m.emoji }}</text>
              </view>
              <text class="mood-label">{{ m.label }}</text>
            </view>
          </view>
          <view v-if="currentMood" class="mood-tip">
            <text class="mood-tip-text">💡 {{ currentMood.tip }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 内容区 ==================== -->
    <view class="home-content">
      <!-- 社交能量卡 -->
      <view class="card energy-card">
        <view class="card-head">
          <view class="card-head-left">
            <text class="card-title">我的社交能量</text>
            <text class="card-subtitle">基于近 7 天的对话表现</text>
          </view>
          <view class="delta-chip">
            <text class="delta-text">📈 较上周 +{{ energyDelta }}</text>
          </view>
        </view>

        <view class="energy-body">
          <view class="ring-wrap" :style="ringStyle">
            <view class="ring-inner">
              <view class="ring-score-row">
                <text class="ring-score">{{ energyScore }}</text>
                <text class="ring-unit">分</text>
              </view>
              <text class="ring-label">社交力指数</text>
            </view>
          </view>
          <view class="energy-side">
            <text class="energy-summary">你的表达很有温度，共情倾听还能再进一步，继续保持自己的节奏吧 ✨</text>
            <view class="energy-tags">
              <view class="energy-tag energy-tag--pink">
                <text class="energy-tag-text">🌟 超过 78% 的学习者</text>
              </view>
              <view class="energy-tag energy-tag--mint">
                <text class="energy-tag-text">🔥 连续打卡 5 天</text>
              </view>
            </view>
          </view>
        </view>

        <view class="ability-list">
          <view
            v-for="item in abilities"
            :key="item.key"
            class="ability-row"
            :class="{ 'ability-row--active': activeAbility === item.key }"
            @click="activeAbility = item.key"
          >
            <view class="ability-name-wrap">
              <text class="ability-emoji">{{ item.emoji }}</text>
              <text class="ability-name">{{ item.name }}</text>
            </view>
            <view class="ability-bar">
              <view
                class="ability-bar-fill"
                :style="{ width: item.score + '%', background: `linear-gradient(90deg, ${item.color}80, ${item.color})` }"
              />
            </view>
            <text class="ability-score">{{ item.score }}</text>
          </view>
        </view>

        <view class="ability-advice">
          <text class="ability-advice-icon">💡</text>
          <text class="ability-advice-text">{{ activeAbilityItem.advice }}</text>
        </view>
      </view>

      <!-- 今日推荐 + 快捷入口 -->
      <view class="pair">
        <view class="pair-item recommend-card" :style="{ background: currentRecommend.gradient }">
          <view class="recommend-deco recommend-deco--lg" />
          <view class="recommend-deco recommend-deco--sm" />

          <view class="recommend-top">
            <view class="recommend-badge">
              <text class="recommend-badge-text">✨ 每日推荐</text>
            </view>
            <view class="recommend-shuffle" @click="switchRecommend">
              <text class="recommend-shuffle-text">🎲 换一个</text>
            </view>
          </view>

          <view class="recommend-main" :key="recommendIndex">
            <view class="recommend-emoji-wrap">
              <text class="recommend-emoji">{{ currentRecommend.emoji }}</text>
            </view>
            <text class="recommend-title">{{ currentRecommend.title }}</text>
            <text class="recommend-desc">{{ currentRecommend.desc }}</text>
            <view class="recommend-tags">
              <text class="recommend-tag">⏱ 约 {{ currentRecommend.minutes }} 分钟</text>
              <text class="recommend-tag">{{ currentRecommend.tag }}</text>
              <text class="recommend-tag">{{ currentRecommend.theme }}</text>
            </view>
          </view>

          <view class="recommend-btn" :style="{ color: currentRecommend.btnColor }" @click="goSimulation">
            <text class="recommend-btn-text">开始模拟</text>
            <text class="recommend-btn-arrow">→</text>
          </view>
        </view>

        <view class="pair-item card quick-card">
          <view class="card-head">
            <text class="card-title">快捷入口</text>
          </view>
          <view class="quick-grid">
            <view
              v-for="entry in quickEntries"
              :key="entry.key"
              class="quick-item"
              @click="goTab(entry.url)"
            >
              <view class="quick-icon" :style="{ backgroundColor: entry.bg }">
                <text class="quick-emoji">{{ entry.emoji }}</text>
              </view>
              <view class="quick-info">
                <text class="quick-title">{{ entry.title }}</text>
                <text class="quick-desc">{{ entry.desc }}</text>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 本周成长轨迹 + 最近对话 -->
      <view class="pair">
        <view class="pair-item card trend-card">
          <view class="card-head">
            <view class="card-head-left">
              <text class="card-title">本周成长轨迹</text>
              <text class="card-subtitle">每天一点点，表达更从容</text>
            </view>
            <text class="card-link-text">共 {{ totalWeekMinutes }} 分钟</text>
          </view>

          <view class="trend-bars">
            <view
              v-for="(day, index) in weekdayBars"
              :key="index"
              class="trend-col"
              @click="selectedDayIndex = index"
            >
              <view class="bar-slot">
                <view
                  class="bar"
                  :class="{
                    'bar--today': day.isToday,
                    'bar--selected': selectedDayIndex === index && !day.isToday,
                    'bar--empty': day.minutes === 0,
                  }"
                  :style="{ height: day.heightPct + '%' }"
                />
              </view>
              <text class="trend-label" :class="{ 'trend-label--active': selectedDayIndex === index }">
                {{ day.label }}
              </text>
            </view>
          </view>

          <view class="trend-detail">
            <view class="trend-detail-badge">
              <text class="trend-detail-badge-text">周{{ selectedDay.label }}</text>
            </view>
            <text class="trend-detail-text">{{ selectedDayDetail }}</text>
          </view>

          <view class="trend-stats">
            <view class="trend-stat">
              <text class="trend-stat-num">{{ totalWeekSessions }}</text>
              <text class="trend-stat-label">本周模拟</text>
            </view>
            <view class="trend-stat-divider" />
            <view class="trend-stat">
              <text class="trend-stat-num">{{ totalWeekMinutes }}</text>
              <text class="trend-stat-label">训练分钟</text>
            </view>
            <view class="trend-stat-divider" />
            <view class="trend-stat">
              <text class="trend-stat-num">5</text>
              <text class="trend-stat-label">连续打卡</text>
            </view>
          </view>
        </view>

        <view class="pair-item card recent-card">
          <view class="card-head">
            <text class="card-title">最近对话</text>
            <view class="card-link" @click="goSocial">
              <text class="card-link-text">全部记录 ›</text>
            </view>
          </view>
          <view class="recent-list">
            <view
              v-for="item in visibleSessions"
              :key="item.sessionId"
              class="recent-item"
              @click="goChatHistory(item)"
            >
              <view class="recent-score" :style="{ background: item.gradient }">
                <text class="recent-score-num">{{ item.score }}</text>
                <text class="recent-score-unit">分</text>
              </view>
              <view class="recent-info">
                <view class="recent-info-top">
                  <text class="recent-theme">{{ item.theme }}</text>
                  <text class="recent-personality">{{ item.personality }}</text>
                </view>
                <view class="recent-info-bottom">
                  <text class="recent-time">{{ item.timeText }}</text>
                  <text class="recent-count">{{ item.messageCount }} 条消息</text>
                </view>
              </view>
              <text class="recent-arrow">›</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 徽章 + 每日小贴士 -->
      <view class="pair">
        <view class="pair-item card badge-card">
          <view class="card-head">
            <text class="card-title">我的徽章</text>
            <text class="card-link-text">{{ unlockedBadgeCount }} / {{ badges.length }} 已解锁</text>
          </view>
          <view class="badge-grid">
            <view
              v-for="badge in badges"
              :key="badge.name"
              class="badge-item"
              :class="{ 'badge-item--locked': !badge.unlocked }"
              @click="showBadge(badge)"
            >
              <view class="badge-icon" :style="{ backgroundColor: badge.unlocked ? badge.bg : '#F1F3F6' }">
                <text class="badge-emoji">{{ badge.emoji }}</text>
              </view>
              <text class="badge-name">{{ badge.name }}</text>
              <text class="badge-desc">{{ badge.unlocked ? badge.desc : '🔒 ' + badge.desc }}</text>
            </view>
          </view>
        </view>

        <view class="pair-item card tip-card">
          <view class="card-head">
            <text class="card-title">每日沟通小贴士</text>
            <view class="card-link" @click="nextTip">
              <text class="card-link-text">🔄 换一条</text>
            </view>
          </view>
          <view class="tip-body" :key="tipIndex">
            <text class="tip-quote">“</text>
            <text class="tip-emoji">{{ currentTip.emoji }}</text>
            <text class="tip-text">{{ currentTip.text }}</text>
            <text class="tip-from">—— {{ currentTip.from }}</text>
          </view>
        </view>
      </view>
    </view>

    <CustomTabBar />
    <FloatingActionButton />
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import CustomTabBar from '@/components/CustomTabBar.vue'
import FloatingActionButton from '@/components/FloatingActionButton.vue'

/* ==================== 类型定义 ==================== */
type MoodKey = 'happy' | 'good' | 'calm' | 'tired' | 'upset'

interface MoodOption {
  key: MoodKey
  emoji: string
  label: string
  tip: string
  bg: string
}

interface AbilityItem {
  key: string
  emoji: string
  name: string
  score: number
  color: string
  advice: string
}

interface RecommendItem {
  emoji: string
  theme: string
  title: string
  desc: string
  minutes: number
  tag: string
  gradient: string
  btnColor: string
}

interface QuickEntry {
  key: string
  emoji: string
  title: string
  desc: string
  bg: string
  url: string
}

interface TrendBar {
  label: string
  minutes: number
  sessions: number
  score: number
  isToday: boolean
  heightPct: number
}

interface RecentSession {
  sessionId: string
  theme: string
  personality: string
  score: number
  messageCount: number
  timeText: string
  gradient: string
}

interface BadgeItem {
  emoji: string
  name: string
  desc: string
  unlocked: boolean
  bg: string
}

interface TipItem {
  emoji: string
  text: string
  from: string
}

/* ==================== 时间与问候 ==================== */
const now = ref(new Date())
const weekdayNames = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

const greeting = computed(() => {
  const h = now.value.getHours()
  if (h < 5) return '夜深了'
  if (h < 11) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const dateText = computed(() => {
  const d = now.value
  return `${d.getMonth() + 1}月${d.getDate()}日 · ${weekdayNames[d.getDay()] ?? ''}`
})

onShow(() => {
  now.value = new Date()
})

/* ==================== 用户信息（本地演示数据） ==================== */
const userInfo = reactive({
  name: '小满',
  avatar: '/static/头像示例/v2-9c5597621d3d2d2070f30633ada5822a_r.jpg',
  level: '沟通进阶者',
  days: 12,
})

/* ==================== 心情打卡 ==================== */
const moodOptions: MoodOption[] = [
  { key: 'happy', emoji: '😄', label: '超开心', tip: '把这份好心情分享给身边的人吧', bg: '#FFE3F0' },
  { key: 'good', emoji: '🙂', label: '还不错', tip: '平静的状态很适合来一次轻松的对话', bg: '#E3F1FF' },
  { key: 'calm', emoji: '😌', label: '很平静', tip: '慢下来，也能听见对方的情绪', bg: '#E0F8EF' },
  { key: 'tired', emoji: '😮‍💨', label: '有点累', tip: '先深呼吸，今天可以从简单的闲聊开始', bg: '#FFF1DD' },
  { key: 'upset', emoji: '😤', label: '小烦躁', tip: '试试用「我信息」表达感受，别急着评判', bg: '#EEE8FF' },
]
const selectedMood = ref<MoodKey>('good')
const currentMood = computed<MoodOption | null>(
  () => moodOptions.find((m) => m.key === selectedMood.value) ?? null,
)

function selectMood(mood: MoodKey) {
  selectedMood.value = mood
}

/* ==================== 社交能量 ==================== */
const energyScore = 86
const energyDelta = 5

const abilities: AbilityItem[] = [
  { key: 'express', emoji: '🗣️', name: '清晰表达', score: 88, color: '#3B9EFF', advice: '你说的话已经很清楚啦，下次可以试着先给结论、再补细节。' },
  { key: 'logic', emoji: '🧩', name: '逻辑条理', score: 82, color: '#A78BFA', advice: '用「首先 / 其次 / 最后」串起观点，对话会更有条理。' },
  { key: 'empathy', emoji: '💗', name: '共情倾听', score: 82, color: '#FF7EB3', advice: '复述对方的关键词再回应，比如「你刚才说的…我理解是…」。' },
  { key: 'relax', emoji: '🎈', name: '互动松弛', score: 85, color: '#2ECFA0', advice: '适当留白和提问，能让对话更自然轻松。' },
  { key: 'calm', emoji: '🌙', name: '情绪稳定', score: 90, color: '#FFAB40', advice: '面对不同意见时先停 3 秒，你已经做得很好。' },
]
const activeAbility = ref('empathy')
const activeAbilityItem = computed<AbilityItem>(
  () => abilities.find((item) => item.key === activeAbility.value) ?? abilities[0]!,
)

const ringStyle = computed(() => ({
  background: `conic-gradient(from 210deg, #FF9BC6 0%, #FF7EB3 22%, #FFAB40 ${energyScore}%, #EAF1FB ${energyScore}%, #EAF1FB 100%)`,
}))

/* ==================== 今日推荐 ==================== */
const recommendations: RecommendItem[] = [
  {
    emoji: '☕',
    theme: '初次见面',
    title: '和「开朗的小夏」破冰',
    desc: '练习自然地开场、接话和自我介绍，找到聊天的节奏。',
    minutes: 5,
    tag: '破冰练习',
    gradient: 'linear-gradient(135deg, #4FA8FF 0%, #3B7DF0 100%)',
    btnColor: '#2F7DE8',
  },
  {
    emoji: '📚',
    theme: '读书交流',
    title: '和「沉稳的阿哲学长」聊书',
    desc: '尝试清晰表达观点，也耐心听懂对方的想法。',
    minutes: 6,
    tag: '表达练习',
    gradient: 'linear-gradient(135deg, #A88BFF 0%, #7C5CE0 100%)',
    btnColor: '#7C5CE0',
  },
  {
    emoji: '💼',
    theme: '面试演练',
    title: '和「社牛面试官阿乐」过招',
    desc: '在轻松的氛围里展示自己，练习随机应变。',
    minutes: 8,
    tag: '进阶挑战',
    gradient: 'linear-gradient(135deg, #FF8FB8 0%, #F0559A 100%)',
    btnColor: '#F0559A',
  },
]
const recommendIndex = ref(0)
const currentRecommend = computed<RecommendItem>(
  () => recommendations[recommendIndex.value] ?? recommendations[0]!,
)

function switchRecommend() {
  recommendIndex.value = (recommendIndex.value + 1) % recommendations.length
}

function goSimulation() {
  uni.switchTab({ url: '/pages/simulation/simulation' })
}

/* ==================== 快捷入口 ==================== */
const quickEntries: QuickEntry[] = [
  { key: 'simulation', emoji: '🎬', title: '情景模拟', desc: '和 AI 角色聊一场', bg: '#E8F4FF', url: '/pages/simulation/simulation' },
  { key: 'relation', emoji: '🕸️', title: '关系图谱', desc: '点亮你的社交星图', bg: '#FFE8F2', url: '/pages/relation/relation' },
  { key: 'social', emoji: '📋', title: '社交记录', desc: '回顾每一次对话', bg: '#E8FBF3', url: '/pages/social/social' },
  { key: 'profile', emoji: '🪪', title: '个人中心', desc: '名片与成长档案', bg: '#FFF3E0', url: '/pages/profile/profile' },
]

function goTab(url: string) {
  uni.switchTab({ url })
}

function goProfile() {
  uni.switchTab({ url: '/pages/profile/profile' })
}

function goSocial() {
  uni.switchTab({ url: '/pages/social/social' })
}

/* ==================== 本周成长轨迹 ==================== */
const weekdayShort = ['一', '二', '三', '四', '五', '六', '日']
const weekMinutes = [12, 0, 18, 9, 0, 24, 15]
const weekSessions = [1, 0, 2, 1, 0, 2, 1]
const weekScores = [79, 0, 85, 81, 0, 88, 86]
const todayIndex = computed(() => (now.value.getDay() + 6) % 7)
const maxWeekMinutes = Math.max(...weekMinutes, 1)

const weekdayBars = computed<TrendBar[]>(() =>
  weekMinutes.map((minutes, index) => ({
    label: weekdayShort[index] ?? '',
    minutes,
    sessions: weekSessions[index] ?? 0,
    score: weekScores[index] ?? 0,
    isToday: index === todayIndex.value,
    heightPct: minutes === 0 ? 5 : Math.max(14, Math.round((minutes / maxWeekMinutes) * 100)),
  })),
)

const selectedDayIndex = ref(todayIndex.value)
const selectedDay = computed<TrendBar>(
  () =>
    weekdayBars.value[selectedDayIndex.value] ??
    weekdayBars.value[0] ?? { label: '', minutes: 0, sessions: 0, score: 0, isToday: false, heightPct: 5 },
)

const selectedDayDetail = computed(() => {
  const d = selectedDay.value
  if (d.minutes === 0) return '这天休息了一下，劳逸结合也很重要'
  return `训练 ${d.minutes} 分钟 · ${d.sessions} 次模拟 · 平均 ${d.score} 分`
})

const totalWeekMinutes = computed(() => weekMinutes.reduce((sum, v) => sum + v, 0))
const totalWeekSessions = computed(() => weekSessions.reduce((sum, v) => sum + v, 0))

/* ==================== 最近对话 ==================== */
const recentSessions: RecentSession[] = [
  { sessionId: 'demo-1', theme: '初次见面', personality: '乐观开朗自来熟', score: 85, messageCount: 6, timeText: '今天 14:20', gradient: 'linear-gradient(135deg, #4FA8FF, #3B7DF0)' },
  { sessionId: 'demo-2', theme: '职场沟通', personality: '沉稳内敛观察者', score: 72, messageCount: 4, timeText: '昨天 09:30', gradient: 'linear-gradient(135deg, #B59CFF, #8B6CF6)' },
  { sessionId: 'demo-3', theme: '冲突化解', personality: '幽默风趣社牛', score: 91, messageCount: 8, timeText: '12月21日', gradient: 'linear-gradient(135deg, #FF9BC6, #FF6BA8)' },
]
const visibleSessions = computed(() => recentSessions.slice(0, 2))

function goChatHistory(item: RecentSession) {
  uni.navigateTo({ url: `/pages/social/chat-history?sessionId=${item.sessionId}&score=${item.score}` })
}

/* ==================== 我的徽章 ==================== */
const badges: BadgeItem[] = [
  { emoji: '🌱', name: '初次开口', desc: '完成首次情景模拟', unlocked: true, bg: '#E8FBF3' },
  { emoji: '🔥', name: '连续打卡', desc: '连续 5 天完成训练', unlocked: true, bg: '#FFF3E0' },
  { emoji: '💗', name: '共情达人', desc: '共情倾听达到 80 分', unlocked: true, bg: '#FFE8F2' },
  { emoji: '🎯', name: '逻辑小能手', desc: '逻辑条理达到 90 分', unlocked: false, bg: '#E8F4FF' },
]
const unlockedBadgeCount = computed(() => badges.filter((b) => b.unlocked).length)

function showBadge(badge: BadgeItem) {
  uni.showToast({
    title: badge.unlocked ? `${badge.name} · ${badge.desc}` : `🔒 ${badge.desc}（待解锁）`,
    icon: 'none',
  })
}

/* ==================== 每日小贴士 ==================== */
const tips: TipItem[] = [
  { emoji: '👂', text: '先复述对方的关键词，再表达自己的看法——被听见，是每个人都想要的礼物。', from: '倾听小技巧' },
  { emoji: '💬', text: '少问「为什么」，多问「你是怎么想的」，「为什么」容易让人觉得被质问。', from: '提问的艺术' },
  { emoji: '🫧', text: '沉默不是冷场，给对方 3 秒钟组织语言，对话会更从容。', from: '松弛感练习' },
  { emoji: '🌷', text: '真诚的赞美要具体：「你刚才讲的那个例子特别清晰」，比「你真棒」更动人。', from: '赞美公式' },
  { emoji: '🧭', text: '在「我信息」后说完感受，再说需求，比如「刚刚那样我有点着急，我们重新来好吗」。', from: '冲突化解' },
]
const tipIndex = ref(0)
const currentTip = computed<TipItem>(() => tips[tipIndex.value] ?? tips[0]!)

function nextTip() {
  tipIndex.value = (tipIndex.value + 1) % tips.length
}
</script>

<style scoped>
/* ================================================================ */
/*  页面基础                                                         */
/* ================================================================ */
.home-page {
  min-height: 100vh;
  box-sizing: border-box;
  padding-bottom: 220rpx;
  overflow-x: hidden;
  background: linear-gradient(165deg, #FFF0F8 0%, #F0F6FF 45%, #F2FFF8 100%);
}

/* ================================================================ */
/*  顶部问候区                                                       */
/* ================================================================ */
.hero {
  position: relative;
  overflow: hidden;
  padding: 48rpx 32rpx 12rpx;
}

.hero-blob {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.hero-blob--pink {
  width: 340rpx;
  height: 340rpx;
  top: -100rpx;
  right: -70rpx;
  background: radial-gradient(circle, #FFD1E8 0%, rgba(255, 209, 232, 0) 70%);
}

.hero-blob--blue {
  width: 300rpx;
  height: 300rpx;
  top: 120rpx;
  left: -110rpx;
  background: radial-gradient(circle, #CBE4FF 0%, rgba(203, 228, 255, 0) 70%);
}

.hero-blob--mint {
  width: 260rpx;
  height: 260rpx;
  bottom: -80rpx;
  right: 140rpx;
  background: radial-gradient(circle, #C9F5E5 0%, rgba(201, 245, 229, 0) 70%);
}

.hero-inner {
  position: relative;
  z-index: 1;
}

.hero-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20rpx;
}

.hero-left {
  flex: 1;
  min-width: 0;
}

.greet-line {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.greet-text {
  font-size: 44rpx;
  font-weight: 800;
  color: #2A3441;
  letter-spacing: 1rpx;
}

.greet-emoji {
  font-size: 40rpx;
  line-height: 1;
}

.hero-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12rpx;
  margin-top: 16rpx;
}

.hero-date {
  font-size: 24rpx;
  color: #5C6B7A;
}

.hero-chip {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.8);
  border: 1rpx solid rgba(255, 126, 179, 0.22);
}

.hero-chip--blue {
  border-color: rgba(59, 158, 255, 0.22);
}

.hero-chip-text {
  font-size: 20rpx;
  color: #5C6B7A;
}

.avatar-wrap {
  position: relative;
  box-sizing: border-box;
  width: 112rpx;
  height: 112rpx;
  padding: 6rpx;
  border-radius: 50%;
  background: #FFFFFF;
  box-shadow: 0 8rpx 24rpx rgba(255, 126, 179, 0.25);
  flex-shrink: 0;
}

.avatar-img {
  display: block;
  width: 100%;
  height: 100%;
  border-radius: 50%;
}

.avatar-tag {
  position: absolute;
  left: 50%;
  bottom: -6rpx;
  transform: translateX(-50%);
  padding: 2rpx 14rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #FF7EB3, #FFAB40);
  white-space: nowrap;
}

.avatar-tag-text {
  font-size: 18rpx;
  font-weight: 600;
  color: #FFFFFF;
}

/* ---------- 心情打卡 ---------- */
.mood-card {
  margin-top: 36rpx;
  padding: 28rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.78);
  border: 1rpx solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.08);
}

.mood-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.mood-title {
  font-size: 28rpx;
  font-weight: 700;
  color: #2A3441;
}

.mood-status {
  font-size: 22rpx;
  color: #FF5C9A;
  flex-shrink: 0;
}

.mood-list {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-top: 22rpx;
}

.mood-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  transition: transform 0.2s ease;
}

.mood-item--active {
  transform: translateY(-4rpx);
}

.mood-emoji-box {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background-color 0.2s ease, transform 0.2s ease;
}

.mood-item--active .mood-emoji-box {
  transform: scale(1.1);
}

.mood-emoji {
  font-size: 40rpx;
  line-height: 1;
}

.mood-label {
  font-size: 20rpx;
  color: #8E9DAB;
}

.mood-item--active .mood-label {
  color: #2A3441;
  font-weight: 600;
}

.mood-tip {
  margin-top: 20rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: rgba(232, 244, 255, 0.8);
}

.mood-tip-text {
  font-size: 22rpx;
  line-height: 1.5;
  color: #3B82D6;
}

/* ================================================================ */
/*  内容区通用                                                       */
/* ================================================================ */
.home-content {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
  padding: 32rpx 24rpx 0;
}

.card {
  background: #FFFFFF;
  border-radius: 32rpx;
  padding: 32rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.7);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

.pair {
  display: flex;
  flex-direction: column;
  gap: 28rpx;
}

.pair-item {
  width: 100%;
  box-sizing: border-box;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-bottom: 24rpx;
}

.card-head-left {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.card-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #2A3441;
}

.card-subtitle {
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8E9DAB;
}

.card-link-text {
  font-size: 24rpx;
  color: #3B9EFF;
  white-space: nowrap;
}

@keyframes fadeUp {
  from {
    opacity: 0;
    transform: translateY(12rpx);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ================================================================ */
/*  社交能量卡                                                       */
/* ================================================================ */
.energy-card {
  background: linear-gradient(160deg, #FFFFFF 0%, #FFFBFD 60%, #F6FAFF 100%);
}

.delta-chip {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: #FFE8F2;
  flex-shrink: 0;
}

.delta-text {
  font-size: 22rpx;
  font-weight: 600;
  color: #FF5C9A;
}

.energy-body {
  display: flex;
  align-items: center;
  gap: 28rpx;
  margin-top: 8rpx;
}

.ring-wrap {
  width: 210rpx;
  height: 210rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.ring-inner {
  width: 168rpx;
  height: 168rpx;
  border-radius: 50%;
  background: #FFFFFF;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ring-score-row {
  display: flex;
  align-items: baseline;
}

.ring-score {
  font-size: 62rpx;
  font-weight: 800;
  color: #2A3441;
  line-height: 1;
}

.ring-unit {
  margin-left: 4rpx;
  font-size: 20rpx;
  color: #8E9DAB;
}

.ring-label {
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8E9DAB;
}

.energy-side {
  flex: 1;
  min-width: 0;
}

.energy-summary {
  display: block;
  font-size: 26rpx;
  line-height: 1.6;
  color: #46566A;
}

.energy-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 18rpx;
}

.energy-tag {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
}

.energy-tag--pink {
  background: #FFE8F2;
}

.energy-tag--mint {
  background: #E8FBF3;
}

.energy-tag-text {
  font-size: 20rpx;
  color: #5C6B7A;
}

.energy-tag--pink .energy-tag-text {
  color: #E91E8C;
}

.energy-tag--mint .energy-tag-text {
  color: #059669;
}

.ability-list {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  margin-top: 26rpx;
}

.ability-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  border: 2rpx solid transparent;
  transition: background-color 0.2s ease, border-color 0.2s ease;
}

.ability-row--active {
  background: #F6FAFF;
  border-color: #E3F0FF;
}

.ability-name-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  width: 176rpx;
  flex-shrink: 0;
}

.ability-emoji {
  font-size: 26rpx;
  line-height: 1;
}

.ability-name {
  font-size: 24rpx;
  color: #46566A;
}

.ability-bar {
  flex: 1;
  height: 14rpx;
  border-radius: 7rpx;
  background: #EEF3F9;
  overflow: hidden;
}

.ability-bar-fill {
  height: 100%;
  border-radius: 7rpx;
  transition: width 0.4s ease;
}

.ability-score {
  width: 56rpx;
  text-align: right;
  font-size: 26rpx;
  font-weight: 700;
  color: #2A3441;
  flex-shrink: 0;
}

.ability-advice {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
  margin-top: 22rpx;
  padding: 20rpx 22rpx;
  border-radius: 20rpx;
  background: #FFF8EC;
}

.ability-advice-icon {
  font-size: 24rpx;
  line-height: 1.5;
}

.ability-advice-text {
  flex: 1;
  font-size: 23rpx;
  line-height: 1.6;
  color: #9A6A1C;
}

/* ================================================================ */
/*  今日推荐卡                                                       */
/* ================================================================ */
.recommend-card {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding: 32rpx;
  border-radius: 32rpx;
  box-shadow: 0 16rpx 40rpx rgba(59, 130, 246, 0.25);
}

.recommend-deco {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.16);
  pointer-events: none;
}

.recommend-deco--lg {
  width: 260rpx;
  height: 260rpx;
  top: -90rpx;
  right: -70rpx;
}

.recommend-deco--sm {
  width: 140rpx;
  height: 140rpx;
  bottom: -50rpx;
  left: -40rpx;
  background: rgba(255, 255, 255, 0.1);
}

.recommend-top {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.recommend-badge {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.22);
}

.recommend-badge-text {
  font-size: 22rpx;
  font-weight: 600;
  color: #FFFFFF;
}

.recommend-shuffle {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
}

.recommend-shuffle-text {
  font-size: 22rpx;
  color: #FFFFFF;
}

.recommend-main {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  margin-top: 28rpx;
  animation: fadeUp 0.35s ease;
}

.recommend-emoji-wrap {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  background: rgba(255, 255, 255, 0.22);
  display: flex;
  align-items: center;
  justify-content: center;
}

.recommend-emoji {
  font-size: 52rpx;
  line-height: 1;
}

.recommend-title {
  margin-top: 22rpx;
  font-size: 36rpx;
  font-weight: 800;
  line-height: 1.3;
  color: #FFFFFF;
}

.recommend-desc {
  margin-top: 12rpx;
  font-size: 24rpx;
  line-height: 1.65;
  color: rgba(255, 255, 255, 0.9);
}

.recommend-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 20rpx;
}

.recommend-tag {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.18);
  font-size: 20rpx;
  color: rgba(255, 255, 255, 0.95);
}

.recommend-btn {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 84rpx;
  margin-top: 28rpx;
  border-radius: 42rpx;
  background: #FFFFFF;
}

.recommend-btn-text {
  font-size: 28rpx;
  font-weight: 700;
}

.recommend-btn-arrow {
  font-size: 30rpx;
  font-weight: 700;
  line-height: 1;
}

/* ================================================================ */
/*  快捷入口                                                         */
/* ================================================================ */
.quick-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;
}

.quick-item {
  box-sizing: border-box;
  width: calc(50% - 10rpx);
  padding: 24rpx;
  border-radius: 24rpx;
  background: #FBFBFE;
  border: 1rpx solid #F1EDF7;
  transition: transform 0.15s ease;
}

.quick-item:active {
  transform: scale(0.97);
}

.quick-icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 16rpx;
}

.quick-emoji {
  font-size: 38rpx;
  line-height: 1;
}

.quick-title {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: #2A3441;
}

.quick-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8E9DAB;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ================================================================ */
/*  本周成长轨迹                                                     */
/* ================================================================ */
.trend-bars {
  display: flex;
  align-items: flex-end;
  gap: 8rpx;
}

.trend-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
}

.bar-slot {
  width: 100%;
  height: 200rpx;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.bar {
  width: 30rpx;
  border-radius: 15rpx 15rpx 8rpx 8rpx;
  background: linear-gradient(180deg, #C7E4FF, #9AD0FF);
  transition: height 0.35s ease, background 0.25s ease;
}

.bar--today {
  background: linear-gradient(180deg, #FFB1D3, #FF7EB3);
}

.bar--selected {
  background: linear-gradient(180deg, #9CC6FF, #5FA1F8);
}

.bar--empty {
  background: #EDF2F8;
}

.trend-label {
  margin-top: 12rpx;
  font-size: 22rpx;
  color: #8E9DAB;
}

.trend-label--active {
  color: #2A3441;
  font-weight: 700;
}

.trend-detail {
  display: flex;
  align-items: center;
  gap: 14rpx;
  margin-top: 24rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: #F7FAFF;
}

.trend-detail-badge {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #FFE8F2;
  flex-shrink: 0;
}

.trend-detail-badge-text {
  font-size: 20rpx;
  font-weight: 600;
  color: #E91E8C;
}

.trend-detail-text {
  flex: 1;
  font-size: 22rpx;
  line-height: 1.5;
  color: #5C6B7A;
}

.trend-stats {
  display: flex;
  align-items: center;
  justify-content: space-around;
  margin-top: 24rpx;
  padding-top: 24rpx;
  border-top: 1rpx solid #F1F4F9;
}

.trend-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.trend-stat-num {
  font-size: 36rpx;
  font-weight: 800;
  color: #2A3441;
  line-height: 1.1;
}

.trend-stat-label {
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8E9DAB;
}

.trend-stat-divider {
  width: 1rpx;
  height: 44rpx;
  background: #EEF2F7;
}

/* ================================================================ */
/*  最近对话                                                         */
/* ================================================================ */
.recent-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.recent-item {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 22rpx;
  border-radius: 24rpx;
  background: #FBFCFE;
  border: 1rpx solid #F1F4FA;
  transition: transform 0.15s ease;
}

.recent-item:active {
  transform: scale(0.985);
}

.recent-score {
  width: 84rpx;
  height: 84rpx;
  border-radius: 50%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.recent-score-num {
  font-size: 32rpx;
  font-weight: 800;
  color: #FFFFFF;
  line-height: 1;
}

.recent-score-unit {
  margin-top: 2rpx;
  font-size: 16rpx;
  color: rgba(255, 255, 255, 0.85);
}

.recent-info {
  flex: 1;
  min-width: 0;
}

.recent-info-top {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.recent-theme {
  font-size: 28rpx;
  font-weight: 700;
  color: #2A3441;
  white-space: nowrap;
}

.recent-personality {
  font-size: 20rpx;
  color: #3B9EFF;
  background: #EBF4FF;
  padding: 4rpx 12rpx;
  border-radius: 10rpx;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.recent-info-bottom {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 10rpx;
}

.recent-time {
  font-size: 20rpx;
  color: #8E9DAB;
}

.recent-count {
  font-size: 20rpx;
  color: #B3C0CC;
}

.recent-arrow {
  font-size: 40rpx;
  line-height: 1;
  color: #C9D4E0;
  flex-shrink: 0;
}

/* ================================================================ */
/*  我的徽章                                                         */
/* ================================================================ */
.badge-grid {
  display: flex;
  gap: 12rpx;
}

.badge-item {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.badge-icon {
  width: 80rpx;
  height: 80rpx;
  border-radius: 26rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.badge-emoji {
  font-size: 40rpx;
  line-height: 1;
}

.badge-item--locked .badge-emoji {
  opacity: 0.45;
}

.badge-name {
  margin-top: 14rpx;
  font-size: 23rpx;
  font-weight: 600;
  color: #2A3441;
}

.badge-item--locked .badge-name {
  color: #A9B4C0;
}

.badge-desc {
  margin-top: 6rpx;
  font-size: 20rpx;
  line-height: 1.4;
  color: #8E9DAB;
}

/* ================================================================ */
/*  每日沟通小贴士                                                   */
/* ================================================================ */
.tip-card {
  background: linear-gradient(150deg, #FFF7FB 0%, #FFFFFF 45%, #F4F9FF 100%);
}

.tip-body {
  position: relative;
  overflow: hidden;
  margin-top: 6rpx;
  padding: 30rpx 28rpx 26rpx;
  border-radius: 24rpx;
  background: #FFFFFF;
  border: 1rpx solid #F5EEF5;
  animation: fadeUp 0.35s ease;
}

.tip-quote {
  position: absolute;
  top: 6rpx;
  right: 20rpx;
  font-size: 96rpx;
  line-height: 1;
  font-weight: 800;
  color: rgba(255, 126, 179, 0.16);
}

.tip-emoji {
  display: block;
  font-size: 42rpx;
  line-height: 1;
}

.tip-text {
  display: block;
  margin-top: 16rpx;
  font-size: 26rpx;
  line-height: 1.7;
  color: #3A4858;
}

.tip-from {
  display: block;
  margin-top: 16rpx;
  font-size: 22rpx;
  color: #8E9DAB;
}

/* ================================================================ */
/*  大屏（H5 宽屏 / PC 浏览器）适配                                   */
/* ================================================================ */
@media (min-width: 768px) {
  .home-page { padding-bottom: 110px; }

  /* 顶部问候 */
  .hero { padding: 28px 32px 8px; }
  .hero-blob--pink { width: 420px; height: 420px; top: -150px; right: -80px; }
  .hero-blob--blue { width: 380px; height: 380px; top: 80px; left: -140px; }
  .hero-blob--mint { width: 320px; height: 320px; bottom: -100px; right: 160px; }
  .hero-inner { max-width: 1480px; margin: 0 auto; }
  .hero-top { gap: 20px; }
  .greet-line { gap: 8px; }
  .greet-text { font-size: 30px; }
  .greet-emoji { font-size: 26px; }
  .hero-meta { gap: 10px; margin-top: 10px; }
  .hero-date { font-size: 14px; }
  .hero-chip { padding: 4px 12px; }
  .hero-chip-text { font-size: 12px; }
  .avatar-wrap { width: 64px; height: 64px; padding: 4px; }
  .avatar-tag { bottom: -6px; padding: 1px 8px; }
  .avatar-tag-text { font-size: 10px; }

  .mood-card { margin-top: 22px; padding: 18px 24px; border-radius: 18px; }
  .mood-head { gap: 12px; }
  .mood-title { font-size: 16px; }
  .mood-status { font-size: 12px; }
  .mood-list { justify-content: flex-start; gap: 24px; margin-top: 12px; }
  .mood-item { gap: 6px; }
  .mood-emoji-box { width: 38px; height: 38px; }
  .mood-emoji { font-size: 22px; }
  .mood-label { font-size: 12px; }
  .mood-tip { margin-top: 12px; padding: 10px 14px; border-radius: 12px; }
  .mood-tip-text { font-size: 13px; }

  /* 内容区通用 */
  .home-content { max-width: 1544px; margin: 0 auto; padding: 16px 32px 0; gap: 24px; box-sizing: border-box; }
  .card { padding: 24px; border-radius: 20px; border-width: 1px; box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08); }
  .pair { flex-direction: row; gap: 24px; align-items: stretch; }
  .pair-item { width: auto; flex: 1 1 0; min-width: 0; }
  .card-head { gap: 12px; margin-bottom: 16px; }
  .card-title { font-size: 17px; }
  .card-subtitle { margin-top: 2px; font-size: 12px; }
  .card-link-text { font-size: 13px; }

  /* 社交能量卡 */
  .delta-chip { padding: 5px 12px; }
  .delta-text { font-size: 12px; }
  .energy-body { gap: 28px; margin-top: 4px; }
  .ring-wrap { width: 148px; height: 148px; }
  .ring-inner { width: 118px; height: 118px; }
  .ring-score { font-size: 38px; }
  .ring-unit { font-size: 12px; margin-left: 2px; }
  .ring-label { margin-top: 4px; font-size: 11px; }
  .energy-summary { font-size: 15px; }
  .energy-tags { gap: 10px; margin-top: 14px; }
  .energy-tag { padding: 6px 12px; }
  .energy-tag-text { font-size: 12px; }
  .ability-list { display: grid; grid-template-columns: 1fr 1fr; column-gap: 32px; row-gap: 2px; margin-top: 18px; }
  .ability-row { gap: 12px; padding: 10px 12px; border-radius: 12px; border-width: 1px; }
  .ability-name-wrap { width: 120px; gap: 8px; }
  .ability-emoji { font-size: 15px; }
  .ability-name { font-size: 14px; }
  .ability-bar { height: 8px; border-radius: 4px; }
  .ability-bar-fill { border-radius: 4px; }
  .ability-score { width: 32px; font-size: 14px; }
  .ability-advice { gap: 8px; margin-top: 14px; padding: 12px 16px; border-radius: 12px; }
  .ability-advice-icon { font-size: 14px; }
  .ability-advice-text { font-size: 13px; }

  /* 今日推荐 */
  .recommend-card { padding: 24px; border-radius: 20px; box-shadow: 0 10px 28px rgba(59, 130, 246, 0.22); }
  .recommend-deco--lg { width: 200px; height: 200px; top: -70px; right: -60px; }
  .recommend-deco--sm { width: 100px; height: 100px; bottom: -40px; left: -30px; }
  .recommend-badge,
  .recommend-shuffle { padding: 5px 12px; }
  .recommend-badge-text,
  .recommend-shuffle-text { font-size: 12px; }
  .recommend-main { margin-top: 18px; }
  .recommend-emoji-wrap { width: 58px; height: 58px; border-radius: 16px; }
  .recommend-emoji { font-size: 30px; }
  .recommend-title { margin-top: 14px; font-size: 22px; }
  .recommend-desc { margin-top: 8px; font-size: 14px; }
  .recommend-tags { gap: 8px; margin-top: 14px; }
  .recommend-tag { padding: 4px 10px; font-size: 12px; }
  .recommend-btn { gap: 6px; height: 46px; margin-top: 20px; border-radius: 23px; }
  .recommend-btn-text { font-size: 15px; }
  .recommend-btn-arrow { font-size: 16px; }

  /* 快捷入口 */
  .quick-grid { gap: 12px; }
  .quick-item { width: calc(50% - 6px); padding: 16px; border-radius: 14px; border-width: 1px; }
  .quick-icon { width: 44px; height: 44px; border-radius: 12px; margin-bottom: 10px; }
  .quick-emoji { font-size: 22px; }
  .quick-title { font-size: 15px; }
  .quick-desc { margin-top: 3px; font-size: 12px; }

  /* 本周成长轨迹 */
  .trend-bars { gap: 6px; }
  .bar-slot { height: 120px; }
  .bar { width: 18px; border-radius: 9px 9px 5px 5px; }
  .trend-label { margin-top: 8px; font-size: 12px; }
  .trend-detail { gap: 8px; margin-top: 14px; padding: 8px 12px; border-radius: 10px; }
  .trend-detail-badge { padding: 3px 9px; }
  .trend-detail-badge-text { font-size: 11px; }
  .trend-detail-text { font-size: 12px; }
  .trend-stats { margin-top: 14px; padding-top: 14px; }
  .trend-stat-num { font-size: 22px; }
  .trend-stat-label { margin-top: 2px; font-size: 11px; }
  .trend-stat-divider { height: 28px; }

  /* 最近对话 */
  .recent-list { gap: 10px; }
  .recent-item { gap: 12px; padding: 12px; border-radius: 14px; border-width: 1px; }
  .recent-score { width: 50px; height: 50px; }
  .recent-score-num { font-size: 18px; }
  .recent-score-unit { font-size: 9px; }
  .recent-info-top { gap: 8px; }
  .recent-theme { font-size: 15px; }
  .recent-personality { padding: 2px 8px; border-radius: 6px; font-size: 11px; }
  .recent-info-bottom { gap: 10px; margin-top: 6px; }
  .recent-time,
  .recent-count { font-size: 11px; }
  .recent-arrow { font-size: 20px; }

  /* 我的徽章 */
  .badge-grid { gap: 10px; }
  .badge-icon { width: 46px; height: 46px; border-radius: 14px; }
  .badge-emoji { font-size: 24px; }
  .badge-name { margin-top: 8px; font-size: 13px; }
  .badge-desc { margin-top: 2px; font-size: 10px; }

  /* 每日沟通小贴士 */
  .tip-body { margin-top: 4px; padding: 18px; border-radius: 14px; border-width: 1px; }
  .tip-quote { top: 4px; right: 12px; font-size: 64px; }
  .tip-emoji { font-size: 26px; }
  .tip-text { margin-top: 10px; font-size: 14px; }
  .tip-from { margin-top: 10px; font-size: 12px; }
}

/* ================================================================ */
/*  宽屏增强（≥1100px）：充分利用横向空间                             */
/* ================================================================ */
@media (min-width: 1100px) {
  /* 心情打卡：横向胶囊铺满整行 */
  .mood-list { justify-content: stretch; gap: 12px; }
  .mood-item { flex: 1; flex-direction: row; justify-content: center; gap: 8px; padding: 10px 8px; border-radius: 14px; background: #F8F9FD; }
  .mood-item--active { transform: none; background: #F1F8FF; box-shadow: inset 0 0 0 1.5px #C7E4FF; }
  .mood-item--active .mood-emoji-box { transform: none; }
  .mood-emoji-box { width: 34px; height: 34px; }
  .mood-emoji { font-size: 20px; }
  .mood-label { font-size: 13px; }

  /* 社交能量卡：左侧概览 + 右侧五维 */
  .energy-card { display: grid; grid-template-columns: 380px 1fr; column-gap: 48px; align-items: center; }
  .energy-card .card-head { grid-column: 1 / -1; }
  .energy-card .energy-body { grid-column: 1; flex-direction: column; align-items: flex-start; gap: 16px; margin-top: 0; }
  .energy-card .ring-wrap { width: 168px; height: 168px; }
  .energy-card .ring-inner { width: 132px; height: 132px; }
  .energy-card .ring-score { font-size: 44px; }
  .energy-card .ring-label { font-size: 12px; }
  .energy-card .ability-list { grid-column: 2; display: grid; grid-template-columns: repeat(auto-fit, minmax(340px, 1fr)); gap: 4px 24px; margin-top: 0; }
  .energy-card .ability-row { padding: 12px 16px; }
  .energy-card .ability-advice { grid-column: 1 / -1; margin-top: 18px; }

  /* 快捷入口：图标 + 文字横排 */
  .quick-item { display: flex; align-items: center; gap: 12px; padding: 14px 16px; }
  .quick-icon { margin-bottom: 0; flex-shrink: 0; }
  .quick-info { flex: 1; min-width: 0; }

  /* 成长轨迹：柱子更饱满 */
  .bar-slot { height: 150px; }
  .bar { width: 28px; border-radius: 14px 14px 6px 6px; }

  /* 徽章：放大展示 */
  .badge-grid { gap: 14px; }
  .badge-icon { width: 64px; height: 64px; border-radius: 20px; }
  .badge-emoji { font-size: 32px; }
  .badge-name { margin-top: 10px; font-size: 14px; }
  .badge-desc { margin-top: 3px; font-size: 11px; }
}

/* ================================================================ */
/*  超宽屏（≥1400px）：最近对话两列并排                              */
/* ================================================================ */
@media (min-width: 1400px) {
  .recent-list { flex-direction: row; gap: 12px; }
  .recent-item { flex: 1; min-width: 0; padding: 14px; }
}
</style>
