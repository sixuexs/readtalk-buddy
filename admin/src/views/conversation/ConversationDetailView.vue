<template>
  <div class="detail-page" v-loading="loading" element-loading-text="加载中...">
    <el-result
      v-if="loadError"
      :icon="notFound ? 'warning' : 'error'"
      :title="notFound ? '会话不存在或已被删除' : '会话加载失败'"
      :sub-title="notFound ? '该会话可能已被删除，请返回列表查看' : '请检查网络后重试'"
    >
      <template #extra>
        <el-button type="primary" @click="router.push('/conversations')">返回列表</el-button>
        <el-button v-if="!notFound" @click="loadDetail">重试</el-button>
      </template>
    </el-result>

    <template v-else-if="detail">
      <!-- 页面欢迎横幅 -->
      <div class="rt-page-hero detail-hero">
        <span class="rt-hero-icon">🗂️</span>
        <div class="hero-main">
          <div class="rt-hero-title">{{ orDash(detail.theme) }}</div>
          <div class="rt-hero-desc">
            {{ orDash(detail.personality) }} · {{ originLabel(detail.origin) }} ·
            {{ formatDateTime(detail.createdAt) }}
          </div>
        </div>
        <div class="header-actions">
          <el-button type="primary" :loading="rescoring" @click="handleRescore">重评分</el-button>
          <el-button type="danger" :loading="deleting" @click="handleDelete">删除</el-button>
          <el-button class="back-btn" @click="router.push('/conversations')">返回列表</el-button>
        </div>
      </div>

      <el-card shadow="never" class="info-card">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">会话信息</span>
            <span class="card-hint">会话元数据与综合评分</span>
          </div>
        </template>
        <el-descriptions :column="3" border class="info-desc">
          <el-descriptions-item label="主题">{{ orDash(detail.theme) }}</el-descriptions-item>
          <el-descriptions-item label="性格">{{ orDash(detail.personality) }}</el-descriptions-item>
          <el-descriptions-item label="来源">
            <el-tag :type="originTagType(detail.origin)" effect="light" disable-transitions>
              {{ originLabel(detail.origin) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="关联书友">
            {{ orDash(detail.relatedContactName) }}
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">
            {{ formatDateTime(detail.createdAt) }}
          </el-descriptions-item>
          <el-descriptions-item label="最近更新">
            {{ formatDateTime(detail.updatedAt) }}
          </el-descriptions-item>
          <el-descriptions-item label="练习重点" :span="2">{{ focusText }}</el-descriptions-item>
          <el-descriptions-item label="综合评分">
            <el-tag v-if="detail.score === null" type="warning" effect="light" disable-transitions>
              未评分
            </el-tag>
            <span v-else class="score-text">{{ detail.score }}<span class="score-unit"> 分</span></span>
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <div v-if="focusResult" class="focus-banner">
        <span class="focus-icon">🎯</span>
        <div class="focus-text">
          专项练习进展：{{ subSkillLabel(focusResult.subSkill) }} 基线
          {{ focusResult.baseline ?? '—' }} → 当前 {{ focusResult.current ?? '—' }}
          <span v-if="focusDeltaText" class="focus-delta">（{{ focusDeltaText }}）</span>
        </div>
      </div>

      <el-card shadow="never">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">消息回放</span>
            <span class="card-hint">共 {{ detail.messages?.length ?? 0 }} 条</span>
          </div>
        </template>
        <ChatReplay :messages="detail.messages ?? []" />
      </el-card>

      <el-card shadow="never">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">评分详情</span>
            <span v-if="detail.evaluation" class="card-hint">
              五维评分 · 子技能 · 证据链
            </span>
          </div>
        </template>

        <template v-if="detail.evaluation">
          <EvaluationPanel
            :evaluation="detail.evaluation"
            :score="detail.score"
            :self-state="detail.selfState"
            :self-comment="detail.selfComment"
          />

          <div class="section-divider"><span class="rt-chart-title">子技能得分</span></div>
          <el-table :data="subSkillRows" border stripe size="small" class="subskill-table">
            <el-table-column label="子技能" width="190">
              <template #default="{ row }">{{ row.cnName }}</template>
            </el-table-column>
            <el-table-column label="所属维度" width="150">
              <template #default="{ row }">{{ row.dimension }}</template>
            </el-table-column>
            <el-table-column label="得分" min-width="240">
              <template #default="{ row }">
                <span v-if="row.score === null" class="muted">—</span>
                <el-progress
                  v-else
                  :percentage="row.score"
                  :stroke-width="10"
                  :color="scoreColor(row.score)"
                />
              </template>
            </el-table-column>
            <el-table-column label="说明" min-width="140">
              <template #default="{ row }">
                <span v-if="row.score === null" class="muted">本场无观察机会</span>
                <span v-else class="muted">{{ row.score }} 分</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="section-divider"><span class="rt-chart-title">证据链</span></div>
          <EvidenceTable :items="detail.evaluation.evidence ?? []" />
        </template>

        <el-empty v-else description="本场会话尚未评分">
          <el-button type="primary" :loading="rescoring" @click="handleRescore">
            立即重评分
          </el-button>
        </el-empty>
      </el-card>

      <el-card shadow="never">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">系统提示词（System Prompt）</span>
            <span class="card-hint">AI 评测所依据的人设提示词</span>
          </div>
        </template>
        <el-collapse class="prompt-collapse">
          <el-collapse-item title="展开查看完整 systemPrompt" name="prompt">
            <pre class="prompt-pre">{{ detail.systemPrompt || '（无）' }}</pre>
          </el-collapse-item>
        </el-collapse>
      </el-card>
    </template>

    <div v-else class="loading-placeholder" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deleteConversation,
  fetchConversationDetail,
  rescoreConversation
} from '@/api/conversations'
import type { ConversationDetail, RescoreFocusResult } from '@/types/conversations'
import {
  SUB_SKILLS,
  dimensionLabel,
  originLabel,
  originTagType,
  subSkillLabel
} from '@/types/conversations'
import { formatDateTime, orDash } from '@/utils/format'
import ChatReplay from '@/components/ChatReplay.vue'
import EvaluationPanel from '@/components/EvaluationPanel.vue'
import EvidenceTable from '@/components/EvidenceTable.vue'

const route = useRoute()
const router = useRouter()

const conversationId = computed(() => String(route.params.id ?? ''))
const detail = ref<ConversationDetail | null>(null)
const loading = ref(false)
const loadError = ref(false)
const notFound = ref(false)
const rescoring = ref(false)
const deleting = ref(false)
const focusResult = ref<RescoreFocusResult | null>(null)

async function loadDetail() {
  const id = conversationId.value
  if (!id) {
    loadError.value = true
    notFound.value = true
    return
  }
  loading.value = true
  loadError.value = false
  notFound.value = false
  try {
    detail.value = await fetchConversationDetail(id)
  } catch (error) {
    // http 拦截器已统一提示，这里只负责页面级空态 / 错误态
    detail.value = null
    loadError.value = true
    const err = error as { response?: { status?: number }; message?: string }
    notFound.value =
      err?.response?.status === 404 || /不存在|未找到|404/.test(err?.message ?? '')
  } finally {
    loading.value = false
  }
}

const focusText = computed(() => {
  const data = detail.value
  if (!data) return '—'
  if (!data.focusSubSkill) return '自由训练'
  const label = subSkillLabel(data.focusSubSkill)
  return data.focusBaseline === null ? label : `${label}（开练前基线 ${data.focusBaseline}）`
})

const focusDeltaText = computed(() => {
  const delta = focusResult.value?.delta
  if (delta === null || delta === undefined) return ''
  return delta >= 0 ? `提升 ${delta} 分` : `下降 ${Math.abs(delta)} 分`
})

const subSkillRows = computed(() => {
  const scores: Record<string, number | null> = detail.value?.evaluation?.subScores ?? {}
  return SUB_SKILLS.map((skill) => ({
    key: skill.key,
    cnName: skill.cnName,
    dimension: dimensionLabel(skill.dimension),
    score: scores[skill.key] ?? null
  }))
})

function scoreColor(score: number): string {
  if (score >= 80) return '#2ECFA0'
  if (score >= 60) return '#3B9EFF'
  if (score >= 40) return '#FFAB40'
  return '#FF5C9A'
}

async function handleRescore() {
  const data = detail.value
  if (!data) return
  try {
    await ElMessageBox.confirm(
      '重评分将重新调用 AI 评测（约 30-60 秒），并触发统计刷新，确定继续？',
      '重评分确认',
      {
        type: 'warning',
        confirmButtonText: '开始重评分',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }
  rescoring.value = true
  try {
    const result = await rescoreConversation(data.id)
    detail.value = { ...data, score: result.score, evaluation: result.evaluation }
    focusResult.value = result.focus ?? null
    if (result.focus && result.focus.delta !== null) {
      const delta = result.focus.delta
      ElMessage.success(
        `重评分完成：${result.score} 分，${subSkillLabel(result.focus.subSkill)} ${
          delta >= 0 ? '+' : ''
        }${delta}`
      )
    } else {
      ElMessage.success(`重评分完成：${result.score} 分`)
    }
  } catch {
    // 502 等失败由 http 拦截器统一提示
  } finally {
    rescoring.value = false
  }
}

async function handleDelete() {
  const data = detail.value
  if (!data) return
  try {
    await ElMessageBox.confirm(
      `确定删除会话「${data.theme}」吗？删除后不可恢复。`,
      '删除会话',
      {
        type: 'warning',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch {
    return
  }
  deleting.value = true
  try {
    await deleteConversation(data.id)
    ElMessage.success('会话已删除')
    router.push('/conversations')
  } catch {
    // http 拦截器已统一提示
  } finally {
    deleting.value = false
  }
}

watch(conversationId, () => {
  focusResult.value = null
  loadDetail()
})

onMounted(loadDetail)
</script>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 320px;
}
.loading-placeholder {
  min-height: 320px;
}
.detail-hero {
  align-items: center;
}
.hero-main {
  flex: 1;
  min-width: 0;
}
.detail-hero .rt-hero-title {
  font-size: 18px;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.header-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
.back-btn {
  background: rgba(255, 255, 255, 0.86);
  border-color: rgba(240, 228, 240, 0.9);
  color: var(--rt-text-secondary);
}
.back-btn:hover {
  background: #fff;
  border-color: #d4eaff;
  color: var(--rt-primary-dark);
}
.card-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.card-hint {
  font-size: 12px;
  color: var(--rt-text-muted);
}
.info-card :deep(.el-descriptions__label.is-bordered-label) {
  background: linear-gradient(135deg, #f7faff, #fdf7ff);
  color: var(--rt-text-secondary);
  font-weight: 600;
}
.info-card :deep(.el-descriptions__table) {
  border-radius: 12px;
  overflow: hidden;
}
.info-card :deep(.el-descriptions__cell) {
  border-color: #f5f0fa;
}
.focus-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  border-radius: 14px;
  background: linear-gradient(135deg, #e6fbf3, #f3eeff 130%);
  border: 1px solid rgba(46, 207, 160, 0.18);
  box-shadow: 0 4px 16px rgba(46, 207, 160, 0.1);
  font-size: 13.5px;
  color: var(--rt-text-secondary);
}
.focus-icon {
  flex: none;
  font-size: 18px;
}
.focus-delta {
  color: #17a67c;
  font-weight: 700;
}
.section-divider {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 18px 0 12px;
}
.section-divider::after {
  content: '';
  flex: 1;
  height: 1px;
  background: linear-gradient(90deg, #e8d4ef, transparent);
}
.score-text {
  font-weight: 700;
  color: var(--rt-primary-dark);
}
.score-unit {
  font-size: 12px;
  font-weight: 500;
  color: var(--rt-text-muted);
}
.muted {
  font-size: 13px;
  color: var(--rt-text-muted);
}
.subskill-table :deep(.el-table__cell) {
  border-color: #f5f0fa;
}
.prompt-collapse {
  border-top: none;
  border-bottom: none;
}
.prompt-collapse :deep(.el-collapse-item__header) {
  padding: 0 14px;
  border-bottom: none;
  border-radius: 10px;
  background: #f7faff;
  color: var(--rt-text-secondary);
  font-weight: 600;
}
.prompt-collapse :deep(.el-collapse-item__wrap) {
  border-bottom: none;
  background: transparent;
}
.prompt-pre {
  margin: 0;
  padding: 12px 14px;
  max-height: 420px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  background: #f3f9ff;
  border: 1px solid #e8f4ff;
  border-radius: 12px;
  font-family: 'JetBrains Mono', 'Cascadia Code', Consolas, 'Courier New', monospace;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--rt-text);
}
</style>
