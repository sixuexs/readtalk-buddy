<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import type { FormInstance, FormRules } from 'element-plus';
import { Key, Plus, Refresh } from '@element-plus/icons-vue';
import type { AdminAccountRow } from '@admin-zbb/contracts';
import { adminsApi } from '@/api/admins';
import { ApiError } from '@/api/http';
import { formatDate, formatTime } from '@/utils/format';

const items = ref<AdminAccountRow[]>([]);
const loading = ref(false);
const error = ref('');
const actingId = ref<string | null>(null);

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    items.value = await adminsApi.list();
  } catch (err) {
    items.value = [];
    error.value = err instanceof ApiError ? err.message : '加载管理员列表失败';
  } finally {
    loading.value = false;
  }
}

function roleLabel(role: string): string {
  return role === 'admin' ? '管理员' : role;
}

/* ───────────── 新增管理员 ───────────── */

const createVisible = ref(false);
const createSaving = ref(false);
const createFormRef = ref<FormInstance>();
const createForm = reactive({ username: '', password: '', confirm: '' });
const createRules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9_]{3,32}$/,
      message: '用户名需为 3~32 位字母、数字或下划线',
      trigger: 'blur',
    },
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' },
    { max: 64, message: '密码最多 64 位', trigger: 'blur' },
  ],
  confirm: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: unknown, callback: (error?: Error) => void) => {
        if (value !== createForm.password) {
          callback(new Error('两次输入的密码不一致'));
        } else {
          callback();
        }
      },
      trigger: 'blur',
    },
  ],
};

function resetCreateForm(): void {
  createForm.username = '';
  createForm.password = '';
  createForm.confirm = '';
  createFormRef.value?.clearValidate();
}

async function submitCreate(): Promise<void> {
  if (!createFormRef.value) {
    return;
  }
  const valid = await createFormRef.value.validate().catch(() => false);
  if (!valid) {
    return;
  }
  createSaving.value = true;
  try {
    const created = await adminsApi.create({
      username: createForm.username.trim(),
      password: createForm.password,
    });
    items.value = [...items.value, created];
    createVisible.value = false;
    ElMessage.success(`已新增管理员「${created.username}」`);
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '新增管理员失败');
  } finally {
    createSaving.value = false;
  }
}

/* ───────────── 启用 / 停用 ───────────── */

async function toggleEnabled(row: AdminAccountRow): Promise<void> {
  const next = !row.enabled;
  try {
    await ElMessageBox.confirm(
      next
        ? `确定启用管理员「${row.username}」吗？启用后可重新登录后台。`
        : `确定停用管理员「${row.username}」吗？停用后其已登录会话立即失效且无法登录。`,
      next ? '启用管理员' : '停用管理员',
      { type: next ? 'info' : 'warning', confirmButtonText: '确定', cancelButtonText: '取消' },
    );
  } catch {
    return;
  }
  actingId.value = row.id;
  try {
    const updated = next ? await adminsApi.enable(row.id) : await adminsApi.disable(row.id);
    const index = items.value.findIndex((a) => a.id === row.id);
    if (index >= 0) {
      items.value.splice(index, 1, updated);
    }
    ElMessage.success(next ? '已启用' : '已停用，该管理员已登录会话已失效');
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '操作失败');
  } finally {
    actingId.value = null;
  }
}

/* ───────────── 重置密码 ───────────── */

const resetVisible = ref(false);
const resetSaving = ref(false);
const resetTarget = ref<AdminAccountRow | null>(null);
const resetFormRef = ref<FormInstance>();
const resetForm = reactive({ newPassword: '', confirm: '' });
const resetRules: FormRules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' },
    { max: 64, message: '密码最多 64 位', trigger: 'blur' },
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: unknown, callback: (error?: Error) => void) => {
        if (value !== resetForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'));
        } else {
          callback();
        }
      },
      trigger: 'blur',
    },
  ],
};

function openReset(row: AdminAccountRow): void {
  resetTarget.value = row;
  resetForm.newPassword = '';
  resetForm.confirm = '';
  resetVisible.value = true;
}

function resetResetForm(): void {
  resetForm.newPassword = '';
  resetForm.confirm = '';
  resetFormRef.value?.clearValidate();
}

async function submitReset(): Promise<void> {
  const target = resetTarget.value;
  if (!target || !resetFormRef.value) {
    return;
  }
  const valid = await resetFormRef.value.validate().catch(() => false);
  if (!valid) {
    return;
  }
  resetSaving.value = true;
  try {
    await adminsApi.resetPassword(target.id, { newPassword: resetForm.newPassword });
    resetVisible.value = false;
    ElMessage.success(`已重置「${target.username}」的密码，旧密码与已登录会话立即失效`);
    void load();
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '重置密码失败');
  } finally {
    resetSaving.value = false;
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
        <h2>管理员</h2>
      </div>
      <div class="page-actions">
        <el-button :loading="loading" @click="load">
          <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
        </el-button>
        <el-button type="primary" @click="createVisible = true">
          <el-icon style="margin-right: 4px"><Plus /></el-icon>新增管理员
        </el-button>
      </div>
    </div>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <section class="panel table-panel">
      <el-table v-loading="loading" :data="items" row-key="id" stripe>
        <el-table-column label="管理员" min-width="220">
          <template #default="scope">
            <div class="user-cell">
              <span class="user-avatar-sm">{{ scope.row.username.slice(0, 1).toUpperCase() }}</span>
              <div>
                <div class="user-cell-name">
                  {{ scope.row.username }}
                  <el-tag v-if="scope.row.self" size="small" effect="light" style="margin-left: 6px">当前登录</el-tag>
                </div>
                <div class="mono user-cell-id">ID {{ scope.row.id }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110">
          <template #default="scope">{{ roleLabel(scope.row.role) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.enabled ? 'success' : 'danger'" size="small" effect="light">
              {{ scope.row.enabled ? '已启用' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="180">
          <template #default="scope">
            <span class="mono">{{ formatTime(scope.row.lastLoginAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="110">
          <template #default="scope">
            <span class="mono">{{ formatDate(scope.row.createdAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="scope">
            <el-tooltip
              :disabled="!scope.row.self"
              content="本人账号请使用右上角「修改密码」"
              placement="top"
            >
              <span>
                <el-button
                  link
                  type="primary"
                  size="small"
                  :disabled="scope.row.self"
                  @click="openReset(scope.row as AdminAccountRow)"
                >
                  <el-icon style="margin-right: 2px"><Key /></el-icon>重置密码
                </el-button>
              </span>
            </el-tooltip>
            <el-tooltip :disabled="!scope.row.self" content="不能停用当前登录账号" placement="top">
              <span>
                <el-button
                  link
                  :type="scope.row.enabled ? 'danger' : 'success'"
                  size="small"
                  :disabled="scope.row.self"
                  :loading="actingId === scope.row.id"
                  @click="toggleEnabled(scope.row as AdminAccountRow)"
                >
                  {{ scope.row.enabled ? '停用' : '启用' }}
                </el-button>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
      <p class="table-note">
        当前登录账号不可在本页停用或重置密码（请用右上角「修改密码」）；系统至少保留一个启用的管理员。
      </p>
    </section>

    <!-- 新增管理员 -->
    <el-dialog
      v-model="createVisible"
      title="新增管理员"
      width="420px"
      :close-on-click-modal="false"
      @closed="resetCreateForm"
    >
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="88px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="createForm.username" placeholder="3~32 位字母、数字或下划线" autocomplete="off" />
        </el-form-item>
        <el-form-item label="初始密码" prop="password">
          <el-input
            v-model="createForm.password"
            type="password"
            show-password
            placeholder="至少 8 位"
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirm">
          <el-input
            v-model="createForm.confirm"
            type="password"
            show-password
            placeholder="再次输入初始密码"
            autocomplete="new-password"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog
      v-model="resetVisible"
      :title="`重置密码 · ${resetTarget?.username ?? ''}`"
      width="420px"
      :close-on-click-modal="false"
      @closed="resetResetForm"
    >
      <el-form ref="resetFormRef" :model="resetForm" :rules="resetRules" label-width="98px">
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="resetForm.newPassword"
            type="password"
            show-password
            placeholder="至少 8 位"
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirm">
          <el-input
            v-model="resetForm.confirm"
            type="password"
            show-password
            placeholder="再次输入新密码"
            autocomplete="new-password"
          />
        </el-form-item>
      </el-form>
      <p class="pwd-tip">重置后该管理员原密码与已登录会话立即失效，需使用新密码重新登录。</p>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetSaving" @click="submitReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>
