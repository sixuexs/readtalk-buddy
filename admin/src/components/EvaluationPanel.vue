<template>
  <div class="eval-panel">
    <div class="eval-top">
      <div class="score-block">
        <div class="score-num">
          <span class="score-value">{{ score ?? '—' }}</span>
          <span class="score-unit">分</span>
        </div>
        <div class="score-label">综合得分</div>
      </div>
      <div class="dim-block">
        <div v-for="dim in dims" :key="dim.key" class="dim-row">
          <span class="dim-name">{{ dim.label }}</span>
          <el-progress
            class="dim-progress"
            :percentage="dim.value"
            :stroke-width="10"
            :color="dim.color"
            :show-text="false"
          />
          <span class="dim-value">{{ dim.value }}</span>
        </div>
      </div>
    </div>

    <div class="eval-divider" />

    <div class="section">
      <div class="section-title rt-chart-title">AI 评语</div>
      <p class="comment ai-comment">{{ evaluation.comment || '暂无评语' }}</p>
    </div>

    <div v-if="strengths.length" class="tag-section">
      <span class="tag-title">亮点</span>
      <div class="tag-list">
        <el-tag
          v-for="item in strengths"
          :key="item"
          type="success"
          effect="light"
          class="candy-tag strength-tag"
          disable-transitions
        >
          {{ item }}
        </el-tag>
      </div>
    </div>

    <div v-if="suggestions.length" class="tag-section">
      <span class="tag-title">改进建议</span>
      <div class="tag-list">
        <el-tag
          v-for="item in suggestions"
          :key="item"
          type="warning"
          effect="light"
          class="candy-tag suggestion-tag"
          disable-transitions
        >
          {{ item }}
        </el-tag>
      </div>
    </div>

    <div v-if="selfState || selfComment" class="self-eval">
      <div class="section-title rt-chart-title">会后自评</div>
      <div v-if="selfState" class="self-state">
        <span class="self-label">交流状态：</span>
        <el-tag effect="light" class="candy-tag self-state-tag" disable-transitions>
          {{ selfState }}
        </el-tag>
      </div>
      <p class="comment self-comment">{{ selfComment || '—' }}</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { ConversationEvaluation } from '@/types/conversations'
import { DIMENSION_LABELS } from '@/types/conversations'

const props = defineProps<{
  evaluation: ConversationEvaluation
  score: number | null
  selfState?: string | null
  selfComment?: string | null
}>()

function clampScore(value: number | null | undefined): number {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return 0
  return Math.min(100, Math.max(0, Math.round(n)))
}

/** 五维 → 糖果色（与 Dashboard 雷达图 / 小程序品牌色一致） */
const DIMENSION_COLORS: Record<string, string> = {
  clarity: '#3B9EFF',
  logicality: '#A78BFA',
  empathyListening: '#FF7EB3',
  interactivity: '#FFAB40',
  relaxation: '#2ECFA0'
}

const dims = computed(() => [
  {
    key: 'clarity',
    label: DIMENSION_LABELS.clarity,
    color: DIMENSION_COLORS.clarity,
    value: clampScore(props.evaluation.clarity)
  },
  {
    key: 'logicality',
    label: DIMENSION_LABELS.logicality,
    color: DIMENSION_COLORS.logicality,
    value: clampScore(props.evaluation.logicality)
  },
  {
    key: 'empathyListening',
    label: DIMENSION_LABELS.empathyListening,
    color: DIMENSION_COLORS.empathyListening,
    value: clampScore(props.evaluation.empathyListening)
  },
  {
    key: 'interactivity',
    label: DIMENSION_LABELS.interactivity,
    color: DIMENSION_COLORS.interactivity,
    value: clampScore(props.evaluation.interactivity)
  },
  {
    key: 'relaxation',
    label: DIMENSION_LABELS.relaxation,
    color: DIMENSION_COLORS.relaxation,
    value: clampScore(props.evaluation.relaxation)
  }
])

const strengths = computed(() => props.evaluation.strengths ?? [])
const suggestions = computed(() => props.evaluation.suggestions ?? [])
</script>

<style scoped>
.eval-top {
  display: flex;
  align-items: center;
  gap: 28px;
  flex-wrap: wrap;
}
.score-block {
  flex: none;
  min-width: 150px;
  padding: 16px 22px;
  text-align: center;
  border-radius: 18px;
  background: linear-gradient(135deg, #f3f9ff 0%, #fff0f8 100%);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 6px 20px rgba(59, 158, 255, 0.12), 0 2px 8px rgba(255, 126, 179, 0.08);
}
.score-num {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 4px;
  line-height: 1.1;
}
.score-value {
  font-size: 48px;
  font-weight: 800;
  letter-spacing: -1px;
  background: linear-gradient(135deg, #1e88e5, #ff5c9a);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: var(--rt-primary-dark);
}
.score-unit {
  font-size: 14px;
  font-weight: 500;
  color: var(--rt-text-muted);
}
.score-label {
  margin-top: 6px;
  font-size: 13px;
  color: var(--rt-text-muted);
}
.dim-block {
  flex: 1;
  min-width: 320px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.dim-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.dim-name {
  flex: none;
  width: 92px;
  font-size: 13px;
  color: var(--rt-text-secondary);
  text-align: right;
}
.dim-progress {
  flex: 1;
}
.dim-value {
  flex: none;
  width: 30px;
  text-align: right;
  font-size: 13px;
  font-weight: 600;
  color: var(--rt-text-secondary);
}
.eval-divider {
  height: 1px;
  margin: 18px 0;
  background: linear-gradient(90deg, transparent, #f0e4f0, transparent);
}
.section {
  margin-bottom: 16px;
}
.section-title {
  margin-bottom: 8px;
}
.comment {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  color: var(--rt-text-secondary);
  white-space: pre-wrap;
}
.ai-comment {
  padding: 12px 16px;
  border-radius: 12px;
  border-left: 3px solid #3b9eff;
  background: linear-gradient(135deg, #f3f9ff, #f8fbff);
}
.tag-section {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 14px;
}
.tag-title {
  flex: none;
  width: 68px;
  font-size: 13px;
  line-height: 24px;
  color: var(--rt-text-muted);
  text-align: right;
}
.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.candy-tag.el-tag {
  border-radius: 999px;
  font-weight: 600;
  font-size: 12.5px;
}
.strength-tag.el-tag {
  background: #e6fbf3;
  color: #17a67c;
}
.suggestion-tag.el-tag {
  background: #fff3e0;
  color: #ef9322;
}
.self-state-tag.el-tag {
  background: #f3eeff;
  color: #8b6cf0;
}
.self-eval {
  margin-top: 16px;
  padding: 14px 18px;
  border-radius: 14px;
  background: linear-gradient(135deg, #fff5fa, #fff0f8);
  border: 1px solid #ffe8f2;
}
.self-state {
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--rt-text-secondary);
}
.self-label {
  color: var(--rt-text-muted);
}
.self-comment {
  color: var(--rt-text);
}
</style>
