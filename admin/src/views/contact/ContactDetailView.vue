<template>
  <div class="detail-page rt-page" v-loading="loading" element-loading-text="加载中...">
    <el-result
      v-if="loadError"
      :icon="notFound ? 'warning' : 'error'"
      :title="notFound ? '联系人不存在或已被删除' : '联系人加载失败'"
      :sub-title="notFound ? '该联系人可能已被删除，请返回列表查看' : '请检查网络后重试'"
    >
      <template #extra>
        <el-button type="primary" @click="router.push('/contacts')">返回列表</el-button>
        <el-button v-if="!notFound" @click="loadDetail">重试</el-button>
      </template>
    </el-result>

    <template v-else-if="detail">
      <!-- 欢迎横幅：联系人名 + 关系/最近联系 + 运维操作 -->
      <div class="rt-page-hero detail-hero">
        <span class="rt-hero-icon">🌟</span>
        <div class="hero-main">
          <div class="rt-hero-title">{{ orDash(detail.contact.name) }}</div>
          <div class="rt-hero-desc">
            {{ relationTypeLabel(detail.contact.relationType) }} · 最近联系
            {{ detail.contact.lastContactDays ?? 0 }} 天
          </div>
        </div>
        <div class="header-actions hero-actions">
          <el-button :loading="dismissing" :disabled="!canDismiss" @click="handleDismiss">
            暂不提醒
          </el-button>
          <el-button :loading="resuming" :disabled="!canResume" @click="handleResume">
            恢复提醒
          </el-button>
          <el-button type="primary" :loading="recalculating" @click="handleRecalculate">
            重算亲密度
          </el-button>
          <el-button type="danger" plain :loading="deleting" @click="handleDelete">
            删除联系人
          </el-button>
        </div>
      </div>

      <el-card shadow="never" class="info-card">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">联系人信息</span>
            <el-button @click="router.push('/contacts')">返回列表</el-button>
          </div>
        </template>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="姓名">{{ orDash(detail.contact.name) }}</el-descriptions-item>
          <el-descriptions-item label="关系类型">
            {{ relationTypeLabel(detail.contact.relationType) }}
          </el-descriptions-item>
          <el-descriptions-item label="生日">
            {{ formatDate(detail.contact.birthday) }}
          </el-descriptions-item>
          <el-descriptions-item label="最近联系">
            {{ detail.contact.lastContactDays ?? 0 }} 天
          </el-descriptions-item>
          <el-descriptions-item label="性格" :span="2">
            {{ orDash(detail.contact.personality) }}
          </el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">
            {{ orDash(detail.contact.note) }}
          </el-descriptions-item>
          <el-descriptions-item label="兴趣标签">
            <template v-if="detail.contact.interests?.length">
              <el-tag
                v-for="(tag, index) in detail.contact.interests"
                :key="tag"
                size="small"
                class="tag-item pastel-tag"
                :class="pastelTagClass(index)"
                disable-transitions
              >
                {{ tag }}
              </el-tag>
            </template>
            <span v-else class="muted">—</span>
          </el-descriptions-item>
          <el-descriptions-item label="身份标签" :span="3">
            <template v-if="detail.contact.labels?.length">
              <el-tag
                v-for="(tag, index) in detail.contact.labels"
                :key="tag"
                size="small"
                class="tag-item pastel-tag"
                :class="pastelTagClass(index + 2)"
                disable-transitions
              >
                {{ tag }}
              </el-tag>
            </template>
            <span v-else class="muted">—</span>
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-card shadow="never" class="score-card">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">亲密度构成</span>
            <span class="card-hint">按四分量加权计算：归一化值 × 权重</span>
          </div>
        </template>
        <div class="score-panel">
          <div class="score-main">
            <span class="score-deco">💗</span>
            <div class="score-value-row">
              <span class="score-value" :style="{ color: scoreColor }">{{ scoreText }}</span>
              <span class="score-unit">分</span>
            </div>
            <div class="score-label">当前亲密度</div>
          </div>
          <el-table :data="breakdownRows" border stripe size="small" class="breakdown-table">
            <el-table-column label="分量" width="100" align="center">
              <template #default="{ row }">
                <span class="component-cell">
                  <i class="component-dot" :style="{ background: breakdownColor(row.key) }" />
                  {{ row.label }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="归一化值" min-width="220">
              <template #default="{ row }">
                <div class="mini-progress">
                  <el-progress
                    :percentage="toPercent(row.normalized)"
                    :stroke-width="8"
                    :color="breakdownColor(row.key)"
                  />
                </div>
              </template>
            </el-table-column>
            <el-table-column label="权重" width="100" align="center">
              <template #default="{ row }">{{ formatWeight(row.weight) }}</template>
            </el-table-column>
            <el-table-column label="加权得分" width="120" align="center">
              <template #default="{ row }">
                <span class="points-value">{{ formatPoints(row.points) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-card>

      <el-card
        shadow="never"
        class="warning-card"
        :class="detail.warning ? warningLevelClass(detail.warning.level) : ''"
      >
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">预警状态</span>
            <span class="card-hint">预警冷却 7 天内不再提醒</span>
          </div>
        </template>

        <el-descriptions v-if="detail.warning" :column="2" border>
          <el-descriptions-item label="预警类型">
            <el-tag :type="warningTagType(detail.warning.type)" disable-transitions>
              {{ warningTypeLabel(detail.warning.type) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="预警级别">
            <el-tag :type="warningLevelTagType(detail.warning.level)" disable-transitions>
              {{ warningLevelLabel(detail.warning.level) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="提醒状态">
            <el-tag v-if="detail.warning.dismissed" type="info" disable-transitions>
              已冷却（7 天内不再提醒）
            </el-tag>
            <el-tag v-else type="success" disable-transitions>提醒中</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="预警时间">
            {{ formatDateTime(detail.contact.warningTime) }}
          </el-descriptions-item>
          <el-descriptions-item label="预警原因" :span="2">
            {{ orDash(detail.warning.reason) }}
          </el-descriptions-item>
        </el-descriptions>
        <el-empty v-else description="当前没有预警" :image-size="60" />
      </el-card>

      <el-card shadow="never" class="timeline-card">
        <template #header>
          <div class="card-header">
            <span class="rt-chart-title">互动记录</span>
            <span class="card-hint">共 {{ interactions.length }} 条</span>
          </div>
        </template>
        <el-timeline v-if="interactions.length">
          <el-timeline-item
            v-for="(item, index) in interactions"
            :key="`${index}-${item.time}`"
            :timestamp="formatDateTime(item.time)"
            :color="candyColor(index)"
            placement="top"
          >
            <div class="timeline-content">
              <el-tag
                :type="interactionTagType(item.type)"
                size="small"
                disable-transitions
                class="timeline-tag"
              >
                {{ orDash(item.type) }}
              </el-tag>
              <span class="timeline-summary">{{ orDash(item.summary) }}</span>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无互动记录" :image-size="60" />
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
  deleteContact,
  dismissContactWarning,
  fetchContactDetail,
  recalculateContactIntimacy,
  resumeContactWarning
} from '@/api/contacts'
import type { ContactDetailResponse } from '@/types/contacts'
import {
  interactionTagType,
  relationTypeLabel,
  warningLevelLabel,
  warningLevelTagType,
  warningTagType,
  warningTypeLabel
} from '@/types/contacts'
import { formatDate, formatDateTime, orDash } from '@/utils/format'

interface BreakdownRow {
  key: string
  label: string
  normalized: number
  weight: number
  points: number
}

const route = useRoute()
const router = useRouter()

const contactId = computed(() => String(route.params.id ?? ''))
const detail = ref<ContactDetailResponse | null>(null)
const loading = ref(false)
const loadError = ref(false)
const notFound = ref(false)
const dismissing = ref(false)
const resuming = ref(false)
const recalculating = ref(false)
const deleting = ref(false)

const interactions = computed(() => detail.value?.contact.interactions ?? [])

const scoreText = computed(() => {
  const score = detail.value?.breakdown?.score
  if (typeof score !== 'number' || Number.isNaN(score)) return '—'
  return Number.isInteger(score) ? String(score) : score.toFixed(1)
})

/** 最终亲密度分段色：>=80 樱粉 / >=60 天蓝 / >=40 暖橙 / 其余 灰蓝 */
const scoreColor = computed(() => {
  const score = detail.value?.breakdown?.score
  if (typeof score !== 'number' || Number.isNaN(score)) return '#C0C4CC'
  if (score >= 80) return '#FF6B9D'
  if (score >= 60) return '#3B9EFF'
  if (score >= 40) return '#FFAB40'
  return '#C0C4CC'
})

/** 四分量迷你进度条配色：时效蓝 / 频率薄荷 / 深度紫 / 质量粉 */
const BREAKDOWN_COLORS: Record<string, string> = {
  ttl: '#3B9EFF',
  frequency: '#2ECFA0',
  depth: '#A78BFA',
  quality: '#FF7EB3'
}

function breakdownColor(key: string): string {
  return BREAKDOWN_COLORS[key] ?? '#3B9EFF'
}

/** 互动记录节点轮换糖果色：蓝 / 粉 / 薄荷 / 橙 / 紫 */
const CANDY_DOT_COLORS = ['#3B9EFF', '#FF7EB3', '#2ECFA0', '#FFAB40', '#A78BFA']

function candyColor(index: number): string {
  return CANDY_DOT_COLORS[index % CANDY_DOT_COLORS.length]
}

/** 兴趣 / 身份标签 pastel 轮换 */
const TAG_TONE_CLASSES = ['is-blue', 'is-pink', 'is-orange', 'is-mint', 'is-lavender']

function pastelTagClass(index: number): string {
  return TAG_TONE_CLASSES[index % TAG_TONE_CLASSES.length]
}

/** 预警级别 pastel 底：RED 粉 / ORANGE 橙 */
function warningLevelClass(level: string | null | undefined): string {
  if (level === 'RED') return 'level-red'
  if (level === 'ORANGE') return 'level-orange'
  return ''
}

const breakdownRows = computed<BreakdownRow[]>(() => {
  const breakdown = detail.value?.breakdown
  if (!breakdown) return []
  return [
    { key: 'ttl', label: '时效', normalized: breakdown.ttl, weight: breakdown.wTtl, points: breakdown.ttlPoints },
    {
      key: 'frequency',
      label: '频率',
      normalized: breakdown.frequency,
      weight: breakdown.wFreq,
      points: breakdown.freqPoints
    },
    {
      key: 'depth',
      label: '深度',
      normalized: breakdown.depth,
      weight: breakdown.wDepth,
      points: breakdown.depthPoints
    },
    {
      key: 'quality',
      label: '质量',
      normalized: breakdown.quality,
      weight: breakdown.wQuality,
      points: breakdown.qualityPoints
    }
  ]
})

/** 预警冷却按钮：有预警且未冷却时可点 */
const canDismiss = computed(() => !!detail.value?.warning && !detail.value.warning.dismissed)

/** 恢复提醒按钮：已冷却（warning.dismissed 或 contact.warningDismissedAt 有值）时可点 */
const canResume = computed(() => {
  const data = detail.value
  if (!data) return false
  if (data.warning?.dismissed) return true
  return data.contact.warningDismissedAt !== null && data.contact.warningDismissedAt !== undefined
})

function toPercent(value: number | null | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 0
  return Math.min(100, Math.max(0, Math.round(value * 100)))
}

function formatWeight(value: number | null | undefined): string {
  if (typeof value !== 'number' || Number.isNaN(value)) return '—'
  return value.toFixed(2)
}

function formatPoints(value: number | null | undefined): string {
  if (typeof value !== 'number' || Number.isNaN(value)) return '—'
  return value.toFixed(1)
}

async function loadDetail() {
  const id = contactId.value
  if (!id) {
    loadError.value = true
    notFound.value = true
    return
  }
  loading.value = true
  loadError.value = false
  notFound.value = false
  try {
    detail.value = await fetchContactDetail(id)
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

async function handleDismiss() {
  const data = detail.value
  if (!data) return
  const id = data.contact.id
  try {
    await ElMessageBox.confirm(
      '暂不提醒后，该联系人预警将进入 7 天冷却期，期间不再推送提醒，确定继续？',
      '暂不提醒',
      {
        type: 'warning',
        confirmButtonText: '确认冷却',
        cancelButtonText: '取消'
      }
    )
  } catch {
    return
  }
  dismissing.value = true
  try {
    await dismissContactWarning(id)
    ElMessage.success('已暂不提醒，7 天内不再推送预警')
    await loadDetail()
  } catch {
    // http 拦截器已统一提示
  } finally {
    dismissing.value = false
  }
}

async function handleResume() {
  const data = detail.value
  if (!data) return
  resuming.value = true
  try {
    await resumeContactWarning(data.contact.id)
    ElMessage.success('已恢复提醒')
    await loadDetail()
  } catch {
    // http 拦截器已统一提示
  } finally {
    resuming.value = false
  }
}

async function handleRecalculate() {
  const data = detail.value
  if (!data) return
  recalculating.value = true
  try {
    const result = await recalculateContactIntimacy(data.contact.id)
    ElMessage.success(`亲密度已重算：${result.intimacy} 分`)
    await loadDetail()
  } catch {
    // http 拦截器已统一提示
  } finally {
    recalculating.value = false
  }
}

async function handleDelete() {
  const data = detail.value
  if (!data) return
  try {
    await ElMessageBox.confirm(
      `确定删除联系人「${data.contact.name}」吗？删除后不可恢复。`,
      '删除联系人',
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
    await deleteContact(data.contact.id)
    ElMessage.success('联系人已删除')
    router.push('/contacts')
  } catch {
    // http 拦截器已统一提示
  } finally {
    deleting.value = false
  }
}

watch(contactId, () => {
  loadDetail()
})

onMounted(loadDetail)
</script>

<style scoped>
.detail-page {
  min-height: 320px;
}
.loading-placeholder {
  min-height: 320px;
}

/* ── 页首横幅与操作组 ── */
.detail-hero {
  flex-wrap: wrap;
  align-items: center;
}
.hero-main {
  flex: 1;
  min-width: 180px;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.hero-actions {
  margin-left: auto;
}
.header-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

/* ── 卡片头 ── */
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.card-hint {
  font-size: 12px;
  color: var(--rt-text-muted);
}

/* ── 信息卡 ── */
.info-card :deep(.el-descriptions__label) {
  color: var(--rt-text-secondary);
  font-weight: 500;
}

/* ── 亲密度面板 ── */
.score-panel {
  display: flex;
  align-items: flex-start;
  gap: 24px;
  flex-wrap: wrap;
}
.score-main {
  position: relative;
  overflow: hidden;
  min-width: 180px;
  padding: 18px 24px 16px;
  border-radius: 16px;
  background: linear-gradient(150deg, #fff0f8 0%, #f0f6ff 60%, #f2fff8 100%);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 6px 20px rgba(255, 126, 179, 0.14);
  text-align: center;
}
.score-deco {
  position: absolute;
  top: -8px;
  right: 4px;
  font-size: 30px;
  opacity: 0.32;
  line-height: 1;
}
.score-value-row {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 4px;
}
.score-value {
  font-size: 44px;
  font-weight: 700;
  line-height: 1.1;
}
.score-unit {
  font-size: 14px;
  color: var(--rt-text-secondary);
}
.score-label {
  margin-top: 4px;
  font-size: 12px;
  color: var(--rt-text-muted);
}
.breakdown-table {
  flex: 1;
  min-width: 420px;
  --el-table-header-bg-color: #e8f4ff;
}
.breakdown-table :deep(th.el-table__cell) {
  background: #e8f4ff;
  color: #1e88e5;
}
.breakdown-table :deep(.el-progress__text) {
  font-size: 12px;
  font-weight: 600;
  color: var(--rt-text-secondary);
}
.mini-progress {
  padding-right: 6px;
}
.component-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.component-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.points-value {
  font-weight: 700;
  color: var(--rt-text);
}

/* ── 预警卡：按级别 pastel 底 ── */
.warning-card :deep(.el-descriptions) {
  border-radius: 12px;
  overflow: hidden;
}
.warning-card.level-red {
  --el-descriptions-item-bordered-label-background: rgba(255, 255, 255, 0.7);
}
.warning-card.level-orange {
  --el-descriptions-item-bordered-label-background: rgba(255, 255, 255, 0.7);
}
.warning-card.level-red {
  background: #ffe8f2;
}
.warning-card.level-orange {
  background: #fff3e0;
}
.warning-card.level-red :deep(.el-card__body) {
  background: #ffe8f2;
  border-radius: 0 0 16px 16px;
}
.warning-card.level-orange :deep(.el-card__body) {
  background: #fff3e0;
  border-radius: 0 0 16px 16px;
}
.warning-card.level-red :deep(.el-descriptions__body),
.warning-card.level-orange :deep(.el-descriptions__body) {
  background: transparent;
}

/* ── 互动记录 ── */
.timeline-card :deep(.el-timeline-item__timestamp) {
  font-size: 12px;
  color: var(--rt-text-muted);
}
.timeline-content {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.timeline-tag {
  flex: none;
}
.timeline-summary {
  font-size: 14px;
  color: var(--rt-text);
  word-break: break-word;
}

/* ── pastel 标签 ── */
.tag-item {
  margin-right: 6px;
  margin-bottom: 4px;
}
.tag-item:last-child {
  margin-right: 0;
}
.pastel-tag {
  border: none;
  font-weight: 500;
}
.pastel-tag.is-blue {
  background: #e8f4ff;
  color: #1e88e5;
}
.pastel-tag.is-pink {
  background: #ffe8f2;
  color: #e91e8c;
}
.pastel-tag.is-orange {
  background: #fff3e0;
  color: #f57c00;
}
.pastel-tag.is-mint {
  background: #e8fbf3;
  color: #059669;
}
.pastel-tag.is-lavender {
  background: #f3eeff;
  color: #7c3aed;
}

.muted {
  color: var(--rt-text-muted);
}
</style>
