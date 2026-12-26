<template>
  <view v-if="visible" class="panel-mask" @click="close">
    <view class="panel-sheet" @click.stop>
      <!-- 顶部标题 -->
      <view class="panel-head">
        <view class="panel-head__icon" :class="{ 'panel-head__icon--mint': kind === 'personality' }">
          <text class="panel-head__emoji">{{ kind === 'theme' ? '🎭' : '🌱' }}</text>
        </view>
        <view class="panel-head__text">
          <text class="panel-head__title">{{ kind === 'theme' ? '添加场景' : '添加性格' }}</text>
          <text class="panel-head__subtitle">{{
            kind === 'theme'
              ? '写下一个你想练习的场景，下次直接选用'
              : '描述一个想遇到的人，Ta 会照这样陪你聊'
          }}</text>
        </view>
        <view class="panel-close" @click="close">
          <text class="panel-close__icon">✕</text>
        </view>
      </view>

      <!-- 图标 -->
      <view class="form-block">
        <view class="form-label-row">
          <text class="form-label">选一个图标</text>
          <text class="form-label__hint">点击切换</text>
        </view>
        <view class="emoji-grid">
          <view
            v-for="e in emojiOptions"
            :key="e"
            class="emoji-chip"
            :class="{ 'emoji-chip--on': emoji === e }"
            @click="emoji = e"
          >
            <text class="emoji-chip__emoji">{{ e }}</text>
          </view>
        </view>
      </view>

      <!-- 名称 -->
      <view class="form-block">
        <view class="form-label-row">
          <text class="form-label">{{ kind === 'theme' ? '场景名称' : '性格名称' }}</text>
          <text class="form-label__hint">{{ name.length }}/{{ NAME_MAX }}</text>
        </view>
        <input
          class="form-input"
          :value="name"
          :placeholder="namePlaceholder"
          placeholder-class="form-placeholder"
          :maxlength="NAME_MAX"
          @input="onNameInput"
        />
      </view>

      <!-- 描述 -->
      <view class="form-block">
        <view class="form-label-row">
          <text class="form-label">一句话描述</text>
          <text class="form-label__hint">选填 · {{ desc.length }}/{{ DESC_MAX }}</text>
        </view>
        <input
          class="form-input"
          :value="desc"
          :placeholder="descPlaceholder"
          placeholder-class="form-placeholder"
          :maxlength="DESC_MAX"
          @input="onDescInput"
        />
      </view>

      <!-- 卡片预览 -->
      <view class="preview-row">
        <view class="preview-card">
          <view class="preview-card__icon" :style="{ background: previewBg }">
            <text class="preview-card__emoji">{{ emoji }}</text>
          </view>
          <view class="preview-card__body">
            <text class="preview-card__title" :class="{ 'preview-card__title--placeholder': !trimmedName }">
              {{ trimmedName || previewTitleFallback }}
            </text>
            <text class="preview-card__desc">{{ trimmedDesc || defaultDesc }}</text>
          </view>
          <view class="preview-card__radio">
            <text class="preview-card__check">✓</text>
          </view>
        </view>
      </view>

      <!-- 操作 -->
      <view class="panel-actions">
        <view class="btn-ghost" @click="close">
          <text class="btn-ghost__text">取消</text>
        </view>
        <view class="btn-primary" :class="{ 'btn-primary--disabled': !canSubmit }" @click="submit">
          <text class="btn-primary__text">✨ 添加并选中</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'

interface CustomOptionDraft {
  name: string
  emoji: string
  desc: string
}

const props = defineProps<{
  visible: boolean
  kind: 'theme' | 'personality'
  existing: string[]
  previewBg: string
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'confirm', payload: CustomOptionDraft): void
}>()

const NAME_MAX = 10
const DESC_MAX = 16

const THEME_EMOJIS = ['🎬', '☕', '📚', '💼', '💬', '🎤', '🎉', '🍰', '🎮', '✈️', '🎨', '🎵', '🏃', '🛍️', '🌙', '💡']
const PERSONALITY_EMOJIS = ['🌞', '🌱', '😎', '🧐', '😊', '🤗', '🐣', '🌸', '🔥', '🧊', '🎭', '🤝', '💗', '🦉', '🐱', '🌈']

const name = ref('')
const desc = ref('')
const emoji = ref('🎬')

const emojiOptions = computed(() => (props.kind === 'theme' ? THEME_EMOJIS : PERSONALITY_EMOJIS))
const namePlaceholder = computed(() =>
  props.kind === 'theme' ? '如：家庭聚餐、社团招新' : '如：温柔体贴型、慢性子',
)
const descPlaceholder = computed(() => defaultDesc.value)
const defaultDesc = computed(() => (props.kind === 'theme' ? '自定义情景练习' : '独特的对话风格'))
const previewTitleFallback = computed(() => (props.kind === 'theme' ? '新场景' : '新性格'))

const trimmedName = computed(() => name.value.trim())
const trimmedDesc = computed(() => desc.value.trim())
const canSubmit = computed(() => !!trimmedName.value)

watch(
  () => props.visible,
  (v) => {
    if (!v) return
    name.value = ''
    desc.value = ''
    emoji.value = emojiOptions.value[0] ?? '🎬'
  },
)

function onNameInput(e: any) {
  name.value = e?.detail?.value ?? ''
}

function onDescInput(e: any) {
  desc.value = e?.detail?.value ?? ''
}

function close() {
  emit('close')
}

function submit() {
  const value = trimmedName.value
  if (!value) {
    uni.showToast({
      title: props.kind === 'theme' ? '先给场景起个名字吧～' : '先给性格起个名字吧～',
      icon: 'none',
    })
    return
  }
  if (props.existing.includes(value)) {
    uni.showToast({ title: '已经有同名的啦，换一个试试', icon: 'none' })
    return
  }
  emit('confirm', {
    name: value,
    emoji: emoji.value,
    desc: trimmedDesc.value || defaultDesc.value,
  })
}
</script>

<style scoped>
/* ================================================================ */
/*  遮罩 & 面板                                                      */
/* ================================================================ */
.panel-mask {
  position: fixed;
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 100000;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  background: rgba(31, 42, 58, 0.46);
  backdrop-filter: blur(6rpx);
  animation: maskFade 0.22s ease;
}

.panel-sheet {
  width: 100%;
  max-height: 88vh;
  box-sizing: border-box;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
  padding: 36rpx 32rpx calc(44rpx + env(safe-area-inset-bottom));
  border-radius: 40rpx 40rpx 0 0;
  background: linear-gradient(180deg, #ffffff 0%, #fbfcff 100%);
  border-top: 1rpx solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 -16rpx 48rpx rgba(42, 52, 65, 0.16);
  animation: sheetUp 0.3s cubic-bezier(0.22, 1, 0.36, 1);
}

@keyframes maskFade {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes sheetUp {
  from {
    opacity: 0;
    transform: translateY(48rpx);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ================================================================ */
/*  顶部标题                                                         */
/* ================================================================ */
.panel-head {
  display: flex;
  align-items: center;
  gap: 18rpx;
}

.panel-head__icon {
  width: 86rpx;
  height: 86rpx;
  border-radius: 26rpx;
  background: linear-gradient(145deg, #ffd6e8, #c9e4ff);
  border: 1rpx solid rgba(255, 255, 255, 0.85);
  box-shadow: 0 8rpx 20rpx rgba(255, 126, 179, 0.18);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.panel-head__icon--mint {
  background: linear-gradient(145deg, #d7f7e8, #c9e4ff);
  box-shadow: 0 8rpx 20rpx rgba(16, 185, 129, 0.16);
}

.panel-head__emoji {
  font-size: 42rpx;
  line-height: 1;
}

.panel-head__text {
  flex: 1;
  min-width: 0;
}

.panel-head__title {
  display: block;
  font-size: 34rpx;
  font-weight: 800;
  color: #2a3441;
  letter-spacing: 1rpx;
}

.panel-head__subtitle {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #8e9dab;
  line-height: 1.4;
}

.panel-close {
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  background: #f3f6fb;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: transform 0.15s ease;
}

.panel-close:active {
  transform: scale(0.92);
}

.panel-close__icon {
  font-size: 24rpx;
  color: #8e9dab;
  line-height: 1;
}

/* ================================================================ */
/*  表单                                                             */
/* ================================================================ */
.form-block {
  margin-top: 26rpx;
}

.form-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
  padding: 0 4rpx;
}

.form-label {
  font-size: 23rpx;
  font-weight: 700;
  color: #35424f;
}

.form-label__hint {
  font-size: 19rpx;
  color: #9aa8b6;
}

.emoji-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}

.emoji-chip {
  width: 72rpx;
  height: 72rpx;
  border-radius: 22rpx;
  background: #f6f9fd;
  border: 2rpx solid transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease, background 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

.emoji-chip:active {
  transform: scale(0.94);
}

.emoji-chip--on {
  background: #eff7ff;
  border-color: #7fbaff;
  box-shadow: 0 8rpx 18rpx rgba(59, 158, 255, 0.18);
}

.emoji-chip__emoji {
  font-size: 34rpx;
  line-height: 1;
}

.form-input {
  width: 100%;
  height: 84rpx;
  display: block;
  box-sizing: border-box;
  padding: 0 26rpx;
  background: #f6f9fd;
  border: 1rpx solid #e6f0fb;
  border-radius: 22rpx;
  font-size: 27rpx;
  color: #2a3441;
}

.form-placeholder {
  color: #b8c4d0;
  font-size: 25rpx;
}

/* ================================================================ */
/*  卡片预览                                                         */
/* ================================================================ */
.preview-row {
  margin-top: 26rpx;
}

.preview-card {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: #eff7ff;
  border: 2rpx solid #7fbaff;
  box-shadow: 0 8rpx 20rpx rgba(59, 158, 255, 0.16);
}

.preview-card__icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 10rpx rgba(59, 158, 255, 0.12);
}

.preview-card__emoji {
  font-size: 34rpx;
  line-height: 1;
}

.preview-card__body {
  flex: 1;
  min-width: 0;
}

.preview-card__title {
  display: block;
  font-size: 27rpx;
  font-weight: 600;
  color: #2f7fe8;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-card__title--placeholder {
  color: #9bb9dd;
}

.preview-card__desc {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: #8e9dab;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-card__radio {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 10rpx rgba(107, 150, 255, 0.3);
}

.preview-card__check {
  font-size: 20rpx;
  font-weight: 700;
  color: #ffffff;
  line-height: 1;
}

/* ================================================================ */
/*  底部操作                                                         */
/* ================================================================ */
.panel-actions {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 30rpx;
}

.btn-ghost {
  flex-shrink: 0;
  padding: 26rpx 44rpx;
  border-radius: 999rpx;
  background: #ffffff;
  border: 2rpx solid #e3ecf7;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease;
}

.btn-ghost:active {
  transform: scale(0.96);
}

.btn-ghost__text {
  font-size: 27rpx;
  font-weight: 600;
  color: #6b7c8d;
  white-space: nowrap;
}

.btn-primary {
  flex: 1;
  min-width: 0;
  padding: 26rpx 0;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 10rpx 24rpx rgba(107, 150, 255, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease, opacity 0.15s ease;
}

.btn-primary:active {
  transform: scale(0.98);
}

.btn-primary--disabled {
  opacity: 0.42;
  box-shadow: none;
}

.btn-primary__text {
  font-size: 27rpx;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 1rpx;
  white-space: nowrap;
}

/* ================================================================ */
/*  宽屏适配（≥768px）                                               */
/* ================================================================ */
@media (min-width: 768px) {
  .panel-mask {
    align-items: center;
    padding: 24px;
    box-sizing: border-box;
    backdrop-filter: blur(3px);
  }

  .panel-sheet {
    width: 480px;
    max-width: 100%;
    max-height: 86vh;
    padding: 24px 26px 28px;
    border-radius: 26px;
    border-top-width: 1px;
    box-shadow: 0 24px 64px rgba(42, 52, 65, 0.22);
  }

  .panel-head {
    gap: 12px;
  }

  .panel-head__icon {
    width: 52px;
    height: 52px;
    border-radius: 16px;
    border-width: 1px;
    box-shadow: 0 6px 14px rgba(255, 126, 179, 0.16);
  }

  .panel-head__icon--mint {
    box-shadow: 0 6px 14px rgba(16, 185, 129, 0.14);
  }

  .panel-head__emoji {
    font-size: 26px;
  }

  .panel-head__title {
    font-size: 20px;
    letter-spacing: 0.5px;
  }

  .panel-head__subtitle {
    margin-top: 3px;
    font-size: 12px;
  }

  .panel-close {
    width: 34px;
    height: 34px;
  }

  .panel-close__icon {
    font-size: 14px;
  }

  .form-block {
    margin-top: 16px;
  }

  .form-label-row {
    margin-bottom: 8px;
    padding: 0 2px;
  }

  .form-label {
    font-size: 13px;
  }

  .form-label__hint {
    font-size: 11px;
  }

  .emoji-grid {
    gap: 7px;
  }

  .emoji-chip {
    width: 44px;
    height: 44px;
    border-radius: 13px;
    border-width: 2px;
  }

  .emoji-chip--on {
    box-shadow: 0 5px 12px rgba(59, 158, 255, 0.18);
  }

  .emoji-chip__emoji {
    font-size: 20px;
  }

  .form-input {
    height: 44px;
    padding: 0 14px;
    border-radius: 12px;
    border-width: 1px;
    font-size: 14px;
  }

  .form-placeholder {
    font-size: 13px;
  }

  .preview-row {
    margin-top: 16px;
  }

  .preview-card {
    gap: 10px;
    padding: 11px 12px;
    border-radius: 14px;
    border-width: 1.5px;
    box-shadow: 0 6px 16px rgba(59, 158, 255, 0.16);
  }

  .preview-card__icon {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    box-shadow: 0 3px 8px rgba(59, 158, 255, 0.12);
  }

  .preview-card__emoji {
    font-size: 20px;
  }

  .preview-card__title {
    font-size: 14px;
  }

  .preview-card__desc {
    margin-top: 2px;
    font-size: 12px;
  }

  .preview-card__radio {
    width: 22px;
    height: 22px;
    box-shadow: 0 3px 8px rgba(107, 150, 255, 0.3);
  }

  .preview-card__check {
    font-size: 12px;
  }

  .panel-actions {
    gap: 10px;
    margin-top: 18px;
  }

  .btn-ghost {
    padding: 13px 26px;
    border-width: 1px;
  }

  .btn-ghost__text {
    font-size: 14px;
  }

  .btn-primary {
    padding: 14px 0;
    box-shadow: 0 8px 20px rgba(107, 150, 255, 0.28);
  }

  .btn-primary__text {
    font-size: 14px;
    letter-spacing: 0.5px;
  }
}
</style>
