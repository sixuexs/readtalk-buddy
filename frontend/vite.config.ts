import { defineConfig } from "vite";
import uni from "@dcloudio/vite-plugin-uni";

// Vite 配置文件：加载 uni-app 构建插件，支持编译为微信小程序等多端产物
// https://vitejs.dev/config/
export default defineConfig({
  plugins: [uni()],
  // 监听所有网卡，便于手机在同一局域网内访问（真机截图/联调用）
  server: {
    host: "0.0.0.0",
    port: 5173,
    strictPort: true,
  },
});
