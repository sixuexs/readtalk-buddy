<template>
  <el-container class="layout">
    <el-aside width="230px" class="aside">
      <div class="logo">
        <span class="logo-mark">阅</span>
        <div class="logo-text">
          <div class="logo-title">阅谈智伴</div>
          <div class="logo-sub">管理后台</div>
        </div>
      </div>
      <el-menu :default-active="activeMenu" router class="side-menu">
        <el-menu-item index="/">
          <span class="menu-emoji">📊</span><span>数据总览</span>
        </el-menu-item>
        <el-menu-item index="/conversations">
          <span class="menu-emoji">💬</span><span>会话管理</span>
        </el-menu-item>
        <el-menu-item index="/contacts">
          <span class="menu-emoji">🌟</span><span>联系人管理</span>
        </el-menu-item>
        <el-sub-menu index="content">
          <template #title>
            <span class="menu-emoji">🎨</span><span>内容配置</span>
          </template>
          <el-menu-item index="/content/virtual-characters">
            <span class="menu-emoji">🎭</span><span>虚拟人物</span>
          </el-menu-item>
          <el-menu-item index="/content/simulation-config">
            <span class="menu-emoji">⚙️</span><span>模拟配置</span>
          </el-menu-item>
        </el-sub-menu>
        <el-menu-item index="/audit">
          <span class="menu-emoji">📝</span><span>审计日志</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-footer">阅谈智伴 · 版本 V1.0</div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="page-title">{{ pageTitle }}</span>
        <el-dropdown @command="onCommand">
          <span class="user-chip">
            <span class="avatar">{{ avatarChar }}</span>
            <span class="user-name">{{ auth.username || '管理员' }}</span>
            <span class="caret">▾</span>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="password">🔑 修改密码</el-dropdown-item>
              <el-dropdown-item command="logout" divided>🚪 退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>

    <el-dialog v-model="pwdVisible" title="🔑 修改密码" width="420px">
      <el-form :model="pwdForm" label-width="90px">
        <el-form-item label="旧密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="pwdForm.confirm" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPassword">确定</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { changePassword } from '@/api/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const pageTitle = computed(() => (route.meta.title as string) ?? '管理后台')
const avatarChar = computed(() => (auth.username || '管').slice(0, 1).toUpperCase())

// 详情页高亮对应列表菜单
const activeMenu = computed(() => {
  const p = route.path
  if (p.startsWith('/conversations')) return '/conversations'
  if (p.startsWith('/contacts')) return '/contacts'
  return p
})

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    auth.logout()
    router.push('/login')
  } else if (cmd === 'password') {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirm = ''
    pwdVisible.value = true
  }
}

async function submitPassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写完整')
    return
  }
  if (pwdForm.newPassword.length < 8) {
    ElMessage.warning('新密码至少 8 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  pwdLoading.value = true
  try {
    await changePassword(pwdForm.oldPassword, pwdForm.newPassword)
    ElMessage.success('密码已修改，请重新登录')
    pwdVisible.value = false
    auth.logout()
    router.push('/login')
  } catch {
    // http 拦截器已提示
  } finally {
    pwdLoading.value = false
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.aside {
  display: flex;
  flex-direction: column;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(12px);
  border-right: 1px solid rgba(240, 228, 240, 0.9);
}
.logo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 18px 20px 14px;
}
.logo-mark {
  flex: none;
  width: 42px;
  height: 42px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 700;
  color: #fff;
  border-radius: 13px;
  background: linear-gradient(145deg, #6bb8ff, #2196f3 55%, #ff7eb3 130%);
  box-shadow: 0 6px 16px rgba(59, 158, 255, 0.4);
}
.logo-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--rt-text);
  line-height: 1.2;
}
.logo-sub {
  font-size: 11.5px;
  color: var(--rt-text-muted);
  letter-spacing: 2px;
}
.side-menu {
  flex: 1;
  border-right: none;
  background: transparent;
  padding: 6px 12px;
}
.side-menu :deep(.el-menu-item),
.side-menu :deep(.el-sub-menu__title) {
  height: 46px;
  line-height: 46px;
  margin-bottom: 4px;
  border-radius: 12px;
  color: var(--rt-text-secondary);
  font-weight: 500;
}
.side-menu :deep(.el-menu-item:hover),
.side-menu :deep(.el-sub-menu__title:hover) {
  background: #f3f9ff;
  color: var(--rt-primary-dark);
}
.side-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, #e8f4ff, #f3eeff);
  color: var(--rt-primary-dark);
  font-weight: 600;
  box-shadow: inset 0 0 0 1px rgba(59, 158, 255, 0.18), 0 3px 10px rgba(59, 158, 255, 0.12);
}
.side-menu :deep(.el-sub-menu .el-menu) {
  background: transparent;
}
.side-menu :deep(.el-sub-menu .el-menu .el-menu-item) {
  height: 42px;
  line-height: 42px;
  padding-left: 44px !important;
  min-width: auto;
}
.menu-emoji {
  margin-right: 9px;
  font-size: 15px;
}
.aside-footer {
  padding: 14px 20px;
  font-size: 11.5px;
  color: var(--rt-text-muted);
  border-top: 1px dashed var(--rt-border);
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.72);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid rgba(240, 228, 240, 0.9);
}
.page-title {
  font-size: 16px;
  font-weight: 700;
  color: var(--rt-text);
  display: inline-flex;
  align-items: center;
  gap: 9px;
}
.page-title::before {
  content: '';
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: linear-gradient(135deg, #3b9eff, #ff7eb3);
  box-shadow: 0 0 0 3px rgba(59, 158, 255, 0.15);
}
.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 5px 12px 5px 6px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid var(--rt-border-light);
  box-shadow: 0 2px 8px rgba(59, 158, 255, 0.1);
  transition: box-shadow 0.2s ease;
}
.user-chip:hover {
  box-shadow: 0 4px 14px rgba(59, 158, 255, 0.2);
}
.avatar {
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  background: linear-gradient(145deg, #ff8db8, #a78bfa);
}
.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--rt-text);
}
.caret {
  font-size: 11px;
  color: var(--rt-text-muted);
}
.main {
  background: transparent;
  overflow: auto;
  padding: 20px;
}
</style>
