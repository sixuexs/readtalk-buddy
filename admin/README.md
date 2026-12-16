# 阅谈智伴 · 管理后台（admin）

## 简介与定位

`admin/` 是阅谈智伴的**运营 / 演示管理控制台**，独立于微信小程序前端，以 Web SPA 形式运行。

- **定位**：面向单用户演示版（`userId=1` / 画像文档 `default`）的运营与演示控制台，用于查看训练数据、管理会话与联系人、维护内容配置、审阅后台操作。
- **不做什么**：不做多用户隔离、不做 RBAC（`admin_user.role` 字段预留，本期恒为 `admin`）、不改变小程序既有接口契约（`/api/simulation`、`/api/user`、`/api/plan`、`/api/relation`、`/api/demo` 不受鉴权影响）。
- **前后端关系**：后端能力位于 Spring Boot 工程的 `com.backend.admin` 包，统一挂在 `/api/admin/**`；写操作**复用既有服务**（`SimulationService` / `IntimacyService` / `RelationGraphService`），不复制业务逻辑。

数据来源与小程序完全一致：同一 MongoDB 库 `readtalk_buddy`。

## 技术栈

| 层 | 选型 |
|---|---|
| 框架 | Vue 3.4（`<script setup>` + TypeScript 5.5） |
| 构建 | Vite 5（开发端口 `5173`，`/api` 代理到 `http://localhost:8080`） |
| UI | Element Plus 2.x（全量引入，中文 locale） |
| 状态 / 路由 | Pinia 2 + Vue Router 4（`createWebHistory`） |
| 图表 | ECharts 6 |
| HTTP | axios（`baseURL: '/api/admin'`，超时 120s 以适配重评分等 LLM 操作） |

## 快速开始

### 前置条件

- Node.js ≥ 18 + pnpm
- 后端可运行：JDK 17+、Maven Wrapper、**MongoDB 已启动**（库名 `readtalk_buddy`）
- 后端 `application.properties` 已创建（该文件被 gitignore，需手动创建），并包含 `admin.auth.*` 配置段，键名如下（值自行填写，**切勿把真实密钥提交到版本库**）：

```properties
# HMAC token 签名密钥（生产必须替换为随机长字符串）
admin.auth.secret=<随机长字符串>
# 首次启动且 admin_user 集合为空时创建的默认账号（演示用，登录后请尽快改密）
admin.auth.default-username=admin
admin.auth.default-password=admin123
# token 有效期（小时）
admin.auth.token-ttl-hours=12
```

### 启动后端

```bash
cd backend
./mvnw spring-boot:run      # Windows PowerShell: .\mvnw.cmd spring-boot:run
# 监听 :8080
```

后端启动时会：`AdminBootstrap` 在 `admin_user` 集合为空时创建默认账号；`SimulationConfigSeed` 在 `simulation_config` 缺失时写入默认主题 / 性格（不覆盖后台已有编辑）。

### 安装与开发

```bash
cd admin
pnpm install
pnpm dev                    # http://localhost:5173
```

### 构建与校验

```bash
pnpm type-check             # vue-tsc --noEmit
pnpm build                  # type-check + vite build → dist/
pnpm preview                # 本地预览构建产物
```

> 生产部署时 `dist/` 为纯静态资源，但 axios 的基础路径是相对路径 `/api/admin`，需与后端**同源部署或反向代理** `/api` 到 Spring Boot。

### 默认账号

| 项 | 值 | 说明 |
|---|---|---|
| 用户名 | `admin` | 配置项 `admin.auth.default-username` |
| 密码 | `admin123` | 配置项 `admin.auth.default-password`；**仅演示用，登录后立即通过顶栏「修改密码」更换** |

默认账号仅在 `admin_user` 集合为空的首启时自动创建；已有账号时不会重置密码。

## 功能模块一览

| 路由 | 页面 | 能力 |
|---|---|---|
| `/login` | 登录 | 用户名密码登录，token 存 localStorage；按密码错误、锁定等返回提示 |
| `/` | 数据总览 | 8 张统计卡（会话总数 / 已评分 / 未评分 / 联系人 / 虚拟人物 / 预警数 / 连续训练天数 / 徽章数）+ ECharts：五维能力雷达、总分趋势（近 20 场）、16 项子技能均分、总分分数段分布、亲密度分布 |
| `/conversations` | 会话管理 | 分页表格，按主题、来源（simulation/offline）、评分状态、关键词（主题/性格）筛选；点击行进详情 |
| `/conversations/:id` | 会话详情 | 基本信息、评分面板（五维 + 子技能 + 证据）、消息回放、systemPrompt 折叠查看；**重评分**（复用评分链路）、**删除**（含关联书友亲密度重算） |
| `/contacts` | 联系人管理 | 分页表格，按关键词（姓名）与「仅看预警」筛选；展示亲密度与预警标签 |
| `/contacts/:id` | 联系人详情 | 联系人信息、亲密度四分量明细（归一化值 / 权重 / 加权得分）、预警状态与互动记录；操作：暂不提醒、恢复提醒、重算亲密度、删除联系人 |
| `/content/virtual-characters` | 虚拟人物 | 表格 + 弹窗新增 / 编辑 / 删除；与小程序共用 `virtual_characters` 集合，保存后小程序立即可用 |
| `/content/simulation-config` | 模拟配置 | 主题、角色性格两个列表行内编辑：名称、启用开关、上移/下移排序、增删行；保存后小程序 `/api/simulation/config` 立即生效 |
| `/audit` | 审计日志 | 分页表格，按操作人、动作、时间范围筛选；展示时间、操作人、动作、对象类型/ID、详情、IP |

访问控制：路由守卫在无 token 时跳转 `/login?redirect=...`；接口返回 `code=401` 时清理本地 token 并跳回登录页。顶栏下拉提供「修改密码」「退出登录」。

## 后端 API 摘要

统一前缀 `/api/admin`。除登录外均需请求头 `Authorization: Bearer <token>`。

**错误约定**：HTTP 状态恒为 200，业务码在响应体 `code` 中；失败时 `data` 为 `{message}`。成功时 `code=0` 且 `data` 为业务数据。

| code | 语义 |
|---|---|
| 0 | 成功 |
| 400 | 参数 / 校验失败（如名称为空、配置全禁用、时间格式错误） |
| 401 | 未登录、token 过期或被篡改、用户名或密码错误 |
| 404 | 对象不存在（会话 / 联系人 / 虚拟人物） |
| 429 | 登录失败次数过多（锁定 10 分钟） |
| 502 | 重评分时 LLM 调用或评分解析失败 |
| 500 | 未预期异常兜底 |

### 认证（AdminAuthController）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/auth/login` | 请求 `{username, password}`；返回 `{token, username, expiresAt}`（`expiresAt` 为 epoch 毫秒）。失败 401；失败 5 次锁 10 分钟返回 429 |
| GET | `/auth/me` | 返回 `{username}` |
| POST | `/auth/password` | 请求 `{oldPassword, newPassword}`；新密码至少 8 位（否则 400），成功返回 `{changed:true}`。改密后需重新登录（前端行为） |

### 仪表盘（AdminDashboardController）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/dashboard/overview` | 返回 `{counts, score, subSkills, intimacyDistribution, growth}`：`counts` 为会话/已评分/未评分/来源计数/联系人/虚拟角色/预警总数；`score` 含总分均值、五维均值、5 段分数分布、近 20 场趋势；`subSkills` 恒 16 项（含 `avg/sampleCount`）；`intimacyDistribution` 恒 3 段（0-39 / 40-69 / 70-100）；`growth` 含连续天数/最佳连续/徽章数 |

### 会话管理（AdminConversationController）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/conversations?page&size&theme&origin&scored&keyword` | 分页列表（`page` 从 1 起，`size` 默认 20、上限 200，`createdAt` 倒序）。`origin` 取 `simulation` / `offline`（旧文档 `origin` 为 null 按 simulation 命中）；`scored` 取 `true` / `false` 过滤评分状态；`keyword` 匹配主题或性格（不区分大小写） |
| GET | `/conversations/{id}` | 详情：会话全字段 + `relatedContactName`；不存在 404 |
| DELETE | `/conversations/{id}` | 删除会话，复用 `SimulationService.deleteSession`（关联书友会自动重算亲密度）；返回 `{deleted:true, sessionId}`；不存在 404 |
| POST | `/conversations/{id}/rescore` | 重新评分，复用 `SimulationService.scoreConversation`（含画像 / 计划等事件联动）；无消息返回 400，LLM/解析失败返回 502 |

### 联系人管理（AdminContactController）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/contacts?page&size&keyword&warningOnly` | 分页列表（演示级：全量取数后内存过滤 + 内存分页）。`keyword` 对姓名不区分大小写包含匹配；`warningOnly=true` 仅返回有预警者 |
| GET | `/contacts/{id}` | 返回 `{contact, breakdown, warning}`：完整联系人文档、亲密度四分量明细（`ttl/frequency/depth/quality` 归一化值 + 权重 + 加权得分 + 最终分）、当前预警（无预警为 null）；不存在 404 |
| POST | `/contacts/{id}/dismiss` | 暂不提醒（7 天冷却）；返回 `{dismissed:true, contactId}` |
| POST | `/contacts/{id}/resume` | 恢复提醒；返回 `{resumed:true, contactId}` |
| POST | `/contacts/{id}/recalculate` | 重算并落库亲密度；返回 `{contactId, intimacy}` |
| DELETE | `/contacts/{id}` | 删除联系人（物理删除 MongoDB 文档，复用 `RelationGraphService`）；返回 `{deleted:true, contactId}` |

预警分类与小程序图谱同口径（复用 `RelationGraphService.warningFor`）。

### 内容配置（AdminContentController）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/virtual-characters` | 全部虚拟人物（`createdAt` 倒序），与小程序共用集合 |
| POST | `/virtual-characters` | 请求 `{name, personality, interests[], labels[], description}`；`name` trim 后非空且 ≤64 字（否则 400）；返回保存后的文档 |
| PUT | `/virtual-characters/{id}` | 更新同上字段；不存在 404 |
| DELETE | `/virtual-characters/{id}` | 返回 `{deleted:true}`；不存在 404 |
| GET | `/simulation-config` | 读取 `simulation_config` 单文档（`id="default"`）；文档缺失时返回内存默认文档（**不落库**） |
| PUT | `/simulation-config` | 保存配置：校验两列表非空、名称非空白且不重复、各至少一项启用（否则 400）；规范化 name/sort 后覆盖保存并写审计 |

配置项结构：`{name, enabled, sort}`。保存后小程序 `GET /api/simulation/config` 立即返回启用项（按 `sort` 升序），响应契约不变（仍为 `{themes: string[], personalities: string[]}`）；配置缺失或读取异常时回退后端 `SimulationDefaults` 硬编码默认值。

### 审计日志（AdminAuditController）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/audit-logs?page&size&username&action&from&to` | 分页查询（`createdAt` 倒序，`size` 默认 20、上限 200）。`username`/`action` 精确匹配；`from`/`to` 为 ISO 本地日期时间（如 `2026-11-27T00:00:00`），格式非法 400 |

审计文档字段：`username`、`action`、`targetType`、`targetId`、`detail`、`ip`、`createdAt`。

已记录的 `action`：`login`、`login_failed`、`password_change`、`conversation_delete`、`conversation_rescore`、`contact_dismiss`、`contact_resume`、`contact_recalculate`、`contact_delete`、`character_create`、`character_update`、`character_delete`、`sim_config_save`。审计写入失败只记日志，不阻断业务操作。

## 鉴权与安全说明

### 机制

- **拦截范围**：`AdminAuthInterceptor` 拦截 `/api/admin/**`，放行 `POST /api/admin/auth/login` 与 `OPTIONS` 预检；小程序既有接口（`/api/simulation`、`/api/user`、`/api/plan`、`/api/relation`、`/api/demo`）完全不受影响。
- **token**：服务端自建 **HMAC-SHA256 无状态 token**，格式 `base64url(payload).base64url(signature)`，payload 为 `{"u": 用户名, "e": 过期秒级时间戳}`；默认 TTL 12 小时（`admin.auth.token-ttl-hours`），签名密钥为 `admin.auth.secret`。未引入 jjwt / Spring Security 过滤器链。
- **密码**：BCrypt 哈希存储（仅依赖 `spring-security-crypto` 一个库），`admin_user.passwordHash`。
- **登录防爆破**：同用户名连续失败 5 次锁定 10 分钟（返回 429）。**锁定状态在进程内存中**，重启后端即清零。
- **失败响应**：HTTP 状态 200 + `{code:401, data:{message:"未登录或登录已过期"}}`，由拦截器直接写回。
- **前端**：token 与用户名存 `localStorage`（`admin_token` / `admin_username`），请求由 axios 拦截器自动附加 `Authorization`；401 时清 token 并跳登录页。

### 生产注意事项（重要）

本后台定位为**开发 / 演示级**，默认配置不可直接上生产：

1. **必须更换默认密码**：首次登录后立即修改 `admin` 密码（或直接改 `admin.auth.default-password` 后再首启）。
2. **必须更换签名密钥**：`admin.auth.secret` 使用随机长字符串，且不要提交到版本库；密钥泄露等于可伪造任意管理员 token。
3. **无 HTTPS**：生产必须置于 HTTPS 之后，否则 token 明文传输。
4. **无 RBAC**：只有「已登录 / 未登录」两态，任何管理员可执行全部操作；`admin_user.role` 仅为后续扩展预留。
5. **限流为单实例内存态**：登录锁定不跨实例、不持久化，无法替代网关层限流。
6. **token 无法服务端撤销**：无黑名单/会话表，登出仅清前端存储，token 在 TTL 内仍有效；修改密码**不会**使旧 token 失效。因此建议缩短 TTL，并在生产引入会话或黑名单机制。
7. **审计仅落库**：`admin_audit_log` 供查询，未做防篡改 / 归档 / 告警。
8. **CORS**：后端对 `/api/**` 开放跨域（既有配置），生产应改为白名单来源。

## 集成冒烟脚本

`admin/scripts/` 下有两个 PowerShell 脚本，均为**接口级集成验证**，需后端 + MongoDB 已启动，且默认账号未改密。

```powershell
# 只读 + 配置回写 + 契约一致性（15 个用例）
pwsh -File admin/scripts/smoke-admin-api.ps1
pwsh -File admin/scripts/smoke-admin-api.ps1 -BaseUrl http://localhost:8080

# 写操作链路（9 个用例；可重复执行、自清理）
pwsh -File admin/scripts/smoke-admin-write.ps1
```

### `smoke-admin-api.ps1` 覆盖

登录成功 / 错误密码 401 / 无 token 401 / `me` / 仪表盘结构（`subSkills` 16 项、亲密度 3 段）/ 会话列表与详情 / 联系人列表与详情（四分量）/ 虚拟人物列表 / 模拟配置读取与原样回写 / **小程序 `/api/simulation/config` 契约不变且与后台配置一致** / 审计含 `login` 与 `sim_config_save` / 小程序既有接口不受鉴权影响。

### `smoke-admin-write.ps1` 覆盖

联系人「冷却 → 详情 `dismissed=true` → 恢复」、亲密度重算、虚拟人物创建 / 更新 / 名称校验 400 / 删除（自清理）、**禁用主题后小程序 config 立即剔除、还原后恢复**、配置全禁用 400、审计含全部写操作动作。

> 提示：两个脚本会把 `simulation_config` 临时改回原值；若中途失败，可再次执行或在后台「模拟配置」页手动校正。脚本断言依赖默认密码，改密后需同步修改脚本内的账号。

## 目录结构

```
admin/
  index.html                    SPA 入口（title: 阅谈智伴 · 管理后台）
  package.json / pnpm-lock.yaml
  pnpm-workspace.yaml           onlyBuiltDependencies（esbuild / vue-demi）
  vite.config.ts                端口 5173，/api → localhost:8080，alias @ → src
  tsconfig.json
  scripts/
    smoke-admin-api.ps1         接口冒烟（15 例）
    smoke-admin-write.ps1       写操作冒烟（9 例）
  src/
    main.ts                     createApp + Pinia + Router + Element Plus(zh-cn)
    App.vue
    api/                        http.ts（axios 实例/拦截器/api 封装）、auth、dashboard、
                                conversations、contacts、content、audit
    types/                      auth、common(PageResult)、dashboard、conversations、
                                contacts、content、audit
    stores/auth.ts              token/username + login/logout（localStorage 持久化）
    router/index.ts             路由表 + 登录守卫
    layouts/AdminLayout.vue     侧边菜单 + 顶栏（改密 / 登出）
    components/                 StatCard、ChartPanel、useEcharts、
                                ChatReplay、EvaluationPanel、EvidenceTable
    views/
      LoginView.vue
      DashboardView.vue
      conversation/ConversationListView.vue、ConversationDetailView.vue
      contact/ContactListView.vue、ContactDetailView.vue
      content/VirtualCharacterView.vue、SimulationConfigView.vue
      audit/AuditLogView.vue
    utils/format.ts             时间/数值格式化
```

后端对应包（`backend/src/main/java/com/backend/admin/`）：

```
com.backend.admin
  controller/   AdminAuthController、AdminDashboardController、AdminConversationController、
                AdminContactController、AdminContentController、AdminAuditController
  service/      AdminAuthService（登录/改密/锁定）、AdminAuditService（审计收口）、
                AdminAuditQueryService、AdminDashboardService、AdminConversationService、
                AdminContactService、AdminContentService
  security/     AdminTokenService（HMAC token）、AdminAuthInterceptor（/api/admin/** 鉴权）
  config/       AdminWebConfig（注册拦截器）、AdminBootstrap（默认账号）
  document/     AdminUserDocument(admin_user)、AdminAuditLogDocument(admin_audit_log)
  repository/   AdminUserRepository、AdminAuditLogRepository
  model/        AdminApiException、LoginRequest、LoginResult、ChangePasswordRequest、
                PageResult、DashboardOverview、ConversationAdminSummary、ContactAdminRow
  AdminExceptionHandler.java    统一映射 com.backend.admin 下异常 → {code, data:{message}}
```

新增的跨包文件：`document/SimulationConfigDocument`、`repository/SimulationConfigRepository`、`seed/SimulationConfigSeed`、`constant/SimulationDefaults`。既有类的增量改动：`SimulationService.getConfig()`（读配置 + 回退）、`IntimacyService.breakdown()`（四分量明细）、`RelationGraphService.warningFor()`（单联系人预警）、`BackendApplication`（`@EnableMongoRepositories` 增加 `com.backend.admin.repository`）。

## 已知边界

- **单用户演示版**：所有数据归属 `userId=1` / `default`，无用户切换、无多租户隔离。
- **演示级安全**：无 HTTPS、无 RBAC、无分布式限流、token 存 localStorage 且不可服务端撤销；默认密码与签名密钥生产必须更换（见上节）。
- **MySQL 不参与后台**：后台全部读写 MongoDB（`conversations`、`contacts`、`virtual_characters`、`user_profile`、`admin_user`、`admin_audit_log`、`simulation_config`）。MySQL `contact` 投影仍由小程序链路的既有事件维护，后台不直接写 MySQL。
- **聚合为演示级实现**：仪表盘全量拉取后内存聚合；联系人列表逐个调用 `warningFor`（内部每次全量 `checkAllContacts`），复杂度约 O(n²)，数据量增长后需改为批量/聚合查询。
- **无前端单元测试**：验证手段为 `pnpm type-check`、`pnpm build` 与两个冒烟脚本；后端 admin 测试类位于 `backend/src/test/java/com/backend/admin/`（随 `./mvnw test` 全量执行）。
- **前端未做权限级菜单显隐 / 操作二次确认之外的保护**：所有已登录管理员看到相同菜单。
