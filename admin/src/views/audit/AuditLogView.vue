<template>
  <div class="audit-page">
    <div class="rt-page-hero">
      <span class="rt-hero-icon">📝</span>
      <div class="hero-text">
        <div class="rt-hero-title">审计日志</div>
        <div class="rt-hero-desc">后台操作全量留痕 · 操作人 / 动作 / 时间范围可追溯</div>
      </div>
    </div>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="rt-chart-title">筛选条件</span>
          <span class="card-hint">按操作人、动作与时间范围组合查询</span>
        </div>
      </template>
      <el-form :inline="true" :model="filters" class="filter-form" @submit.prevent>
        <el-form-item label="操作人">
          <el-input
            v-model="filters.username"
            class="w-180"
            placeholder="按操作人筛选"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="动作">
          <el-select v-model="filters.action" class="w-180" placeholder="全部动作" clearable>
            <el-option
              v-for="(label, value) in ACTION_LABELS"
              :key="value"
              :label="label"
              :value="value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="filters.range"
            class="w-range"
            type="datetimerange"
            value-format="YYYY-MM-DDTHH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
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
          <span class="rt-chart-title">操作记录</span>
          <span class="card-hint">共 {{ total }} 条 · 最近操作在前</span>
        </div>
      </template>
      <el-table v-loading="loading" :data="rows" border stripe class="audit-table">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">
            <span class="time-text">{{ formatDateTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作人" width="130" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="user-name">{{ orDash(row.username) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="动作" width="140">
          <template #default="{ row }">
            <el-tag
              :type="actionTagType(row.action)"
              effect="light"
              class="action-tag"
              disable-transitions
            >
              {{ actionLabel(row.action) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="对象类型" width="120">
          <template #default="{ row }">{{ orDash(row.targetType) }}</template>
        </el-table-column>
        <el-table-column label="对象 ID" width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="code-text">{{ orDash(row.targetId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="详情" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ orDash(row.detail) }}</template>
        </el-table-column>
        <el-table-column label="IP" width="140">
          <template #default="{ row }">
            <span class="code-text">{{ orDash(row.ip) }}</span>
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
          @current-change="loadLogs"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { fetchAuditLogs } from '@/api/audit'
import { ACTION_LABELS, type AdminAuditLog } from '@/types/audit'
import { formatDateTime, orDash } from '@/utils/format'

const filters = reactive<{
  username: string
  action: string
  range: [string, string] | null
}>({
  username: '',
  action: '',
  range: null
})

const rows = ref<AdminAuditLog[]>([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const loading = ref(false)

/** 请求序号：快速切换筛选/分页时丢弃过期响应 */
let requestSeq = 0

function actionLabel(action: string): string {
  return ACTION_LABELS[action] || action
}

/** 动作 → 糖果色标签（纯视觉映射，未知动作回退 info） */
type AuditTagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

const ACTION_TAG_TYPES: Record<string, AuditTagType> = {
  login: 'success',
  login_failed: 'danger',
  password_change: 'info',
  conversation_delete: 'danger',
  conversation_rescore: 'primary',
  contact_dismiss: 'warning',
  contact_resume: 'warning',
  contact_recalculate: 'warning',
  contact_delete: 'danger',
  character_create: 'primary',
  character_update: 'primary',
  character_delete: 'danger',
  sim_config_save: 'warning'
}

function actionTagType(action: string): AuditTagType {
  return ACTION_TAG_TYPES[action] ?? 'info'
}

async function loadLogs() {
  const seq = ++requestSeq
  loading.value = true
  try {
    const result = await fetchAuditLogs({
      page: page.value,
      size: size.value,
      username: filters.username.trim() || undefined,
      action: filters.action || undefined,
      from: filters.range?.[0],
      to: filters.range?.[1]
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

function handleSearch() {
  page.value = 1
  loadLogs()
}

function handleReset() {
  filters.username = ''
  filters.action = ''
  filters.range = null
  page.value = 1
  loadLogs()
}

function handleSizeChange() {
  page.value = 1
  loadLogs()
}

onMounted(loadLogs)
</script>

<style scoped>
.audit-page {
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
.w-range {
  width: 380px;
}
.time-text {
  font-size: 13px;
  color: var(--rt-text-secondary);
}
.user-name {
  font-weight: 600;
  color: var(--rt-text);
}
.code-text {
  font-size: 12.5px;
  color: var(--rt-text-secondary);
  font-family: 'JetBrains Mono', 'Cascadia Code', Consolas, 'Courier New', monospace;
}
.action-tag.el-tag {
  border-radius: 999px;
  font-weight: 600;
}
.pager {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
