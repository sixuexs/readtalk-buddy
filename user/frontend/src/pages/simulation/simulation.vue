<template>
  <!-- ==================== 配置入口页 ==================== -->
  <view v-if="pageState === 'config'" class="config-page">
    <!-- 顶部 Hero -->
    <view class="config-hero">
      <view class="hero-blob hero-blob--pink" />
      <view class="hero-blob hero-blob--blue" />
      <view class="hero-blob hero-blob--mint" />

      <view class="hero-inner">
        <view class="hero-heading">
          <view class="hero-heading__text">
            <text class="hero-title">情景模拟</text>
            <text class="hero-subtitle">用一场剧本，预演你的真实社交 ✨</text>
          </view>
          <view class="hero-icon">
            <text class="hero-icon__emoji">🎬</text>
          </view>
        </view>

        <view class="hero-chip-row">
          <view class="hero-chip">
            <text class="hero-chip__emoji">🤖</text>
            <text class="hero-chip__text">AI 角色陪你练</text>
          </view>
          <view class="hero-chip">
            <text class="hero-chip__emoji">📈</text>
            <text class="hero-chip__text">聊完自动评分</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 配置内容 -->
    <view class="config-content">
      <!-- 主题选择 -->
      <view class="config-card">
        <view class="config-head">
          <view class="config-head__left">
            <view class="config-head__icon">
              <text class="config-head__emoji">🎭</text>
            </view>
            <view class="config-head__text">
              <text class="config-head__title">选择主题</text>
              <text class="config-head__sub">今天想练习哪种场景？</text>
            </view>
          </view>
          <text class="config-head__step">STEP 1</text>
        </view>

        <view class="option-grid option-grid--themes">
          <view
            v-for="item in themeCards"
            :key="item.value"
            class="option-card"
            :class="{ 'option-card--active': selectedTheme === item.value }"
            @click="selectedTheme = item.value"
          >
            <view class="option-card__icon" :style="{ background: item.bg }">
              <text class="option-card__emoji">{{ item.emoji }}</text>
            </view>
            <view class="option-card__body">
              <view class="option-card__title-row">
                <text class="option-card__title">{{ item.value }}</text>
                <text v-if="item.custom" class="option-card__badge">自定义</text>
              </view>
              <text class="option-card__desc">{{ item.desc }}</text>
            </view>
            <view
              v-if="item.custom"
              class="option-card__remove"
              hover-class="option-card__remove--hover"
              @click.stop="removeTheme(item.value)"
            >
              <text class="option-card__remove-icon">✕</text>
            </view>
            <view
              class="option-card__radio"
              :class="{ 'option-card__radio--on': selectedTheme === item.value }"
            >
              <text v-if="selectedTheme === item.value" class="option-card__radio-icon">✓</text>
            </view>
          </view>
          <view
            class="option-card option-card--add"
            hover-class="option-card--add--hover"
            @click="openAddPanel('theme')"
          >
            <view class="option-card__icon option-card__icon--add">
              <text class="option-card__plus">＋</text>
            </view>
            <view class="option-card__body">
              <text class="option-card__title option-card__title--add">添加场景</text>
              <text class="option-card__desc">没找到合适的？自己加一个</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 性格选择 -->
      <view class="config-card">
        <view class="config-head">
          <view class="config-head__left">
            <view class="config-head__icon config-head__icon--mint">
              <text class="config-head__emoji">🌱</text>
            </view>
            <view class="config-head__text">
              <text class="config-head__title">选择对方性格</text>
              <text class="config-head__sub">Ta 会用这样的方式和你聊天</text>
            </view>
          </view>
          <text class="config-head__step">STEP 2</text>
        </view>

        <view class="option-grid option-grid--personalities">
          <view
            v-for="item in personalityCards"
            :key="item.value"
            class="option-card"
            :class="{ 'option-card--active': selectedPersonality === item.value }"
            @click="selectedPersonality = item.value"
          >
            <view class="option-card__icon" :style="{ background: item.bg }">
              <text class="option-card__emoji">{{ item.emoji }}</text>
            </view>
            <view class="option-card__body">
              <view class="option-card__title-row">
                <text class="option-card__title">{{ item.value }}</text>
                <text v-if="item.custom" class="option-card__badge">自定义</text>
              </view>
              <text class="option-card__desc">{{ item.desc }}</text>
            </view>
            <view
              v-if="item.custom"
              class="option-card__remove"
              hover-class="option-card__remove--hover"
              @click.stop="removePersonality(item.value)"
            >
              <text class="option-card__remove-icon">✕</text>
            </view>
            <view
              class="option-card__radio"
              :class="{ 'option-card__radio--on': selectedPersonality === item.value }"
            >
              <text v-if="selectedPersonality === item.value" class="option-card__radio-icon">✓</text>
            </view>
          </view>
          <view
            class="option-card option-card--add"
            hover-class="option-card--add--hover"
            @click="openAddPanel('personality')"
          >
            <view class="option-card__icon option-card__icon--add option-card__icon--add-mint">
              <text class="option-card__plus option-card__plus--mint">＋</text>
            </view>
            <view class="option-card__body">
              <text class="option-card__title option-card__title--add option-card__title--add-mint">添加性格</text>
              <text class="option-card__desc">想遇到不一样的 Ta？自定义一个</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 操作区 -->
      <view class="config-actions">
        <view class="random-btn" hover-class="random-btn--hover" @click="randomConfig">
          <text class="random-btn__text">🎲 随机搭配</text>
        </view>
        <view
          class="start-btn"
          :class="{ 'start-btn--disabled': !canStart || starting }"
          hover-class="start-btn--hover"
          @click="handleStart"
        >
          <text class="start-btn__text">{{ starting ? '正在准备剧本…' : '开始模拟' }}</text>
          <text v-if="!starting" class="start-btn__arrow">→</text>
        </view>
      </view>

      <text class="config-footnote">💡 聊完后会自动生成社交评分与复盘建议，并保存到「社交记录」</text>
    </view>

    <AddOptionPanel
      :visible="addPanelVisible"
      :kind="addPanelKind"
      :existing="addPanelExisting"
      :preview-bg="addPreviewBg"
      @close="closeAddPanel"
      @confirm="onOptionConfirm"
    />

    <CustomTabBar />
  </view>

  <!-- ==================== 聊天页 ==================== -->
  <!-- 聊天页不显示底部 tab bar，避免键盘弹起时漏出 -->
  <view v-else class="chat-page">
    <view class="chat-blob chat-blob--pink" />
    <view class="chat-blob chat-blob--blue" />

    <!-- 顶部标题栏：返回 + 角色信息 -->
    <view class="title-bar">
      <view class="title-inner">
        <view class="title-back" @click="backToConfig">
          <text class="title-back__icon">‹</text>
        </view>
        <view class="title-center">
          <image class="title-avatar" :src="otherAvatar" mode="aspectFill" />
          <view class="title-center__text">
            <text class="title-text">{{ selectedTheme || '情景模拟' }}</text>
            <text class="title-sub">{{ selectedPersonality }} · 正在模拟</text>
          </view>
        </view>
        <view class="title-placeholder" />
      </view>
    </view>

    <!-- 聊天区域 -->
    <scroll-view
      class="chat-area"
      scroll-y
      :scroll-into-view="scrollIntoId"
      scroll-with-animation
      :style="{ '--kb': inputBarBottom + 'px' }"
    >
      <view class="msg-list">
        <view v-if="messages.length" class="scene-pill">
          <text class="scene-pill__text">🎬 场景开始 · 放松开口吧</text>
        </view>

        <view
          v-for="msg in messages"
          :key="msg.id"
          :id="'msg-' + msg.id"
          class="msg-row"
          :class="msg.role === 'self' ? 'msg-row--right' : 'msg-row--left'"
        >
          <template v-if="msg.role === 'other'">
            <image class="avatar" :src="msg.avatar" mode="aspectFill" />
            <view class="msg-body">
              <view class="bubble bubble--other">
                <text class="bubble-text bubble-text--other">{{ msg.content }}</text>
              </view>
              <text class="msg-time">{{ formatMsgTime(msg.timestamp) }}</text>
            </view>
          </template>
          <template v-else>
            <view class="msg-body msg-body--right">
              <view class="bubble bubble--self">
                <text class="bubble-text bubble-text--self">{{ msg.content }}</text>
              </view>
              <text class="msg-time">{{ formatMsgTime(msg.timestamp) }}</text>
            </view>
            <image class="avatar" :src="msg.avatar" mode="aspectFill" />
          </template>
        </view>

        <!-- AI 正在输入 -->
        <view v-if="sending" class="msg-row msg-row--left">
          <image class="avatar" :src="otherAvatar" mode="aspectFill" />
          <view class="msg-body">
            <view class="bubble bubble--other typing-bubble">
              <view class="typing-dots">
                <view class="typing-dot" />
                <view class="typing-dot" />
                <view class="typing-dot" />
              </view>
            </view>
          </view>
        </view>

        <view id="msg-anchor" />
      </view>
    </scroll-view>

    <!-- 底部输入区（fixed：位于底部导航栏上方，键盘弹起时再上移） -->
    <view class="input-bar" :style="{ '--kb': inputBarBottom + 'px' }">
      <view class="input-inner">
        <input
          ref="inputRef"
          class="input-box"
          v-model="inputText"
          placeholder="说点什么吧…"
          placeholder-class="input-placeholder"
          confirm-type="send"
          maxlength="500"
          :adjust-position="false"
          :hold-keyboard="true"
          @confirm="handleSend"
        />
        <view class="send-btn" :class="{ 'send-btn--disabled': !canSend }" @click="handleSend">
          <text class="send-btn__text">发送</text>
        </view>
      </view>
    </view>

    <!-- 聊天页保留底部导航栏 -->
    <CustomTabBar />
  </view>
</template>

<script setup lang="ts">
import { ref, reactive, computed, nextTick, onMounted, onUnmounted } from 'vue'
import CustomTabBar from '@/components/CustomTabBar.vue'
import AddOptionPanel from '@/components/simulation/AddOptionPanel.vue'
import { getConfig, startSimulation, sendMessage } from '@/api/simulation'
import type { Message } from '@/types/simulation'

interface OptionMeta {
  emoji: string
  desc: string
  bg: string
}

interface OptionCard extends OptionMeta {
  value: string
  custom: boolean
}

interface CustomOption {
  name: string
  emoji: string
  desc: string
  bg: string
}

interface CustomOptionStore {
  themes: CustomOption[]
  personalities: CustomOption[]
}

const CUSTOM_OPTIONS_KEY = 'simulation:custom-options'
const MAX_CUSTOM_OPTIONS = 20

const CUSTOM_THEME_BGS = [
  'linear-gradient(145deg, #e3f1ff, #9cc8ff)',
  'linear-gradient(145deg, #ffe8f2, #ffb1d3)',
  'linear-gradient(145deg, #d7f7e8, #7ee0bc)',
  'linear-gradient(145deg, #fff3b8, #ffd34d)',
  'linear-gradient(145deg, #e4daff, #b39bff)',
  'linear-gradient(145deg, #ffe3c2, #ffb86b)',
]
const CUSTOM_PERSONALITY_BGS = [
  'linear-gradient(145deg, #d9e8ff, #8fb8ff)',
  'linear-gradient(145deg, #ffe0ee, #ff9bc6)',
  'linear-gradient(145deg, #d7f7e8, #7ee0bc)',
  'linear-gradient(145deg, #fff3b8, #ffd34d)',
  'linear-gradient(145deg, #e4daff, #b39bff)',
  'linear-gradient(145deg, #ffe3c2, #ffb86b)',
]

// ===== 页面状态 =====
const pageState = ref<'config' | 'chat'>('config')

// ===== 配置页数据 =====
const themeOptions = ref<string[]>(['初次见面', '读书交流', '读后感分享', '面试演练', '日常闲聊'])
const personalityOptions = ref<string[]>(['乐观开朗自来熟', '不善交际慢热', '幽默风趣社牛', '沉稳内敛观察者'])
const selectedTheme = ref('')
const selectedPersonality = ref('')
const starting = ref(false)

const themeMetaMap: Record<string, OptionMeta> = {
  初次见面: { emoji: '☕', desc: '第一次打招呼', bg: 'linear-gradient(145deg, #ffe3c2, #ffb86b)' },
  读书交流: { emoji: '📚', desc: '聊聊最近读的书', bg: 'linear-gradient(145deg, #d9e8ff, #8fb8ff)' },
  读后感分享: { emoji: '📖', desc: '分享打动你的段落', bg: 'linear-gradient(145deg, #e4daff, #b39bff)' },
  面试演练: { emoji: '💼', desc: '模拟一场求职面试', bg: 'linear-gradient(145deg, #c9f5e5, #7ee0bc)' },
  日常闲聊: { emoji: '💬', desc: '轻松随意的日常对话', bg: 'linear-gradient(145deg, #ffe0ee, #ff9bc6)' },
}
const defaultThemeMeta: OptionMeta = {
  emoji: '🎬',
  desc: '自定义情景练习',
  bg: 'linear-gradient(145deg, #e3f1ff, #9cc8ff)',
}

const personalityMetaMap: Record<string, OptionMeta> = {
  乐观开朗自来熟: { emoji: '🌞', desc: '热情主动，话多不冷场', bg: 'linear-gradient(145deg, #fff3b8, #ffd34d)' },
  不善交际慢热: { emoji: '🌱', desc: '有点害羞，熟了才聊得开', bg: 'linear-gradient(145deg, #d7f7e8, #7ee0bc)' },
  幽默风趣社牛: { emoji: '😎', desc: '梗多幽默，节奏轻快', bg: 'linear-gradient(145deg, #d9e8ff, #8fb8ff)' },
  沉稳内敛观察者: { emoji: '🧐', desc: '语气平静，想好再回应', bg: 'linear-gradient(145deg, #e4daff, #b39bff)' },
}
const defaultPersonalityMeta: OptionMeta = {
  emoji: '🎭',
  desc: '独特的对话风格',
  bg: 'linear-gradient(145deg, #ffe8f2, #ffb1d3)',
}

function themeMeta(theme: string): OptionMeta {
  return themeMetaMap[theme] ?? defaultThemeMeta
}

function personalityMeta(name: string): OptionMeta {
  return personalityMetaMap[name] ?? defaultPersonalityMeta
}

/* ==================== 自定义场景 / 性格（本地保存） ==================== */
function sanitizeCustomList(input: unknown, fallbackDesc: string, fallbackBg: string): CustomOption[] {
  if (!Array.isArray(input)) return []
  const list: CustomOption[] = []
  for (const raw of input) {
    if (!raw || typeof raw !== 'object') continue
    const item = raw as Partial<CustomOption>
    if (typeof item.name !== 'string' || !item.name.trim()) continue
    const name = item.name.trim()
    if (list.some((it) => it.name === name)) continue
    list.push({
      name,
      emoji: typeof item.emoji === 'string' && item.emoji ? item.emoji : '🎬',
      desc: typeof item.desc === 'string' && item.desc ? item.desc : fallbackDesc,
      bg: typeof item.bg === 'string' && item.bg ? item.bg : fallbackBg,
    })
  }
  return list
}

function loadCustomStore(): CustomOptionStore {
  try {
    const raw = uni.getStorageSync(CUSTOM_OPTIONS_KEY) as Partial<CustomOptionStore> | '' | undefined
    if (!raw || typeof raw !== 'object') {
      return { themes: [], personalities: [] }
    }
    return {
      themes: sanitizeCustomList(raw.themes, defaultThemeMeta.desc, defaultThemeMeta.bg),
      personalities: sanitizeCustomList(raw.personalities, defaultPersonalityMeta.desc, defaultPersonalityMeta.bg),
    }
  } catch {
    return { themes: [], personalities: [] }
  }
}

const initialCustom = loadCustomStore()
const customThemes = ref<CustomOption[]>(initialCustom.themes)
const customPersonalities = ref<CustomOption[]>(initialCustom.personalities)

function persistCustomOptions() {
  try {
    uni.setStorageSync(CUSTOM_OPTIONS_KEY, {
      themes: customThemes.value,
      personalities: customPersonalities.value,
    })
  } catch {
    // 存储失败时仅保留本次会话内的选项
  }
}

const addPanelVisible = ref(false)
const addPanelKind = ref<'theme' | 'personality'>('theme')

const themeCards = computed<OptionCard[]>(() => {
  const list: OptionCard[] = themeOptions.value.map((value) => ({
    value,
    ...themeMeta(value),
    custom: false,
  }))
  const seen = new Set(themeOptions.value)
  for (const item of customThemes.value) {
    if (seen.has(item.name)) continue
    seen.add(item.name)
    list.push({ value: item.name, emoji: item.emoji, desc: item.desc, bg: item.bg, custom: true })
  }
  return list
})

const personalityCards = computed<OptionCard[]>(() => {
  const list: OptionCard[] = personalityOptions.value.map((value) => ({
    value,
    ...personalityMeta(value),
    custom: false,
  }))
  const seen = new Set(personalityOptions.value)
  for (const item of customPersonalities.value) {
    if (seen.has(item.name)) continue
    seen.add(item.name)
    list.push({ value: item.name, emoji: item.emoji, desc: item.desc, bg: item.bg, custom: true })
  }
  return list
})

const addPanelExisting = computed(() =>
  (addPanelKind.value === 'theme' ? themeCards.value : personalityCards.value).map((item) => item.value),
)

const addPreviewBg = computed(() => {
  if (addPanelKind.value === 'theme') {
    return CUSTOM_THEME_BGS[customThemes.value.length % CUSTOM_THEME_BGS.length]
  }
  return CUSTOM_PERSONALITY_BGS[customPersonalities.value.length % CUSTOM_PERSONALITY_BGS.length]
})

function openAddPanel(kind: 'theme' | 'personality') {
  if (starting.value) return
  addPanelKind.value = kind
  addPanelVisible.value = true
}

function closeAddPanel() {
  addPanelVisible.value = false
}

function onOptionConfirm(payload: { name: string; emoji: string; desc: string }) {
  const kind = addPanelKind.value
  const list = kind === 'theme' ? customThemes.value : customPersonalities.value
  if (list.length >= MAX_CUSTOM_OPTIONS) {
    uni.showToast({ title: `最多添加 ${MAX_CUSTOM_OPTIONS} 个啦`, icon: 'none' })
    return
  }
  if (addPanelExisting.value.includes(payload.name)) {
    uni.showToast({ title: '已经有同名的啦，换一个试试', icon: 'none' })
    return
  }
  const bg = addPreviewBg.value
  list.push({ name: payload.name, emoji: payload.emoji, desc: payload.desc, bg })
  persistCustomOptions()
  if (kind === 'theme') {
    selectedTheme.value = payload.name
  } else {
    selectedPersonality.value = payload.name
  }
  addPanelVisible.value = false
  uni.showToast({ title: '已添加并选中 ✨', icon: 'none' })
}

function removeTheme(name: string) {
  removeCustomOption('theme', name)
}

function removePersonality(name: string) {
  removeCustomOption('personality', name)
}

function removeCustomOption(kind: 'theme' | 'personality', name: string) {
  const label = kind === 'theme' ? '场景' : '性格'
  uni.showModal({
    title: `删除${label}「${name}」？`,
    content: '删除后可以随时重新添加',
    confirmText: '删除',
    confirmColor: '#ff6b9d',
    success: (res) => {
      if (!res.confirm) return
      if (kind === 'theme') {
        customThemes.value = customThemes.value.filter((item) => item.name !== name)
        if (selectedTheme.value === name) selectedTheme.value = ''
      } else {
        customPersonalities.value = customPersonalities.value.filter((item) => item.name !== name)
        if (selectedPersonality.value === name) selectedPersonality.value = ''
      }
      persistCustomOptions()
      uni.showToast({ title: '已删除', icon: 'none' })
    },
  })
}

const canStart = computed(() => !!selectedTheme.value && !!selectedPersonality.value)

// 随机填充配置（含自定义项）
function randomConfig() {
  if (starting.value) return
  const themes = themeCards.value
  const personalities = personalityCards.value
  if (themes.length) {
    selectedTheme.value = themes[Math.floor(Math.random() * themes.length)]?.value ?? ''
  }
  if (personalities.length) {
    selectedPersonality.value = personalities[Math.floor(Math.random() * personalities.length)]?.value ?? ''
  }
}

// ===== 聊天页数据 =====
// 对话人头像：按性格匹配，未知/自定义性格按名称稳定分配
// 注意：H5 开发服务器的 static 中间件不解码 URL，静态资源必须放在纯英文路径下
const AVATAR_SUNNY = '/static/avatars/avatar-sunny.jpg'
const AVATAR_SHY = '/static/avatars/avatar-shy.jpg'
const AVATAR_HUMOR = '/static/avatars/avatar-humor.jpg'
const AVATAR_CALM = '/static/avatars/avatar-calm.jpg'
const PERSONALITY_AVATAR_MAP: Record<string, string> = {
  乐观开朗自来熟: AVATAR_SUNNY,
  不善交际慢热: AVATAR_SHY,
  幽默风趣社牛: AVATAR_HUMOR,
  沉稳内敛观察者: AVATAR_CALM,
}
const PERSONALITY_AVATARS = [AVATAR_SUNNY, AVATAR_SHY, AVATAR_HUMOR, AVATAR_CALM]
const DEFAULT_OTHER_AVATAR = AVATAR_SUNNY

function resolveOtherAvatar(personality: string): string {
  const key = (personality || '').trim()
  const exact = PERSONALITY_AVATAR_MAP[key]
  if (exact) return exact
  if (/乐观|开朗|自来熟|阳光|热情/.test(key)) return AVATAR_SUNNY
  if (/慢热|害羞|腼腆|不善|内向/.test(key)) return AVATAR_SHY
  if (/幽默|社牛|风趣|搞笑/.test(key)) return AVATAR_HUMOR
  if (/沉稳|内敛|观察|冷静|安静/.test(key)) return AVATAR_CALM
  if (!key) return DEFAULT_OTHER_AVATAR
  // 自定义性格：按名称哈希稳定分配，避免每次进入换头像
  let hash = 0
  for (let i = 0; i < key.length; i += 1) {
    hash = (hash * 31 + key.charCodeAt(i)) >>> 0
  }
  return PERSONALITY_AVATARS[hash % PERSONALITY_AVATARS.length] ?? DEFAULT_OTHER_AVATAR
}

const otherAvatar = computed(() => resolveOtherAvatar(selectedPersonality.value))
const selfAvatar = '/static/avatars/self.jpg'

const messages = reactive<Message[]>([])
const sessionId = ref('')
const inputText = ref('')
const sending = ref(false)
const scrollIntoId = ref('msg-anchor')
const inputRef = ref<{ focus: () => void } | null>(null)
let msgIdCounter = 0
let chatToken = 0

// 键盘高度（px），0 表示键盘收起
const keyboardHeight = ref(0)
// 键盘弹起时输入栏/滚动区的额外上移量，通过 CSS 变量 --kb 参与底部偏移计算
const inputBarBottom = computed(() => keyboardHeight.value)
const canSend = computed(() => !!inputText.value.trim() && !sending.value)

function onKbHeightChange(res: { height: number }) {
  keyboardHeight.value = res.height
}

onMounted(() => {
  if (typeof uni.onKeyboardHeightChange === 'function') {
    uni.onKeyboardHeightChange(onKbHeightChange)
  }
})

// 尝试拉取远程配置，失败时保留默认选项
onMounted(async () => {
  try {
    const res = await getConfig()
    if (res.code === 0 && res.data) {
      if (Array.isArray(res.data.themes) && res.data.themes.length) {
        themeOptions.value = res.data.themes
        if (!themeCards.value.some((item) => item.value === selectedTheme.value)) {
          selectedTheme.value = ''
        }
      }
      if (Array.isArray(res.data.personalities) && res.data.personalities.length) {
        personalityOptions.value = res.data.personalities
        if (!personalityCards.value.some((item) => item.value === selectedPersonality.value)) {
          selectedPersonality.value = ''
        }
      }
    }
  } catch {
    // 后端不可用时使用默认配置
  }
})

onUnmounted(() => {
  chatToken += 1
  if (typeof uni.offKeyboardHeightChange === 'function') {
    uni.offKeyboardHeightChange(onKbHeightChange)
  }
})

// 开始模拟：调 startSimulation 获取开场白 + sessionId
async function handleStart() {
  if (!canStart.value || starting.value) return
  starting.value = true
  chatToken += 1
  sending.value = false
  msgIdCounter = 1
  messages.length = 0

  try {
    const res = await startSimulation({
      theme: selectedTheme.value,
      personality: selectedPersonality.value,
    })
    if (res.code !== 0) throw new Error('start failed')
    sessionId.value = res.data.sessionId
    messages.push({
      id: String(msgIdCounter),
      role: 'other',
      avatar: otherAvatar.value,
      content: res.data.greeting.content,
      timestamp: res.data.greeting.timestamp || Date.now(),
    })
  } catch {
    // 后端不可用时本地降级
    sessionId.value = 'local-' + Date.now()
    messages.push({
      id: String(msgIdCounter),
      role: 'other',
      avatar: otherAvatar.value,
      content: '你好！很高兴认识你。',
      timestamp: Date.now(),
    })
  } finally {
    starting.value = false
  }

  pageState.value = 'chat'
  scrollIntoId.value = 'msg-anchor'
}

// 发送消息
async function handleSend() {
  const text = inputText.value.trim()
  if (!text || sending.value) return

  const token = chatToken
  msgIdCounter++
  messages.push({
    id: String(msgIdCounter),
    role: 'self',
    avatar: selfAvatar,
    content: text,
    timestamp: Date.now(),
  })
  inputText.value = ''
  sending.value = true
  await scrollToBottom()

  // 保持键盘不收起
  nextTick(() => {
    inputRef.value?.focus()
  })

  try {
    const res = await sendMessage({ scenarioId: sessionId.value, message: text })
    if (token !== chatToken) return
    if (res.code === 0) {
      msgIdCounter++
      messages.push({
        id: String(msgIdCounter),
        role: 'other',
        avatar: otherAvatar.value,
        content: res.data.reply.content,
        timestamp: res.data.reply.timestamp || Date.now(),
      })
      await scrollToBottom()
    }
  } catch {
    if (token !== chatToken) return
    uni.showToast({ title: '网络异常，请重试', icon: 'none' })
  } finally {
    if (token === chatToken) sending.value = false
  }
}

function backToConfig() {
  chatToken += 1
  sending.value = false
  pageState.value = 'config'
}

async function scrollToBottom() {
  scrollIntoId.value = ''
  await nextTick()
  scrollIntoId.value = 'msg-anchor'
}

function formatMsgTime(ts: number): string {
  if (!ts) return ''
  const d = new Date(ts)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}
</script>

<style scoped>
/* ================================================================ */
/*  配置页：页面基础 & Hero                                          */
/* ================================================================ */
.config-page {
  min-height: 100vh;
  box-sizing: border-box;
  padding-bottom: 220rpx;
  overflow-x: hidden;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
}

.config-hero {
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

.hero-icon {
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

.hero-icon__emoji {
  font-size: 46rpx;
  line-height: 1;
}

.hero-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-top: 26rpx;
}

.hero-chip {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.82);
  border: 1rpx solid rgba(240, 228, 240, 0.85);
  box-shadow: 0 6rpx 16rpx rgba(59, 158, 255, 0.08);
}

.hero-chip__emoji {
  font-size: 24rpx;
  line-height: 1;
}

.hero-chip__text {
  font-size: 21rpx;
  color: #5c6b7a;
  font-weight: 500;
}

/* ================================================================ */
/*  配置页：内容区 & 配置卡片                                         */
/* ================================================================ */
.config-content {
  padding: 28rpx 32rpx 0;
}

.config-card {
  background: #ffffff;
  border-radius: 32rpx;
  padding: 28rpx 24rpx 26rpx;
  margin-bottom: 22rpx;
  border: 1rpx solid rgba(240, 228, 240, 0.8);
  box-shadow: 0 12rpx 32rpx rgba(59, 158, 255, 0.1);
}

.config-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 0 6rpx 20rpx;
}

.config-head__left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}

.config-head__icon {
  width: 64rpx;
  height: 64rpx;
  border-radius: 20rpx;
  background: #ebf4ff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.config-head__icon--mint {
  background: #e6faf2;
}

.config-head__emoji {
  font-size: 32rpx;
  line-height: 1;
}

.config-head__text {
  min-width: 0;
}

.config-head__title {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
}

.config-head__sub {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: #8e9dab;
}

.config-head__step {
  flex-shrink: 0;
  font-size: 18rpx;
  font-weight: 700;
  color: #3b9eff;
  background: #ebf4ff;
  padding: 5rpx 16rpx;
  border-radius: 999rpx;
  letter-spacing: 1rpx;
  white-space: nowrap;
}

/* ================================================================ */
/*  配置页：选项卡片                                                 */
/* ================================================================ */
.option-grid {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.option-card {
  position: relative;
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: #f8fafd;
  border: 2rpx solid transparent;
  transition: transform 0.15s ease, background 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

.option-card:active {
  transform: scale(0.98);
}

.option-card--active {
  background: #eff7ff;
  border-color: #7fbaff;
  box-shadow: 0 8rpx 20rpx rgba(59, 158, 255, 0.16);
}

.option-card__icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 10rpx rgba(59, 158, 255, 0.12);
}

.option-card__emoji {
  font-size: 34rpx;
  line-height: 1;
}

.option-card__body {
  flex: 1;
  min-width: 0;
}

.option-card__title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}

.option-card__title {
  display: block;
  min-width: 0;
  font-size: 27rpx;
  font-weight: 600;
  color: #2a3441;
  line-height: 1.35;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.option-card__badge {
  flex-shrink: 0;
  font-size: 17rpx;
  font-weight: 600;
  color: #7c6cf0;
  background: #efecff;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  line-height: 1.5;
}

.option-card__desc {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: #8e9dab;
  line-height: 1.4;
}

.option-card--active .option-card__title {
  color: #2f7fe8;
}

.option-card__radio {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  border: 2rpx solid #dbe4ef;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: all 0.2s ease;
}

.option-card__radio--on {
  border-color: transparent;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 4rpx 10rpx rgba(107, 150, 255, 0.3);
}

.option-card__radio-icon {
  font-size: 20rpx;
  font-weight: 700;
  color: #ffffff;
  line-height: 1;
}

/* 自定义卡片：删除按钮 / 添加卡片 */
.option-card__remove {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background: #fff0f5;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform 0.15s ease, background 0.2s ease;
}

.option-card__remove--hover {
  transform: scale(0.92);
  background: #ffe3ee;
}

.option-card__remove-icon {
  font-size: 20rpx;
  font-weight: 700;
  color: #ff7aa5;
  line-height: 1;
}

.option-card--add {
  background: rgba(255, 255, 255, 0.55);
  border: 2rpx dashed #b9d4f5;
  box-shadow: none;
}

.option-card--add--hover {
  background: #f2f8ff;
}

.option-card__icon--add {
  background: #eef5ff;
  border: 2rpx dashed #9cc4f5;
  box-shadow: none;
}

.option-card__icon--add-mint {
  background: #e9faf3;
  border-color: #8fdcc0;
}

.option-card__plus {
  font-size: 40rpx;
  font-weight: 300;
  color: #4a8fe0;
  line-height: 1;
}

.option-card__plus--mint {
  color: #23a67d;
}

.option-card__title--add {
  color: #3b87e8;
}

.option-card__title--add-mint {
  color: #1f9a74;
}

.option-card--add .option-card__desc {
  color: #93a9c4;
}

/* ================================================================ */
/*  配置页：操作区                                                   */
/* ================================================================ */
.config-actions {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 8rpx;
}

.random-btn {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24rpx 30rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.86);
  border: 2rpx dashed #b9d4f5;
  transition: transform 0.15s ease;
}

.random-btn--hover {
  transform: scale(0.96);
}

.random-btn__text {
  font-size: 25rpx;
  font-weight: 600;
  color: #4a8fe0;
  white-space: nowrap;
}

.start-btn {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 26rpx 0;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 12rpx 28rpx rgba(107, 150, 255, 0.32);
  transition: transform 0.15s ease, opacity 0.15s ease;
}

.start-btn--hover {
  transform: scale(0.98);
}

.start-btn--disabled {
  opacity: 0.4;
  box-shadow: none;
}

.start-btn__text {
  font-size: 28rpx;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 2rpx;
  white-space: nowrap;
}

.start-btn__arrow {
  font-size: 28rpx;
  font-weight: 700;
  color: #ffffff;
  line-height: 1;
}

.config-footnote {
  display: block;
  text-align: center;
  margin-top: 22rpx;
  font-size: 20rpx;
  color: #9aa8b6;
  line-height: 1.5;
}

/* ================================================================ */
/*  聊天页                                                           */
/* ================================================================ */
.chat-page {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background: linear-gradient(165deg, #fff0f8 0%, #f0f6ff 45%, #f2fff8 100%);
}

.chat-blob {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
  z-index: 0;
}

.chat-blob--pink {
  width: 420rpx;
  height: 420rpx;
  top: -140rpx;
  right: -120rpx;
  background: radial-gradient(circle, #ffd1e8 0%, rgba(255, 209, 232, 0) 70%);
}

.chat-blob--blue {
  width: 380rpx;
  height: 380rpx;
  bottom: 120rpx;
  left: -160rpx;
  background: radial-gradient(circle, #cbe4ff 0%, rgba(203, 228, 255, 0) 70%);
}

/* 顶部标题栏 */
.title-bar {
  position: relative;
  z-index: 2;
  flex-shrink: 0;
  padding: 18rpx 24rpx;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(20rpx);
  border-bottom: 1rpx solid rgba(240, 228, 240, 0.8);
}

.title-inner {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.title-back {
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  background: #f3f8ff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform 0.15s ease;
}

.title-back:active {
  transform: scale(0.92);
}

.title-back__icon {
  font-size: 44rpx;
  font-weight: 600;
  color: #3b9eff;
  line-height: 1;
  margin-top: -6rpx;
}

.title-center {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
}

.title-avatar {
  width: 60rpx;
  height: 60rpx;
  border-radius: 20rpx;
  flex-shrink: 0;
  display: block;
  background: #eef3fb;
  border: 2rpx solid #ffffff;
  box-shadow: 0 4rpx 10rpx rgba(59, 158, 255, 0.14);
}

.title-center__text {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
}

.title-text {
  font-size: 28rpx;
  font-weight: 700;
  color: #2a3441;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.title-sub {
  margin-top: 2rpx;
  font-size: 19rpx;
  color: #8e9dab;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.title-placeholder {
  width: 64rpx;
  flex-shrink: 0;
}

/* 聊天滚动区 */
.chat-area {
  position: relative;
  z-index: 1;
  flex: 1;
  min-height: 0;
  box-sizing: border-box;
  /* 底部留白 = 导航栏(130rpx + 安全区) + 输入栏(104rpx) + 键盘高度 */
  padding-bottom: calc(234rpx + env(safe-area-inset-bottom) + var(--kb, 0px));
}

.msg-list {
  display: flex;
  flex-direction: column;
  gap: 22rpx;
  padding: 22rpx 24rpx 28rpx;
}

.scene-pill {
  align-self: center;
  padding: 8rpx 22rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.76);
  border: 1rpx solid rgba(240, 228, 240, 0.9);
  box-shadow: 0 4rpx 12rpx rgba(59, 158, 255, 0.06);
}

.scene-pill__text {
  font-size: 19rpx;
  color: #8e9dab;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 14rpx;
  animation: msgIn 0.28s ease;
}

@keyframes msgIn {
  from {
    opacity: 0;
    transform: translateY(14rpx) scale(0.98);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

.msg-row--left {
  flex-direction: row;
}

.msg-row--right {
  flex-direction: row;
  justify-content: flex-end;
}

.avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 24rpx;
  flex-shrink: 0;
  display: block;
  background: #eef3fb;
  border: 2rpx solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 6rpx 16rpx rgba(59, 158, 255, 0.14);
}

.msg-body {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  max-width: 74%;
  min-width: 0;
}

.msg-body--right {
  align-items: flex-end;
}

.bubble {
  max-width: 100%;
  padding: 18rpx 24rpx;
  position: relative;
  word-break: break-word;
}

.bubble--other {
  background: #ffffff;
  border: 1rpx solid rgba(240, 228, 240, 0.9);
  border-radius: 8rpx 28rpx 28rpx 28rpx;
  box-shadow: 0 8rpx 20rpx rgba(59, 158, 255, 0.08);
}

.bubble--self {
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  border-radius: 28rpx 8rpx 28rpx 28rpx;
  box-shadow: 0 8rpx 20rpx rgba(107, 150, 255, 0.26);
}

.bubble-text {
  display: block;
  font-size: 27rpx;
  line-height: 1.65;
  word-break: break-word;
  white-space: pre-wrap;
}

.bubble-text--other {
  color: #35424f;
}

.bubble-text--self {
  color: #ffffff;
}

.msg-time {
  margin-top: 8rpx;
  padding: 0 6rpx;
  font-size: 19rpx;
  color: #a0acb8;
}

/* 正在输入 */
.typing-bubble {
  padding: 22rpx 26rpx;
}

.typing-dots {
  display: flex;
  align-items: center;
  gap: 8rpx;
  height: 28rpx;
}

.typing-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: #b9c6d6;
  animation: typingBounce 1.1s ease-in-out infinite;
}

.typing-dot:nth-child(2) {
  animation-delay: 0.15s;
}

.typing-dot:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes typingBounce {
  0%,
  60%,
  100% {
    transform: translateY(0);
    opacity: 0.55;
  }
  30% {
    transform: translateY(-8rpx);
    opacity: 1;
  }
}

/* 底部输入区 */
.input-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: calc(130rpx + env(safe-area-inset-bottom) + var(--kb, 0px));
  z-index: 10;
  box-sizing: border-box;
  padding: 14rpx 24rpx;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(20rpx);
  border-top: 1rpx solid rgba(240, 228, 240, 0.85);
  box-shadow: 0 -6rpx 24rpx rgba(59, 158, 255, 0.08);
}

.input-inner {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.input-box {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  display: block;
  box-sizing: border-box;
  padding: 0 28rpx;
  background: #f4f8fd;
  border: 1rpx solid #e6f0fb;
  border-radius: 999rpx;
  font-size: 27rpx;
  color: #2a3441;
}

.input-placeholder {
  color: #b8c4d0;
  font-size: 25rpx;
}

.send-btn {
  flex-shrink: 0;
  height: 76rpx;
  padding: 0 34rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 8rpx 18rpx rgba(107, 150, 255, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease, opacity 0.15s ease;
}

.send-btn:active {
  transform: scale(0.96);
}

.send-btn--disabled {
  opacity: 0.4;
  box-shadow: none;
}

.send-btn__text {
  font-size: 26rpx;
  font-weight: 700;
  color: #ffffff;
  white-space: nowrap;
}

/* ================================================================ */
/*  宽屏适配（≥768px）                                               */
/* ================================================================ */
@media (min-width: 768px) {
  /* ---------- 配置页 ---------- */
  .config-page {
    padding-bottom: 110px;
  }

  .config-hero {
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

  .hero-chip-row {
    gap: 10px;
    margin-top: 16px;
  }

  .hero-chip {
    gap: 5px;
    padding: 6px 14px;
    border-width: 1px;
    box-shadow: 0 4px 12px rgba(59, 158, 255, 0.08);
  }

  .hero-chip__emoji {
    font-size: 14px;
  }

  .hero-chip__text {
    font-size: 12px;
  }

  .config-content {
    max-width: 1544px;
    margin: 0 auto;
    padding: 16px 32px 0;
    box-sizing: border-box;
  }

  .config-card {
    padding: 20px 20px 22px;
    margin-bottom: 16px;
    border-radius: 20px;
    border-width: 1px;
    box-shadow: 0 8px 24px rgba(59, 158, 255, 0.08);
  }

  .config-head {
    padding: 0 4px 14px;
    gap: 8px;
  }

  .config-head__left {
    gap: 10px;
  }

  .config-head__icon {
    width: 40px;
    height: 40px;
    border-radius: 12px;
  }

  .config-head__emoji {
    font-size: 20px;
  }

  .config-head__title {
    font-size: 15px;
  }

  .config-head__sub {
    margin-top: 2px;
    font-size: 12px;
  }

  .config-head__step {
    font-size: 10px;
    padding: 3px 9px;
    letter-spacing: 0.5px;
  }

  .option-grid {
    display: grid;
    gap: 12px;
  }

  .option-grid--themes,
  .option-grid--personalities {
    grid-template-columns: repeat(auto-fill, minmax(212px, 1fr));
  }

  .option-card {
    gap: 10px;
    padding: 11px 12px;
    border-radius: 14px;
    border-width: 1.5px;
  }

  .option-card--active {
    box-shadow: 0 6px 16px rgba(59, 158, 255, 0.16);
  }

  .option-card__icon {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    box-shadow: 0 3px 8px rgba(59, 158, 255, 0.12);
  }

  .option-card__emoji {
    font-size: 20px;
  }

  .option-card__title {
    font-size: 14px;
  }

  .option-card__desc {
    margin-top: 2px;
    font-size: 12px;
  }

  .option-card__title-row {
    gap: 6px;
  }

  .option-card__badge {
    font-size: 10px;
    padding: 1px 6px;
  }

  .option-card__remove {
    width: 26px;
    height: 26px;
  }

  .option-card__remove-icon {
    font-size: 12px;
  }

  .option-card__icon--add {
    border-width: 1.5px;
    box-shadow: none;
  }

  .option-card__plus {
    font-size: 22px;
  }

  .option-card__radio {
    width: 22px;
    height: 22px;
    border-width: 2px;
  }

  .option-card__radio-icon {
    font-size: 12px;
  }

  .config-actions {
    gap: 12px;
    margin-top: 4px;
  }

  .random-btn {
    padding: 13px 22px;
    border-width: 2px;
  }

  .random-btn__text {
    font-size: 13px;
  }

  .start-btn {
    gap: 6px;
    padding: 14px 0;
    box-shadow: 0 8px 20px rgba(107, 150, 255, 0.3);
  }

  .start-btn__text {
    font-size: 15px;
    letter-spacing: 1px;
  }

  .start-btn__arrow {
    font-size: 15px;
  }

  .config-footnote {
    margin-top: 14px;
    font-size: 12px;
  }

  /* ---------- 聊天页 ---------- */
  .chat-blob--pink {
    width: 480px;
    height: 480px;
    top: -180px;
    right: -140px;
  }

  .chat-blob--blue {
    width: 440px;
    height: 440px;
    bottom: 80px;
    left: -180px;
  }

  .title-bar {
    padding: 10px 32px;
    border-bottom-width: 1px;
    backdrop-filter: blur(10px);
  }

  .title-inner {
    gap: 8px;
  }

  .title-back {
    width: 38px;
    height: 38px;
  }

  .title-back__icon {
    font-size: 26px;
    margin-top: -4px;
  }

  .title-center {
    gap: 8px;
  }

  .title-avatar {
    width: 36px;
    height: 36px;
    border-radius: 12px;
    border-width: 1px;
    box-shadow: 0 3px 8px rgba(59, 158, 255, 0.12);
  }

  .title-text {
    font-size: 15px;
  }

  .title-sub {
    margin-top: 1px;
    font-size: 11px;
  }

  .title-placeholder {
    width: 38px;
  }

  .chat-area {
    /* 底部留白 = 导航栏(20 + 56px) + 输入栏(64px) + 键盘高度 */
    padding-bottom: calc(140px + var(--kb, 0px));
  }

  .msg-list {
    box-sizing: border-box;
    gap: 14px;
    padding: 16px 32px 24px;
  }

  .scene-pill {
    padding: 5px 12px;
    border-width: 1px;
    box-shadow: 0 3px 8px rgba(59, 158, 255, 0.06);
  }

  .scene-pill__text {
    font-size: 11px;
  }

  .msg-row {
    gap: 9px;
  }

  .avatar {
    width: 40px;
    height: 40px;
    border-radius: 13px;
    border-width: 1px;
    box-shadow: 0 4px 10px rgba(59, 158, 255, 0.12);
  }

  .msg-body {
    max-width: 68%;
  }

  .bubble {
    padding: 10px 14px;
  }

  .bubble--other {
    border-width: 1px;
    border-radius: 4px 15px 15px 15px;
    box-shadow: 0 4px 12px rgba(59, 158, 255, 0.08);
  }

  .bubble--self {
    border-radius: 15px 4px 15px 15px;
    box-shadow: 0 4px 12px rgba(107, 150, 255, 0.24);
  }

  .bubble-text {
    font-size: 14px;
    line-height: 1.6;
  }

  .msg-time {
    margin-top: 5px;
    padding: 0 4px;
    font-size: 11px;
  }

  .typing-bubble {
    padding: 12px 14px;
  }

  .typing-dots {
    gap: 5px;
    height: 16px;
  }

  .typing-dot {
    width: 6px;
    height: 6px;
  }

  .input-bar {
    bottom: calc(76px + var(--kb, 0px));
    padding: 10px 32px;
    border-top-width: 1px;
    backdrop-filter: blur(10px);
    box-shadow: 0 -4px 16px rgba(59, 158, 255, 0.06);
  }

  .input-inner {
    gap: 10px;
  }

  .input-box {
    height: 44px;
    padding: 0 16px;
    font-size: 14px;
    border-width: 1px;
  }

  .input-placeholder {
    font-size: 13px;
  }

  .send-btn {
    height: 44px;
    padding: 0 20px;
    box-shadow: 0 6px 14px rgba(107, 150, 255, 0.26);
  }

  .send-btn__text {
    font-size: 14px;
  }
}
</style>
