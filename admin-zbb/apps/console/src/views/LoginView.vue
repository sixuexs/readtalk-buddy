<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import type { FormInstance, FormRules } from 'element-plus';
import { Lock, User } from '@element-plus/icons-vue';
import { useAuthStore } from '@/stores/auth';
import { ApiError } from '@/api/http';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const formRef = ref<FormInstance>();
const form = reactive({ username: '', password: '' });
const loading = ref(false);
const errorText = ref('');

const rules: FormRules = {
  username: [{ required: true, message: '请输入管理员用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
};

async function submit(): Promise<void> {
  if (!formRef.value) {
    return;
  }
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) {
    return;
  }
  loading.value = true;
  errorText.value = '';
  try {
    await auth.login({ username: form.username.trim(), password: form.password });
    ElMessage.success('登录成功');
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/';
    await router.replace(redirect);
  } catch (err) {
    errorText.value = err instanceof ApiError ? err.message : '登录失败，请稍后重试';
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-hero">
      <div class="hero-brand">
        <div class="brand-logo">阅</div>
        <div>
          <div class="hero-brand-name">阅谈智伴</div>
          <div class="hero-brand-sub">社交能力提升平台 · 管理后台</div>
        </div>
      </div>

      <div class="hero-main">
        <p class="hero-eyebrow">阅谈智伴 · 运营管理后台</p>
        <h1>
          用户与画像<span class="hl">统一管理</span>，<br />
          内容做<span class="hl">集中配置</span>，<br />
          操作留<span class="hl">完整审计</span>。
        </h1>
        <p class="hero-desc">
          面向平台运营的管理控制台：用户与画像、活跃与留存分析、内容配置与操作审计。
        </p>
        <ul class="hero-points">
          <li>总览 / 活跃分析：用户规模、评分分布、16 项子技能、活跃与留存</li>
          <li>用户 / 管理员：信息检索、账号启停、管理员账号与密码管理</li>
          <li>内容配置：虚拟人物库、情景模拟主题与性格</li>
        </ul>
      </div>

      <div class="hero-stats">
        <div class="hero-stat"><b>5 × 16</b><span>五维 × 子技能评估体系</span></div>
        <div class="hero-stat"><b>6</b><span>管理模块</span></div>
        <div class="hero-stat"><b>全程</b><span>关键操作留痕可追溯</span></div>
      </div>
    </section>

    <section class="login-card-wrap">
      <div class="login-card">
        <h2>登录管理后台</h2>

        <el-alert v-if="errorText" :title="errorText" type="error" show-icon :closable="false" class="login-error" />

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="管理员用户名"
              :prefix-icon="User"
              autocomplete="username"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="登录密码"
              :prefix-icon="Lock"
              autocomplete="current-password"
            />
          </el-form-item>
          <el-button type="primary" size="large" class="login-submit" :loading="loading" native-type="submit">
            登 录
          </el-button>
        </el-form>
      </div>
    </section>
  </div>
</template>
