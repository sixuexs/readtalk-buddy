<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { Refresh } from '@element-plus/icons-vue';
import type {
  AnalyticsContent,
  AnalyticsContentItem,
  AnalyticsFunnel,
  AnalyticsOverview,
  AnalyticsRetention,
  AnalyticsRetentionCell,
} from '@admin-zbb/contracts';
import { analyticsApi } from '@/api/analytics';
import { ApiError } from '@/api/http';
import ChartBox from '@/components/ChartBox.vue';
import StatCard from '@/components/StatCard.vue';
import { activityTrendOption, retentionHeatmapOption } from '@/charts/builders';
import { fmtNum, fmtPct } from '@/utils/format';

/** 样本量低于该阈值时在页面上明示“样本不足，仅供参考”。 */
const SMALL_SAMPLE = 10;
const FUNNEL_COLORS = ['#4F6EF7', '#6E86F9', '#12B5A5', '#F59E0B', '#EF7C6B'];

const loading = ref(false);
const error = ref('');

const days = ref(30);
const weeks = ref(8);

const overview = ref<AnalyticsOverview | null>(null);
const funnel = ref<AnalyticsFunnel | null>(null);
const retention = ref<AnalyticsRetention | null>(null);
const content = ref<AnalyticsContent | null>(null);

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    const [ov, fn, rt, ct] = await Promise.all([
      analyticsApi.overview(days.value),
      analyticsApi.funnel(days.value),
      analyticsApi.retention(weeks.value),
      analyticsApi.content(days.value),
    ]);
    overview.value = ov;
    funnel.value = fn;
    retention.value = rt;
    content.value = ct;
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '加载活跃分析失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});

/* ───────────── 统计卡片 ───────────── */

type Accent = 'blue' | 'teal' | 'purple' | 'amber' | 'coral';

const statCards = computed(() => {
  const s = overview.value?.summary;
  if (!s) {
    return [];
  }
  return [
    {
      label: '注册用户',
      value: s.totalUsers,
      hint: `启用 ${s.enabledUsers} · 停用 ${s.totalUsers - s.enabledUsers}`,
      accent: 'blue' as Accent,
    },
    {
      label: `新注册（${days.value} 天）`,
      value: s.newUsers,
      hint: `窗口内新增账号`,
      accent: 'teal' as Accent,
    },
    {
      label: '活跃用户（今日）',
      value: s.active.today,
      hint: `任一行为 · 近 7 日 ${s.active.last7Days} · 近 30 日 ${s.active.last30Days}`,
      accent: 'purple' as Accent,
    },
    {
      label: '训练用户（今日）',
      value: s.training.today,
      hint: `完成评分 · 近 7 日 ${s.training.last7Days} · 近 30 日 ${s.training.last30Days}`,
      accent: 'amber' as Accent,
    },
    {
      label: `训练场次（${days.value} 天）`,
      value: s.sessionsTotal,
      hint: `已评分 ${s.sessionsScored} · 未评分 ${s.sessionsTotal - s.sessionsScored}`,
      accent: 'blue' as Accent,
    },
    {
      label: '场均分（窗口内）',
      value: s.sessionsScored > 0 ? fmtNum(s.overallAvgScore) : '—',
      hint: `已评分 ${s.sessionsScored} 场`,
      accent: 'coral' as Accent,
    },
  ];
});

/* ───────────── 活跃趋势 ───────────── */

const trendOpt = computed(() => activityTrendOption(overview.value?.daily ?? []));

/* ───────────── 激活漏斗 ───────────── */

function funnelBarWidth(count: number, base: number): string {
  if (base <= 0 || count <= 0) {
    return '0%';
  }
  return `${Math.max(2, (count / base) * 100).toFixed(1)}%`;
}

const funnelBase = computed(() => funnel.value?.steps[0]?.count ?? 0);

const funnelNote = computed(() => {
  const f = funnel.value;
  if (!f) {
    return '';
  }
  if (f.cohortSize === 0) {
    return '所选窗口内没有新注册用户，暂无可分析的激活样本。';
  }
  if (f.cohortSize < SMALL_SAMPLE) {
    return `样本不足：窗口内仅 ${f.cohortSize} 位新注册用户，转化率波动大，仅供参考。`;
  }
  return '';
});

/* ───────────── 留存热力 ───────────── */

const retentionOpt = computed(() =>
  retention.value
    ? retentionHeatmapOption(retention.value)
    : retentionHeatmapOption({ weeks: 0, cohorts: [] }),
);

const retentionRegisteredTotal = computed(() =>
  (retention.value?.cohorts ?? []).reduce((sum, c) => sum + c.registered, 0),
);

const retentionNote = computed(() => {
  const r = retention.value;
  if (!r) {
    return '';
  }
  if (retentionRegisteredTotal.value === 0) {
    return `近 ${r.weeks} 周没有新注册用户，留存矩阵为空。`;
  }
  if (retentionRegisteredTotal.value < SMALL_SAMPLE) {
    return `样本不足：近 ${r.weeks} 周仅 ${retentionRegisteredTotal.value} 位新注册用户，留存率仅供参考。`;
  }
  return '';
});

/** 取出某偏移周的格子（无该周数据返回 null）。 */
function cellAt(cohortIndex: number, offset: number): AnalyticsRetentionCell | null {
  const cohort = retention.value?.cohorts[cohortIndex];
  return cohort?.cells.find((c) => c.offset === offset) ?? null;
}

const retentionLatest = computed(() => {
  const cohorts = retention.value?.cohorts ?? [];
  const withUsers = [...cohorts].reverse().filter((c) => c.registered > 0);
  if (withUsers.length === 0) {
    return null;
  }
  // 优先展示已观察到 W1 的最近队列；若都还没到 W1（如全部是本周注册），退回最近队列并标注待观察
  const observed = withUsers.find((c) => c.cells.some((cell) => cell.offset === 1));
  const picked = observed ?? withUsers[0];
  const index = cohorts.indexOf(picked);
  return {
    week: picked.week,
    registered: picked.registered,
    observed: Boolean(observed),
    w1: cellAt(index, 1),
    w2: cellAt(index, 2),
  };
});

/* ───────────── 内容表现 ───────────── */

const contentEligibleTotal = computed(() =>
  (content.value?.themes ?? []).reduce((sum, i) => sum + i.eligibleSessions, 0),
);

const contentNote = computed(() => {
  const c = content.value;
  if (!c) {
    return '';
  }
  if (c.themes.length === 0) {
    return `窗口内没有训练场次。`;
  }
  if (contentEligibleTotal.value === 0) {
    return '当前窗口内还没有已过 7 日观察窗的场次，7 日回访率暂无法计算（显示为 —）。';
  }
  if (contentEligibleTotal.value < SMALL_SAMPLE) {
    return `样本不足：已过 7 日观察窗的场次仅 ${contentEligibleTotal.value} 场，回访率仅供参考。`;
  }
  return '';
});

const contentTables = computed<{ key: string; title: string; sub: string; rows: AnalyticsContentItem[] }[]>(
  () => {
    const c = content.value;
    if (!c) {
      return [];
    }
    return [
      { key: 'theme', title: '按训练主题', sub: '情景模拟 / 线下记录的主题维度', rows: c.themes },
      { key: 'personality', title: '按虚拟人物性格', sub: '训练对象的性格维度', rows: c.personalities },
    ];
  },
);
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>活跃分析</h2>
      </div>
      <div class="page-actions">
        <el-select v-model="days" style="width: 120px" @change="load">
          <el-option :value="7" label="近 7 天" />
          <el-option :value="14" label="近 14 天" />
          <el-option :value="30" label="近 30 天" />
          <el-option :value="90" label="近 90 天" />
        </el-select>
        <el-button :loading="loading" @click="load">
          <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <template v-if="overview && funnel && retention && content">
      <div v-loading="loading" class="stat-grid">
        <StatCard
          v-for="card in statCards"
          :key="card.label"
          :label="card.label"
          :value="card.value"
          :hint="card.hint"
          :accent="card.accent"
        />
      </div>

      <div class="chart-grid">
        <ChartBox
          class="span-12"
          title="活跃趋势"
          :subtitle="`近 ${overview.days} 天 · 日活跃（任一行为）/ 训练用户（完成评分）/ 新注册人数`"
          :option="trendOpt"
          :height="296"
        />

        <section class="panel span-5">
          <header class="panel-head">
            <div>
              <h3 class="panel-title">新用户激活漏斗</h3>
              <p class="panel-sub">
                近 {{ funnel.days }} 天注册的 {{ funnel.cohortSize }} 位用户 · 按注册后行为逐步转化
              </p>
            </div>
          </header>
          <div class="funnel-list">
            <div v-for="(step, i) in funnel.steps" :key="step.key" class="funnel-row">
              <div class="funnel-row-head">
                <span class="funnel-step">{{ i + 1 }}. {{ step.label }}</span>
                <span class="funnel-count">{{ step.count }} 人</span>
              </div>
              <div class="funnel-track">
                <div
                  class="funnel-fill"
                  :style="{
                    width: funnelBarWidth(step.count, funnelBase),
                    background: FUNNEL_COLORS[i % FUNNEL_COLORS.length],
                  }"
                />
              </div>
              <div class="funnel-meta">
                占注册 {{ fmtPct(step.rate, 1) }}
                <template v-if="step.stepRate !== null"> · 较上一步 {{ fmtPct(step.stepRate, 1) }}</template>
              </div>
            </div>
          </div>
          <p v-if="funnelNote" class="muted-tip sample-note">{{ funnelNote }}</p>
          <p class="muted-tip sample-note">
            口径：开始首场 = 有开启训练事件；获得评分 = 有已评分训练；次周仍训练 = 注册后第 7~14 天内完成过评分训练。
          </p>
        </section>

        <div class="span-7 funnel-side">
          <ChartBox
            title="注册周留存热力"
            :subtitle="`近 ${retention.weeks} 周注册队列 · 每格 = 该周内完成 ≥1 场已评分训练的用户占比`"
            :option="retentionOpt"
            :height="316"
          >
            <template #extra>
              <el-select v-model="weeks" size="small" style="width: 96px" @change="load">
                <el-option :value="4" label="近 4 周" />
                <el-option :value="8" label="近 8 周" />
                <el-option :value="12" label="近 12 周" />
              </el-select>
            </template>
          </ChartBox>
          <div v-if="retentionLatest" class="retention-foot">
            <template v-if="retentionLatest.observed">
              <span>
                最近已观察到次周的队列 <b class="mono">{{ retentionLatest.week }}</b>（{{ retentionLatest.registered }} 人）：
                W1 留存 {{ fmtPct(retentionLatest.w1?.rate ?? null, 0) }} · W2 留存
                {{ fmtPct(retentionLatest.w2?.rate ?? null, 0) }}
              </span>
              <span v-if="!retentionLatest.w2" class="muted-tip">W2 尚未到期</span>
            </template>
            <span v-else>
              最近注册周 <b class="mono">{{ retentionLatest.week }}</b>（{{ retentionLatest.registered }} 人）注册未满一周，W1 留存待观察
            </span>
          </div>
          <p v-if="retentionNote" class="muted-tip sample-note">{{ retentionNote }}</p>
        </div>

        <section class="panel span-12">
          <header class="panel-head">
            <div>
              <h3 class="panel-title">内容表现与 7 日回访</h3>
              <p class="panel-sub">
                近 {{ content.days }} 天 · 场均分 = 该主题 / 性格下已评分会话的总分均值；7 日回访率仅统计已过 7 日观察窗的场次
              </p>
            </div>
          </header>
          <p v-if="contentNote" class="muted-tip sample-note">{{ contentNote }}</p>
          <div class="content-tables">
            <div v-for="table in contentTables" :key="table.key" class="content-table-block">
              <div class="content-table-title">
                {{ table.title }}
                <span class="muted-tip">{{ table.sub }}</span>
              </div>
              <el-table :data="table.rows" row-key="name" size="small" stripe>
                <el-table-column prop="name" label="名称" min-width="140" />
                <el-table-column label="场次" width="80" align="right">
                  <template #default="scope"><span class="mono">{{ scope.row.sessions }}</span></template>
                </el-table-column>
                <el-table-column label="已评分" width="86" align="right">
                  <template #default="scope"><span class="mono">{{ scope.row.scored }}</span></template>
                </el-table-column>
                <el-table-column label="场均分" width="90" align="right">
                  <template #default="scope">
                    <span class="mono">{{ scope.row.scored > 0 ? fmtNum(scope.row.avgScore) : '—' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="观察窗场次" width="110" align="right">
                  <template #default="scope"><span class="mono">{{ scope.row.eligibleSessions }}</span></template>
                </el-table-column>
                <el-table-column label="7 日回访" width="110" align="right">
                  <template #default="scope">
                    <span class="mono">
                      {{ scope.row.eligibleSessions > 0 ? `${scope.row.followedSessions} / ${scope.row.eligibleSessions}` : '—' }}
                    </span>
                  </template>
                </el-table-column>
                <el-table-column label="7 日回访率" width="110" align="right">
                  <template #default="scope">
                    <span class="mono">{{ fmtPct(scope.row.followup7dRate, 1) }}</span>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </section>
      </div>
    </template>
    <el-skeleton v-else-if="loading" :rows="10" animated />
  </div>
</template>
