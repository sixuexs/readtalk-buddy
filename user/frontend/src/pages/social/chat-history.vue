<template>
  <view class="detail-page">
    <!-- ==================== 顶部 Hero ==================== -->
    <view class="detail-hero">
      <view class="hero-blob hero-blob--pink" />
      <view class="hero-blob hero-blob--blue" />
      <view class="hero-blob hero-blob--mint" />

      <view class="hero-inner">
        <view class="hero-heading">
          <view class="hero-heading__text">
            <view class="hero-title-row">
              <text class="hero-title">{{ isPractice ? '实操复盘' : '聊天记录' }}</text>
              <text v-if="isPractice" class="hero-badge">🎙 SenseVoice 转写</text>
            </view>
            <text class="hero-subtitle">{{ heroSubtitle }}</text>
          </view>
          <view class="hero-icon">
            <text class="hero-icon__emoji">{{ isPractice ? '🎙' : '💬' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 内容区 ==================== -->
    <view class="detail-content">
      <view class="detail-top">
        <!-- 评分卡片 -->
        <view class="score-card">
          <view class="score-card__head">
            <text class="score-card__title">社交评分</text>
            <text class="score-card__tag">{{ scoreLabel }}</text>
          </view>
          <view class="score-card__body">
            <view class="score-main">
              <text class="score-main__num" :style="{ color: scoreTextColor }">{{ score }}</text>
              <text class="score-main__unit">分</text>
            </view>
            <view class="dimensions">
              <view v-for="dim in dimensions" :key="dim.label" class="dimension-item">
                <text class="dimension-label">{{ dim.label }}</text>
                <view class="dimension-bar">
                  <view
                    class="dimension-bar__fill"
                    :class="dim.fillClass"
                    :style="{ width: dim.score + '%' }"
                  />
                </view>
                <text class="dimension-score">{{ dim.score }}</text>
              </view>
            </view>
          </view>
        </view>

        <!-- 评语卡片 -->
        <view class="comment-card">
          <view class="comment-card__head">
            <text class="comment-card__title">{{ isPractice ? 'AI 复盘建议' : 'AI 评语' }}</text>
          </view>
          <text class="comment-card__text">{{ comment.text }}</text>
          <view class="comment-tags">
            <view class="tag-group">
              <text class="tag-group__label">优点</text>
              <text v-for="p in comment.positives" :key="p" class="tag tag--positive">{{ p }}</text>
            </view>
            <view class="tag-group">
              <text class="tag-group__label">建议</text>
              <text v-for="s in comment.suggestions" :key="s" class="tag tag--suggest">{{ s }}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 分割线 -->
      <view class="section-divider">
        <view class="section-divider__line" />
        <text class="section-divider__text">{{ isPractice ? '对话实录' : '聊天记录' }}</text>
        <view class="section-divider__line" />
      </view>

      <!-- 实操复盘：转写全文 -->
      <template v-if="isPractice">
        <view v-if="practiceRecord" class="transcript-card">
          <view class="transcript-head">
            <view class="transcript-head__left">
              <text class="transcript-head__emoji">📝</text>
              <text class="transcript-head__title">语音转写实录</text>
            </view>
            <text class="transcript-head__time">{{ formatFullTime(practiceRecord.createdAt) }}</text>
          </view>
          <text class="transcript-text">{{ practiceRecord.transcript }}</text>
          <view class="transcript-foot">
            <text class="transcript-foot__count">
              共 {{ practiceRecord.transcript.length }} 字 · 由 SenseVoiceSmall 识别
            </text>
          </view>
        </view>

        <view v-if="practiceRecord" class="delete-row">
          <view class="delete-btn" hover-class="delete-btn--hover" @click="handleDeletePractice">
            <text class="delete-btn__text">🗑 删除这条实操记录</text>
          </view>
        </view>
      </template>

      <!-- 普通记录：消息时间线 -->
      <template v-else>
        <view v-if="messages.length === 0" class="empty-msg">
          <view class="empty-msg__icon-wrap">
            <text class="empty-msg__emoji">📭</text>
          </view>
          <text class="empty-msg__text">暂无消息记录</text>
        </view>
        <view v-else class="timeline">
          <view
            v-for="msg in messages"
            :key="msg.id"
            :id="'msg-' + msg.id"
            class="timeline-item"
          >
            <!-- 时间线节点 -->
            <view class="timeline-node">
              <view
                class="timeline-dot"
                :class="msg.role === 'self' ? 'timeline-dot--self' : 'timeline-dot--other'"
              />
              <view class="timeline-line" />
            </view>
            <!-- 消息卡片 -->
            <view
              class="msg-card"
              :class="msg.role === 'self' ? 'msg-card--self' : 'msg-card--other'"
            >
              <view class="msg-card__header">
                <text
                  class="msg-card__role"
                  :class="msg.role === 'self' ? 'msg-card__role--self' : 'msg-card__role--other'"
                >{{ msg.role === 'self' ? '你' : '对方' }}</text>
                <text class="msg-card__time">{{ formatMsgTime(msg.timestamp) }}</text>
              </view>
              <text class="msg-card__content">{{ msg.content }}</text>
            </view>
          </view>
          <view id="msg-anchor" />
        </view>
      </template>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { getHistory } from '@/api/simulation'
import type { Message } from '@/types/simulation'
import {
  analyzeTranscript,
  deletePracticeRecord,
  findPracticeRecord,
} from '@/utils/practiceRecords'
import type { PracticeRecord } from '@/utils/practiceRecords'

interface DimensionItem {
  label: string
  score: number
  fillClass: string
}

const messages = ref<Message[]>([])
const score = ref<number>(85) // 默认占位值
const practiceRecord = ref<PracticeRecord | null>(null)

const isPractice = computed(() => !!practiceRecord.value)

const practiceAnalysis = computed(() => {
  if (!practiceRecord.value) return null
  return analyzeTranscript(practiceRecord.value.transcript)
})

// ===== 前端示例消息数据 =====
const mockMessagesMap: Record<string, { score: number; messages: Message[] }> = {
  'demo-1': {
    score: 85,
    messages: [
      { id: 'd1-1', role: 'other', avatar: '', content: '你好呀！很高兴认识你，你是第一次参加这种活动吗？', timestamp: Date.now() - 600000 },
      { id: 'd1-2', role: 'self', avatar: '', content: '你好！是的，第一次来，有点紧张哈哈。', timestamp: Date.now() - 540000 },
      { id: 'd1-3', role: 'other', avatar: '', content: '别紧张，大家都很友好的。你平时喜欢做什么呀？', timestamp: Date.now() - 480000 },
      { id: 'd1-4', role: 'self', avatar: '', content: '我比较喜欢看书和跑步，最近在看一本很有意思的小说。', timestamp: Date.now() - 420000 },
      { id: 'd1-5', role: 'other', avatar: '', content: '听起来很棒！是什么类型的小说？我也想找点新书看。', timestamp: Date.now() - 360000 },
      { id: 'd1-6', role: 'self', avatar: '', content: '是悬疑推理类的，剧情很紧凑，推荐给你！', timestamp: Date.now() - 300000 },
    ],
  },
  'demo-2': {
    score: 72,
    messages: [
      { id: 'd2-1', role: 'other', avatar: '', content: '小李，关于这个项目的进度，我想和你确认一下。', timestamp: Date.now() - 900000 },
      { id: 'd2-2', role: 'self', avatar: '', content: '好的，您说。目前前端部分已经完成了 80%。', timestamp: Date.now() - 840000 },
      { id: 'd2-3', role: 'other', avatar: '', content: '那后端接口部分呢？有没有遇到什么阻塞？', timestamp: Date.now() - 780000 },
      { id: 'd2-4', role: 'self', avatar: '', content: '接口部分还在联调，预计明天可以全部完成。', timestamp: Date.now() - 720000 },
    ],
  },
  'demo-3': {
    score: 91,
    messages: [
      { id: 'd3-1', role: 'other', avatar: '', content: '我觉得这个方案有些问题，想和你讨论一下。', timestamp: Date.now() - 1200000 },
      { id: 'd3-2', role: 'self', avatar: '', content: '好的，我理解你的顾虑，可以先说说具体是哪方面的问题吗？', timestamp: Date.now() - 1140000 },
      { id: 'd3-3', role: 'other', avatar: '', content: '主要是成本方面，我觉得预算有点超了。', timestamp: Date.now() - 1080000 },
      { id: 'd3-4', role: 'self', avatar: '', content: '确实，我也注意到了。不过我们可以分阶段执行，先做核心功能，控制初期成本。', timestamp: Date.now() - 1020000 },
      { id: 'd3-5', role: 'other', avatar: '', content: '这个思路不错，能具体说说第一阶段包含哪些功能吗？', timestamp: Date.now() - 960000 },
      { id: 'd3-6', role: 'self', avatar: '', content: '第一阶段先做用户注册登录、核心业务流和基础报表，其他功能后续迭代。', timestamp: Date.now() - 900000 },
      { id: 'd3-7', role: 'other', avatar: '', content: '好的，这样的话我觉得可以接受。谢谢你的耐心解释！', timestamp: Date.now() - 840000 },
      { id: 'd3-8', role: 'self', avatar: '', content: '没问题，有问题随时沟通！', timestamp: Date.now() - 780000 },
    ],
  },
}

onLoad(async (query: any) => {
  const sessionId = query?.sessionId
  if (!sessionId) {
    uni.showToast({ title: '参数错误', icon: 'none' })
    return
  }
  // 接收 score 参数，若无则使用默认占位值 85
  if (query?.score) {
    const parsed = Number(query.score)
    if (!isNaN(parsed)) {
      score.value = parsed
    }
  }

  // 实操复盘记录：直接展示本地转写全文
  const savedPractice = findPracticeRecord(sessionId)
  if (savedPractice) {
    practiceRecord.value = savedPractice
    score.value = savedPractice.session.score ?? 75
    uni.setNavigationBarTitle({ title: '实操复盘' })
    return
  }

  // 判断是否为示例数据
  const mockData = mockMessagesMap[sessionId]
  if (mockData) {
    score.value = mockData.score
    messages.value = mockData.messages
    return
  }

  try {
    const res = await getHistory(sessionId)
    if (res.code === 0 && res.data?.messages) {
      messages.value = res.data.messages
    }
  } catch {
    uni.showToast({ title: '加载失败', icon: 'none' })
  }
})

/* ==================== 评分与评语 ==================== */

const scoreTier = computed(() => {
  const s = score.value
  if (s >= 85) return 'high'
  if (s >= 70) return 'mid'
  return 'low'
})

const scoreTextColor = computed(() => {
  if (scoreTier.value === 'high') return '#FF5C9A'
  if (scoreTier.value === 'mid') return '#2F8BEF'
  return '#F2990F'
})

const scoreLabel = computed(() => {
  if (scoreTier.value === 'high') return '✨ 高光表现'
  if (scoreTier.value === 'mid') return '🌱 稳步进阶'
  return '💪 继续加油'
})

const dimensions = computed<DimensionItem[]>(() => {
  const analysis = practiceAnalysis.value
  if (analysis) {
    return [
      { label: '表达力', score: analysis.expression, fillClass: '' },
      { label: '亲和力', score: analysis.warmth, fillClass: 'dimension-bar__fill--warm' },
      { label: '逻辑性', score: analysis.logic, fillClass: 'dimension-bar__fill--green' },
    ]
  }
  return [
    { label: '表达力', score: 88, fillClass: '' },
    { label: '亲和力', score: 82, fillClass: 'dimension-bar__fill--warm' },
    { label: '逻辑性', score: 90, fillClass: 'dimension-bar__fill--green' },
  ]
})

const comment = computed(() => {
  const analysis = practiceAnalysis.value
  if (analysis) {
    return {
      text: analysis.comment,
      positives: analysis.positives,
      suggestions: analysis.suggestions,
    }
  }
  return {
    text: '本次对话中，你在表达清晰度方面表现优秀，能够准确传达想法。建议在倾听对方观点时多一些耐心，适当使用共情语句来提升沟通效果。',
    positives: ['表达清晰', '态度积极', '逻辑严谨'],
    suggestions: ['多倾听对方', '增加共情表达'],
  }
})

const heroSubtitle = computed(() => {
  if (practiceRecord.value) {
    const s = practiceRecord.value.session
    return `${s.theme} · ${s.personality} · ${formatFullTime(practiceRecord.value.createdAt)}`
  }
  return score.value >= 85
    ? '这一场聊得很棒，来看看你的闪光点 ✨'
    : '每一次交流都值得被看见 🌱'
})

/* ==================== 操作 ==================== */

function handleDeletePractice() {
  const record = practiceRecord.value
  if (!record) return
  uni.showModal({
    title: '删除这条实操记录？',
    content: '删除后将无法恢复',
    confirmText: '删除',
    confirmColor: '#ff6b9d',
    success: (res) => {
      if (!res.confirm) return
      deletePracticeRecord(record.session.sessionId)
      uni.showToast({ title: '已删除', icon: 'none' })
      setTimeout(() => uni.navigateBack(), 350)
    },
  })
}

/* ==================== 时间格式化 ==================== */

const formatMsgTime = (ts: number): string => {
  if (!ts) return ''
  const d = new Date(ts)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function formatFullTime(ts: number): string {
  if (!ts) return ''
  const d = new Date(ts)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}/${pad(d.getMonth() + 1)}/${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
</script>

<style scoped>
/* ================================================================ */
/*  页面基础                                                         */
/* ================================================================ */
.detail-page {
  min-height: 100vh;
  box-sizing: border-box;
  padding-bottom: 60rpx;
  overflow-x: hidden;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
}

/* ================================================================ */
/*  顶部 Hero                                                        */
/* ================================================================ */
.detail-hero {
  position: relative;
  overflow: hidden;
  padding: 36rpx 32rpx 8rpx;
}

.hero-blob {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.hero-blob--pink {
  width: 300rpx;
  height: 300rpx;
  top: -110rpx;
  right: -70rpx;
  background: radial-gradient(circle, #ffd1e8 0%, rgba(255, 209, 232, 0) 70%);
}

.hero-blob--blue {
  width: 280rpx;
  height: 280rpx;
  top: 60rpx;
  left: -110rpx;
  background: radial-gradient(circle, #cbe4ff 0%, rgba(203, 228, 255, 0) 70%);
}

.hero-blob--mint {
  width: 240rpx;
  height: 240rpx;
  bottom: -100rpx;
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

.hero-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx 14rpx;
}

.hero-title {
  font-size: 42rpx;
  font-weight: 800;
  color: #2a3441;
  letter-spacing: 2rpx;
}

.hero-badge {
  font-size: 19rpx;
  font-weight: 600;
  color: #5b4dd6;
  background: rgba(255, 255, 255, 0.75);
  border: 1rpx solid rgba(139, 125, 255, 0.32);
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  line-height: 1.4;
}

.hero-subtitle {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: #6b7c8d;
  line-height: 1.5;
}

.hero-icon {
  width: 88rpx;
  height: 88rpx;
  border-radius: 26rpx;
  background: linear-gradient(145deg, #ffe8f2, #e8f4ff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  border: 1rpx solid rgba(255, 255, 255, 0.8);
  box-shadow: 0 8rpx 20rpx rgba(255, 126, 179, 0.16);
}

.hero-icon__emoji {
  font-size: 44rpx;
  line-height: 1;
}

/* ================================================================ */
/*  内容区                                                           */
/* ================================================================ */
.detail-content {
  padding: 24rpx 32rpx 0;
}

.detail-top {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

/* 评分卡片 */
.score-card {
  background: #ffffff;
  border-radius: 32rpx;
  padding: 28rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

.score-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}

.score-card__title {
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
}

.score-card__tag {
  font-size: 20rpx;
  font-weight: 600;
  color: #ff5c9a;
  background: #ffe8f2;
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  line-height: 1.5;
  white-space: nowrap;
}

.score-card__body {
  display: flex;
  align-items: center;
  gap: 26rpx;
  margin-top: 22rpx;
}

.score-main {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 150rpx;
  flex-shrink: 0;
}

.score-main__num {
  font-size: 76rpx;
  font-weight: 800;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.score-main__unit {
  margin-top: 6rpx;
  font-size: 22rpx;
  color: #a0acb8;
}

.dimensions {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.dimension-item {
  display: flex;
  align-items: center;
}

.dimension-label {
  width: 84rpx;
  flex-shrink: 0;
  font-size: 22rpx;
  color: #6b7c8d;
}

.dimension-bar {
  flex: 1;
  height: 14rpx;
  border-radius: 999rpx;
  background: #eef3fb;
  overflow: hidden;
  margin: 0 14rpx;
}

.dimension-bar__fill {
  height: 100%;
  border-radius: 999rpx;
  background: linear-gradient(90deg, #8cc8ff, #3b9eff);
}

.dimension-bar__fill--warm {
  background: linear-gradient(90deg, #ffd08a, #ffa11e);
}

.dimension-bar__fill--green {
  background: linear-gradient(90deg, #7ee0bc, #10b981);
}

.dimension-score {
  width: 48rpx;
  text-align: right;
  font-size: 23rpx;
  font-weight: 700;
  color: #2a3441;
  flex-shrink: 0;
}

/* 评语卡片 */
.comment-card {
  background: #ffffff;
  border-radius: 32rpx;
  padding: 28rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

.comment-card__head {
  margin-bottom: 14rpx;
}

.comment-card__title {
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
}

.comment-card__text {
  display: block;
  font-size: 25rpx;
  line-height: 1.8;
  color: #4b5a6b;
}

.comment-tags {
  margin-top: 20rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.tag-group {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
}

.tag-group__label {
  font-size: 21rpx;
  font-weight: 600;
  color: #8e9dab;
  margin-right: 2rpx;
}

.tag {
  font-size: 20rpx;
  padding: 5rpx 16rpx;
  border-radius: 999rpx;
  line-height: 1.4;
}

.tag--positive {
  color: #0e9f6e;
  background: #e6faf2;
}

.tag--suggest {
  color: #d4850a;
  background: #fff6e5;
}

/* ================================================================ */
/*  分割线                                                           */
/* ================================================================ */
.section-divider {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin: 32rpx 8rpx 24rpx;
}

.section-divider__line {
  flex: 1;
  height: 1rpx;
  background: #e3ebf5;
}

.section-divider__text {
  font-size: 22rpx;
  color: #8e9dab;
  letter-spacing: 2rpx;
  white-space: nowrap;
}

/* ================================================================ */
/*  实操复盘：转写实录                                                */
/* ================================================================ */
.transcript-card {
  background: #ffffff;
  border-radius: 32rpx;
  padding: 28rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 32rpx rgba(107, 150, 255, 0.1);
}

.transcript-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}

.transcript-head__left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}

.transcript-head__emoji {
  font-size: 30rpx;
  line-height: 1;
}

.transcript-head__title {
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
}

.transcript-head__time {
  font-size: 20rpx;
  color: #a0acb8;
  flex-shrink: 0;
}

.transcript-text {
  display: block;
  margin-top: 20rpx;
  padding: 22rpx 24rpx;
  border-radius: 24rpx;
  background: #f8fbff;
  border: 1rpx solid #e8f1fb;
  font-size: 26rpx;
  line-height: 1.85;
  color: #3a4858;
  white-space: pre-wrap;
  word-break: break-word;
}

.transcript-foot {
  margin-top: 16rpx;
  display: flex;
  justify-content: flex-end;
}

.transcript-foot__count {
  font-size: 20rpx;
  color: #a0acb8;
}

/* 删除按钮 */
.delete-row {
  display: flex;
  justify-content: center;
  margin-top: 32rpx;
}

.delete-btn {
  padding: 16rpx 36rpx;
  border-radius: 999rpx;
  background: #fff2f6;
  border: 1rpx solid rgba(255, 126, 179, 0.28);
  transition: transform 0.15s ease;
}

.delete-btn--hover {
  transform: scale(0.96);
}

.delete-btn__text {
  font-size: 23rpx;
  font-weight: 600;
  color: #e0447f;
}

/* ================================================================ */
/*  普通记录：空态 & 时间线                                           */
/* ================================================================ */
.empty-msg {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 80rpx 0 40rpx;
}

.empty-msg__icon-wrap {
  width: 132rpx;
  height: 132rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #ffe8f2, #e8f4ff);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 12rpx 28rpx rgba(255, 126, 179, 0.16);
}

.empty-msg__emoji {
  font-size: 60rpx;
  line-height: 1;
}

.empty-msg__text {
  margin-top: 22rpx;
  font-size: 26rpx;
  color: #8e9dab;
}

.timeline {
  padding: 0 0 20rpx;
}

.timeline-item {
  display: flex;
  align-items: stretch;
}

.timeline-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 32rpx;
  flex-shrink: 0;
  margin-right: 16rpx;
}

.timeline-dot {
  width: 18rpx;
  height: 18rpx;
  border-radius: 50%;
  flex-shrink: 0;
  margin-top: 30rpx;
}

.timeline-dot--self {
  background: #3b9eff;
  box-shadow: 0 0 0 6rpx rgba(59, 158, 255, 0.14);
}

.timeline-dot--other {
  background: #ffa11e;
  box-shadow: 0 0 0 6rpx rgba(255, 161, 30, 0.14);
}

.timeline-line {
  width: 2rpx;
  flex: 1;
  background: #e3ebf5;
  margin-top: 8rpx;
}

.timeline-item:last-child .timeline-line {
  display: none;
}

.msg-card {
  flex: 1;
  min-width: 0;
  border-radius: 24rpx;
  margin-bottom: 20rpx;
  padding: 20rpx 22rpx;
  background: #ffffff;
  border: 1rpx solid rgba(240, 228, 240, 0.75);
  box-shadow: 0 8rpx 22rpx rgba(59, 158, 255, 0.07);
}

.msg-card--self {
  background: #f4f9ff;
  border-color: rgba(59, 158, 255, 0.16);
}

.msg-card--other {
  background: #fffaf3;
  border-color: rgba(255, 161, 30, 0.18);
}

.msg-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.msg-card__role {
  font-size: 21rpx;
  font-weight: 600;
  padding: 3rpx 14rpx;
  border-radius: 999rpx;
  line-height: 1.4;
}

.msg-card__role--self {
  color: #2f8bef;
  background: #e3f1ff;
}

.msg-card__role--other {
  color: #d4850a;
  background: #fff0d6;
}

.msg-card__time {
  font-size: 20rpx;
  color: #a0acb8;
}

.msg-card__content {
  display: block;
  margin-top: 12rpx;
  font-size: 26rpx;
  line-height: 1.7;
  color: #3a4858;
  word-break: break-word;
  white-space: pre-wrap;
}

/* ================================================================ */
/*  宽屏适配（≥768px）                                               */
/* ================================================================ */
@media (min-width: 768px) {
  .detail-page {
    padding-bottom: 40px;
  }

  .detail-hero {
    padding: 24px 32px 8px;
  }

  .hero-blob--pink {
    width: 380px;
    height: 380px;
    top: -150px;
    right: -80px;
  }

  .hero-blob--blue {
    width: 340px;
    height: 340px;
    top: 40px;
    left: -130px;
  }

  .hero-blob--mint {
    width: 280px;
    height: 280px;
    bottom: -110px;
    right: 160px;
  }

  .hero-inner {
    max-width: 1036px;
    margin: 0 auto;
  }

  .hero-heading {
    gap: 12px;
  }

  .hero-title-row {
    gap: 6px 10px;
  }

  .hero-title {
    font-size: 30px;
    letter-spacing: 1px;
  }

  .hero-badge {
    font-size: 11px;
    padding: 3px 10px;
    border-width: 1px;
  }

  .hero-subtitle {
    margin-top: 6px;
    font-size: 14px;
  }

  .hero-icon {
    width: 56px;
    height: 56px;
    border-radius: 16px;
    border-width: 1px;
    box-shadow: 0 8px 20px rgba(255, 126, 179, 0.16);
  }

  .hero-icon__emoji {
    font-size: 28px;
  }

  .detail-content {
    max-width: 1100px;
    margin: 0 auto;
    padding: 16px 32px 0;
    box-sizing: border-box;
  }

  .detail-top {
    display: grid;
    grid-template-columns: 360px minmax(0, 1fr);
    gap: 20px;
    align-items: stretch;
  }

  .score-card {
    padding: 20px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .score-card__title {
    font-size: 15px;
  }

  .score-card__tag {
    font-size: 11px;
    padding: 3px 10px;
  }

  .score-card__body {
    gap: 18px;
    margin-top: 16px;
  }

  .score-main {
    width: 92px;
  }

  .score-main__num {
    font-size: 46px;
  }

  .score-main__unit {
    margin-top: 4px;
    font-size: 12px;
  }

  .dimensions {
    gap: 12px;
  }

  .dimension-label {
    width: 50px;
    font-size: 12px;
  }

  .dimension-bar {
    height: 8px;
    margin: 0 9px;
  }

  .dimension-score {
    width: 30px;
    font-size: 13px;
  }

  .comment-card {
    padding: 20px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .comment-card__head {
    margin-bottom: 10px;
  }

  .comment-card__title {
    font-size: 15px;
  }

  .comment-card__text {
    font-size: 13px;
    line-height: 1.75;
  }

  .comment-tags {
    margin-top: 14px;
    gap: 10px;
  }

  .tag-group {
    gap: 7px;
  }

  .tag-group__label {
    font-size: 12px;
  }

  .tag {
    font-size: 11px;
    padding: 3px 10px;
  }

  .section-divider {
    gap: 12px;
    margin: 22px 4px 16px;
  }

  .section-divider__text {
    font-size: 12px;
    letter-spacing: 1px;
  }

  .transcript-card {
    padding: 20px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(107, 150, 255, 0.08);
  }

  .transcript-head {
    gap: 10px;
  }

  .transcript-head__left {
    gap: 7px;
  }

  .transcript-head__emoji {
    font-size: 17px;
  }

  .transcript-head__title {
    font-size: 15px;
  }

  .transcript-head__time {
    font-size: 12px;
  }

  .transcript-text {
    margin-top: 14px;
    padding: 14px 16px;
    border-radius: 14px;
    border-width: 1px;
    font-size: 14px;
    line-height: 1.8;
  }

  .transcript-foot {
    margin-top: 10px;
  }

  .transcript-foot__count {
    font-size: 12px;
  }

  .delete-row {
    margin-top: 20px;
  }

  .delete-btn {
    padding: 9px 20px;
    border-width: 1px;
  }

  .delete-btn__text {
    font-size: 12px;
  }

  .empty-msg {
    padding: 56px 0 28px;
  }

  .empty-msg__icon-wrap {
    width: 78px;
    height: 78px;
  }

  .empty-msg__emoji {
    font-size: 36px;
  }

  .empty-msg__text {
    margin-top: 14px;
    font-size: 14px;
  }

  .timeline {
    padding: 0 0 12px;
  }

  .timeline-node {
    width: 18px;
    margin-right: 10px;
  }

  .timeline-dot {
    width: 10px;
    height: 10px;
    margin-top: 22px;
  }

  .timeline-dot--self,
  .timeline-dot--other {
    box-shadow: 0 0 0 4px rgba(59, 158, 255, 0.1);
  }

  .timeline-line {
    width: 1px;
    margin-top: 6px;
  }

  .msg-card {
    border-radius: 16px;
    margin-bottom: 14px;
    padding: 14px 16px;
    border-width: 1px;
    box-shadow: 0 6px 16px rgba(59, 158, 255, 0.06);
  }

  .msg-card__role {
    font-size: 12px;
    padding: 2px 9px;
  }

  .msg-card__time {
    font-size: 12px;
  }

  .msg-card__content {
    margin-top: 8px;
    font-size: 14px;
    line-height: 1.65;
  }
}
</style>
