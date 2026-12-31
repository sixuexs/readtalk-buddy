<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { Refresh } from '@element-plus/icons-vue';
import { DIMENSIONS, DIMENSION_FIELD, type DashboardOverview } from '@admin-zbb/contracts';
import { dashboardApi } from '@/api/dashboard';
import { ApiError } from '@/api/http';
import ChartBox from '@/components/ChartBox.vue';
import StatCard from '@/components/StatCard.vue';
import {
  bucketBarOption,
  radarOption,
  scoreTrendOption,
  subSkillOption,
} from '@/charts/builders';
import { fmtNum } from '@/utils/format';

const loading = ref(false);
const error = ref('');
const data = ref<DashboardOverview | null>(null);

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    data.value = await dashboardApi.overview();
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '加载总览失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});

const radarOpt = computed(() => {
  const avgs = data.value?.score.dimensionAvgs;
  return radarOption(
    DIMENSIONS.map((d) => ({
      label: d.label,
      value: avgs ? (avgs[DIMENSION_FIELD[d.key]] ?? null) : null,
    })),
  );
});
const distributionOpt = computed(() => bucketBarOption(data.value?.score.distribution ?? []));
const subSkillOpt = computed(() => subSkillOption(data.value?.subSkills ?? []));
const trendOpt = computed(() => scoreTrendOption(data.value?.score.trend ?? []));

type Accent = 'blue' | 'teal' | 'purple' | 'amber' | 'coral';

const statCards = computed(() => {
  const d = data.value;
  if (!d) {
    return [];
  }
  const c = d.counts;
  const scoredRate = c.conversationsTotal > 0 ? Math.round((c.conversationsScored / c.conversationsTotal) * 100) : 0;
  return [
    {
      label: '注册用户',
      value: c.usersTotal,
      hint: `启用 ${c.usersEnabled} · 停用 ${c.usersTotal - c.usersEnabled}`,
      accent: 'blue' as Accent,
    },
    {
      label: '会话总数',
      value: c.conversationsTotal,
      hint: `模拟 ${c.originSimulation} · 线下 ${c.originOffline}`,
      accent: 'teal' as Accent,
    },
    {
      label: '已评分',
      value: c.conversationsScored,
      hint: `评分率 ${scoredRate}% · 未评分 ${c.conversationsUnscored}`,
      accent: 'purple' as Accent,
    },
    {
      label: '整体均分',
      value: c.conversationsScored > 0 ? fmtNum(d.score.overallAvg) : '—',
      hint: '已评分会话总分均值',
      accent: 'amber' as Accent,
    },
    {
      label: '虚拟人物',
      value: c.virtualCharactersTotal,
      hint: '内容配置可维护',
      accent: 'blue' as Accent,
    },
  ];
});
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>平台总览</h2>
      </div>
      <div class="page-actions">
        <el-button :loading="loading" @click="load">
          <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <template v-if="data">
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
        <ChartBox class="span-6" title="五维均分" subtitle="全部已评分会话 · 0-100" :option="radarOpt" :height="252" />
        <ChartBox class="span-6" title="总分分布" subtitle="已评分会话总分段" :option="distributionOpt" :height="252" />

        <ChartBox
          class="span-7"
          title="16 项子技能均分"
          subtitle="跨用户画像聚合 · 颜色 = 所属五维 · 悬停查看样本数"
          :option="subSkillOpt"
          :height="340"
        />

        <div class="span-5" style="display: flex; flex-direction: column; gap: 16px">
          <ChartBox
            title="最近评分趋势"
            :subtitle="`最近 ${data.score.trend.length} 场已评分会话`"
            :option="trendOpt"
            :height="212"
          />
          <section class="panel">
            <header class="panel-head">
              <div>
                <h3 class="panel-title">成长概览</h3>
                <p class="panel-sub">全部用户画像聚合</p>
              </div>
            </header>
            <div class="metric-row">
              <div><span>当前连续天数合计</span><b>{{ data.growth.streakDays }} 天</b></div>
              <div><span>最佳连续</span><b>{{ data.growth.bestStreak }} 天</b></div>
              <div><span>徽章总数</span><b>{{ data.growth.badgesCount }} 枚</b></div>
            </div>
          </section>
        </div>
      </div>
    </template>
    <el-skeleton v-else-if="loading" :rows="8" animated />
  </div>
</template>
