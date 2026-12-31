<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Refresh, RefreshLeft, Search, View } from '@element-plus/icons-vue';
import type { AdminUserRow } from '@admin-zbb/contracts';
import { usersApi } from '@/api/users';
import { ApiError } from '@/api/http';
import { fmtNum, formatDate, relativeDays } from '@/utils/format';

const router = useRouter();

const items = ref<AdminUserRow[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(10);
const loading = ref(false);
const error = ref('');
const actingId = ref<number | null>(null);

const filters = reactive({
  keyword: '',
  enabled: '' as '' | 'true' | 'false',
});

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    const res = await usersApi.list({
      keyword: filters.keyword.trim() || undefined,
      enabled: filters.enabled,
      page: page.value,
      size: size.value,
    });
    items.value = res.list;
    total.value = res.total;
  } catch (err) {
    items.value = [];
    error.value = err instanceof ApiError ? err.message : '加载用户列表失败';
  } finally {
    loading.value = false;
  }
}

function search(): void {
  page.value = 1;
  void load();
}

function resetFilters(): void {
  filters.keyword = '';
  filters.enabled = '';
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

function openDetail(user: any): void {
  void router.push(`/users/${user.id}`);
}

async function toggleEnabled(user: any): Promise<void> {
  const next = !user.enabled;
  try {
    await ElMessageBox.confirm(
      next
        ? `确定启用用户「${user.nickname || user.username}」吗？`
        : `确定停用用户「${user.nickname || user.username}」吗？停用后其登录状态将立即失效，且无法继续使用用户端。`,
      next ? '启用用户' : '停用用户',
      { type: next ? 'info' : 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  actingId.value = user.id;
  try {
    const updated = next ? await usersApi.enable(user.id) : await usersApi.disable(user.id);
    ElMessage.success(next ? '已启用' : '已停用');
    const index = items.value.findIndex((u) => u.id === user.id);
    if (index >= 0) {
      items.value.splice(index, 1, updated);
    }
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '操作失败');
  } finally {
    actingId.value = null;
  }
}

onMounted(() => {
  void load();
});
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>用户</h2>
      </div>
      <div class="page-actions">
        <el-button :loading="loading" @click="load">
          <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
      </div>
    </div>

    <section class="panel filter-bar">
      <el-input
        v-model="filters.keyword"
        placeholder="用户名 / 昵称"
        clearable
        style="width: 220px"
        @keyup.enter="search"
      />
      <el-select v-model="filters.enabled" placeholder="账号状态" clearable style="width: 130px">
        <el-option label="已启用" value="true" />
        <el-option label="已停用" value="false" />
      </el-select>
      <el-button type="primary" @click="search">
        <el-icon style="margin-right: 4px"><Search /></el-icon>查询
      </el-button>
      <el-button @click="resetFilters">
        <el-icon style="margin-right: 4px"><RefreshLeft /></el-icon>重置
      </el-button>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <section class="panel table-panel">
      <el-table v-loading="loading" :data="items" row-key="id" stripe>
        <el-table-column label="用户" min-width="220">
          <template #default="scope">
            <div class="user-cell">
              <span class="user-avatar-sm">{{ scope.row.avatar || (scope.row.nickname || scope.row.username || '?').slice(0, 1) }}</span>
              <div>
                <div class="user-cell-name">{{ scope.row.nickname || scope.row.username }}</div>
                <div class="mono user-cell-id">{{ scope.row.username }} · ID {{ scope.row.id }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.enabled ? 'success' : 'danger'" size="small" effect="light">
              {{ scope.row.enabled ? '已启用' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="会话（已评/总数）" width="150">
          <template #default="scope">
            <span class="mono">{{ scope.row.conversationsScored }} / {{ scope.row.conversationsTotal }}</span>
          </template>
        </el-table-column>
        <el-table-column label="综合分" width="90">
          <template #default="scope">
            <span class="score-num">{{ fmtNum(scope.row.overallScore) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="120">
          <template #default="scope">
            <span>{{ relativeDays(scope.row.lastLoginAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="120">
          <template #default="scope">
            <span class="mono">{{ formatDate(scope.row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="scope">
            <el-button link type="primary" size="small" @click="openDetail(scope.row)">
              <el-icon style="margin-right: 2px"><View /></el-icon>详情
            </el-button>
            <el-button
              link
              :type="scope.row.enabled ? 'danger' : 'success'"
              size="small"
              :loading="actingId === scope.row.id"
              @click="toggleEnabled(scope.row)"
            >
              {{ scope.row.enabled ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="table-foot">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          :page-sizes="[10, 20, 50]"
          @current-change="onPageChange"
          @size-change="onSizeChange"
        />
      </div>
    </section>
  </div>
</template>
