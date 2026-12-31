<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { ArrowLeft, Refresh } from '@element-plus/icons-vue';
import {
  DIMENSIONS,
  SUB_SKILL_MAP,
  SUB_SKILLS,
  type DimensionKey,
  type SubSkillStat,
  type UserDetailResponse,
  type UserProfileDocument,
} from '@admin-zbb/contracts';
import { usersApi } from '@/api/users';
import { ApiError } from '@/api/http';
import ChartBox from '@/components/ChartBox.vue';
import { radarOption, scoreTrendOption, subSkillOption } from '@/charts/builders';
import { fmtNum, formatDate, formatTime, relativeDays } from '@/utils/format';

const route = useRoute();
const router = useRouter();

const userId = computed(() => String(route.params.id ?? ''));
const detail = ref<UserDetailResponse | null>(null);
const loading = ref(false);
const error = ref('');
const acting = ref(false);

const PROFILE_DIM_FIELD: Record<DimensionKey, keyof UserProfileDocument> = {
  clarity: 'avgClarity',
  logicality: 'avgLogicality',
  empathy_listening: 'avgEmpathyListening',
  interactivity: 'avgInteractivity',
  relaxation: 'avgRelaxation',
};

async function load(): Promise<void> {
  if (!userId.value) {
    return;
  }
  loading.value = true;
  error.value = '';
  try {
    detail.value = await usersApi.detail(userId.value);
  } catch (err) {
    detail.value = null;
    error.value = err instanceof ApiError ? err.message : '加载用户详情失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});
watch(userId, () => {
  void load();
});

const profile = computed<UserProfileDocument | null>(() => detail.value?.profile ?? null);

const radarOpt = computed(() => {
  const p = profile.value;
  return radarOption(
    DIMENSIONS.map((d) => ({
      label: d.label,
      value: p ? Number(p[PROFILE_DIM_FIELD[d.key]] ?? 0) : null,
    })),
  );
});

const subSkillStats = computed<SubSkillStat[]>(() => {
  const p = profile.value;
  if (!p) {
    return [];
  }
  return SUB_SKILLS.map((s) => ({
    key: s.key,
    cnName: s.cnName,
    dimension: s.dimension,
    avg: p.subSkillAverages?.[s.key] ?? null,
    sampleCount: p.subSkillSampleCount?.[s.key] ?? 0,
  }));
});

const subSkillOpt = computed(() => subSkillOption(subSkillStats.value));

const scoreHistoryOpt = computed(() => {
  const history = [...(profile.value?.scoreHistory ?? [])].sort(
    (a, b) => Date.parse(a.scoredAt ?? '') - Date.parse(b.scoredAt ?? ''),
  );
  return scoreTrendOption(
    history.map((h) => ({ theme: h.theme, score: h.score, createdAt: h.scoredAt })),
  );
});

const badges = computed(() => {
  const list = [...(profile.value?.badges ?? [])];
  return list
    .sort((a, b) => b.level - a.level || Date.parse(b.achievedAt ?? '') - Date.parse(a.achievedAt ?? ''))
    .map((b) => ({
      ...b,
      cnName: SUB_SKILL_MAP[b.subSkill]?.cnName ?? b.subSkill,
    }));
});

const weeklyGoals = computed(() => {
  const p = profile.value;
  const goals = p?.weeklyGoals ?? [];
  return goals.map((text, index) => ({
    text,
    done: Boolean(p?.weeklyGoalsStatus?.[index]),
  }));
});

function backToList(): void {
  void router.push('/users');
}

async function toggleEnabled(): Promise<void> {
  const user = detail.value?.user;
  if (!user) {
    return;
  }
  const next = !user.enabled;
  try {
    await ElMessageBox.confirm(
      next
        ? `确定启用用户「${user.nickname || user.username}」吗？`
        : `确定停用用户「${user.nickname || user.username}」吗？停用后其登录状态将立即失效。`,
      next ? '启用用户' : '停用用户',
      { type: next ? 'info' : 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  acting.value = true;
  try {
    await (next ? usersApi.enable(user.id) : usersApi.disable(user.id));
    ElMessage.success(next ? '已启用' : '已停用');
    await load();
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '操作失败');
  } finally {
    acting.value = false;
  }
}
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <div class="breadcrumb">
          <el-button link type="primary" size="small" @click="backToList">
            <el-icon style="margin-right: 2px"><ArrowLeft /></el-icon>用户
          </el-button>
          <span>/</span>
          <span>用户详情</span>
        </div>
        <h2>{{ detail ? `用户 · ${detail.user.nickname || detail.user.username}` : '用户详情' }}</h2>
      </div>
      <div v-if="detail" class="page-actions">
        <el-button :loading="loading" @click="load">
          <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
        <el-button :type="detail.user.enabled ? 'danger' : 'success'" plain :loading="acting" @click="toggleEnabled">
          {{ detail.user.enabled ? '停用账号' : '启用账号' }}
        </el-button>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
    <el-skeleton v-if="loading && !detail" :rows="10" animated />

    <template v-if="detail">
      <section class="panel">
        <div class="profile-head">
          <div class="profile-avatar profile-avatar-lg">
            {{ detail.user.avatar || (detail.user.nickname || detail.user.username).slice(0, 1) }}
          </div>
          <div class="profile-main">
            <div class="profile-name-row">
              <strong>{{ detail.user.nickname || detail.user.username }}</strong>
              <span class="mono profile-id">{{ detail.user.username }} · ID {{ detail.user.id }}</span>
              <el-tag :type="detail.user.enabled ? 'success' : 'danger'" size="small" effect="light">
                {{ detail.user.enabled ? '已启用' : '已停用' }}
              </el-tag>
            </div>
            <p class="profile-bio">
              {{ profile?.biography || '暂无个人简介' }}
            </p>
            <div v-if="profile?.interests?.length" class="tag-row">
              <span v-for="i in profile.interests" :key="i" class="soft-tag">{{ i }}</span>
            </div>
          </div>
        </div>
        <div class="meta-grid meta-grid-6">
          <div><span>注册时间</span><b>{{ formatDate(detail.user.createdAt) }}</b></div>
          <div><span>最近登录</span><b>{{ relativeDays(detail.user.lastLoginAt) }}</b></div>
          <div><span>会话总数</span><b>{{ detail.user.conversationsTotal }} 场</b></div>
          <div><span>已评分</span><b>{{ detail.user.conversationsScored }} 场</b></div>
          <div><span>综合分</span><b>{{ fmtNum(detail.user.overallScore) }}</b></div>
        </div>
      </section>

      <template v-if="profile">
        <div class="detail-two-col">
          <section class="panel">
            <header class="panel-head">
              <div>
                <h3 class="panel-title">个人画像</h3>
                <p class="panel-sub">最近更新 {{ formatTime(profile.lastUpdated) }}</p>
              </div>
            </header>
            <div class="metric-row">
              <div><span>连续训练</span><b>{{ profile.streakDays }} 天</b></div>
              <div><span>最佳连续</span><b>{{ profile.bestStreak }} 天</b></div>
              <div><span>徽章</span><b>{{ badges.length }} 枚</b></div>
              <div><span>最近活跃</span><b>{{ profile.lastActiveDate || '—' }}</b></div>
            </div>
            <p v-if="profile.assessment" class="profile-bio" style="margin-top: 12px">{{ profile.assessment }}</p>
            <div v-if="profile.topStrengths?.length" class="tag-row" style="margin-top: 10px">
              <span v-for="s in profile.topStrengths" :key="s" class="soft-tag">{{ s }}</span>
            </div>
          </section>

          <section class="panel">
            <header class="panel-head">
              <div>
                <h3 class="panel-title">周目标与提升计划</h3>
                <p class="panel-sub">来自画像文档</p>
              </div>
            </header>
            <ul v-if="weeklyGoals.length" class="rule-list">
              <li v-for="(g, i) in weeklyGoals" :key="i">
                <el-tag :type="g.done ? 'success' : 'info'" size="small" effect="light">
                  {{ g.done ? '已完成' : '未完成' }}
                </el-tag>
                <span style="margin-left: 6px">{{ g.text }}</span>
              </li>
            </ul>
            <p v-else class="muted-tip">暂无周目标</p>
            <p v-if="profile.improvementPlan" class="profile-bio" style="margin-top: 10px">
              {{ profile.improvementPlan }}
            </p>
          </section>
        </div>

        <div class="chart-grid">
          <ChartBox class="span-4" title="五维均分" :subtitle="`画像综合分 ${profile.overallScore ?? '—'}`" :option="radarOpt" :height="260" />
          <ChartBox
            class="span-8"
            title="评分记录"
            :subtitle="`共 ${profile.scoreHistory?.length ?? 0} 条历史评分`"
            :option="scoreHistoryOpt"
            :height="260"
          />
          <ChartBox
            class="span-12"
            title="16 项子技能均分"
            subtitle="近 10 场含分均值 · 颜色 = 所属五维 · 悬停查看样本数"
            :option="subSkillOpt"
            :height="330"
          />
        </div>

        <section v-if="badges.length" class="panel table-panel">
          <header class="panel-head" style="padding: 8px 12px 4px">
            <div>
              <h3 class="panel-title">子技能徽章</h3>
              <p class="panel-sub">共 {{ badges.length }} 枚</p>
            </div>
          </header>
          <el-table :data="badges" row-key="subSkill" stripe size="small">
            <el-table-column label="子技能" min-width="140">
              <template #default="scope">{{ scope.row.cnName }}</template>
            </el-table-column>
            <el-table-column label="等级" width="90">
              <template #default="scope">
                <el-tag size="small" effect="light" :type="scope.row.level >= 2 ? 'success' : 'primary'">
                  Lv.{{ scope.row.level }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="达成时间" width="180">
              <template #default="scope"><span class="mono">{{ formatTime(scope.row.achievedAt) }}</span></template>
            </el-table-column>
            <el-table-column label="最近升级" width="180">
              <template #default="scope"><span class="mono">{{ formatTime(scope.row.lastUpgradedAt) }}</span></template>
            </el-table-column>
          </el-table>
        </section>
      </template>
      <el-alert v-else title="该用户暂无画像数据（尚未完成任何评分）" type="info" show-icon :closable="false" />

    </template>
  </div>
</template>
