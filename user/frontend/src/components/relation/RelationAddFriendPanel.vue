<template>
  <view v-if="show" class="add-panel" @tap.stop="handleClose">
    <view class="add-panel__sheet" @tap.stop>
      <view class="add-panel__header">
        <view class="add-panel__header-text">
          <text class="add-panel__title">{{ copy.panelTitle }}</text>
          <text class="add-panel__subtitle">{{ copy.panelSubtitle }}</text>
        </view>
        <view class="add-panel__close" @tap.stop="handleClose">
          <text class="add-panel__close-icon">✕</text>
        </view>
      </view>

      <scroll-view class="add-panel__body" scroll-y :show-scrollbar="false">
        <!-- 名字 -->
        <view class="form-field">
          <view class="form-field__head">
            <text class="form-field__label">{{ copy.nameLabel }}</text>
            <text class="form-field__required">必填</text>
          </view>
          <input
            class="form-input"
            type="text"
            :value="name"
            :placeholder="copy.namePlaceholder"
            placeholder-class="form-placeholder"
            maxlength="12"
            @input="onNameInput"
          />
        </view>

        <!-- 关系类型 -->
        <view class="form-field">
          <text class="form-field__label">{{ copy.relationLabel }}</text>
          <view class="relation-picker">
            <view
              v-for="item in relationOptions"
              :key="item.type"
              class="relation-option"
              :class="{ 'relation-option--active': relationType === item.type }"
              :style="relationOptionStyle(item.type)"
              @tap.stop="relationType = item.type"
            >
              <text class="relation-option__icon">{{ item.icon }}</text>
              <text
                class="relation-option__text"
                :style="relationType === item.type ? { color: relationMainColor(item.type) } : {}"
              >{{ item.type }}</text>
            </view>
          </view>
        </view>

        <!-- 性格 -->
        <view class="form-field">
          <text class="form-field__label">{{ copy.personalityLabel }}</text>
          <input
            class="form-input"
            type="text"
            :value="personality"
            :placeholder="copy.personalityPlaceholder"
            placeholder-class="form-placeholder"
            maxlength="30"
            @input="onPersonalityInput"
          />
        </view>

        <!-- 爱好 -->
        <view class="form-field">
          <text class="form-field__label">{{ copy.interestsLabel }}</text>
          <view class="tag-input-row">
            <input
              class="form-input tag-input"
              type="text"
              :value="interestInput"
              :placeholder="copy.interestsPlaceholder"
              placeholder-class="form-placeholder"
              maxlength="10"
              confirm-type="done"
              @input="onInterestInput"
              @confirm="addInterest"
            />
            <view class="tag-add-btn" @tap.stop="addInterest">
              <text class="tag-add-btn__text">＋ {{ copy.tagAdd }}</text>
            </view>
          </view>
          <view v-if="interests.length" class="tag-list">
            <view
              v-for="(tag, idx) in interests"
              :key="'i-' + tag"
              class="form-tag"
              :style="{ background: tagStyle(idx).bg }"
              @tap.stop="removeInterest(idx)"
            >
              <text class="form-tag__text" :style="{ color: tagStyle(idx).color }">{{ tag }}</text>
              <text class="form-tag__close" :style="{ color: tagStyle(idx).color }">✕</text>
            </view>
          </view>
          <view class="suggest-row">
            <text class="suggest-row__label">{{ copy.suggestionsLabel }}</text>
            <view
              v-for="tag in interestSuggestions"
              :key="tag"
              class="suggest-chip"
              :class="{ 'suggest-chip--picked': interests.includes(tag) }"
              @tap.stop="toggleInterest(tag)"
            >
              <text class="suggest-chip__text">{{ tag }}</text>
            </view>
          </view>
        </view>

        <!-- 身份 -->
        <view class="form-field">
          <text class="form-field__label">{{ copy.labelsLabel }}</text>
          <view class="tag-input-row">
            <input
              class="form-input tag-input"
              type="text"
              :value="labelInput"
              :placeholder="copy.labelsPlaceholder"
              placeholder-class="form-placeholder"
              maxlength="10"
              confirm-type="done"
              @input="onLabelInput"
              @confirm="addLabel"
            />
            <view class="tag-add-btn" @tap.stop="addLabel">
              <text class="tag-add-btn__text">＋ {{ copy.tagAdd }}</text>
            </view>
          </view>
          <view v-if="labels.length" class="tag-list">
            <view
              v-for="(tag, idx) in labels"
              :key="'l-' + tag"
              class="form-tag"
              :style="{ background: tagStyle(idx + 2).bg }"
              @tap.stop="removeLabel(idx)"
            >
              <text class="form-tag__text" :style="{ color: tagStyle(idx + 2).color }">{{ tag }}</text>
              <text class="form-tag__close" :style="{ color: tagStyle(idx + 2).color }">✕</text>
            </view>
          </view>
          <view class="suggest-row">
            <text class="suggest-row__label">{{ copy.suggestionsLabel }}</text>
            <view
              v-for="tag in labelSuggestions"
              :key="tag"
              class="suggest-chip"
              :class="{ 'suggest-chip--picked': labels.includes(tag) }"
              @tap.stop="toggleLabel(tag)"
            >
              <text class="suggest-chip__text">{{ tag }}</text>
            </view>
          </view>
        </view>

        <!-- 初识亲密度 -->
        <view class="form-field">
          <view class="form-field__head">
            <text class="form-field__label">{{ copy.intimacyLabel }}</text>
            <text class="intimacy-value" :style="{ color: intimacyColor }">{{ intimacy }}%</text>
          </view>
          <slider
            class="intimacy-slider"
            :value="intimacy"
            :min="10"
            :max="95"
            :step="5"
            active-color="#FF7EB3"
            background-color="#EAF1FB"
            :block-size="18"
            @change="onIntimacyChange"
          />
          <text class="form-field__hint">{{ copy.intimacyHint }}</text>
        </view>

        <!-- 相识小记 -->
        <view class="form-field">
          <text class="form-field__label">{{ copy.noteLabel }}</text>
          <input
            class="form-input"
            type="text"
            :value="note"
            :placeholder="copy.notePlaceholder"
            placeholder-class="form-placeholder"
            maxlength="24"
            @input="onNoteInput"
          />
        </view>
      </scroll-view>

      <view class="add-panel__footer">
        <view class="add-panel__btn add-panel__btn--ghost" @tap.stop="handleClose">
          <text class="add-panel__btn-text add-panel__btn-text--ghost">{{ copy.cancel }}</text>
        </view>
        <view class="add-panel__btn add-panel__btn--primary" @tap.stop="handleSubmit">
          <text class="add-panel__btn-text add-panel__btn-text--primary">{{ copy.submit }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import type { Ref } from 'vue'
import type { RelationContact, RelationType } from '@/types/relation'
import {
  RELATION_LEGEND,
  getRelationPalette,
  intimacyBadgeColor,
  tagPaletteByIndex,
} from '@/constants/freshTheme'
import { RELATION_PAGE } from '@/constants/relationCopy'

const copy = RELATION_PAGE.addFriend
const relationOptions = RELATION_LEGEND

const props = defineProps<{
  show: boolean
}>()

const emit = defineEmits<{
  close: []
  submit: [contact: RelationContact]
}>()

const MAX_TAGS = 6
const DEFAULT_INTIMACY = 50

const interestSuggestions = ['阅读', '运动', '旅行', '音乐', '电影', '美食', '摄影', '游戏']
const labelSuggestions = ['大学同学', '高中同学', '书友', '邻居', '活动认识', '客户']

const name = ref('')
const relationType = ref<RelationType>('朋友')
const personality = ref('')
const note = ref('')
const interestInput = ref('')
const interests = ref<string[]>([])
const labelInput = ref('')
const labels = ref<string[]>([])
const intimacy = ref(DEFAULT_INTIMACY)

const intimacyColor = computed(() => intimacyBadgeColor(intimacy.value))

watch(
  () => props.show,
  (visible) => {
    if (visible) resetForm()
  },
)

function resetForm() {
  name.value = ''
  relationType.value = '朋友'
  personality.value = ''
  note.value = ''
  interestInput.value = ''
  interests.value = []
  labelInput.value = ''
  labels.value = []
  intimacy.value = DEFAULT_INTIMACY
}

function readInput(e: any): string {
  return e?.detail?.value ?? ''
}

function onNameInput(e: any) {
  name.value = readInput(e)
}

function onPersonalityInput(e: any) {
  personality.value = readInput(e)
}

function onNoteInput(e: any) {
  note.value = readInput(e)
}

function onInterestInput(e: any) {
  interestInput.value = readInput(e)
}

function onLabelInput(e: any) {
  labelInput.value = readInput(e)
}

function onIntimacyChange(e: any) {
  intimacy.value = Number(e?.detail?.value ?? DEFAULT_INTIMACY)
}

function relationMainColor(type: RelationType): string {
  return getRelationPalette(type).main
}

function relationOptionStyle(type: RelationType) {
  if (relationType.value !== type) return {}
  const palette = getRelationPalette(type)
  return {
    background: palette.light,
    borderColor: palette.main,
    boxShadow: `0 4rpx 14rpx ${palette.shadow}`,
  }
}

function tagStyle(index: number) {
  const palette = tagPaletteByIndex(index)
  return { bg: palette.bg, color: palette.text }
}

/** 把输入文本（逗号/顿号/空格分隔）拆成标签 */
function splitTags(raw: string): string[] {
  return raw
    .split(/[,，、;；\s]+/)
    .map((s) => s.trim().replace(/^[#＃]/, ''))
    .filter(Boolean)
}

function mergeTags(target: Ref<string[]>, raw: string): boolean {
  const incoming = splitTags(raw)
  if (!incoming.length) return false
  let overflow = false
  for (const tag of incoming) {
    if (target.value.includes(tag)) continue
    if (target.value.length >= MAX_TAGS) {
      overflow = true
      break
    }
    target.value.push(tag)
  }
  if (overflow) {
    uni.showToast({ title: copy.tagLimit, icon: 'none' })
  }
  return true
}

function addInterest() {
  if (mergeTags(interests, interestInput.value)) interestInput.value = ''
}

function removeInterest(idx: number) {
  interests.value.splice(idx, 1)
}

function toggleInterest(tag: string) {
  const idx = interests.value.indexOf(tag)
  if (idx >= 0) {
    interests.value.splice(idx, 1)
    return
  }
  if (interests.value.length >= MAX_TAGS) {
    uni.showToast({ title: copy.tagLimit, icon: 'none' })
    return
  }
  interests.value.push(tag)
}

function addLabel() {
  if (mergeTags(labels, labelInput.value)) labelInput.value = ''
}

function removeLabel(idx: number) {
  labels.value.splice(idx, 1)
}

function toggleLabel(tag: string) {
  const idx = labels.value.indexOf(tag)
  if (idx >= 0) {
    labels.value.splice(idx, 1)
    return
  }
  if (labels.value.length >= MAX_TAGS) {
    uni.showToast({ title: copy.tagLimit, icon: 'none' })
    return
  }
  labels.value.push(tag)
}

function handleSubmit() {
  const trimmedName = name.value.trim()
  if (!trimmedName) {
    uni.showToast({ title: copy.nameRequired, icon: 'none' })
    return
  }
  // 输入框中尚未点「添加」的文字一并收进标签
  if (interestInput.value.trim()) {
    mergeTags(interests, interestInput.value)
    interestInput.value = ''
  }
  if (labelInput.value.trim()) {
    mergeTags(labels, labelInput.value)
    labelInput.value = ''
  }
  const contact: RelationContact = {
    id: `p-${Date.now().toString(36)}`,
    name: trimmedName,
    relationType: relationType.value,
    intimacy: intimacy.value,
    lastContactDays: 0,
    note: note.value.trim() || undefined,
    personality: personality.value.trim() || undefined,
    interests: interests.value.length ? [...interests.value] : undefined,
    labels: labels.value.length ? [...labels.value] : undefined,
  }
  emit('submit', contact)
  resetForm()
}

function handleClose() {
  emit('close')
}
</script>

<style scoped>
.add-panel {
  position: fixed;
  inset: 0;
  z-index: 10000;
  display: flex;
  align-items: flex-end;
  justify-content: center;
  background: rgba(42, 52, 65, 0.45);
  animation: addPanelFade 0.2s ease;
}

.add-panel__sheet {
  width: 100%;
  max-width: 560px;
  max-height: 90vh;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #fff8fc 0%, #f8fbff 100%);
  border-radius: 28rpx 28rpx 0 0;
  overflow: hidden;
  box-shadow: 0 -8rpx 40rpx rgba(255, 126, 179, 0.2);
  animation: addPanelUp 0.26s ease;
}

.add-panel__header {
  flex-shrink: 0;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  padding: 32rpx 32rpx 28rpx;
  background: linear-gradient(135deg, #6bb8ff 0%, #a78bfa 52%, #ff7eb3 100%);
}

.add-panel__header-text {
  flex: 1;
  min-width: 0;
}

.add-panel__title {
  display: block;
  font-size: 36rpx;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 1rpx;
}

.add-panel__subtitle {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: rgba(255, 255, 255, 0.86);
  line-height: 1.45;
}

.add-panel__close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.25);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.add-panel__close-icon {
  font-size: 30rpx;
  color: #ffffff;
  line-height: 1;
  font-weight: 300;
}

.add-panel__body {
  flex: 1;
  min-height: 0;
  max-height: 56vh;
  padding: 24rpx 28rpx 8rpx;
  box-sizing: border-box;
}

.form-field {
  background: #ffffff;
  border-radius: 18rpx;
  padding: 22rpx 24rpx;
  margin-bottom: 16rpx;
  border: 1rpx solid rgba(255, 126, 179, 0.12);
  box-shadow: 0 4rpx 16rpx rgba(59, 158, 255, 0.06);
}

.form-field__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
}

.form-field__head .form-field__label {
  margin-bottom: 0;
}

.form-field__label {
  display: block;
  font-size: 24rpx;
  font-weight: 600;
  color: #5c6b7a;
  margin-bottom: 14rpx;
}

.form-field__required {
  font-size: 20rpx;
  color: #ff6b9d;
  background: #ffe8f2;
  padding: 2rpx 12rpx;
  border-radius: 16rpx;
}

.form-field__hint {
  display: block;
  margin-top: 10rpx;
  font-size: 20rpx;
  color: #8e9dab;
}

.form-input {
  box-sizing: border-box;
  width: 100%;
  height: 72rpx;
  padding: 0 20rpx;
  background: #f7fafd;
  border-radius: 14rpx;
  border: 1rpx solid #eaf1fb;
  font-size: 28rpx;
  color: #2a3441;
}

.form-placeholder {
  color: #b0bec5;
  font-size: 26rpx;
}

.relation-picker {
  display: flex;
  gap: 12rpx;
}

.relation-option {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 14rpx 0;
  border-radius: 14rpx;
  background: #f7fafd;
  border: 2rpx solid transparent;
  transition: all 0.2s ease;
}

.relation-option__icon {
  font-size: 26rpx;
  line-height: 1;
}

.relation-option__text {
  font-size: 24rpx;
  color: #5c6b7a;
  font-weight: 600;
}

.tag-input-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.tag-input {
  flex: 1;
  min-width: 0;
}

.tag-add-btn {
  flex-shrink: 0;
  height: 72rpx;
  padding: 0 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 14rpx;
  background: linear-gradient(135deg, #6bb8ff, #3b9eff);
  box-shadow: 0 4rpx 12rpx rgba(59, 158, 255, 0.25);
}

.tag-add-btn__text {
  font-size: 24rpx;
  color: #ffffff;
  font-weight: 600;
  white-space: nowrap;
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 16rpx;
}

.form-tag {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 18rpx;
  border-radius: 24rpx;
}

.form-tag__text {
  font-size: 24rpx;
  font-weight: 600;
}

.form-tag__close {
  font-size: 20rpx;
  opacity: 0.7;
}

.suggest-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10rpx;
  margin-top: 16rpx;
}

.suggest-row__label {
  font-size: 22rpx;
  color: #8e9dab;
}

.suggest-chip {
  padding: 6rpx 18rpx;
  border-radius: 20rpx;
  background: #f3f7fb;
  border: 1rpx solid transparent;
}

.suggest-chip__text {
  font-size: 22rpx;
  color: #6b7c8d;
}

.suggest-chip--picked {
  background: #e8f4ff;
  border-color: #8cc8ff;
}

.suggest-chip--picked .suggest-chip__text {
  color: #1e88e5;
  font-weight: 600;
}

.intimacy-value {
  font-size: 30rpx;
  font-weight: 700;
}

.intimacy-slider {
  margin: 8rpx 0 0;
}

.add-panel__footer {
  flex-shrink: 0;
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx calc(24rpx + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.9);
  border-top: 1rpx solid rgba(255, 126, 179, 0.12);
}

.add-panel__btn {
  height: 84rpx;
  border-radius: 42rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease;
}

.add-panel__btn:active {
  transform: scale(0.97);
}

.add-panel__btn--ghost {
  flex: 1;
  background: #ffffff;
  border: 1rpx solid #e6eef3;
}

.add-panel__btn--primary {
  flex: 2;
  background: linear-gradient(135deg, #ff9bc6, #ff6b9d);
  box-shadow: 0 6rpx 18rpx rgba(255, 107, 157, 0.3);
}

.add-panel__btn-text {
  font-size: 28rpx;
  font-weight: 600;
}

.add-panel__btn-text--ghost {
  color: #5c6b7a;
}

.add-panel__btn-text--primary {
  color: #ffffff;
}

@keyframes addPanelFade {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes addPanelUp {
  from {
    transform: translateY(48rpx);
    opacity: 0.7;
  }
  to {
    transform: translateY(0);
    opacity: 1;
  }
}

@media (min-width: 768px) {
  .add-panel {
    align-items: center;
    padding: 24px;
  }

  .add-panel__sheet {
    max-width: 520px;
    max-height: 88vh;
    border-radius: 20px;
  }

  .add-panel__header {
    padding: 20px 24px 18px;
  }

  .add-panel__title {
    font-size: 19px;
  }

  .add-panel__subtitle {
    font-size: 12px;
    margin-top: 4px;
  }

  .add-panel__close {
    width: 34px;
    height: 34px;
  }

  .add-panel__close-icon {
    font-size: 18px;
  }

  .add-panel__body {
    max-height: 60vh;
    padding: 16px 20px 4px;
  }

  .form-field {
    padding: 14px 16px;
    margin-bottom: 12px;
    border-radius: 12px;
  }

  .form-field__label {
    font-size: 13px;
    margin-bottom: 8px;
  }

  .form-field__head .form-field__label {
    margin-bottom: 0;
  }

  .form-field__required {
    font-size: 11px;
    padding: 1px 8px;
  }

  .form-field__hint {
    font-size: 11px;
    margin-top: 6px;
  }

  .form-input {
    height: 40px;
    padding: 0 12px;
    border-radius: 10px;
    font-size: 14px;
  }

  .form-placeholder {
    font-size: 13px;
  }

  .relation-option {
    padding: 8px 0;
    border-radius: 10px;
    gap: 4px;
  }

  .relation-option__icon {
    font-size: 15px;
  }

  .relation-option__text {
    font-size: 13px;
  }

  .tag-add-btn {
    height: 40px;
    padding: 0 14px;
    border-radius: 10px;
  }

  .tag-add-btn__text {
    font-size: 13px;
  }

  .tag-list {
    gap: 8px;
    margin-top: 10px;
  }

  .form-tag {
    padding: 4px 10px;
  }

  .form-tag__text {
    font-size: 12px;
  }

  .form-tag__close {
    font-size: 10px;
  }

  .suggest-row {
    gap: 6px;
    margin-top: 10px;
  }

  .suggest-row__label {
    font-size: 11px;
  }

  .suggest-chip {
    padding: 3px 10px;
    border-radius: 12px;
  }

  .suggest-chip__text {
    font-size: 12px;
  }

  .intimacy-value {
    font-size: 15px;
  }

  .add-panel__footer {
    gap: 10px;
    padding: 12px 20px 16px;
  }

  .add-panel__btn {
    height: 42px;
    border-radius: 12px;
  }

  .add-panel__btn-text {
    font-size: 14px;
  }
}
</style>
