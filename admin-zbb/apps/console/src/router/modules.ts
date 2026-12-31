import type { Component } from 'vue';
import { Collection, DataAnalysis, Odometer, Setting, User, UserFilled } from '@element-plus/icons-vue';

export interface ConsoleModule {
  path: string;
  name: string;
  title: string;
  icon: Component;
  summary: string;
}

export const CONSOLE_MODULES: ConsoleModule[] = [
  {
    path: '/',
    name: 'dashboard',
    title: '总览',
    icon: Odometer,
    summary: '平台规模、会话评分、五维与子技能均分、成长概览。',
  },
  {
    path: '/analytics',
    name: 'analytics',
    title: '活跃分析',
    icon: DataAnalysis,
    summary: '活跃趋势、新用户激活漏斗、留存热力与主题 / 性格表现。',
  },
  {
    path: '/users',
    name: 'users',
    title: '用户',
    icon: User,
    summary: '用户账号列表、启用停用与画像详情。',
  },
  {
    path: '/admins',
    name: 'admins',
    title: '管理员',
    icon: UserFilled,
    summary: '管理员账号列表、新增、启用停用与重置密码（停用 / 重置立即吊销 token）。',
  },
  {
    path: '/content',
    name: 'content',
    title: '内容配置',
    icon: Collection,
    summary: '虚拟人物库与情景模拟主题 / 性格配置。',
  },
  {
    path: '/governance',
    name: 'governance',
    title: '平台治理',
    icon: Setting,
    summary: '管理员操作审计日志。',
  },
];
