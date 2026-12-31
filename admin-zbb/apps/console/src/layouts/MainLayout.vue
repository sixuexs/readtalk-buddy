<script setup lang="ts">
import { computed, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import type { FormInstance, FormRules } from 'element-plus';
import { ArrowDown, Lock, SwitchButton } from '@element-plus/icons-vue';
import { CONSOLE_MODULES } from '@/router/modules';
import { useAuthStore } from '@/stores/auth';
import { authApi } from '@/api/auth';
import { ApiError } from '@/api/http';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const currentModule = computed(() => CONSOLE_MODULES.find((m) => m.path === route.path) ?? null);
const pageTitle = computed(() => {
  if (currentModule.value) {
    return currentModule.value.title;
  }
  return typeof route.meta.title === 'string' ? route.meta.title : '运营控制台';
});
const initials = computed(() => (auth.admin?.username ?? '管').slice(0, 1).toUpperCase());

function isActive(path: string): boolean {
  if (path === '/') {
    return route.path === '/';
  }
  return route.path === path || route.path.startsWith(`${path}/`);
}

/* 修改密码 */
const pwdVisible = ref(false);
const pwdSaving = ref(false);
const pwdFormRef = ref<FormInstance>();
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' });
const pwdRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, message: '新密码至少 8 位', trigger: 'blur' },
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: unknown, callback: (error?: Error) => void) => {
        if (value !== pwdForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'));
        } else {
          callback();
        }
      },
      trigger: 'blur',
    },
  ],
};

function resetPwdForm(): void {
  pwdForm.oldPassword = '';
  pwdForm.newPassword = '';
  pwdForm.confirm = '';
  pwdFormRef.value?.clearValidate();
}

async function submitPassword(): Promise<void> {
  if (!pwdFormRef.value) {
    return;
  }
  const valid = await pwdFormRef.value.validate().catch(() => false);
  if (!valid) {
    return;
  }
  pwdSaving.value = true;
  try {
    await authApi.changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword });
    pwdVisible.value = false;
    ElMessage.success('密码已修改，请使用新密码重新登录');
    auth.clear();
    await router.replace('/login');
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '修改密码失败');
  } finally {
    pwdSaving.value = false;
  }
}

async function onCommand(command: string): Promise<void> {
  if (command === 'password') {
    pwdVisible.value = true;
    return;
  }
  if (command === 'logout') {
    await auth.logout();
    ElMessage.success('已退出登录');
    await router.replace('/login');
  }
}
</script>

<template>
  <el-container class="shell">
    <el-aside width="228px" class="shell-aside">
      <div class="brand">
        <div class="brand-logo">阅</div>
        <div>
          <div class="brand-name">阅谈智伴</div>
          <div class="brand-sub">运营管理后台</div>
        </div>
      </div>

      <nav class="nav">
        <div class="nav-caption">功能导航</div>
        <router-link
          v-for="m in CONSOLE_MODULES"
          :key="m.name"
          :to="m.path"
          class="nav-item"
          :class="{ active: isActive(m.path) }"
        >
          <el-icon :size="17"><component :is="m.icon" /></el-icon>
          <span class="nav-title">{{ m.title }}</span>
        </router-link>
      </nav>

    </el-aside>

    <el-container class="shell-main">
      <el-header class="shell-header" height="60px">
        <div class="header-left">
          <h1 class="page-heading">{{ pageTitle }}</h1>
        </div>
        <div class="header-right">
          <el-dropdown trigger="click" @command="onCommand">
            <button class="user-chip" type="button">
              <span class="user-avatar">{{ initials }}</span>
              <span class="user-meta">
                <span class="user-name">{{ auth.admin?.username ?? '加载中…' }}</span>
                <span class="user-role">管理员</span>
              </span>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>账号：{{ auth.admin?.username }}</el-dropdown-item>
                <el-dropdown-item divided command="password">
                  <el-icon><Lock /></el-icon>修改密码
                </el-dropdown-item>
                <el-dropdown-item command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="shell-content">
        <router-view />
      </el-main>
    </el-container>

    <el-dialog
      v-model="pwdVisible"
      title="修改密码"
      width="420px"
      :close-on-click-modal="false"
      @closed="resetPwdForm"
    >
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="88px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="pwdForm.newPassword"
            type="password"
            show-password
            autocomplete="new-password"
            placeholder="至少 8 位"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirm">
          <el-input v-model="pwdForm.confirm" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <p class="pwd-tip">修改成功后需使用新密码重新登录。</p>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>
