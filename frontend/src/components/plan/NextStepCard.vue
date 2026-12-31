<template>
  <view v-if="weakest && rec" class="next-card">
    <view class="next-card__head">
      <text class="next-card__title">下一步建议</text>
      <text class="next-card__hint">按本场短板推荐</text>
    </view>
    <text class="next-card__lead">
      本场「{{ rec.cnName }}」得分最低（{{ weakest.score }} 分），下一场优先练它
    </text>
    <view class="next-card__scene">
      <text class="next-card__scene-label">推荐情境</text>
      <text class="next-card__scene-value">{{ rec.theme }} · {{ rec.personality }}</text>
    </view>
    <text v-if="rec.feed" class="next-card__feed">{{ rec.feed }}</text>
    <view class="next-card__actions">
      <view class="next-card__btn next-card__btn--primary" @tap="trainNow">
        <text class="next-card__btn-text next-card__btn-text--primary">去练这一场</text>
      </view>
      <view class="next-card__btn" @tap="goPlan">
        <text class="next-card__btn-text">查看提升计划</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { getPlanRecommendation } from '@/api/plan'
import { setSimFocus } from '@/store/simFocus'
import type { PlanRecommendation } from '@/types/plan'

/**
 * 评分后下一步建议：按本场子技能分取最低项 → 后端推荐映射（主题 / 性格 / 训练要点）。
 * 无计划的新用户同样可用（后端按指定子技能返回自由靶向推荐）。
 */
const props = defineProps<{ subScores?: Record<string, number | null> | null }>()

const weakest = computed<{ subSkill: string; score: number } | null>(() => {
  const entries = Object.entries(props.subScores ?? {}).filter(
    (entry): entry is [string, number] => typeof entry[1] === 'number',
  )
  if (!entries.length) return null
  entries.sort((a, b) => a[1] - b[1])
  return { subSkill: entries[0][0], score: entries[0][1] }
})

const rec = ref<PlanRecommendation | null>(null)
let requestSeq = 0

watch(
  weakest,
  async (w) => {
    const seq = ++requestSeq
    rec.value = null
    if (!w) return
    try {
      const res = await getPlanRecommendation(w.subSkill)
      if (seq !== requestSeq) return
      rec.value = res.code === 0 ? res.data.recommendation : null
    } catch {
      if (seq === requestSeq) rec.value = null
    }
  },
  { immediate: true },
)

function trainNow() {
  const r = rec.value
  if (!r) return
  setSimFocus({
    focusSubSkill: r.subSkill,
    cnName: r.cnName,
    theme: r.theme,
    personality: r.personality,
    prescriptionTaskId: r.taskId ?? null,
  })
  uni.switchTab({ url: '/pages/simulation/simulation' })
}

function goPlan() {
  uni.navigateTo({ url: '/pages/plan/plan?seg=growth' })
}
</script>

<style scoped>
.next-card {
  margin: 16rpx 24rpx;
  padding: 26rpx 28rpx;
  background: #ffffff;
  border-radius: 16rpx;
  border: 2rpx solid #e3ecff;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.next-card__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12rpx;
}

.next-card__title {
  font-size: 30rpx;
  font-weight: 600;
  color: #2b3a55;
}

.next-card__hint {
  font-size: 22rpx;
  color: #8a94a6;
}

.next-card__lead {
  font-size: 26rpx;
  color: #3d4a63;
  line-height: 1.6;
}

.next-card__scene {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.next-card__scene-label {
  font-size: 22rpx;
  color: #5b8def;
  background: #eef4ff;
  padding: 4rpx 16rpx;
  border-radius: 18rpx;
}

.next-card__scene-value {
  font-size: 25rpx;
  font-weight: 600;
  color: #2b4a8f;
}

.next-card__feed {
  font-size: 24rpx;
  color: #5a6b8c;
  line-height: 1.6;
  background: #f7f9ff;
  border-radius: 12rpx;
  padding: 14rpx 18rpx;
}

.next-card__actions {
  display: flex;
  gap: 16rpx;
  margin-top: 4rpx;
}

.next-card__btn {
  flex: 1;
  height: 72rpx;
  border-radius: 36rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 2rpx solid #d6e2fb;
  background: #ffffff;
}

.next-card__btn--primary {
  border-color: transparent;
  background: linear-gradient(135deg, #5b8def, #3b6fd4);
  box-shadow: 0 4rpx 14rpx rgba(59, 111, 212, 0.26);
}

.next-card__btn:active {
  opacity: 0.85;
}

.next-card__btn-text {
  font-size: 26rpx;
  font-weight: 600;
  color: #3b6fd4;
}

.next-card__btn-text--primary {
  color: #ffffff;
}
</style>
