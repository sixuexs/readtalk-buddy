<template>
  <div class="conversation-page">
    <div class="rt-page-hero">
      <span class="rt-hero-icon">💬</span>
      <div class="hero-text">
        <div class="rt-hero-title">会话管理</div>
        <div class="rt-hero-desc">情景模拟与线下复盘会话 · 回放 / 重评分 / 删除</div>
      </div>
    </div>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="rt-chart-title">筛选条件</span>
          <span class="card-hint">支持主题 / 来源 / 评分状态 / 关键词组合查询</span>
        </div>
      </template>
      <el-form :inline="true" :model="filters" class="filter-form" @submit.prevent>
        <el-form-item label="主题">
          <el-input
            v-model="filters.theme"
            class="w-180"
            placeholder="按主题筛选"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="filters.origin" class="w-150" placeholder="全部来源" clearable>
            <el-option
              v-for="(label, value) in ORIGIN_LABELS"
              :key="value"
              :label="label"
              :value="value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="评分状态">
          <el-select v-model="filters.scored" class="w-130">
            <el-option label="全部" value="" />
            <el-option label="已评分" value="true" />
            <el-option label="未评分" value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input
            v-model="filters.keyword"
            class="w-200"
            placeholder="主题/性格关键词"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="rt-chart-title">会话列表</span>
          <span class="card-hint">共 {{ total }} 场 · 点击任意行查看回放与评分详情</span>
        </div>
      </template>
      <el-table
        v-loading="loading"
        :data="rows"
        border
        stripe
        class="conversation-table"
        row-class-name="clickable-row"
        empty-text="暂无会话"
        @row-click="goDetail"
      >
        <el-table-column label="主题" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="theme-text">{{ orDash(row.theme) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="性格" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ orDash(row.personality) }}</template>
        </el-table-column>
        <el-table-column label="来源" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              :type="originTagType(row.origin)"
              effect="light"
              class="origin-tag"
              disable-transitions
            >
              {{ originLabel(row.origin) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="row.score === null || row.score === undefined"
              type="warning"
              effect="light"
              class="pending-tag"
              disable-transitions
            >
              未评分
            </el-tag>
            <span v-else class="score-text">{{ row.score }}<span class="score-unit"> 分</span></span>
          </template>
        </el-table-column>
        <el-table-column label="消息数" width="90" align="center">
          <template #default="{ row }">
            <span class="msg-count">{{ row.messageCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="关联书友" width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ orDash(row.relatedContactName) }}</template>
        </el-table-column>
        <el-table-column label="练习重点" width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag
              v-if="row.focusSubSkill"
              effect="light"
              class="focus-tag"
              size="small"
              disable-transitions
            >
              {{ subSkillLabel(row.focusSubSkill) }}
            </el-tag>
            <span v-else class="muted-text">—</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            <span class="time-text">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="goDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadConversations"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchConversations } from '@/api/conversations'
import type { ConversationAdminSummary } from '@/types/conversations'
import { ORIGIN_LABELS, originLabel, originTagType, subSkillLabel } from '@/types/conversations'
import { formatDateTime, orDash } from '@/utils/format'

const router = useRouter()

const filters = reactive({
  theme: '',
  origin: '',
  scored: '',
  keyword: ''
})

const rows = ref<ConversationAdminSummary[]>([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const loading = ref(false)

/** 请求序号：快速切换筛选/分页时丢弃过期响应 */
let requestSeq = 0

async function loadConversations() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const result = await fetchConversations({
      page: page.value,
      size: size.value,
      theme: filters.theme.trim() || undefined,
      origin: filters.origin || undefined,
      scored: filters.scored || undefined,
      keyword: filters.keyword.trim() || undefined
    })
    if (seq !== requestSeq) return
    rows.value = result.list
    total.value = result.total
  } catch {
    // http 拦截器已统一提示，页面无需重复提示
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function goDetail(row: ConversationAdminSummary) {
  if (!row?.id) return
  router.push(`/conversations/${row.id}`)
}

function handleSearch() {
  page.value = 1
  loadConversations()
}

function handleReset() {
  filters.theme = ''
  filters.origin = ''
  filters.scored = ''
  filters.keyword = ''
  page.value = 1
  loadConversations()
}

function handleSizeChange() {
  page.value = 1
  loadConversations()
}

onMounted(loadConversations)
</script>

<style scoped>
.conversation-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.hero-text {
  flex: 1;
  min-width: 0;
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
.filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
}
.filter-form :deep(.el-form-item) {
  margin-bottom: 12px;
}
.w-180 {
  width: 180px;
}
.w-150 {
  width: 150px;
}
.w-130 {
  width: 130px;
}
.w-200 {
  width: 200px;
}
.theme-text {
  font-weight: 600;
  color: var(--rt-text);
}
.msg-count {
  font-weight: 600;
  color: var(--rt-text-secondary);
}
.time-text {
  font-size: 13px;
  color: var(--rt-text-secondary);
}
.muted-text {
  color: var(--rt-text-muted);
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
.origin-tag.el-tag {
  border-radius: 8px;
  font-weight: 600;
}
.pending-tag.el-tag {
  background: #fff3e0;
  color: #ef9322;
  border-radius: 8px;
  font-weight: 600;
}
.focus-tag.el-tag {
  max-width: 100%;
  overflow: hidden;
  background: #e8f4ff;
  color: #1e88e5;
  border-radius: 999px;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
:deep(.clickable-row) {
  cursor: pointer;
}
:deep(.conversation-table .el-table__row:hover > td.el-table__cell) {
  background: #f3f9ff;
}
</style>
