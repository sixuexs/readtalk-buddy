<template>
  <div class="rt-page">
    <!-- 欢迎横幅 -->
    <div class="rt-page-hero">
      <span class="rt-hero-icon">🌟</span>
      <div class="hero-main">
        <div class="rt-hero-title">联系人管理</div>
        <div class="rt-hero-desc">书友档案 · 亲密度 · 预警运维</div>
      </div>
      <span class="hero-total">
        <span class="hero-total-value">{{ total }}</span>
        <span class="hero-total-label">位联系人</span>
      </span>
    </div>

    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" :model="filters" class="filter-form" @submit.prevent>
        <el-form-item label="姓名">
          <el-input
            v-model="filters.keyword"
            class="w-200"
            placeholder="按姓名搜索"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="仅看预警">
          <el-switch v-model="filters.warningOnly" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="table-header">
          <span class="rt-chart-title">联系人列表</span>
          <span class="card-hint">点击任意一行查看联系人详情</span>
        </div>
      </template>

      <el-table
        v-loading="loading"
        :data="rows"
        border
        stripe
        row-class-name="clickable-row"
        empty-text="暂无联系人"
        @row-click="goDetail"
      >
        <el-table-column label="姓名" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="name-cell">{{ orDash(row.name) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="关系类型" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              size="small"
              class="pastel-tag"
              :class="relationTagClass(row.relationType)"
              disable-transitions
            >
              {{ relationTypeLabel(row.relationType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="亲密度" width="170">
          <template #default="{ row }">
            <div class="intimacy-cell" :class="intimacyTone(row.intimacy)">
              <el-progress
                :percentage="clampPercent(row.intimacy)"
                :stroke-width="10"
                :color="intimacyColor(row.intimacy)"
              />
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近联系" width="110" align="center">
          <template #default="{ row }">{{ row.lastContactDays ?? 0 }} 天</template>
        </el-table-column>
        <el-table-column label="预警" min-width="180">
          <template #default="{ row }">
            <template v-if="row.warning">
              <el-tag :type="warningTagType(row.warning.type)" disable-transitions>
                {{ warningTypeLabel(row.warning.type) }}
              </el-tag>
              <el-tag v-if="row.warning.dismissed" type="info" disable-transitions class="tag-gap">
                已冷却
              </el-tag>
            </template>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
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
          @current-change="loadContacts"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchContacts } from '@/api/contacts'
import type { ContactAdminRow } from '@/types/contacts'
import { relationTypeLabel, warningTagType, warningTypeLabel } from '@/types/contacts'
import { formatDateTime, orDash } from '@/utils/format'

const router = useRouter()

const filters = reactive({
  keyword: '',
  warningOnly: false
})

const rows = ref<ContactAdminRow[]>([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const loading = ref(false)

/** 请求序号：快速切换筛选/分页时丢弃过期响应 */
let requestSeq = 0

/** el-progress 百分比需落在 0-100，避免后端脏数据告警 */
function clampPercent(value: number | null | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) return 0
  return Math.min(100, Math.max(0, Math.round(value)))
}

/** 亲密度分段色：>=80 樱粉 / >=60 天蓝 / >=40 暖橙 / 其余 灰蓝 */
function intimacyColor(value: number | null | undefined): string {
  const score = typeof value === 'number' && !Number.isNaN(value) ? value : 0
  if (score >= 80) return '#FF6B9D'
  if (score >= 60) return '#3B9EFF'
  if (score >= 40) return '#FFAB40'
  return '#C0C4CC'
}

/** 亲密度文字分段色（用于百分比文字同色加粗） */
function intimacyTone(value: number | null | undefined): string {
  const score = typeof value === 'number' && !Number.isNaN(value) ? value : 0
  if (score >= 80) return 'band-pink'
  if (score >= 60) return 'band-blue'
  if (score >= 40) return 'band-orange'
  return 'band-gray'
}

/** 关系类型 pastel 色：家人橙 / 朋友蓝 / 同事紫 / 同学薄荷 / 其余灰蓝 */
function relationTagClass(type: string | null | undefined): string {
  switch (type) {
    case '家人':
      return 'is-orange'
    case '朋友':
      return 'is-blue'
    case '同事':
      return 'is-lavender'
    case '同学':
      return 'is-mint'
    default:
      return 'is-slate'
  }
}

async function loadContacts() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const result = await fetchContacts({
      page: page.value,
      size: size.value,
      keyword: filters.keyword.trim() || undefined,
      warningOnly: filters.warningOnly ? 'true' : 'false'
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

function goDetail(row: ContactAdminRow) {
  if (!row?.id) return
  router.push(`/contacts/${row.id}`)
}

function handleSearch() {
  page.value = 1
  loadContacts()
}

function handleReset() {
  filters.keyword = ''
  filters.warningOnly = false
  page.value = 1
  loadContacts()
}

function handleSizeChange() {
  page.value = 1
  loadContacts()
}

onMounted(loadContacts)
</script>

<style scoped>
.hero-main {
  flex: 1;
  min-width: 0;
}
.hero-total {
  margin-left: auto;
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.78);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 2px 10px rgba(59, 158, 255, 0.14);
}
.hero-total-value {
  font-size: 20px;
  font-weight: 700;
  color: var(--rt-primary-dark);
  line-height: 1.2;
}
.hero-total-label {
  font-size: 12px;
  color: var(--rt-text-secondary);
}
.filter-card :deep(.el-form-item__label) {
  color: var(--rt-text-secondary);
  font-weight: 500;
}
.filter-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
}
.filter-form :deep(.el-form-item) {
  margin-bottom: 12px;
}
.w-200 {
  width: 200px;
}
.table-header {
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
.name-cell {
  font-weight: 600;
  color: var(--rt-text);
}
.intimacy-cell :deep(.el-progress__text) {
  font-weight: 700;
  font-size: 12.5px;
}
.intimacy-cell.band-pink :deep(.el-progress__text) {
  color: #ff6b9d;
}
.intimacy-cell.band-blue :deep(.el-progress__text) {
  color: #3b9eff;
}
.intimacy-cell.band-orange :deep(.el-progress__text) {
  color: #ffab40;
}
.intimacy-cell.band-gray :deep(.el-progress__text) {
  color: #c0c4cc;
}
.tag-gap {
  margin-left: 6px;
}
.muted {
  color: var(--rt-text-muted);
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
:deep(.clickable-row) {
  cursor: pointer;
}

/* ── 糖果 pastel 标签（关系类型） ── */
.pastel-tag {
  border: none;
  font-weight: 500;
}
.pastel-tag.is-orange {
  background: #fff3e0;
  color: #ef9322;
}
.pastel-tag.is-blue {
  background: #e8f4ff;
  color: #1e88e5;
}
.pastel-tag.is-lavender {
  background: #f3eeff;
  color: #8b6cf0;
}
.pastel-tag.is-mint {
  background: #e6fbf3;
  color: #17a67c;
}
.pastel-tag.is-slate {
  background: #eef2f7;
  color: #5c6b7a;
}
</style>
