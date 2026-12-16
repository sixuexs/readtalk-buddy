import { createRouter, createWebHistory } from 'vue-router'
import { TOKEN_KEY } from '@/api/http'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { public: true }
    },
    {
      path: '/',
      component: () => import('@/layouts/AdminLayout.vue'),
      children: [
        {
          path: '',
          name: 'dashboard',
          component: () => import('@/views/DashboardView.vue'),
          meta: { title: '数据总览' }
        },
        {
          path: 'conversations',
          name: 'conversations',
          component: () => import('@/views/conversation/ConversationListView.vue'),
          meta: { title: '会话管理' }
        },
        {
          path: 'conversations/:id',
          name: 'conversation-detail',
          component: () => import('@/views/conversation/ConversationDetailView.vue'),
          meta: { title: '会话详情' }
        },
        {
          path: 'contacts',
          name: 'contacts',
          component: () => import('@/views/contact/ContactListView.vue'),
          meta: { title: '联系人管理' }
        },
        {
          path: 'contacts/:id',
          name: 'contact-detail',
          component: () => import('@/views/contact/ContactDetailView.vue'),
          meta: { title: '联系人详情' }
        },
        {
          path: 'content/virtual-characters',
          name: 'virtual-characters',
          component: () => import('@/views/content/VirtualCharacterView.vue'),
          meta: { title: '虚拟人物' }
        },
        {
          path: 'content/simulation-config',
          name: 'simulation-config',
          component: () => import('@/views/content/SimulationConfigView.vue'),
          meta: { title: '模拟配置' }
        },
        {
          path: 'audit',
          name: 'audit',
          component: () => import('@/views/audit/AuditLogView.vue'),
          meta: { title: '审计日志' }
        }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (!localStorage.getItem(TOKEN_KEY)) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
