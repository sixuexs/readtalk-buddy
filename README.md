# 阅谈智伴 · 基于多智能体协同的社交能力提升平台

面向真实社交场景的沟通训练与复盘工具：微信小程序端做情景模拟、AI 评分、提升计划、关系运维；`admin-zbb` 提供多用户运营管理后台；`backend` 为统一根后端（Spring Boot + MongoDB + Spring AI）。

## 目录结构

| 目录 | 说明 |
|---|---|
| `backend/` | 根后端（Spring Boot 3.5 / Java 17 / Maven）：用户认证与多用户隔离、情景模拟与 AI 评分、提升计划与周报、关系运维、沟通辅助、站内消息、运营分析、管理端接口（`/api/admin/**`） |
| `frontend/` | 微信小程序端（uni-app 3 / Vue 3 / TypeScript），可同时构建 H5 便于浏览器联调 |
| `admin-zbb/` | 当前管理后台（Vue 3 + Vite + Element Plus + ECharts + Pinia），直接调用根后端 `/api/admin/**` |
| `admin/` | 旧版单用户演示控制台（历史遗留，保留存档，不再作为主管理端） |
| `user/` | 队友独立完成的浏览器用户端子项目，单独维护，本仓库的改造不涉及该目录 |
| `guide_docs/` | 设计文档与实施单（评分 Rubric、多智能体设计等） |
| `软著申请材料/` | 软著相关材料（归档） |

## 环境要求

- JDK 17+，Maven Wrapper 已内置（`backend/mvnw` / `mvnw.cmd`）
- MongoDB（默认 `localhost:27017`，库名 `readtalk_buddy`）
- Node.js 18+（`frontend`、`admin-zbb` 各自独立安装依赖）
- 可选：MySQL（仅 JPA 旧表；本地无 MySQL 时后端仍可依赖 Mongo 启动）
- AI 能力需要 DeepSeek API Key；线下录音转写可选阿里云百炼 ASR（不配则 Mock 转写）

## 根后端配置（重要）

`backend/src/main/resources/application.properties` 已被 `.gitignore` 忽略，不会进仓库。首次配置：

```bash
cd backend/src/main/resources
cp application.example.properties application.properties
```

然后填写 `application.properties` 中的：

- `deepseek.api.key`（及可选 `aliyun.asr.api-key`）
- `spring.datasource.*`（本地 MySQL；无则保留默认）
- **必填** `admin.auth.secret`、`user.auth.secret`：随机长字符串，建议 `openssl rand -hex 32` 生成；未配置时后端拒绝启动（代码中不再有硬编码兜底密钥）。
- **可选的初始账号**（仅当对应集合为空时创建一次，未配置则跳过创建，代码中不含内置默认口令）：
  - `admin.auth.default-username / admin.auth.default-password` → 初始管理员
  - `user.auth.default-username / user.auth.default-password` → 演示用户（ID=1，绑定历史演示数据）

也可用环境变量覆盖（Spring 宽松绑定），例如 `ADMIN_AUTH_SECRET`、`USER_AUTH_SECRET`、`DEEPSEEK_API_KEY`。

> 注意：修改 `*.default-password` 只影响**首次空库创建**的账号，不会修改数据库中已存在账号的密码。已有管理员请在 `admin-zbb` 右上角「修改密码」；其他管理员可在「管理员」页重置。

## 启动

```bash
# 1. 根后端 :8080（需 MongoDB 已运行）
cd backend
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# 2. 管理后台 :5183（/api 代理到 :8080，可用 VITE_API_TARGET 覆盖）
cd admin-zbb
npm install
npm run dev

# 3. 小程序端
cd frontend
pnpm install                    # 或 npm install
pnpm dev:mp-weixin              # 构建到 dist/dev/mp-weixin，用微信开发者工具导入
pnpm build:mp-weixin            # 生产构建
pnpm dev:h5                     # 可选：浏览器联调（:5173，自动请求当前主机 :8080）
```

小程序真机/换网络时，在 `frontend/.env.local` 设置 `VITE_API_BASE_URL=http://<本机局域网IP>:8080`（参考 `frontend/.env.example`），并放行 Windows 防火墙 8080 入站；不要使用 VMware 虚拟网卡地址。

## 演示数据脚本

`backend/scripts/seed-multi-users.js` 用于向 MongoDB 写入多用户演示数据（在已启动过一次根后端、存在 `demo` 账号后执行）：

```bash
mongosh "mongodb://localhost:27017/readtalk_buddy" backend/scripts/seed-multi-users.js
```

脚本行为：

- 写入 11 个演示账号（`_id` 6–16：linxi、chenmo、zhaoyue、suning、heyan、wangyu、liujia、xiaofan、tangtang、gulin、zhouzhou）；密码哈希复用数据库中 `demo` 账号的当前哈希（即这些账号与 `demo` 同口令，仅作演示数据）。
- 生成 10 份画像、77 场会话、32 个联系人；`zhouzhou`（ID 16）故意保持 0 会话无画像，用于“新用户空态 / 空画像兜底”演示。
- **幂等**：按用户名与 userId 先清理再重建，可重复执行；同时对齐 `counters` 自增序列。
- 日期相对脚本内固定基准时间 `NOW_MS` 生成（默认 `2026-12-27T08:30:00Z`），时间久了可自行修改该常量后再执行。

其他说明：

- `UserEventBackfill` 会在启动时一次性把历史会话回填为 `user_event`（供「活跃分析」使用），以 `analytics_meta` 标记幂等，无需手工执行。
- 管理端、用户端接口的白名单/隐私边界：管理端仅提供平台级匿名聚合与账号/内容治理，不提供查看用户私聊内容、好友关系的入口。

## 校验与测试

```bash
cd backend && ./mvnw test        # 全量单测 + Web 集成测试（需本地 MongoDB；测试账号与审计数据会在用例结束后清理）
cd admin-zbb && npm run type-check && npm run build
cd frontend && npm run type-check && npm run build:mp-weixin
```

## 安全与清理备忘

- 仓库不包含 `application.properties`、任何真实 API Key / HMAC 密钥 / 初始口令；部署时请替换为强随机值。
- 历史测试/探针账号已清理；如本地库里出现 `probe_*`、`t_*`、`tn_*`、`top_*`、`viewer_tmp_*` 等前缀的账号或管理员，属于测试残留，可直接从 `user_account` / `admin_user` 删除（集成测试也会写入临时管理员并在结束时清理）。
- 管理员 token 为带 `tokenVersion` 的 HMAC：退出登录、修改密码、被停用、被重置密码都会使旧 token 立即失效（401）。
- 轮换 `admin.auth.secret` / `user.auth.secret` 会使对应端所有已登录会话立即失效，需要重新登录。
