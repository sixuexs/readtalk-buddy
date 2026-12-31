import { createApp } from 'vue';
import { createPinia } from 'pinia';
import ElementPlus, { ElMessage } from 'element-plus';
import zhCn from 'element-plus/es/locale/lang/zh-cn';
import 'element-plus/dist/index.css';
import App from './App.vue';
import router from './router';
import { useAuthStore } from '@/stores/auth';
import './styles/main.css';

const app = createApp(App);

app.use(createPinia());
app.use(router);
app.use(ElementPlus, { locale: zhCn });

let lastNoticeAt = 0;
window.addEventListener('admin-zbb:unauthorized', () => {
  const auth = useAuthStore();
  auth.clear();
  if (router.currentRoute.value.path !== '/login') {
    const now = Date.now();
    if (now - lastNoticeAt > 1500) {
      lastNoticeAt = now;
      ElMessage.warning('登录已失效，请重新登录');
    }
    void router.replace({
      path: '/login',
      query: { redirect: router.currentRoute.value.fullPath },
    });
  }
});

app.mount('#app');
