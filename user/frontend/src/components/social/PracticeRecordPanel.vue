<template>
  <view v-if="visible" class="panel-mask" @click="onMaskClick">
    <view class="panel-sheet" @click.stop>
      <!-- 顶部标题 -->
      <view class="panel-head">
        <view class="panel-head__icon">
          <text class="panel-head__emoji">🎙</text>
        </view>
        <view class="panel-head__text">
          <text class="panel-head__title">实操复盘</text>
          <text class="panel-head__subtitle">真实社交后录一段音，让 SenseVoice 帮你记下来</text>
        </view>
        <view class="panel-close" @click="close">
          <text class="panel-close__icon">✕</text>
        </view>
      </view>

      <!-- 模型信息 + Key 设置 -->
      <view class="model-row">
        <view class="model-chip">
          <view class="model-chip__dot" />
          <text class="model-chip__name">SenseVoice</text>
          <text class="model-chip__free"></text>
        </view>
        <view class="key-toggle" @click="keyEditorOpen = !keyEditorOpen">
          <text class="key-toggle__text">{{ hasKey ? '🔑 Key 已配置' : '🔑 配置 API Key' }}</text>
          <text class="key-toggle__arrow">{{ keyEditorOpen ? '▴' : '▾' }}</text>
        </view>
      </view>

      <view v-if="keyEditorOpen || !hasKey" class="key-editor">
        <text class="key-editor__hint">在硅基流动控制台创建 API Key，仅保存在本机，不会上传到别处</text>
        <view class="key-editor__row">
          <input
            class="key-editor__input"
            :value="keyInput"
            password
            placeholder="粘贴 sk- 开头的 API Key"
            placeholder-class="key-editor__placeholder"
            @input="onKeyInput"
          />
          <view class="key-editor__save" @click="saveKey">
            <text class="key-editor__save-text">保存</text>
          </view>
        </view>
      </view>

      <!-- 待机：开始录音 -->
      <view v-if="stage === 'idle'" class="record-stage">
        <view class="record-btn" :class="{ 'record-btn--disabled': !canRecord }" @click="onRecordClick">
          <text class="record-btn__emoji">🎙</text>
        </view>
        <text class="record-hint">{{ canRecord ? '点击开始录音，结束后自动转写' : '当前环境不支持录音，可直接输入文字' }}</text>
        <view class="manual-link" @click="enterManualInput">
          <text class="manual-link__text">✍️ 或者直接输入 / 粘贴对话内容</text>
        </view>
      </view>

      <!-- 录音中 -->
      <view v-else-if="stage === 'recording'" class="record-stage">
        <view class="record-live">
          <view class="record-live__ring record-live__ring--outer" />
          <view class="record-live__ring record-live__ring--inner" />
          <view class="record-btn record-btn--active" @click="stopRecording">
            <view class="wave-bars">
              <view
                v-for="n in 5"
                :key="n"
                class="wave-bars__bar"
                :style="{ animationDelay: `${(n - 1) * 0.12}s` }"
              />
            </view>
          </view>
        </view>
        <text class="record-timer">{{ formattedElapsed }}</text>
        <text class="record-hint">正在录音 · 最长 {{ MAX_RECORD_SECONDS }} 秒，点击波形停止并识别</text>
        <view class="record-cancel" @click="cancelRecording">
          <text class="record-cancel__text">取消录音</text>
        </view>
      </view>

      <!-- 转写中 -->
      <view v-else-if="stage === 'processing'" class="record-stage">
        <view class="processing-box">
          <view class="processing-spinner" />
          <text class="processing-title">SenseVoice 正在听写…</text>
          <text class="processing-hint">把这段对话变成文字，稍等片刻</text>
        </view>
      </view>

      <!-- 结果编辑 / 预览 -->
      <view v-else class="review-stage">
        <view class="review-label-row">
          <text class="review-label">识别结果</text>
          <text class="review-label__hint">可编辑修改 · {{ draft.length }} 字</text>
        </view>
        <textarea
          class="review-textarea"
          :value="draft"
          placeholder="把刚才的对话写在这里，或稍作修改…"
          placeholder-class="review-textarea__placeholder"
          maxlength="1500"
          auto-height
          @input="onDraftInput"
        ></textarea>

        <view v-if="draft.trim()" class="preview-card">
          <view class="preview-cell">
            <text class="preview-cell__value">{{ preview.theme }}</text>
            <text class="preview-cell__label">主题</text>
          </view>
          <view class="preview-divider" />
          <view class="preview-cell">
            <text class="preview-cell__value preview-cell__value--score">{{ preview.score }}</text>
            <text class="preview-cell__label">预估得分</text>
          </view>
          <view class="preview-divider" />
          <view class="preview-cell">
            <text class="preview-cell__value">{{ preview.messageCount }}</text>
            <text class="preview-cell__label">消息条数</text>
          </view>
        </view>

        <view class="review-actions">
          <view class="btn-ghost" @click="backToIdle">
            <text class="btn-ghost__text">🔁 重录</text>
          </view>
          <view class="btn-primary" :class="{ 'btn-primary--disabled': !draft.trim() }" @click="saveRecord">
            <text class="btn-primary__text">✨ 存为社交记录</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
  analyzeTranscript,
  appendPracticeRecord,
  buildPracticeRecord,
  getAsrApiKey,
  setAsrApiKey,
  transcribeAudio,
} from '@/utils/practiceRecords'
import type { PracticeRecord } from '@/utils/practiceRecords'

const props = defineProps<{ visible: boolean }>()
const emit = defineEmits<{
  (e: 'close'): void
  (e: 'saved', record: PracticeRecord): void
}>()

type PanelStage = 'idle' | 'recording' | 'processing' | 'review'

const MAX_RECORD_SECONDS = 120

const stage = ref<PanelStage>('idle')
const draft = ref('')
const elapsedSeconds = ref(0)
const canRecord = ref(isRecordingSupported())

const apiKey = ref(getAsrApiKey())
const keyInput = ref(apiKey.value)
const keyEditorOpen = ref(false)

const hasKey = computed(() => !!apiKey.value)

const formattedElapsed = computed(() => {
  const s = elapsedSeconds.value
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
})

const preview = computed(() => analyzeTranscript(draft.value || ' '))

/* ==================== 录音（浏览器 MediaRecorder） ==================== */
let recorder: MediaRecorder | null = null
let stream: MediaStream | null = null
let chunks: Blob[] = []
let timer: ReturnType<typeof setInterval> | null = null
let startedAt = 0
let wantTranscribe = false
let starting = false
let runId = 0

function isRecordingSupported(): boolean {
  return (
    typeof navigator !== 'undefined' &&
    typeof navigator.mediaDevices?.getUserMedia === 'function' &&
    typeof MediaRecorder !== 'undefined'
  )
}

function pickMimeType(): string {
  if (typeof MediaRecorder.isTypeSupported !== 'function') return ''
  const candidates = ['audio/webm;codecs=opus', 'audio/webm', 'audio/ogg;codecs=opus', 'audio/mp4']
  return candidates.find((type) => MediaRecorder.isTypeSupported(type)) ?? ''
}

function clearTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

function cleanupStream() {
  if (stream) {
    stream.getTracks().forEach((track) => track.stop())
    stream = null
  }
}

function disposeRecording() {
  runId += 1
  wantTranscribe = false
  clearTimer()
  const rec = recorder
  recorder = null
  if (rec && rec.state !== 'inactive') {
    rec.onstop = null
    rec.ondataavailable = null
    try {
      rec.stop()
    } catch {
      // 忽略停止异常
    }
  }
  cleanupStream()
  chunks = []
}

async function onRecordClick() {
  if (!canRecord.value) {
    enterManualInput()
    return
  }
  if (!ensureKey()) return
  await startRecording()
}

function ensureKey(): boolean {
  const key = keyInput.value.trim() || apiKey.value.trim()
  if (!key) {
    keyEditorOpen.value = true
    uni.showToast({ title: '先填一下硅基流动 API Key 哦', icon: 'none' })
    return false
  }
  if (key !== apiKey.value) {
    setAsrApiKey(key)
    apiKey.value = key
  }
  return true
}

async function startRecording() {
  if (starting || stage.value === 'recording') return
  starting = true
  try {
    stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    const mimeType = pickMimeType()
    const rec = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream)
    recorder = rec
    chunks = []
    wantTranscribe = true
    rec.ondataavailable = (event: BlobEvent) => {
      if (event.data && event.data.size > 0) chunks.push(event.data)
    }
    rec.onstop = () => onRecorderStop(rec)
    rec.start()
    stage.value = 'recording'
    elapsedSeconds.value = 0
    startedAt = Date.now()
    clearTimer()
    timer = setInterval(() => {
      elapsedSeconds.value = Math.floor((Date.now() - startedAt) / 1000)
      if (elapsedSeconds.value >= MAX_RECORD_SECONDS) stopRecording()
    }, 250)
  } catch (err) {
    cleanupStream()
    recorder = null
    const denied =
      err instanceof Error && (err.name === 'NotAllowedError' || err.name === 'SecurityError')
    uni.showToast({
      title: denied ? '麦克风权限被拒绝，可改用文字输入' : '无法启动录音，可改用文字输入',
      icon: 'none',
    })
  } finally {
    starting = false
  }
}

function stopRecording() {
  wantTranscribe = true
  clearTimer()
  const rec = recorder
  if (!rec || rec.state === 'inactive') return
  try {
    rec.stop()
  } catch {
    // 忽略停止异常
  }
}

function cancelRecording() {
  wantTranscribe = false
  clearTimer()
  const rec = recorder
  recorder = null
  if (rec && rec.state !== 'inactive') {
    rec.onstop = null
    rec.ondataavailable = null
    try {
      rec.stop()
    } catch {
      // 忽略停止异常
    }
  }
  cleanupStream()
  chunks = []
  stage.value = 'idle'
  elapsedSeconds.value = 0
}

function onRecorderStop(rec: MediaRecorder) {
  clearTimer()
  if (recorder !== rec) return
  const type = rec.mimeType || chunks[0]?.type || 'audio/webm'
  const seconds = elapsedSeconds.value
  const blob = new Blob(chunks, { type })
  chunks = []
  cleanupStream()
  recorder = null
  if (!wantTranscribe) {
    stage.value = 'idle'
    return
  }
  if (seconds < 1 && blob.size < 2048) {
    stage.value = 'idle'
    elapsedSeconds.value = 0
    uni.showToast({ title: '说得太短啦，再录一次试试', icon: 'none' })
    return
  }
  void handleTranscribe(blob)
}

function describeAsrError(err: unknown): string {
  if (err instanceof Error) {
    if (err.name === 'TypeError' || err.message === 'Failed to fetch') return '连接识别服务失败'
    return err.message || '识别失败'
  }
  return '识别失败'
}

async function handleTranscribe(blob: Blob) {
  const myRun = runId
  stage.value = 'processing'
  try {
    const text = await transcribeAudio(blob, apiKey.value)
    if (myRun !== runId || !props.visible) return
    draft.value = text
    stage.value = 'review'
    if (!text) {
      uni.showToast({ title: '没听清内容，可以重录或手动输入', icon: 'none' })
    }
  } catch (err) {
    if (myRun !== runId || !props.visible) return
    uni.showToast({ title: `${describeAsrError(err)}，可手动输入文字`, icon: 'none' })
    draft.value = ''
    stage.value = 'review'
  }
}

/* ==================== 输入 / Key / 保存 ==================== */

function onKeyInput(e: any) {
  keyInput.value = e?.detail?.value ?? ''
}

function saveKey() {
  const key = keyInput.value.trim()
  if (!key) {
    uni.showToast({ title: '请填写 API Key', icon: 'none' })
    return
  }
  setAsrApiKey(key)
  apiKey.value = key
  keyEditorOpen.value = false
  uni.showToast({ title: '已保存到本机', icon: 'none' })
}

function onDraftInput(e: any) {
  draft.value = e?.detail?.value ?? ''
}

function enterManualInput() {
  if (stage.value === 'recording') disposeRecording()
  stage.value = 'review'
}

function backToIdle() {
  disposeRecording()
  stage.value = 'idle'
  draft.value = ''
  elapsedSeconds.value = 0
}

function saveRecord() {
  const text = draft.value.trim()
  if (!text) {
    uni.showToast({ title: '先记录一点对话内容吧～', icon: 'none' })
    return
  }
  const list = appendPracticeRecord(buildPracticeRecord(text))
  emit('saved', list[0])
  uni.showToast({ title: '已保存到社交记录 ✨', icon: 'none' })
  resetPanel()
  emit('close')
}

function resetPanel() {
  disposeRecording()
  stage.value = 'idle'
  draft.value = ''
  elapsedSeconds.value = 0
  keyEditorOpen.value = false
  apiKey.value = getAsrApiKey()
  keyInput.value = apiKey.value
}

function close() {
  disposeRecording()
  emit('close')
}

function onMaskClick() {
  if (stage.value === 'processing') return
  close()
}

watch(
  () => props.visible,
  (visible) => {
    if (visible) resetPanel()
    else disposeRecording()
  },
)

onBeforeUnmount(() => {
  disposeRecording()
})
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
/*  模型 & API Key                                                   */
/* ================================================================ */
.model-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-top: 24rpx;
}

.model-chip {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #f3f0ff;
}

.model-chip__dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: #10b981;
  box-shadow: 0 0 0 4rpx rgba(16, 185, 129, 0.18);
}

.model-chip__name {
  font-size: 21rpx;
  font-weight: 600;
  color: #5b4dd6;
}

.model-chip__free {
  font-size: 18rpx;
  font-weight: 600;
  color: #0e9f6e;
  background: #e6faf2;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
}

.key-toggle {
  display: flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 6rpx;
  transition: transform 0.15s ease;
}

.key-toggle:active {
  transform: scale(0.95);
}

.key-toggle__text {
  font-size: 21rpx;
  color: #5c6b7a;
  font-weight: 500;
}

.key-toggle__arrow {
  font-size: 20rpx;
  color: #a0acb8;
}

.key-editor {
  margin-top: 16rpx;
  padding: 20rpx;
  border-radius: 24rpx;
  background: #f7faff;
  border: 1rpx solid #e8f1fb;
  animation: letterFade 0.2s ease;
}

@keyframes letterFade {
  from {
    opacity: 0;
    transform: translateY(-8rpx);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.key-editor__hint {
  display: block;
  font-size: 20rpx;
  color: #8e9dab;
  line-height: 1.5;
}

.key-editor__row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-top: 14rpx;
}

.key-editor__input {
  flex: 1;
  min-width: 0;
  display: block;
  height: 72rpx;
  padding: 0 22rpx;
  box-sizing: border-box;
  background: #ffffff;
  border: 1rpx solid #e3edf9;
  border-radius: 18rpx;
  font-size: 24rpx;
  color: #2a3441;
}

.key-editor__placeholder {
  color: #b8c4d0;
  font-size: 23rpx;
}

.key-editor__save {
  flex-shrink: 0;
  height: 72rpx;
  padding: 0 30rpx;
  border-radius: 18rpx;
  background: linear-gradient(135deg, #6bb8ff, #3b9eff);
  box-shadow: 0 6rpx 14rpx rgba(59, 158, 255, 0.24);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease;
}

.key-editor__save:active {
  transform: scale(0.95);
}

.key-editor__save-text {
  font-size: 24rpx;
  font-weight: 600;
  color: #ffffff;
}

/* ================================================================ */
/*  录音阶段                                                         */
/* ================================================================ */
.record-stage {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 48rpx 0 12rpx;
}

.record-btn {
  position: relative;
  width: 168rpx;
  height: 168rpx;
  border-radius: 50%;
  background: linear-gradient(145deg, #ff8fbd, #ff6b9d);
  box-shadow: 0 18rpx 40rpx rgba(255, 107, 157, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.16s ease;
}

.record-btn:active {
  transform: scale(0.94);
}

.record-btn--active {
  background: linear-gradient(145deg, #6bb8ff, #8b7dff);
  box-shadow: 0 18rpx 40rpx rgba(107, 150, 255, 0.35);
}

.record-btn--disabled {
  background: linear-gradient(145deg, #d7e0ec, #c3cfdd);
  box-shadow: 0 12rpx 28rpx rgba(142, 157, 171, 0.22);
}

.record-btn__emoji {
  font-size: 58rpx;
  line-height: 1;
}

.record-hint {
  margin-top: 24rpx;
  font-size: 22rpx;
  color: #8e9dab;
  text-align: center;
  line-height: 1.5;
}

.manual-link {
  margin-top: 22rpx;
  padding: 12rpx 20rpx;
  transition: transform 0.15s ease;
}

.manual-link:active {
  transform: scale(0.96);
}

.manual-link__text {
  font-size: 23rpx;
  color: #3b9eff;
  font-weight: 500;
}

/* 录音中 */
.record-live {
  position: relative;
  width: 168rpx;
  height: 168rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.record-live__ring {
  position: absolute;
  border-radius: 50%;
  border: 2rpx solid rgba(107, 150, 255, 0.4);
  animation: pulseRing 1.6s ease-out infinite;
  pointer-events: none;
}

.record-live__ring--inner {
  left: -20rpx;
  top: -20rpx;
  right: -20rpx;
  bottom: -20rpx;
}

.record-live__ring--outer {
  left: -44rpx;
  top: -44rpx;
  right: -44rpx;
  bottom: -44rpx;
  animation-delay: 0.5s;
  border-color: rgba(107, 150, 255, 0.22);
}

@keyframes pulseRing {
  0% {
    opacity: 0.9;
    transform: scale(0.92);
  }
  100% {
    opacity: 0;
    transform: scale(1.12);
  }
}

.wave-bars {
  display: flex;
  align-items: center;
  gap: 8rpx;
  height: 56rpx;
}

.wave-bars__bar {
  width: 8rpx;
  height: 24rpx;
  border-radius: 4rpx;
  background: #ffffff;
  animation: waveBar 0.9s ease-in-out infinite;
}

@keyframes waveBar {
  0%,
  100% {
    transform: scaleY(0.45);
  }
  50% {
    transform: scaleY(1);
  }
}

.record-timer {
  margin-top: 28rpx;
  font-size: 56rpx;
  font-weight: 800;
  color: #2a3441;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.record-cancel {
  margin-top: 20rpx;
  padding: 10rpx 24rpx;
  transition: transform 0.15s ease;
}

.record-cancel:active {
  transform: scale(0.95);
}

.record-cancel__text {
  font-size: 22rpx;
  color: #a0acb8;
}

/* 转写中 */
.processing-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 28rpx 0 40rpx;
}

.processing-spinner {
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  border: 6rpx solid #e8f1ff;
  border-top-color: #3b9eff;
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.processing-title {
  margin-top: 28rpx;
  font-size: 30rpx;
  font-weight: 700;
  color: #2a3441;
}

.processing-hint {
  margin-top: 10rpx;
  font-size: 21rpx;
  color: #8e9dab;
}

/* ================================================================ */
/*  结果编辑区                                                       */
/* ================================================================ */
.review-stage {
  margin-top: 28rpx;
}

.review-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14rpx;
}

.review-label {
  font-size: 26rpx;
  font-weight: 700;
  color: #2a3441;
}

.review-label__hint {
  font-size: 20rpx;
  color: #a0acb8;
}

.review-textarea {
  width: 100%;
  min-height: 260rpx;
  box-sizing: border-box;
  padding: 24rpx;
  background: #f8fbff;
  border: 1rpx solid #e8f1fb;
  border-radius: 24rpx;
  font-size: 26rpx;
  line-height: 1.7;
  color: #34404f;
}

.review-textarea__placeholder {
  color: #b8c4d0;
  font-size: 24rpx;
}

.preview-card {
  display: flex;
  align-items: center;
  margin-top: 20rpx;
  padding: 20rpx 0;
  border-radius: 24rpx;
  background: #f4f9ff;
  border: 1rpx solid #e8f1fb;
}

.preview-cell {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
}

.preview-cell__value {
  font-size: 28rpx;
  font-weight: 800;
  color: #2a3441;
  line-height: 1.2;
}

.preview-cell__value--score {
  color: #3b9eff;
}

.preview-cell__label {
  font-size: 19rpx;
  color: #8e9dab;
}

.preview-divider {
  width: 1rpx;
  height: 48rpx;
  background: #e3edf9;
}

.review-actions {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 26rpx;
}

.btn-ghost {
  flex-shrink: 0;
  padding: 24rpx 32rpx;
  border-radius: 999rpx;
  background: #f3f6fb;
  transition: transform 0.15s ease;
}

.btn-ghost:active {
  transform: scale(0.96);
}

.btn-ghost__text {
  font-size: 25rpx;
  font-weight: 600;
  color: #5c6b7a;
  white-space: nowrap;
}

.btn-primary {
  flex: 1;
  min-width: 0;
  padding: 24rpx 0;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #6bb8ff, #8b7dff);
  box-shadow: 0 10rpx 24rpx rgba(107, 150, 255, 0.3);
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.15s ease, opacity 0.15s ease;
}

.btn-primary:active {
  transform: scale(0.97);
}

.btn-primary--disabled {
  opacity: 0.45;
  box-shadow: none;
}

.btn-primary__text {
  font-size: 27rpx;
  font-weight: 700;
  color: #ffffff;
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
    width: 560px;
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

  .model-row {
    gap: 8px;
    margin-top: 16px;
  }

  .model-chip {
    gap: 6px;
    padding: 5px 11px;
  }

  .model-chip__dot {
    width: 7px;
    height: 7px;
  }

  .model-chip__name {
    font-size: 12px;
  }

  .model-chip__free {
    font-size: 10px;
    padding: 1px 6px;
  }

  .key-toggle {
    gap: 4px;
    padding: 5px 4px;
  }

  .key-toggle__text {
    font-size: 12px;
  }

  .key-toggle__arrow {
    font-size: 11px;
  }

  .key-editor {
    margin-top: 10px;
    padding: 12px;
    border-radius: 14px;
    border-width: 1px;
  }

  .key-editor__hint {
    font-size: 11px;
  }

  .key-editor__row {
    gap: 8px;
    margin-top: 8px;
  }

  .key-editor__input {
    height: 38px;
    padding: 0 12px;
    border-radius: 10px;
    border-width: 1px;
    font-size: 13px;
  }

  .key-editor__placeholder {
    font-size: 12px;
  }

  .key-editor__save {
    height: 38px;
    padding: 0 16px;
    border-radius: 10px;
    box-shadow: 0 4px 10px rgba(59, 158, 255, 0.22);
  }

  .key-editor__save-text {
    font-size: 13px;
  }

  .record-stage {
    padding: 28px 0 8px;
  }

  .record-btn {
    width: 98px;
    height: 98px;
    box-shadow: 0 12px 26px rgba(255, 107, 157, 0.32);
  }

  .record-btn--active {
    box-shadow: 0 12px 26px rgba(107, 150, 255, 0.32);
  }

  .record-btn--disabled {
    box-shadow: 0 8px 18px rgba(142, 157, 171, 0.2);
  }

  .record-btn__emoji {
    font-size: 34px;
  }

  .record-hint {
    margin-top: 14px;
    font-size: 12px;
  }

  .manual-link {
    margin-top: 12px;
    padding: 7px 12px;
  }

  .manual-link__text {
    font-size: 12px;
  }

  .record-live {
    width: 98px;
    height: 98px;
  }

  .record-live__ring {
    border-width: 1px;
  }

  .record-live__ring--inner {
    left: -12px;
    top: -12px;
    right: -12px;
    bottom: -12px;
  }

  .record-live__ring--outer {
    left: -26px;
    top: -26px;
    right: -26px;
    bottom: -26px;
  }

  .wave-bars {
    gap: 5px;
    height: 32px;
  }

  .wave-bars__bar {
    width: 5px;
    height: 14px;
    border-radius: 3px;
  }

  .record-timer {
    margin-top: 16px;
    font-size: 34px;
  }

  .record-cancel {
    margin-top: 12px;
    padding: 6px 14px;
  }

  .record-cancel__text {
    font-size: 12px;
  }

  .processing-box {
    padding: 16px 0 24px;
  }

  .processing-spinner {
    width: 38px;
    height: 38px;
    border-width: 4px;
  }

  .processing-title {
    margin-top: 16px;
    font-size: 16px;
  }

  .processing-hint {
    margin-top: 6px;
    font-size: 12px;
  }

  .review-stage {
    margin-top: 18px;
  }

  .review-label-row {
    margin-bottom: 8px;
  }

  .review-label {
    font-size: 14px;
  }

  .review-label__hint {
    font-size: 11px;
  }

  .review-textarea {
    min-height: 140px;
    padding: 14px;
    border-radius: 14px;
    border-width: 1px;
    font-size: 13px;
  }

  .review-textarea__placeholder {
    font-size: 12px;
  }

  .preview-card {
    margin-top: 12px;
    padding: 12px 0;
    border-radius: 14px;
    border-width: 1px;
  }

  .preview-cell {
    gap: 3px;
  }

  .preview-cell__value {
    font-size: 16px;
  }

  .preview-cell__label {
    font-size: 11px;
  }

  .preview-divider {
    height: 28px;
  }

  .review-actions {
    gap: 10px;
    margin-top: 16px;
  }

  .btn-ghost {
    padding: 13px 18px;
  }

  .btn-ghost__text {
    font-size: 13px;
  }

  .btn-primary {
    padding: 13px 0;
    box-shadow: 0 8px 18px rgba(107, 150, 255, 0.28);
  }

  .btn-primary__text {
    font-size: 14px;
  }
}
</style>
