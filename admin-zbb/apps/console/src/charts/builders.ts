import type { EChartsOption } from 'echarts';
import {
  DIMENSIONS,
  type AnalyticsDailyPoint,
  type AnalyticsRetention,
  type Bucket,
  type SubSkillStat,
} from '@admin-zbb/contracts';
import { DIM_COLORS, PALETTE } from '@/theme/palette';

const AXIS_LABEL = { color: PALETTE.muted, fontSize: 12 };

export interface RadarDimension {
  label: string;
  value: number | null;
}

/** 五维均分雷达（全网总览 / 单用户画像共用） */
export function radarOption(dims: RadarDimension[]): EChartsOption {
  return {
    tooltip: { trigger: 'item' },
    radar: {
      indicator: dims.map((d) => ({ name: `${d.label}\n${d.value ?? '-'}`, max: 100 })),
      radius: '58%',
      center: ['50%', '54%'],
      splitNumber: 4,
      axisName: { color: PALETTE.text, fontSize: 12, lineHeight: 15 },
      axisLine: { lineStyle: { color: PALETTE.axis } },
      splitLine: { lineStyle: { color: PALETTE.axis } },
      splitArea: { areaStyle: { color: ['transparent'] } },
    },
    series: [
      {
        type: 'radar',
        symbolSize: 5,
        data: [
          {
            value: dims.map((d) => d.value ?? 0),
            name: '五维均分',
            lineStyle: { color: PALETTE.primary, width: 2 },
            itemStyle: { color: PALETTE.primary },
            areaStyle: { color: 'rgba(79, 110, 247, 0.16)' },
          },
        ],
      },
    ],
  };
}

/** 通用计数桶柱状图（总分分布） */
export function bucketBarOption(buckets: Bucket[], color: string | string[] = PALETTE.primary): EChartsOption {
  const palette: string[] = Array.isArray(color) ? color : [color];
  return {
    grid: { top: 30, right: 14, bottom: 10, left: 8, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    xAxis: {
      type: 'category',
      data: buckets.map((b) => b.label),
      axisLine: { lineStyle: { color: PALETTE.axis } },
      axisTick: { show: false },
      axisLabel: AXIS_LABEL,
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: PALETTE.grid } },
      axisLabel: AXIS_LABEL,
    },
    series: [
      {
        type: 'bar',
        barWidth: 26,
        data: buckets.map((b, i) => ({
          value: b.count,
          itemStyle: {
            color: palette[i % palette.length],
            borderRadius: [6, 6, 0, 0],
          },
        })),
        label: { show: true, position: 'top', color: PALETTE.text, fontSize: 12 },
      },
    ],
  };
}

/** 16 项子技能均分横向柱（颜色 = 所属五维） */
export function subSkillOption(subSkills: SubSkillStat[]): EChartsOption {
  const sorted = [...subSkills].sort((a, b) => (a.avg ?? 0) - (b.avg ?? 0));
  return {
    grid: { top: 6, right: 44, bottom: 6, left: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params;
        const item = sorted[p.dataIndex];
        if (!item) {
          return '';
        }
        const dim = DIMENSIONS.find((d) => d.key === item.dimension)?.label ?? item.dimension;
        return `${item.cnName}（${dim}）<br/>均分：${item.avg ?? '-'} · 样本：${item.sampleCount}`;
      },
    },
    xAxis: {
      type: 'value',
      min: 0,
      max: 100,
      splitLine: { lineStyle: { color: PALETTE.grid } },
      axisLabel: AXIS_LABEL,
    },
    yAxis: {
      type: 'category',
      data: sorted.map((s) => s.cnName),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: PALETTE.text, fontSize: 12 },
    },
    series: [
      {
        type: 'bar',
        barWidth: 9,
        data: sorted.map((s) => ({
          value: s.avg ?? 0,
          itemStyle: { color: DIM_COLORS[s.dimension] ?? PALETTE.primary, borderRadius: [0, 5, 5, 0] },
        })),
        label: {
          show: true,
          position: 'right',
          color: PALETTE.text,
          fontSize: 11,
          formatter: (p: any) => (p.dataIndex >= 0 && sorted[p.dataIndex]?.avg === null ? '-' : `${p.value}`),
        },
      },
    ],
  };
}

export interface ScorePoint {
  theme: string;
  score: number;
  createdAt: string | null;
}

/** 评分趋势折线（最近 N 场已评分会话） */
export function scoreTrendOption(points: ScorePoint[]): EChartsOption {
  return {
    grid: { top: 20, right: 18, bottom: 8, left: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params;
        const item = points[p.dataIndex];
        if (!item) {
          return '';
        }
        return `${item.createdAt ? item.createdAt.slice(0, 10) : ''} ${item.theme}<br/>总分 ${item.score}`;
      },
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: points.map((_, i) => `#${i + 1}`),
      axisLine: { lineStyle: { color: PALETTE.axis } },
      axisTick: { show: false },
      axisLabel: { color: PALETTE.muted, fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: 100,
      splitLine: { lineStyle: { color: PALETTE.grid } },
      axisLabel: AXIS_LABEL,
    },
    series: [
      {
        name: '总分',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: points.map((p) => p.score),
        lineStyle: { width: 2.2, color: PALETTE.primary },
        itemStyle: { color: PALETTE.primary },
        areaStyle: { color: 'rgba(79, 110, 247, 0.12)' },
      },
    ],
  };
}

/* ───────────────────────── 运营分析 ───────────────────────── */

/** 活跃趋势：日活跃 / 训练活跃折线 + 每日新注册柱（同一 y 轴，人数口径）。 */
export function activityTrendOption(daily: AnalyticsDailyPoint[]): EChartsOption {
  const label = (date: string) => date.slice(5);
  return {
    grid: { top: 42, right: 18, bottom: 8, left: 8, containLabel: true },
    legend: {
      top: 6,
      right: 8,
      itemWidth: 12,
      itemHeight: 8,
      textStyle: { color: PALETTE.text, fontSize: 12 },
      data: ['活跃用户', '训练用户', '新注册'],
    },
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const list = Array.isArray(params) ? params : [params];
        const item = daily[list[0]?.dataIndex];
        if (!item) {
          return '';
        }
        return [
          `<b>${item.date}</b>`,
          `活跃用户（任一行为）：${item.activeUsers} 人`,
          `训练用户（完成评分）：${item.trainingUsers} 人`,
          `新注册：${item.newUsers} 人`,
        ].join('<br/>');
      },
    },
    xAxis: {
      type: 'category',
      boundaryGap: true,
      data: daily.map((d) => label(d.date)),
      axisLine: { lineStyle: { color: PALETTE.axis } },
      axisTick: { show: false },
      axisLabel: { ...AXIS_LABEL, fontSize: 11 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: PALETTE.grid } },
      axisLabel: AXIS_LABEL,
    },
    series: [
      {
        name: '新注册',
        type: 'bar',
        barWidth: '38%',
        data: daily.map((d) => d.newUsers),
        itemStyle: { color: PALETTE.amber, opacity: 0.45, borderRadius: [4, 4, 0, 0] },
      },
      {
        name: '活跃用户',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: daily.map((d) => d.activeUsers),
        lineStyle: { width: 2.2, color: PALETTE.primary },
        itemStyle: { color: PALETTE.primary },
        areaStyle: { color: 'rgba(79, 110, 247, 0.10)' },
      },
      {
        name: '训练用户',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: daily.map((d) => d.trainingUsers),
        lineStyle: { width: 2.2, color: PALETTE.teal },
        itemStyle: { color: PALETTE.teal },
      },
    ],
  };
}

/** 注册周 Cohort 留存热力：x=注册后第几周，y=注册周（新→旧），值=当周训练留存率。 */
export function retentionHeatmapOption(retention: AnalyticsRetention): EChartsOption {
  // 只画有注册用户的队列，避免空行占位
  const cohorts = [...retention.cohorts].filter((c) => c.registered > 0).reverse();
  const maxOffset = cohorts.reduce((acc, c) => Math.max(acc, ...c.cells.map((cell) => cell.offset)), 0);
  const offsets = Array.from({ length: maxOffset + 1 }, (_, i) => i);

  const data: any[] = [];
  cohorts.forEach((cohort, y) => {
    const byOffset = new Map(cohort.cells.map((cell) => [cell.offset, cell]));
    offsets.forEach((offset) => {
      const cell = byOffset.get(offset);
      if (!cell) {
        return;
      }
      const pct = cell.rate === null ? null : Math.round(cell.rate * 1000) / 10;
      data.push({
        value: [offset, y, pct],
        active: cell.active,
        registered: cohort.registered,
        cohortWeek: cohort.week,
        offset,
        label: { color: pct !== null && pct >= 60 ? '#FFFFFF' : PALETTE.text },
        itemStyle: pct === null ? { color: '#F5F7FB' } : undefined,
      });
    });
  });

  return {
    grid: { top: 12, right: 16, bottom: 46, left: 8, containLabel: true },
    tooltip: {
      formatter: (p: any) => {
        const d = p.data;
        if (!d) {
          return '';
        }
        const rate = d.value[2] === null ? '—' : `${d.value[2]}%`;
        return [
          `<b>${d.cohortWeek} 注册周</b>`,
          `注册 ${d.registered} 人 · W${d.offset}`,
          `当周训练 ${d.active} 人 · 留存 ${rate}`,
        ].join('<br/>');
      },
    },
    xAxis: {
      type: 'category',
      data: offsets.map((o) => `W${o}`),
      splitArea: { show: false },
      axisLine: { lineStyle: { color: PALETTE.axis } },
      axisTick: { show: false },
      axisLabel: AXIS_LABEL,
    },
    yAxis: {
      type: 'category',
      data: cohorts.map((c) => `${c.week.slice(5)} · ${c.registered}人`),
      splitArea: { show: false },
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { ...AXIS_LABEL, fontSize: 11 },
    },
    visualMap: {
      min: 0,
      max: 100,
      calculable: false,
      orient: 'horizontal',
      left: 'center',
      bottom: 4,
      precision: 0,
      text: ['100%', '0%'],
      textStyle: { color: PALETTE.muted, fontSize: 11 },
      inRange: { color: ['#EEF1F7', '#C7D2FE', PALETTE.primary] },
    },
    series: [
      {
        type: 'heatmap',
        data,
        label: {
          show: true,
          fontSize: 11,
          formatter: (p: any) =>
            p.data.value[2] === null ? '—' : `${Math.round(p.data.value[2])}%`,
          color: PALETTE.text,
        },
        itemStyle: {
          borderColor: '#FFFFFF',
          borderWidth: 2,
          borderRadius: 4,
        },
        emphasis: {
          itemStyle: { borderColor: PALETTE.text, borderWidth: 1 },
        },
      },
    ],
  };
}
