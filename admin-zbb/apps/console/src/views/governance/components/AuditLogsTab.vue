<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { Refresh, RefreshLeft, Search } from '@element-plus/icons-vue';
import { AUDIT_ACTION_LABELS, auditActionLabel, type AuditLogItem } from '@admin-zbb/contracts';
import { auditApi } from '@/api/audit';
import { ApiError } from '@/api/http';
import { formatTime } from '@/utils/format';

const ACTION_OPTIONS = Object.entries(AUDIT_ACTION_LABELS).map(([value, label]) => ({ value, label }));

const items = ref<AuditLogItem[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const loading = ref(false);
const error = ref('');

const filters = reactive({
  username: '',
  action: '',
  range: [] as string[],
});

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    const [from, to] = filters.range ?? [];
    const res = await auditApi.list({
      page: page.value,
      size: size.value,
      username: filters.username.trim() || undefined,
      action: filters.action || undefined,
      from: from || undefined,
      to: to || undefined,
    });
    items.value = res.list;
    total.value = res.total;
  } catch (err) {
    items.value = [];
    error.value = err instanceof ApiError ? err.message : '加载审计日志失败';
  } finally {
    loading.value = false;
  }
}

function search(): void {
  page.value = 1;
  void load();
}

function resetFilters(): void {
  filters.username = '';
  filters.action = '';
  filters.range = [];
  search();
}

function onPageChange(p: number): void {
  page.value = p;
  void load();
}

function onSizeChange(s: number): void {
  size.value = s;
  page.value = 1;
  void load();
}

onMounted(() => {
  void load();
});
</script>

<template>
  <div class="tab-stack">
    <section class="panel filter-bar">
      <el-input
        v-model="filters.username"
        placeholder="操作管理员"
        clearable
        style="width: 160px"
        @keyup.enter="search"
      />
      <el-select v-model="filters.action" placeholder="动作类型" clearable filterable style="width: 170px">
        <el-option v-for="opt in ACTION_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
      </el-select>
      <el-date-picker
        v-model="filters.range"
        type="datetimerange"
        range-separator="至"
        start-placeholder="开始时间"
        end-placeholder="结束时间"
        value-format="YYYY-MM-DDTHH:mm:ss"
        style="width: 360px"
      />
      <el-button type="primary" @click="search">
        <el-icon style="margin-right: 4px"><Search /></el-icon>查询
      </el-button>
      <el-button @click="resetFilters">
        <el-icon style="margin-right: 4px"><RefreshLeft /></el-icon>重置
      </el-button>
      <el-button :loading="loading" @click="load">
        <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
      </el-button>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <section class="panel table-panel">
      <el-table v-loading="loading" :data="items" row-key="id" stripe>
        <el-table-column label="时间" width="170">
          <template #default="scope"><span class="mono">{{ formatTime(scope.row.createdAt) }}</span></template>
        </el-table-column>
        <el-table-column label="管理员" width="120">
          <template #default="scope">{{ scope.row.username }}</template>
        </el-table-column>
        <el-table-column label="动作" width="150">
          <template #default="scope">
            <el-tag size="small" effect="light" :type="scope.row.action === 'login_failed' ? 'danger' : 'primary'">
              {{ auditActionLabel(scope.row.action) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="对象" min-width="170">
          <template #default="scope">
            <span v-if="scope.row.targetType || scope.row.targetId" class="mono">
              {{ scope.row.targetType || '—' }} / {{ scope.row.targetId || '—' }}
            </span>
            <span v-else class="muted-tip">—</span>
          </template>
        </el-table-column>
        <el-table-column label="详情" min-width="200">
          <template #default="scope">
            <span>{{ scope.row.detail || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="IP" width="130">
          <template #default="scope"><span class="mono">{{ scope.row.ip || '—' }}</span></template>
        </el-table-column>
      </el-table>
      <div class="table-foot">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          :page-sizes="[20, 50, 100]"
          @current-change="onPageChange"
          @size-change="onSizeChange"
        />
      </div>
    </section>
  </div>
</template>
