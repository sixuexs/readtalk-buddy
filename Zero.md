# Zero

本文件为 Coding agent 在此仓库中工作时提供指导。

## 构建与运行

```bash
# 后端 (Spring Boot 3.5.14, Java 17, Maven) — 需要 MongoDB 先运行
cd backend && ./mvnw spring-boot:run    # :8080
./mvnw test                             # 全量测试（含 admin 8 个测试类；集成测试需 MongoDB 运行）

# 前端 (uni-app 3.x, Vue 3 + TypeScript, pnpm) — 微信小程序
cd frontend && pnpm install
pnpm dev:mp-weixin                      # 开发构建 → 微信开发者工具导入 dist/dev/mp-weixin
pnpm build:mp-weixin                    # 生产构建
pnpm type-check                         # vue-tsc --noEmit (TS 4.9)

# 管理后台 (Vue 3 + Vite + Element Plus, pnpm) — 独立 SPA，需后端已运行
cd admin && pnpm install
pnpm dev                                # http://localhost:5173（/api 代理到 :8080）
pnpm build                              # vue-tsc --noEmit + vite build → dist/
pnpm type-check                         # 仅类型检查
```

**MongoDB 必须先启动。** 数据库名 `readtalk_buddy`，无嵌入式 DB。MongoDB 未运行时后端无法启动。

## 架构

```
Frontend (uni-app Vue3, mp-weixin) ──HTTP──▶ Backend (:8080, Spring Boot 3.5, Java 17)
                                              ├── DeepSeek v4-flash (ChatClient)
                                              └── MongoDB localhost:27017 (readtalk_buddy)
```

- **后台管理面**：`admin/` 独立 Vue3 SPA 走 `/api/admin/**`（`com.backend.admin` 包，HMAC token 鉴权），复用后端既有服务读写同一 MongoDB；不改小程序链路契约。详见下方「后台管理（admin）」。

### 后端目录结构

```
backend/src/main/java/com/backend/
  controller/   SimulationController — 所有 REST 端点 (/api/simulation/*)
  service/      SimulationService — 对话编排、prompt 构建、AI 评分
  agent/        5 个 ReactAgent (Spring AI Alibaba Graph):
                SimulationAgent, UserProfileAgent, IceBreakAgent, RelationAgent, CommAssistAgent
                每个 Agent 配一个 XxxTools 类 (@Tool 注解暴露给 LLM)
  document/     MongoDB @Document: ConversationDocument, UserProfileDocument, ContactDocument
  repository/   Spring Data MongoDB Repository (3 个)
  store/        ConversationStore — MongoDB CRUD 封装
  model/        Lombok @Data DTO: ApiResponse<T>, ChatMessage, StartRequest 等
  config/       CorsConfig — 允许所有来源跨域
  client/       空目录 — 预留
```

- **Multi-Agent 架构**：5 个特化 ReactAgent。Agent 间通过 **Spring Event** 松耦合通信（如 `ScoringCompletedEvent` → `UserProfileListener` 自动更新画像），共享 MongoDB 读写数据。无中心路由 Agent。
- **LLM**：DeepSeek v4-flash，通过 Spring AI `ChatClient` 调用。API key 及其他 LLM 配置在 `application.properties` 中。
- **ApiResponse<T>** 统一响应格式：`{ code: 0, data: ... }`，只有 `code` 和 `data` 两个字段（无 `message`）。

### 前端目录结构

```
frontend/src/
  pages/
    home/home.vue               占位页面 ("首页" 标题)
    social/social.vue           社交记录列表（完整实现，含 mock 数据降级）
    social/chat-history.vue     chat-history 子页面（不在 pages.json 中，通过 navigateTo 进入）
    relation/relation.vue       关系图谱（完整实现：力导向图 + 通讯录 + 详情抽屉 + 分析面板）
    simulation/simulation.vue   情景模拟（完整实现：配置选择 + 聊天界面 + 键盘适配）
    profile/profile.vue         个人中心（部分实现：菜单项占位）
  components/
    CustomTabBar.vue            5 个 tab 自定义导航栏（中间按钮凸起）
    FloatingActionButton.vue    可展开 "+" 悬浮按钮（扫码连接、沟通辅助）
    relation/                   关系页子组件 (RelationGraphChart, ContactList, PersonDrawer, InsightPanel, StarSearch)
  api/simulation.ts             所有 API 封装 (uni.request)
  types/simulation.ts           Message, Scenario, SessionSummary 等类型
  types/relation.ts             RelationContact, RelationViewMode
  types/relationInsight.ts      关系分析类型
  constants/freshTheme.ts       主题色、图例配色
  constants/relationCopy.ts     关系页文案常量
  utils/                        工具函数 (relationGraph, relationInsight, relationSearch, wx-canvas)
  data/mockRelations.ts         关系模拟数据
  pages.json                    页面路由 + tabBar 配置（非 Vue Router）
```

- **无状态管理库**（无 Pinia/Vuex）。每个页面用本地 `ref`/`reactive`。
- 目标平台 **微信小程序**。用 `<view>`、`<text>`、`<image>` 替代 HTML 标签。**禁止** `window`、`document`、`localStorage`、DOM API。
- API 基础地址硬编码 `http://localhost:8080` 在 `api/simulation.ts`。
- 自定义 tabBar 在 `pages.json` 中声明 `"custom": true`。

## API 端点

所有端点前缀：`/api/simulation`

| 模块 | 端点 | 方法 |
|------|------|------|
| 情景模拟 | `/config`, `/scenario`, `/start`, `/send`, `/history`, `/sessions`, `/score` | GET/POST |
| 用户画像 | `/profile`, `/profile/assess` | GET/POST |
| 关系运维 | `/contacts`, `/contacts/check`, `/contacts/{id}/intimacy`, `/contacts/{id}/drift`, `/contacts/{id}/recover` | GET/POST |
| 破冰分析 | `/icebreak` | POST |
| 沟通辅助 | `/assist/analyze`, `/assist/score` | POST |
| Agent管理 | `/agents`, `/agent` | GET/POST |
| 后台管理（admin） | `/api/admin/**`：`/auth/{login,me,password}`、`/dashboard/overview`、`/conversations[/{id}]`、`/conversations/{id}/rescore`、`/contacts[/{id}]`、`/contacts/{id}/{dismiss,resume,recalculate}`、`/virtual-characters[/{id}]`、`/simulation-config`、`/audit-logs` | GET/POST/PUT/DELETE |

`/api/admin/**` 除 `/api/admin/auth/login` 外均需 `Authorization: Bearer <token>`，响应同样是 `{code, data}`（失败 `data={message}`），详见下方「后台管理（admin）」。

## 前后端命名约定

- **`scenarioId` = `sessionId`**：前端 `sendMessage({ scenarioId })` 传的是 `startSimulation` 返回的 sessionId。两者是同一个值。
- **API 响应解包**：`res.code === 0` → 使用 `res.data`。错误时 `catch` 用 `uni.showToast`。
- **MongoDB 消息存储**：消息以 `MessageItem` 内嵌在 `ConversationDocument.messages[]` 中，不是独立集合。每条消息有 `role` ("self" | "other")、`content`、`timestamp`（epoch ms）。

## 前端强制要求

### 每个 tab 页面必须包含
```vue
<CustomTabBar />
<FloatingActionButton />
```
漏掉 → 底部导航栏消失。CustomTabBar 接管系统 tabBar。

### FAB 与 TabBar 联动
CustomTabBar 点击时 emit `uni.$emit('tab-switch')`，FAB 监听 `uni.$on('tab-switch')` 自动收起。这是通过 uni 全局事件总线实现的。

### 聊天页键盘适配（simulation.vue）
输入框设置 `:adjust-position="false"`，用 `uni.onKeyboardHeightChange` 获取键盘高度，动态调整 `position: fixed` 的 input bar 的 `bottom` 值。**不要改这个模式。**

## 后端注意事项

### `application.properties` 被 gitignore
需手动创建：
```properties
spring.application.name=backend
server.port=8080
deepseek.api.key=sk-...
deepseek.api.url=https://api.deepseek.com
deepseek.api.model=deepseek-v4-flash
deepseek.api.temperature=0.8
deepseek.api.max-tokens=1024
spring.ai.zhipuai.chat.enabled=false
spring.data.mongodb.host=localhost
spring.data.mongodb.port=27017
spring.data.mongodb.database=readtalk_buddy
```

### 评分解析 (scoreConversation)
LLM 返回纯 JSON，Jackson 解析。JSON 必须包含：`expression`, `affinity`, `logic`, `totalScore`（int）、`comment`（string）、`strengths`, `suggestions`（string[]）。解析失败 → `RuntimeException`。

### Agent 新增方式
1. 创建 `XxxTools.java`：`@Component` + `@Tool` 方法
2. 创建 `XxxAgent.java`：`@Component` + `implements Agent`
3. 自动发现注册 — 无需手动配置

## 后台管理（admin）

独立 Vue3 SPA（`admin/`，开发端口 5173）+ 后端 `com.backend.admin` 包，定位**运营 / 演示管理控制台**，贴合单用户演示版（`userId=1` / `default`），不做多用户与 RBAC（`admin_user.role` 仅预留）。前端目录、页面与端点用法见 `admin/README.md`。

**包结构**（`backend/src/main/java/com/backend/admin/`）：

| 子包 | 内容 |
|---|---|
| `controller/` | AdminAuth / AdminDashboard / AdminConversation / AdminContact / AdminContent / AdminAudit 共 6 个，统一挂在 `/api/admin/**`，控制器只透传参数不含鉴权 |
| `service/` | AdminAuthService（登录/改密/失败锁定/默认账号）、AdminAuditService（审计写入收口）、AdminAuditQueryService、AdminDashboardService、AdminConversationService、AdminContactService、AdminContentService |
| `security/` | AdminTokenService（HMAC-SHA256 无状态 token）、AdminAuthInterceptor（`/api/admin/**` 鉴权） |
| `config/` | AdminWebConfig（注册拦截器）、AdminBootstrap（默认账号引导） |
| `document/` `repository/` `model/` | `admin_user`、`admin_audit_log` 文档与仓库；`PageResult`、`DashboardOverview` 等模型 |
| `AdminExceptionHandler` | 仅作用于 `com.backend.admin` 下控制器，异常统一映射为 200 + `{code, data:{message}}` |

**鉴权机制**：

- 拦截 `/api/admin/**`（放行 `POST /api/admin/auth/login` 与 `OPTIONS`）；小程序既有接口不受影响。
- token 为自建 HMAC-SHA256 无状态签名（`base64url(payload).base64url(sig)`，payload 为 `{u, e}`），默认 TTL 12 小时（`admin.auth.token-ttl-hours`），密钥 `admin.auth.secret`。
- 密码用 BCrypt（仅依赖 `spring-security-crypto`，未引入 Spring Security 过滤器链）。
- 登录失败 5 次锁 10 分钟（进程内存态，单实例，重启清零）。
- 默认账号 `admin` / `admin123`（`admin.auth.default-username` / `admin.auth.default-password`），仅在 `admin_user` 集合为空的首启时由 `AdminBootstrap` 创建；**演示默认密码，登录后立即修改**。

**新增集合**（详见后台模块）：

- `admin_user`：管理员账号（username 唯一索引、BCrypt `passwordHash`、`role`、时间戳）。
- `admin_audit_log`：操作审计（username / action / targetType / targetId / detail / ip / createdAt），动作含 `login`、`login_failed`、`password_change`、`conversation_delete`、`conversation_rescore`、`contact_dismiss`、`contact_resume`、`contact_recalculate`、`contact_delete`、`character_create`、`character_update`、`character_delete`、`sim_config_save`。
- `simulation_config`：单文档（`id="default"`）存主题 / 角色性格可编辑配置，元素为 `{name, enabled, sort}`。

**配置可编辑化与回退**：

- `SimulationService.getConfig()` 改为优先读 `simulation_config` 的启用项（按 `sort` 升序），文档缺失 / 读取异常 / 启用列表为空时回退 `SimulationDefaults` 硬编码默认值；`/api/simulation/config` 返回契约不变（`{themes, personalities}`）。
- `SimulationConfigSeed` 仅在文档缺失时写入默认配置，不覆盖后台编辑；保存端校验两列表非空、名称去空白不重复、各至少一项启用（否则 400）。
- 既有类的增量改动仅 4 处、均为新增能力不改旧逻辑：`SimulationService.getConfig()`、`IntimacyService.breakdown()`（四分量明细）、`RelationGraphService.warningFor()`（单联系人预警分类）、`BackendApplication` 的 `@EnableMongoRepositories` 增加 `com.backend.admin.repository` 包。

**错误码约定**：HTTP 恒 200 + `{code, data:{message}}`。`0` 成功、`400` 参数/校验、`401` 未登录/过期/密码错误、`404` 对象不存在、`429` 登录锁定、`502` 重评分 LLM/解析失败、`500` 兜底。

**验证**：`backend/src/test/java/com/backend/admin/` 下 8 个测试类随 `./mvnw test` 全量执行；`admin` 侧 `pnpm type-check` + `pnpm build`；接口级集成冒烟 `pwsh -File admin/scripts/smoke-admin-api.ps1`（15 例）与 `smoke-admin-write.ps1`（9 例），需后端 + MongoDB 运行。

## 模仿文件
- `frontend/src/data/mockRelations.ts` — 关系图谱演示数据
- 关系页组件在 `frontend/src/components/relation/` 下
