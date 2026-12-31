import { createRouter, createWebHistory } from 'vue-router';
import type { RouteRecordRaw } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' },
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    children: [
      {
        path: '',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '总览' },
      },
      {
        path: 'analytics',
        name: 'analytics',
        component: () => import('@/views/analytics/AnalyticsView.vue'),
        meta: { title: '活跃分析' },
      },
      {
        path: 'users',
        name: 'users',
        component: () => import('@/views/users/UsersView.vue'),
        meta: { title: '用户' },
      },
      {
        path: 'users/:id',
        name: 'user-detail',
        component: () => import('@/views/users/UserDetailView.vue'),
        meta: { title: '用户详情' },
      },
      {
        path: 'admins',
        name: 'admins',
        component: () => import('@/views/admins/AdminsView.vue'),
        meta: { title: '管理员' },
      },
      {
        path: 'content',
        name: 'content',
        component: () => import('@/views/content/ContentView.vue'),
        meta: { title: '内容配置' },
      },
      {
        path: 'governance',
        name: 'governance',
        component: () => import('@/views/governance/GovernanceView.vue'),
        meta: { title: '平台治理' },
      },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
});

router.beforeEach(async (to) => {
  const auth = useAuthStore();
  if (to.meta.public) {
    if (auth.token && to.path === '/login') {
      return { path: '/' };
    }
    return true;
  }
  if (!auth.token) {
    return {
      path: '/login',
      query: to.fullPath !== '/' ? { redirect: to.fullPath } : {},
    };
  }
  if (!auth.admin) {
    await auth.fetchMe();
  }
  if (!auth.token) {
    return {
      path: '/login',
      query: to.fullPath !== '/' ? { redirect: to.fullPath } : {},
    };
  }
  return true;
});

router.afterEach((to) => {
  const title = typeof to.meta.title === 'string' ? to.meta.title : '';
  document.title = title ? `${title} · 阅谈智伴后台` : '阅谈智伴后台';
});

export default router;
