<template>
  <div class="dashboard-page" v-loading="loading" element-loading-text="加载中...">
    <el-card v-if="loadError" shadow="never">
      <el-empty description="仪表盘数据加载失败">
        <el-button type="primary" @click="loadOverview">重新加载</el-button>
      </el-empty>
    </el-card>

    <template v-else-if="overview">
      <!-- 欢迎横幅 -->
      <div class="rt-page-hero">
        <span class="rt-hero-icon">👋</span>
        <div>
          <div class="rt-hero-title">数据总览</div>
          <div class="rt-hero-desc">训练与关系数据一目了然 · 与小程序实时同源</div>
        </div>
      </div>

      <!-- 顶部统计卡 -->
      <el-row :gutter="16" class="stat-row">
        <el-col v-for="card in statCards" :key="card.label" :xs="12" :sm="8" :md="6">
          <StatCard
            :label="card.label"
            :value="card.value"
            :suffix="card.suffix"
            :hint="card.hint"
            :tone="card.tone"
            :icon="card.icon"
          />
        </el-col>
      </el-row>

      <el-card v-if="overview.counts.conversationsTotal === 0" shadow="never">
        <el-empty description="暂无会话数据，完成一场情景模拟或线下复盘后即可查看统计图表" />
      </el-card>

      <template v-else>
        <el-row :gutter="16" class="chart-row">
          <el-col :xs="24" :md="10">
            <el-card shadow="never">
              <template #header>
                <div class="chart-header">
                  <span class="rt-chart-title">五维能力雷达</span>
                  <span class="chart-hint">综合均分 {{ formatAvg(overview.score.overallAvg) }}</span>
                </div>
              </template>
              <ChartPanel v-if="radarOption" :option="radarOption" height="300px" />
              <el-empty v-else description="暂无评分数据" :image-size="60" />
            </el-card>
          </el-col>
          <el-col :xs="24" :md="14">
            <el-card shadow="never">
              <template #header>
                <div class="chart-header">
                  <span class="rt-chart-title">总分趋势</span>
                  <span class="chart-hint">最近 20 场已评分会话</span>
                </div>
              </template>
              <ChartPanel v-if="trendOption" :option="trendOption" height="300px" />
              <el-empty v-else description="暂无已评分会话" :image-size="60" />
            </el-card>
          </el-col>
        </el-row>

        <el-row :gutter="16" class="chart-row">
          <el-col :xs="24">
            <el-card shadow="never">
              <template #header>
                <div class="chart-header">
                  <span class="rt-chart-title">子技能平均分（16 项）</span>
                  <span class="chart-hint">灰色条形为样本不足（少于 2 场）</span>
                </div>
              </template>
              <ChartPanel v-if="subSkillOption" :option="subSkillOption" height="440px" />
              <el-empty v-else description="暂无子技能数据" :image-size="60" />
            </el-card>
          </el-col>
        </el-row>

        <el-row :gutter="16" class="chart-row">
          <el-col :xs="24" :md="12">
            <el-card shadow="never">
              <template #header>
                <div class="chart-header">
                  <span class="rt-chart-title">总分分数段分布</span>
                  <span class="chart-hint">单位：场</span>
                </div>
              </template>
              <ChartPanel v-if="distributionOption" :option="distributionOption" height="280px" />
              <el-empty v-else description="暂无评分数据" :image-size="60" />
            </el-card>
          </el-col>
          <el-col :xs="24" :md="12">
            <el-card shadow="never">
              <template #header>
                <div class="chart-header">
                  <span class="rt-chart-title">亲密度分布</span>
                  <span class="chart-hint">单位：位联系人</span>
                </div>
              </template>
              <ChartPanel v-if="intimacyOption" :option="intimacyOption" height="280px" />
              <el-empty v-else description="暂无联系人亲密度数据" :image-size="60" />
            </el-card>
          </el-col>
        </el-row>
      </template>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import { fetchDashboardOverview } from '@/api/dashboard'
import type { DashboardOverview } from '@/types/dashboard'
import { DIMENSION_LABELS } from '@/types/conversations'
import { formatDate, formatDateTime } from '@/utils/format'
import ChartPanel from '@/components/ChartPanel.vue'
import StatCard from '@/components/StatCard.vue'

interface StatCardItem {
  label: string
  value: number | string
  suffix?: string
  hint?: string
  tone?: string
  icon?: string
}

const overview = ref<DashboardOverview | null>(null)
const loading = ref(false)
const loadError = ref(false)

/** 五维 → 糖果色（与小程序关系四色同族） */
const DIMENSION_COLORS: Record<string, string> = {
  clarity: '#3B9EFF',
  logicality: '#A78BFA',
  empathy_listening: '#FF7EB3',
  interactivity: '#FFAB40',
  relaxation: '#2ECFA0'
}

/** 分数段柱状轮换色 */
const CANDY_PALETTE = ['#FF7EB3', '#FFAB40', '#3B9EFF', '#A78BFA', '#2ECFA0']

async function loadOverview() {
  loading.value = true
  loadError.value = false
  try {
    overview.value = await fetchDashboardOverview()
  } catch {
    // http 拦截器已统一提示
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function formatAvg(value: number | null | undefined): string {
  const n = Number(value ?? 0)
  if (!Number.isFinite(n)) return '0.0'
  return n.toFixed(1)
}

const statCards = computed<StatCardItem[]>(() => {
  const data = overview.value
  const counts = data?.counts
  const growth = data?.growth
  return [
    {
      label: '会话总数',
      value: counts?.conversationsTotal ?? 0,
      hint: `情景模拟 ${counts?.originSimulation ?? 0} · 线下复盘 ${counts?.originOffline ?? 0}`,
      tone: 'primary',
      icon: '💬'
    },
    { label: '已评分', value: counts?.conversationsScored ?? 0, tone: 'success', icon: '✅' },
    { label: '未评分', value: counts?.conversationsUnscored ?? 0, tone: 'warning', icon: '⏳' },
    { label: '联系人', value: counts?.contactsTotal ?? 0, tone: 'info', icon: '🌟' },
    { label: '虚拟人物', value: counts?.virtualCharactersTotal ?? 0, tone: 'primary', icon: '🎭' },
    { label: '预警数', value: counts?.warningsTotal ?? 0, tone: 'danger', icon: '⚠️' },
    {
      label: '连续训练天数',
      value: growth?.streakDays ?? 0,
      suffix: '天',
      hint: `历史最长连续 ${growth?.bestStreak ?? 0} 天`,
      tone: 'success',
      icon: '🔥'
    },
    { label: '徽章数', value: growth?.badgesCount ?? 0, tone: 'warning', icon: '🏅' }
  ]
})

const radarOption = computed<EChartsOption | null>(() => {
  const dims = overview.value?.score.dimensionAvgs
  if (!dims) return null
  const value = [
    Number(dims.clarity ?? 0),
    Number(dims.logicality ?? 0),
    Number(dims.empathyListening ?? 0),
    Number(dims.interactivity ?? 0),
    Number(dims.relaxation ?? 0)
  ]
  return {
    tooltip: { trigger: 'item' },
    radar: {
      center: ['50%', '54%'],
      // 半径预留左右五字标签空间，避免窄卡片裁切（原 64% 会溢出）
      radius: '52%',
      splitNumber: 5,
      indicator: [
        { name: DIMENSION_LABELS.clarity, max: 100 },
        { name: DIMENSION_LABELS.logicality, max: 100 },
        { name: DIMENSION_LABELS.empathyListening, max: 100 },
        { name: DIMENSION_LABELS.interactivity, max: 100 },
        { name: DIMENSION_LABELS.relaxation, max: 100 }
      ],
      axisName: { color: '#5C6B7A', fontSize: 11 },
      splitArea: { areaStyle: { color: ['#FAFCFF', '#F3F9FF'] } },
      splitLine: { lineStyle: { color: '#E8ECF4' } },
      axisLine: { lineStyle: { color: '#E8ECF4' } }
    },
    series: [
      {
        type: 'radar',
        name: '五维平均分',
        symbolSize: 5,
        data: [{ value, name: '五维平均分' }],
        areaStyle: { opacity: 0.22, color: '#3B9EFF' },
        lineStyle: { width: 2.5, color: '#3B9EFF' },
        itemStyle: { color: '#3B9EFF', borderColor: '#fff', borderWidth: 1.5 }
      }
    ]
  }
})

const trendOption = computed<EChartsOption | null>(() => {
  const trend = overview.value?.score.trend ?? []
  if (!trend.length) return null
  return {
    tooltip: {
      trigger: 'axis',
      formatter: (params: unknown) => {
        const first = (Array.isArray(params) ? params[0] : params) as
          | { dataIndex?: number }
          | undefined
        const index = first?.dataIndex
        const item = index === undefined ? undefined : trend[index]
        if (!item) return ''
        return [
          `<div style="font-weight:600">${formatDateTime(item.createdAt)}</div>`,
          `主题：${item.theme || '—'}`,
          `总分：${item.score} 分`
        ].join('<br/>')
      }
    },
    grid: { left: 44, right: 24, top: 24, bottom: 58 },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: trend.map((item) => formatDate(item.createdAt).slice(5)),
      axisLabel: { color: '#5C6B7A', rotate: trend.length > 8 ? 40 : 0 },
      axisLine: { lineStyle: { color: '#E8ECF4' } },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: 100,
      splitLine: { lineStyle: { color: '#F0F4FA' } },
      axisLabel: { color: '#5C6B7A' }
    },
    series: [
      {
        type: 'line',
        name: '总分',
        smooth: true,
        symbolSize: 7,
        data: trend.map((item) => item.score),
        lineStyle: { width: 3, color: '#3B9EFF' },
        itemStyle: { color: '#3B9EFF', borderColor: '#fff', borderWidth: 2 },
        areaStyle: { color: 'rgba(59,158,255,0.14)' }
      }
    ]
  }
})

const subSkillOption = computed<EChartsOption | null>(() => {
  const list = overview.value?.subSkills ?? []
  if (!list.length) return null
  // yAxis category 自下而上，反转后与后端 ALL 展示顺序（自上而下）一致
  const ordered = [...list].reverse()
  return {
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: unknown) => {
        const first = (Array.isArray(params) ? params[0] : params) as
          | { dataIndex?: number }
          | undefined
        const index = first?.dataIndex
        const item = index === undefined ? undefined : ordered[index]
        if (!item) return ''
        const scoreText = item.avg === null ? '样本不足' : `${Number(item.avg).toFixed(1)} 分`
        return [
          `<div style="font-weight:600">${item.cnName}</div>`,
          `均分：${scoreText}`,
          `样本：${item.sampleCount} 场`
        ].join('<br/>')
      }
    },
    grid: { left: 124, right: 90, top: 8, bottom: 16 },
    xAxis: {
      type: 'value',
      min: 0,
      max: 100,
      splitLine: { lineStyle: { color: '#F0F4FA' } },
      axisLabel: { color: '#8E9DAB' }
    },
    yAxis: {
      type: 'category',
      data: ordered.map((item) => item.cnName),
      axisLabel: { color: '#5C6B7A', fontSize: 11 },
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#E8ECF4' } }
    },
    series: [
      {
        type: 'bar',
        name: '子技能均分',
        barMaxWidth: 12,
        data: ordered.map((item) => ({
          value: item.avg === null ? 0 : Number(item.avg),
          itemStyle: {
            borderRadius: [0, 6, 6, 0],
            color: item.avg === null ? '#E8ECF4' : DIMENSION_COLORS[item.dimension] ?? '#3B9EFF'
          }
        })),
        label: {
          show: true,
          position: 'right',
          fontSize: 11,
          color: '#5C6B7A',
          formatter: (params: unknown) => {
            const index = (params as { dataIndex?: number })?.dataIndex
            const item = index === undefined ? undefined : ordered[index]
            if (!item) return ''
            return item.avg === null ? `样本不足(${item.sampleCount})` : Number(item.avg).toFixed(1)
          }
        }
      }
    ]
  }
})

const distributionOption = computed<EChartsOption | null>(() => {
  const distribution = overview.value?.score.distribution ?? []
  if (!distribution.length) return null
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 20, top: 32, bottom: 32 },
    xAxis: {
      type: 'category',
      data: distribution.map((item) => item.label),
      axisLabel: { color: '#5C6B7A' },
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#E8ECF4' } }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#F0F4FA' } },
      axisLabel: { color: '#5C6B7A' }
    },
    series: [
      {
        type: 'bar',
        name: '会话数',
        barMaxWidth: 40,
        data: distribution.map((item, index) => ({
          value: item.count,
          itemStyle: { color: CANDY_PALETTE[index % CANDY_PALETTE.length], borderRadius: [6, 6, 0, 0] }
        })),
        label: { show: true, position: 'top', color: '#5C6B7A', fontSize: 12 }
      }
    ]
  }
})

const intimacyOption = computed<EChartsOption | null>(() => {
  const distribution = overview.value?.intimacyDistribution ?? []
  if (!distribution.length) return null
  return {
    color: ['#FFAB40', '#3B9EFF', '#FF6B9D'],
    tooltip: { trigger: 'item', formatter: '{b}：{c} 位（{d}%）' },
    legend: { bottom: 0, icon: 'circle', textStyle: { color: '#5C6B7A' } },
    series: [
      {
        type: 'pie',
        name: '亲密度分布',
        radius: ['42%', '66%'],
        center: ['50%', '44%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { formatter: '{b}: {c}', color: '#5C6B7A', fontSize: 12 },
        data: distribution.map((item) => ({ name: item.label, value: item.count }))
      }
    ]
  }
})

onMounted(loadOverview)
</script>

<style scoped>
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 320px;
}
.stat-row .el-col {
  margin-bottom: 16px;
}
.chart-row .el-col {
  margin-bottom: 16px;
}
.chart-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.chart-hint {
  font-size: 12px;
  color: var(--rt-text-muted);
}
</style>
