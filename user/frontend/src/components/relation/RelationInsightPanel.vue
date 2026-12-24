<template>
  <view id="relation-insight" class="insight-section">
    <view
      v-if="showQuery"
      class="query-bar"
      @tap.stop="openAnalysis"
    >
      <view class="query-bar__left">
        <view class="query-bar__icon">
          <text class="query-bar__icon-text">问</text>
        </view>
        <text class="query-bar__text">{{ queryText }}</text>
      </view>
      <text class="query-bar__action">立即查看 ›</text>
    </view>

    <view class="insight-card">
      <view class="insight-card__head">
        <view class="insight-tabs">
          <view
            v-for="tab in tabs"
            :key="tab.id"
            class="insight-tab"
            :class="{ 'insight-tab--active': activeTab === tab.id }"
            @tap.stop="activeTab = tab.id"
          >
            <text class="insight-tab__emoji">{{ tab.icon }}</text>
            <text class="insight-tab__label">{{ tab.label }}</text>
            <view
              v-if="activeTab === tab.id"
              class="insight-tab__line"
              :style="{ background: tab.color }"
            />
          </view>
        </view>
        <view class="insight-brand">
          <view class="insight-brand__dots">
            <view class="insight-brand__dot insight-brand__dot--green" />
            <view class="insight-brand__dot insight-brand__dot--yellow" />
            <view class="insight-brand__dot insight-brand__dot--blue" />
          </view>
          <text class="insight-brand__name">智伴</text>
        </view>
      </view>

      <text class="insight-card__disclaimer">
        内容由阅谈智伴根据当前关系数据生成，仅供参考
      </text>

      <!-- 关系分析 -->
      <view v-if="activeTab === 'analysis' && focus" class="insight-body">
        <view class="focus-card">
          <view class="focus-card__hero" :style="{ background: heroGradient }">
            <view class="focus-card__avatar" :style="{ borderColor: relationMain + '40' }">
              <text :style="{ color: relationMain }">{{ focus.name.slice(0, 1) }}</text>
            </view>
            <view class="focus-card__hero-text">
              <text class="focus-card__name">聚焦：{{ focus.name }}</text>
              <view
                class="focus-card__relation-pill"
                :style="{ background: relationLight, borderColor: relationMain + '30' }"
              >
                <text :style="{ color: relationMain }">{{ relationIcon }} {{ focus.relationType }}</text>
              </view>
            </view>
            <view class="focus-card__score">
              <text class="focus-card__score-num">{{ focus.intimacy }}</text>
              <text class="focus-card__score-unit">%</text>
            </view>
          </view>

          <view class="focus-card__body">
            <!-- 亲密度 -->
            <view class="info-row info-row--pink">
              <text class="info-row__icon">💞</text>
              <view class="info-row__main">
                <text class="info-row__label">亲密度</text>
                <view class="intimacy-track">
                  <view
                    class="intimacy-track__fill"
                    :style="{
                      width: focus.intimacy + '%',
                      background: intimacyColor,
                    }"
                  />
                </view>
                <text class="info-row__desc">{{ intimacyDesc }}</text>
              </view>
            </view>

            <!-- 标签 -->
            <view class="info-row info-row--blue">
              <text class="info-row__icon">🏷️</text>
              <view class="info-row__main">
                <text class="info-row__label">身份标签</text>
                <view class="tag-row">
                  <view
                    v-for="(tag, idx) in displayLabels"
                    :key="tag"
                    class="tag-pill"
                    :style="tagStyle(idx)"
                  >
                    <text>{{ tag }}</text>
                  </view>
                </view>
              </view>
            </view>

            <!-- 性格 -->
            <view v-if="focus.personality" class="info-row info-row--purple">
              <text class="info-row__icon">🎭</text>
              <view class="info-row__main">
                <text class="info-row__label">性格速写</text>
                <text class="info-row__value">{{ focus.personality }}</text>
              </view>
            </view>

            <!-- 兴趣 -->
            <view v-if="focus.interests?.length" class="info-row info-row--mint">
              <text class="info-row__icon">🎯</text>
              <view class="info-row__main">
                <text class="info-row__label">快乐星球 · 共同话题</text>
                <view class="tag-row">
                  <view
                    v-for="(tag, idx) in focus.interests"
                    :key="tag"
                    class="tag-pill"
                    :style="tagStyle(idx + 2)"
                  >
                    <text>{{ tag }}</text>
                  </view>
                </view>
              </view>
            </view>

            <!-- 小贴士 -->
            <view class="tip-card" :class="'tip-card--' + analysisTip.tone">
              <text class="tip-card__icon">{{ analysisTip.icon }}</text>
              <text class="tip-card__text">{{ analysisTip.text }}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 维护建议 -->
      <view v-else-if="activeTab === 'suggest' && focus" class="insight-body">
        <view class="focus-card">
          <view class="focus-card__hero focus-card__hero--suggest">
            <text class="focus-card__suggest-title">✨ 给 {{ focus.name }} 的维护锦囊</text>
            <view class="focus-card__score focus-card__score--light">
              <text class="focus-card__score-num">{{ focus.intimacy }}</text>
              <text class="focus-card__score-unit">%</text>
            </view>
          </view>
          <view class="focus-card__body focus-card__body--tips">
            <view
              v-for="(tip, idx) in suggestTips"
              :key="idx"
              class="suggest-tip"
              :class="'suggest-tip--' + tip.tone"
            >
              <view class="suggest-tip__badge">
                <text>{{ tip.icon }}</text>
              </view>
              <text class="suggest-tip__text">{{ tip.text }}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 预警提示 -->
      <view v-else-if="activeTab === 'warning'" class="insight-body">
        <view v-if="warnings.length" class="insight-warnings">
          <view
            v-for="w in warnings"
            :key="w.contactId"
            class="insight-warning"
            :class="'insight-warning--' + w.level"
            @tap.stop="emit('focusContact', w.contactId)"
          >
            <text class="insight-warning__icon">{{ w.level === 'high' ? '🚨' : '⚠️' }}</text>
            <view class="insight-warning__content">
              <text class="insight-warning__name">{{ w.name }}</text>
              <text class="insight-warning__msg">{{ w.message }}</text>
            </view>
          </view>
        </view>
        <view v-else class="insight-empty insight-empty--good">
          <text class="insight-empty__icon">🌈</text>
          <text>暂无预警，关系网络状态良好</text>
        </view>
      </view>

      <view v-if="!focus && activeTab !== 'warning'" class="insight-empty">
        <text>暂无联系人数据</text>
      </view>
    </view>

    <!-- 智伴顾问弹窗：接大模型生成维护建议，并支持追问 -->
    <view v-if="coachVisible" class="coach-mask" @tap="closeCoach">
      <view class="coach-sheet" @tap.stop>
        <view class="coach-head">
          <view class="coach-head__left">
            <view class="coach-head__avatar">
              <text>{{ (focus?.name || '伴').slice(0, 1) }}</text>
            </view>
            <view class="coach-head__text">
              <text class="coach-head__title">智伴 · 关系维护顾问</text>
              <text class="coach-head__sub">
                {{ focus?.name }} · 亲密度 {{ focus?.intimacy }}%
                <text v-if="coachBadge" class="coach-head__badge">{{ coachBadge }}</text>
              </text>
            </view>
          </view>
          <view class="coach-close" @tap.stop="closeCoach">
            <text>✕</text>
          </view>
        </view>

        <view class="coach-body">
          <view v-if="coachLoading && !coachHasContent" class="coach-loading">
            <view class="coach-loading__dots">
              <view class="coach-loading__dot" />
              <view class="coach-loading__dot" />
              <view class="coach-loading__dot" />
            </view>
            <text class="coach-loading__text">智伴正在整理建议，边想边显示，稍等一下…</text>
          </view>

          <view v-if="coachSummary" class="coach-summary">
            <text>{{ coachSummary }}</text>
          </view>

          <view
            v-for="(item, idx) in coachAdvice"
            :key="idx"
            class="coach-advice"
          >
            <view class="coach-advice__index">
              <text>{{ idx + 1 }}</text>
            </view>
            <view class="coach-advice__main">
              <text class="coach-advice__title">{{ item.title }}</text>
              <text class="coach-advice__text">{{ item.content }}</text>
            </view>
          </view>

          <view v-if="coachOpener" class="coach-opener">
            <view class="coach-opener__head">
              <text class="coach-opener__label">可以直接发的话</text>
              <text class="coach-opener__copy" @tap.stop="copyOpener">复制</text>
            </view>
            <text class="coach-opener__text">{{ coachOpener }}</text>
          </view>

          <view v-if="coachLoading && coachHasContent" class="coach-loading coach-loading--inline">
            <view class="coach-loading__dots">
              <view class="coach-loading__dot" />
              <view class="coach-loading__dot" />
              <view class="coach-loading__dot" />
            </view>
            <text class="coach-loading__text">继续生成中…</text>
          </view>

          <view class="coach-chat">
            <view
              v-for="(msg, idx) in coachMessages"
              :key="idx"
              class="coach-msg"
              :class="'coach-msg--' + msg.role"
            >
              <text class="coach-msg__text">{{ msg.content }}</text>
            </view>
            <view v-if="coachSending" class="coach-msg coach-msg--assistant coach-msg--typing">
              <text>智伴正在想…</text>
            </view>
          </view>
        </view>

        <view class="coach-quick">
          <view
            v-for="q in coachQuickQuestions"
            :key="q"
            class="coach-quick__chip"
            @tap.stop="askQuick(q)"
          >
            <text>{{ q }}</text>
          </view>
        </view>

        <view class="coach-input">
          <input
            v-model="coachInput"
            class="coach-input__field"
            placeholder="继续追问，比如：第一句怎么发？"
            confirm-type="send"
            :disabled="coachSending || coachLoading"
            @confirm="sendCoach"
          />
          <view
            class="coach-input__send"
            :class="{ 'coach-input__send--disabled': coachSending || coachLoading || !coachInput.trim() }"
            @tap.stop="sendCoach"
          >
            <text>发送</text>
          </view>
        </view>
        <text class="coach-foot">内容由 AI 生成，仅供沟通参考</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, nextTick, watch } from 'vue'
import type { RelationContact } from '@/types/relation'
import type { RelationInsightTab, RelationInsightTabItem } from '@/types/relationInsight'
import { getRelationAdvice, askRelationCoach, streamRelationAdvice } from '@/api/relationCoach'
import type { CoachAdviceItem, CoachTurn } from '@/api/relationCoach'
import {
  buildAnalysisTip,
  buildQueryText,
  buildSuggestTips,
  buildWarnings,
  focusLabels,
  resolveFocusContact,
  shouldShowQueryBar,
} from '@/utils/relationInsight'
import {
  getRelationPalette,
  insightHeroGradient,
  intimacyBarColor,
  tagPaletteByIndex,
} from '@/constants/freshTheme'
import { RELATION_TYPE_ICON } from '@/constants/relationCopy'
import { intimacyDescription } from '@/utils/relationGraph'

const props = defineProps<{
  contacts: RelationContact[]
  selectedId?: string | null
}>()

const emit = defineEmits<{
  focusContact: [id: string]
}>()

const tabs: (RelationInsightTabItem & { icon: string; color: string })[] = [
  { id: 'analysis', label: '关系分析', icon: '🔍', color: '#3B9EFF' },
  { id: 'suggest', label: '维护建议', icon: '💡', color: '#FF7EB3' },
  { id: 'warning', label: '预警提示', icon: '🔔', color: '#FFAB40' },
]

const activeTab = ref<RelationInsightTab>('analysis')

const focus = computed(() =>
  resolveFocusContact(props.contacts, props.selectedId),
)

const showQuery = computed(() => shouldShowQueryBar(focus.value))

const queryText = computed(() =>
  focus.value ? buildQueryText(focus.value) : '',
)

const suggestTips = computed(() =>
  focus.value ? buildSuggestTips(focus.value) : [],
)

const analysisTip = computed(() =>
  focus.value
    ? buildAnalysisTip(focus.value)
    : { icon: '✨', text: '', tone: 'mint' as const },
)

const warnings = computed(() => buildWarnings(props.contacts))

const displayLabels = computed(() =>
  focus.value ? focusLabels(focus.value) : [],
)

const heroGradient = computed(() =>
  focus.value ? insightHeroGradient(focus.value.relationType) : '#F7FBFF',
)

const relationMain = computed(() =>
  focus.value ? getRelationPalette(focus.value.relationType).main : '#3B9EFF',
)

const relationLight = computed(() =>
  focus.value ? getRelationPalette(focus.value.relationType).light : '#E8F4FF',
)

const relationIcon = computed(() =>
  focus.value ? RELATION_TYPE_ICON[focus.value.relationType] : '✨',
)

const intimacyColor = computed(() =>
  focus.value ? intimacyBarColor(focus.value.intimacy) : '#3B9EFF',
)

const intimacyDesc = computed(() =>
  focus.value ? intimacyDescription(focus.value.intimacy) : '',
)

function tagStyle(index: number) {
  const p = tagPaletteByIndex(index)
  return { background: p.bg, color: p.text }
}

// ───────────── 智伴顾问弹窗 ─────────────
const coachVisible = ref(false)
const coachLoading = ref(false)
const coachSending = ref(false)
const coachDegraded = ref(false)
const coachSummary = ref('')
const coachAdvice = ref<CoachAdviceItem[]>([])
const coachOpener = ref('')
const coachMessages = ref<CoachTurn[]>([])
const coachInput = ref('')

const coachQuickQuestions = [
  '第一句该怎么发？',
  '送什么小礼物合适？',
  '冷场了怎么接？',
]

const coachBadge = computed(() => {
  if (coachLoading.value && !coachHasContent.value) return ''
  return coachDegraded.value ? '离线建议' : 'AI 生成'
})

/** 有任意内容就不再显示整块 loading，改成底部「继续生成中」 */
const coachHasContent = computed(
  () => !!coachSummary.value || coachAdvice.value.length > 0 || !!coachOpener.value,
)

interface CoachHistoryTurn {
  role: 'user' | 'assistant'
  content: string
}

function localAdvice(contact: RelationContact): CoachAdviceItem[] {
  const topic = contact.interests?.[0] || contact.labels?.[0] || '日常'
  const items: CoachAdviceItem[] = [
    { title: '低门槛开场', content: `先发一句和「${topic}」有关的小事，不问“最近怎么样”，压力更小。` },
    { title: '给个由头', content: `分享一篇「${topic}」相关的文章或活动，顺手问对方感不感兴趣。` },
  ]
  if (contact.lastContactDays >= 30) {
    items.push({ title: '先破冰', content: `隔了 ${contact.lastContactDays} 天，先用共同回忆开一句玩笑，别一上来就长篇大论。` })
  } else {
    items.push({ title: '留个尾巴', content: '聊到一半主动收尾，说下次继续，给下一次联系留个自然的由头。' })
  }
  return items
}

function localOpener(contact: RelationContact): string {
  const topic = contact.interests?.[0] || '阅读'
  return `嗨，${contact.name}，刚看到一篇和「${topic}」有关的分享，突然想起你，最近还有在关注这方面吗？`
}

function applyCoachData(data: { summary?: string; advice?: CoachAdviceItem[]; opener?: string; degraded?: boolean }) {
  coachSummary.value = data.summary || coachSummary.value
  if (data.advice && data.advice.length) {
    coachAdvice.value = data.advice
  }
  coachOpener.value = data.opener || coachOpener.value
  coachDegraded.value = !!data.degraded
}

async function initCoach(contact: RelationContact) {
  coachLoading.value = true
  coachDegraded.value = false
  coachSummary.value = ''
  coachAdvice.value = []
  coachOpener.value = ''
  coachMessages.value = []
  coachInput.value = ''
  try {
    await streamRelationAdvice(contact, {
      onMeta: (meta) => {
        if (meta?.degraded) coachDegraded.value = true
      },
      // 第一段文字到手就先渲染，loading 立即让位
      onSummary: (text) => {
        coachSummary.value = text
        coachLoading.value = false
        void nextTick(() => scrollCoachToBottom())
      },
      onAdvice: (item) => {
        coachAdvice.value = [...coachAdvice.value, item]
        coachLoading.value = false
        void nextTick(() => scrollCoachToBottom())
      },
      onOpener: (text) => {
        coachOpener.value = text
        coachLoading.value = false
        void nextTick(() => scrollCoachToBottom())
      },
      onDone: (data) => applyCoachData(data),
      onDegraded: (data) => {
        coachDegraded.value = true
        applyCoachData(data)
      },
    })
    if (!coachAdvice.value.length) {
      coachAdvice.value = localAdvice(contact)
      coachDegraded.value = true
    }
    if (!coachOpener.value) {
      coachOpener.value = localOpener(contact)
    }
  } catch {
    coachSummary.value = `「${contact.name}」亲密度 ${contact.intimacy}%，先从一次轻量的互动开始，把联系接回来。`
    coachAdvice.value = localAdvice(contact)
    coachOpener.value = localOpener(contact)
    coachDegraded.value = true
  } finally {
    coachLoading.value = false
  }
}

function openCoach(contact: RelationContact) {
  coachVisible.value = true
  void initCoach(contact)
}

// 页面一打开就帮当前低亲密度联系人预热建议：等用户点「立即查看」时后端缓存已就绪，基本秒开
const warmedKeys = new Set<string>()
function warmAdvice(contact: RelationContact | null) {
  if (!contact || !showQuery.value || coachVisible.value) return
  const key = `${contact.id}|${contact.intimacy}|${contact.lastContactDays}`
  if (warmedKeys.has(key)) return
  warmedKeys.add(key)
  void getRelationAdvice(contact).catch(() => {})
}

watch(
  [focus, showQuery],
  () => warmAdvice(focus.value),
  { immediate: true },
)

function closeCoach() {
  coachVisible.value = false
  coachMessages.value = []
  coachInput.value = ''
}

function copyOpener() {
  if (!coachOpener.value) return
  uni.setClipboardData({
    data: coachOpener.value,
    success: () => uni.showToast({ title: '已复制，可直接粘贴发送', icon: 'none' }),
  })
}

async function askQuestion(question: string) {
  const contact = focus.value
  const text = question.trim()
  if (!contact || !text || coachSending.value || coachLoading.value) return
  const history: CoachHistoryTurn[] = coachMessages.value.map((m) => ({
    role: m.role,
    content: m.content,
  }))
  coachMessages.value = [...coachMessages.value, { role: 'user', content: text }]
  coachInput.value = ''
  coachSending.value = true
  void nextTick(() => scrollCoachToBottom())
  try {
    const res = await askRelationCoach(contact, text, history)
    const reply =
      res.code === 0 && res.data?.reply
        ? res.data.reply
        : '网络有点不顺，先试试刚给你的开场话术，等对方回了再往下聊。'
    coachMessages.value = [...coachMessages.value, { role: 'assistant', content: reply }]
  } catch {
    coachMessages.value = [
      ...coachMessages.value,
      { role: 'assistant', content: '网络有点不顺，先试试刚给你的开场话术，等对方回了再往下聊。' },
    ]
  } finally {
    coachSending.value = false
    await nextTick()
    scrollCoachToBottom()
  }
}

/** H5 下把对话区滚到最新一条，保证追问的回复能立刻看到（小程序端 body 自带滚动，不需要单独处理） */
function scrollCoachToBottom() {
  // #ifdef H5
  const el = document.querySelector('.coach-body') as HTMLElement | null
  if (el) {
    el.scrollTop = el.scrollHeight
  }
  // #endif
}

function askQuick(question: string) {
  void askQuestion(question)
}

function sendCoach() {
  void askQuestion(coachInput.value)
}

function openAnalysis() {
  activeTab.value = 'analysis'
  if (!focus.value) return
  emit('focusContact', focus.value.id)
  openCoach(focus.value)
}
</script>

<style scoped>
.insight-section {
  margin-top: 24rpx;
  padding-bottom: 8rpx;
}

.query-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 22rpx 28rpx;
  margin-bottom: 20rpx;
  background: linear-gradient(90deg, #ffe8f2, #e8f4ff);
  border-radius: 16rpx;
  border: 1rpx solid rgba(255, 126, 179, 0.2);
}

.query-bar__left {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
}

.query-bar__icon {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #6bb8ff, #ff6b9d);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.query-bar__icon-text {
  font-size: 24rpx;
  font-weight: 700;
  color: #fff;
}

.query-bar__text {
  flex: 1;
  font-size: 26rpx;
  color: #2a3441;
  line-height: 1.45;
}

.query-bar__action {
  font-size: 24rpx;
  color: #1e88e5;
  flex-shrink: 0;
  font-weight: 600;
}

.insight-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 28rpx 28rpx 32rpx;
  box-shadow: 0 8rpx 32rpx rgba(59, 158, 255, 0.1);
  border: 1rpx solid rgba(255, 126, 179, 0.12);
}

.insight-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
}

.insight-tabs {
  display: flex;
  align-items: center;
  gap: 28rpx;
  flex: 1;
  min-width: 0;
  flex-wrap: wrap;
}

.insight-tab {
  position: relative;
  display: flex;
  align-items: center;
  gap: 6rpx;
  padding-bottom: 12rpx;
}

.insight-tab__emoji {
  font-size: 24rpx;
}

.insight-tab__label {
  font-size: 28rpx;
  color: #8e9dab;
  font-weight: 500;
}

.insight-tab--active .insight-tab__label {
  color: #2a3441;
  font-weight: 700;
}

.insight-tab__line {
  position: absolute;
  left: 50%;
  bottom: 0;
  transform: translateX(-50%);
  width: 48rpx;
  height: 6rpx;
  border-radius: 3rpx;
}

.insight-brand {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
  padding-top: 4rpx;
}

.insight-brand__dots {
  display: flex;
  align-items: center;
  gap: 6rpx;
}

.insight-brand__dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
}

.insight-brand__dot--green { background: #2ecfa0; }
.insight-brand__dot--yellow { background: #ffb347; }
.insight-brand__dot--blue { background: #3b9eff; }

.insight-brand__name {
  font-size: 24rpx;
  color: #5c6b7a;
  font-weight: 600;
}

.insight-card__disclaimer {
  display: block;
  font-size: 22rpx;
  color: #b0bec5;
  margin-top: 16rpx;
  margin-bottom: 24rpx;
}

/* ========== 聚焦卡片 ========== */
.focus-card {
  border-radius: 20rpx;
  overflow: hidden;
  border: 1rpx solid rgba(59, 158, 255, 0.1);
  box-shadow: 0 4rpx 20rpx rgba(255, 126, 179, 0.08);
}

.focus-card__hero {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 28rpx 28rpx 24rpx;
}

.focus-card__hero--suggest {
  background: linear-gradient(135deg, #ffe8f2 0%, #e8f4ff 100%);
  justify-content: space-between;
}

.focus-card__avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.95);
  border: 4rpx solid rgba(255, 255, 255, 0.8);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.1);
}

.focus-card__avatar text {
  font-size: 36rpx;
  font-weight: 700;
}

.focus-card__hero-text {
  flex: 1;
  min-width: 0;
}

.focus-card__name {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: #2a3441;
}

.focus-card__relation-pill {
  display: inline-block;
  margin-top: 10rpx;
  padding: 4rpx 16rpx;
  border-radius: 20rpx;
  border: 1rpx solid transparent;
}

.focus-card__relation-pill text {
  font-size: 22rpx;
  font-weight: 600;
}

.focus-card__score {
  text-align: center;
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: rgba(255, 255, 255, 0.92);
  flex-shrink: 0;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.08);
}

.focus-card__score--light {
  background: #fff;
}

.focus-card__score-num {
  font-size: 36rpx;
  font-weight: 800;
  color: #ff6b9d;
}

.focus-card__score-unit {
  font-size: 22rpx;
  font-weight: 600;
  color: #3b9eff;
}

.focus-card__suggest-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.focus-card__body {
  padding: 24rpx;
  background: linear-gradient(180deg, #fffbfe 0%, #f8fbff 100%);
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.focus-card__body--tips {
  gap: 14rpx;
}

/* 信息行 */
.info-row {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 20rpx 22rpx;
  border-radius: 16rpx;
  border: 1rpx solid transparent;
}

.info-row--pink {
  background: linear-gradient(135deg, #fff0f6, #ffe8f2);
  border-color: rgba(255, 107, 157, 0.15);
}

.info-row--blue {
  background: linear-gradient(135deg, #f0f8ff, #e8f4ff);
  border-color: rgba(59, 158, 255, 0.15);
}

.info-row--purple {
  background: linear-gradient(135deg, #f8f4ff, #f3eeff);
  border-color: rgba(167, 139, 250, 0.15);
}

.info-row--mint {
  background: linear-gradient(135deg, #f0fdf8, #e6fbf3);
  border-color: rgba(46, 207, 160, 0.15);
}

.info-row__icon {
  font-size: 32rpx;
  line-height: 1.2;
  flex-shrink: 0;
}

.info-row__main {
  flex: 1;
  min-width: 0;
}

.info-row__label {
  display: block;
  font-size: 24rpx;
  font-weight: 600;
  color: #5c6b7a;
  margin-bottom: 10rpx;
}

.info-row__value {
  font-size: 28rpx;
  color: #2a3441;
  line-height: 1.55;
}

.info-row__desc {
  display: block;
  font-size: 24rpx;
  color: #ff7eb3;
  margin-top: 8rpx;
  font-weight: 500;
}

.intimacy-track {
  height: 14rpx;
  background: rgba(255, 255, 255, 0.8);
  border-radius: 8rpx;
  overflow: hidden;
  border: 1rpx solid rgba(255, 126, 179, 0.15);
}

.intimacy-track__fill {
  height: 100%;
  border-radius: 8rpx;
  transition: width 0.4s ease;
}

.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}

.tag-pill {
  padding: 8rpx 20rpx;
  border-radius: 24rpx;
}

.tag-pill text {
  font-size: 24rpx;
  font-weight: 600;
}

/* 小贴士 */
.tip-card {
  display: flex;
  align-items: flex-start;
  gap: 14rpx;
  padding: 22rpx 24rpx;
  border-radius: 16rpx;
  margin-top: 4rpx;
}

.tip-card--warm {
  background: linear-gradient(135deg, #fff8e8, #ffe8cc);
  border: 1rpx solid rgba(255, 171, 64, 0.25);
}

.tip-card--mint {
  background: linear-gradient(135deg, #e8fbf3, #d4f5e8);
  border: 1rpx solid rgba(46, 207, 160, 0.25);
}

.tip-card__icon {
  font-size: 32rpx;
  flex-shrink: 0;
}

.tip-card__text {
  flex: 1;
  font-size: 26rpx;
  color: #2a3441;
  line-height: 1.55;
  font-weight: 500;
}

/* 维护建议 */
.suggest-tip {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 22rpx 24rpx;
  border-radius: 16rpx;
  border: 1rpx solid transparent;
}

.suggest-tip--blue {
  background: linear-gradient(135deg, #f0f8ff, #e8f4ff);
  border-color: rgba(59, 158, 255, 0.18);
}

.suggest-tip--purple {
  background: linear-gradient(135deg, #f8f4ff, #f3eeff);
  border-color: rgba(167, 139, 250, 0.18);
}

.suggest-tip--warm {
  background: linear-gradient(135deg, #fff8e8, #ffe8cc);
  border-color: rgba(255, 171, 64, 0.22);
}

.suggest-tip--mint {
  background: linear-gradient(135deg, #f0fdf8, #e6fbf3);
  border-color: rgba(46, 207, 160, 0.22);
}

.suggest-tip__badge {
  width: 52rpx;
  height: 52rpx;
  border-radius: 14rpx;
  background: rgba(255, 255, 255, 0.85);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 28rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.06);
}

.suggest-tip__text {
  flex: 1;
  font-size: 28rpx;
  color: #2a3441;
  line-height: 1.6;
}

/* 预警 */
.insight-warnings {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.insight-warning {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 24rpx 28rpx;
  border-radius: 16rpx;
  border: 1rpx solid transparent;
}

.insight-warning--medium {
  background: linear-gradient(135deg, #fff8e8, #fff3e0);
  border-color: rgba(255, 171, 64, 0.25);
  border-left: 6rpx solid #ffb347;
}

.insight-warning--high {
  background: linear-gradient(135deg, #fff0f0, #ffe8e8);
  border-color: rgba(255, 107, 107, 0.25);
  border-left: 6rpx solid #ff6b6b;
}

.insight-warning__icon {
  font-size: 32rpx;
}

.insight-warning__name {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
  margin-bottom: 6rpx;
}

.insight-warning__msg {
  font-size: 26rpx;
  color: #5c6b7a;
  line-height: 1.5;
}

.insight-empty {
  padding: 48rpx 24rpx;
  text-align: center;
}

.insight-empty--good {
  background: linear-gradient(135deg, #f0fdf8, #e8f4ff);
  border-radius: 16rpx;
}

.insight-empty__icon {
  display: block;
  font-size: 48rpx;
  margin-bottom: 12rpx;
}

.insight-empty text {
  font-size: 26rpx;
  color: #5c6b7a;
}

/* ==================== 智伴顾问弹窗 ==================== */
.coach-mask {
  position: fixed;
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 100001;
  background: rgba(20, 30, 44, 0.45);
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.coach-sheet {
  width: 100%;
  max-width: 720rpx;
  max-height: 88vh;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  background: #ffffff;
  border-radius: 28rpx 28rpx 0 0;
  padding: 24rpx 24rpx calc(20rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -8rpx 40rpx rgba(59, 158, 255, 0.18);
}

.coach-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding-bottom: 18rpx;
  border-bottom: 1rpx solid rgba(255, 126, 179, 0.14);
  flex-shrink: 0;
}

.coach-head__left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
}

.coach-head__avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #ffb8d9, #8cc8ff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.coach-head__avatar text {
  font-size: 30rpx;
  font-weight: 700;
  color: #ffffff;
}

.coach-head__text {
  min-width: 0;
}

.coach-head__title {
  display: block;
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.coach-head__sub {
  display: block;
  font-size: 22rpx;
  color: #7b8a99;
  margin-top: 4rpx;
}

.coach-head__badge {
  margin-left: 10rpx;
  padding: 2rpx 10rpx;
  border-radius: 16rpx;
  background: rgba(59, 158, 255, 0.12);
  color: #1e88e5;
  font-size: 20rpx;
}

.coach-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: #f3f6fa;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.coach-close text {
  font-size: 26rpx;
  color: #8e9dab;
}

.coach-body {
  flex: 1;
  min-height: 180rpx;
  max-height: 48vh;
  overflow-y: auto;
  padding: 20rpx 2rpx 8rpx;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.coach-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 18rpx;
  padding: 70rpx 24rpx;
}

.coach-loading__dots {
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.coach-loading__dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: #ff8ab5;
  animation: coach-blink 1.2s infinite ease-in-out;
}

.coach-loading__dot:nth-child(2) { animation-delay: 0.2s; background: #8cc8ff; }
.coach-loading__dot:nth-child(3) { animation-delay: 0.4s; }

.coach-loading--inline {
  flex-direction: row;
  gap: 12rpx;
  padding: 8rpx 0;
  align-self: flex-start;
}

.coach-loading__text {
  font-size: 24rpx;
  color: #7b8a99;
  text-align: center;
  line-height: 1.6;
}

@keyframes coach-blink {
  0%, 100% { opacity: 0.3; transform: translateY(0); }
  50% { opacity: 1; transform: translateY(-6rpx); }
}

.coach-summary {
  padding: 20rpx 22rpx;
  border-radius: 16rpx;
  background: linear-gradient(135deg, #fff2f8, #f0f8ff);
  border: 1rpx solid rgba(255, 126, 179, 0.18);
}

.coach-summary text {
  font-size: 26rpx;
  line-height: 1.55;
  color: #3c4b5c;
}

.coach-advice {
  display: flex;
  align-items: flex-start;
  gap: 14rpx;
  padding: 18rpx 20rpx;
  border-radius: 16rpx;
  background: #f8fbff;
  border: 1rpx solid rgba(59, 158, 255, 0.12);
}

.coach-advice__index {
  width: 40rpx;
  height: 40rpx;
  border-radius: 12rpx;
  background: linear-gradient(145deg, #8cc8ff, #3b9eff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.coach-advice__index text {
  font-size: 22rpx;
  font-weight: 700;
  color: #ffffff;
}

.coach-advice__main {
  flex: 1;
  min-width: 0;
}

.coach-advice__title {
  display: block;
  font-size: 26rpx;
  font-weight: 700;
  color: #2a3441;
}

.coach-advice__text {
  display: block;
  margin-top: 6rpx;
  font-size: 25rpx;
  line-height: 1.55;
  color: #5c6b7a;
}

.coach-opener {
  padding: 20rpx 22rpx;
  border-radius: 16rpx;
  background: linear-gradient(135deg, #fffaf0, #fff2f8);
  border: 1rpx solid rgba(255, 171, 64, 0.22);
}

.coach-opener__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.coach-opener__label {
  font-size: 23rpx;
  font-weight: 700;
  color: #b7791f;
}

.coach-opener__copy {
  font-size: 22rpx;
  color: #1e88e5;
  font-weight: 600;
  padding: 4rpx 14rpx;
  border-radius: 16rpx;
  background: rgba(59, 158, 255, 0.1);
}

.coach-opener__text {
  display: block;
  margin-top: 12rpx;
  font-size: 27rpx;
  line-height: 1.6;
  color: #2a3441;
}

.coach-chat {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.coach-msg {
  max-width: 86%;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
}

.coach-msg--user {
  align-self: flex-end;
  background: linear-gradient(135deg, #ff9bc6, #ff6b9d);
  border-bottom-right-radius: 6rpx;
}

.coach-msg--user .coach-msg__text {
  color: #ffffff;
}

.coach-msg--assistant {
  align-self: flex-start;
  background: #f2f7fd;
  border-bottom-left-radius: 6rpx;
}

.coach-msg--assistant .coach-msg__text {
  color: #2a3441;
}

.coach-msg__text {
  font-size: 26rpx;
  line-height: 1.6;
}

.coach-msg--typing text {
  color: #8e9dab;
  font-size: 24rpx;
}

.coach-quick {
  display: flex;
  gap: 12rpx;
  overflow-x: auto;
  padding: 16rpx 0 12rpx;
  flex-shrink: 0;
}

.coach-quick__chip {
  flex-shrink: 0;
  padding: 10rpx 18rpx;
  border-radius: 24rpx;
  background: linear-gradient(135deg, #ffe8f2, #e8f4ff);
  border: 1rpx solid rgba(255, 126, 179, 0.18);
}

.coach-quick__chip text {
  font-size: 23rpx;
  color: #1e88e5;
}

.coach-input {
  display: flex;
  align-items: center;
  gap: 12rpx;
  flex-shrink: 0;
}

.coach-input__field {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  line-height: 76rpx;
  padding: 0 22rpx;
  border-radius: 38rpx;
  background: #f3f6fa;
  font-size: 26rpx;
  color: #2a3441;
}

.coach-input__send {
  flex-shrink: 0;
  padding: 0 28rpx;
  height: 76rpx;
  border-radius: 38rpx;
  background: linear-gradient(145deg, #8cc8ff, #3b9eff);
  display: flex;
  align-items: center;
  justify-content: center;
}

.coach-input__send text {
  font-size: 26rpx;
  font-weight: 600;
  color: #ffffff;
}

.coach-input__send--disabled {
  opacity: 0.45;
}

.coach-foot {
  display: block;
  margin-top: 12rpx;
  text-align: center;
  font-size: 20rpx;
  color: #b0bec5;
}

@media (min-width: 768px) {
  .coach-mask { align-items: center; }

  .coach-sheet {
    max-width: 620px;
    max-height: 82vh;
    border-radius: 18px;
    padding: 20px 24px 18px;
  }

  .coach-head__avatar { width: 44px; height: 44px; }
  .coach-head__avatar text { font-size: 18px; }
  .coach-head__title { font-size: 17px; }
  .coach-head__sub { font-size: 12px; }
  .coach-body { max-height: 44vh; }
  .coach-summary text,
  .coach-msg__text,
  .coach-advice__text,
  .coach-opener__text { font-size: 14px; }
  .coach-advice__title { font-size: 14px; }
  .coach-input__field { height: 42px; line-height: 42px; font-size: 14px; border-radius: 21px; }
  .coach-input__send { height: 42px; border-radius: 21px; }
  .coach-input__send text { font-size: 14px; }
}

@media (min-width: 768px) {
  .insight-section { margin-top: 20px; }

  .query-bar {
    padding: 14px 20px;
    margin-bottom: 16px;
    border-radius: 12px;
  }

  .query-bar__icon { width: 32px; height: 32px; }
  .query-bar__icon-text { font-size: 14px; }
  .query-bar__text { font-size: 14px; }
  .query-bar__action { font-size: 13px; }

  .insight-card {
    border-radius: 14px;
    padding: 20px 24px 24px;
  }

  .insight-tab__label { font-size: 15px; }
  .insight-tab__line { width: 32px; height: 3px; }

  .focus-card__hero { padding: 18px 20px 16px; }
  .focus-card__avatar { width: 48px; height: 48px; }
  .focus-card__avatar text { font-size: 20px; }
  .focus-card__name { font-size: 17px; }
  .focus-card__body { padding: 16px; gap: 12px; }

  .info-row { padding: 14px 16px; }
  .info-row__label { font-size: 13px; }
  .info-row__value,
  .suggest-tip__text { font-size: 14px; }

  .tag-pill text { font-size: 13px; }
}
</style>
