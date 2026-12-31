# admin-zbb · 阅谈智伴管理后台

Vue 3 + Vite + Element Plus + ECharts + Pinia 的管理员控制台，**直接调用根后端 Spring Boot `/api/admin/**` 接口**，不再有独立的内存契约服务与种子数据。

## 运行

前置：根后端 `backend/` 已启动（默认 `http://localhost:8080`，MongoDB 可用）。初始管理员账号由根后端配置 `admin.auth.default-username / default-password` 提供（仅当 `admin_user` 集合为空时创建，仓库不含内置默认口令）；本地演示配置见根后端 `application.properties`，部署时请改强密码并在首次登录后立即修改。

```bash
cd admin-zbb
npm install
npm run dev        # 控制台 http://localhost:5183，/api 代理到 http://localhost:8080
npm run type-check
npm run build
```

换后端地址：`VITE_API_TARGET=http://x.x.x.x:8080 npm run dev`（Vite 代理目标）；也可在 `apps/console/vite.config.ts` 中调整。

## 目录

```
admin-zbb/
├── packages/contracts/      共享类型与接口路径（对齐根后端 /api/admin/** 响应模型）
└── apps/console/            管理员 SPA
    └── src/
        ├── api/             http(鉴权/401) + 各模块接口封装
        ├── views/           总览 / 活跃分析 / 用户 / 管理员 / 内容配置 / 平台治理
        ├── charts/          ECharts 图表构造（雷达 / 柱状 / 子技能 / 趋势 / 活跃趋势 / 留存热力）
        └── router/          路由与菜单
```

## 模块与对应接口

| 模块 | 页面 | 根后端接口 | 能力 |
|---|---|---|---|
| 总览 | `/` | `GET /api/admin/dashboard/overview` | 平台级聚合：注册/启用用户、会话与评分、五维均分、总分分布、16 项子技能、成长概览 |
| 活跃分析 | `/analytics` | `GET /api/admin/analytics/overview|funnel|retention|content` | 活跃趋势（日活 / 训练用户 / 新注册）、新用户激活漏斗、注册周 Cohort 留存热力、主题 / 性格表现与 7 日回访；样本不足时页面明示仅供参考 |
| 管理员 | `/admins` | `GET/POST /api/admin/admins`、`POST /{id}/enable|disable|reset-password` | 管理员账号列表（当前登录标记）、新增、启用停用、重置他人密码；停用 / 重置立即吊销该账号已签发 token；不能停用自己或最后一个启用账号 |
| 用户 | `/users`、`/users/:id` | `GET /api/admin/users`、`GET /{id}`、`POST /{id}/enable|disable` | 账号检索 / 按状态筛选、画像聚合详情（雷达、子技能、评分记录、徽章、周目标）、启用停用（停用即吊销 token） |
| 内容配置 | `/content` | `/api/admin/virtual-characters` CRUD、`GET/PUT /api/admin/simulation-config` | 虚拟人物库；情景模拟主题/性格配置（至少各启用一项） |
| 平台治理 | `/governance` | `GET /api/admin/audit-logs` | 审计日志（管理员 / 动作 / 时间范围筛选、分页） |

## 登录与鉴权

- `POST /api/admin/auth/login` 返回 `{ token, username, expiresAt }`，token 存于 `localStorage`（`admin_zbb_token`），所有请求自动携带 `Authorization: Bearer <token>`。
- 接口返回 `code=401` 时自动清理登录态并跳回登录页；登录接口自身的 401 按普通错误提示。
- 管理员 token 为带版本号（`v` = 账号 `tokenVersion`）的 HMAC：拦截器校验账号存在、启用且版本一致。**退出登录（`POST /api/admin/auth/logout`）、修改密码、被停用、被重置密码** 都会自增 `tokenVersion`，使旧 token 立即失效（401）。
- 修改密码走 `POST /api/admin/auth/password`（校验旧密码），成功后当前 token 也失效，需重新登录。
- 当前根后端为单管理员角色模型（`admin_user`，`role` 预留 RBAC），多管理员账号已支持；控制台按已登录管理员可执行全部管理操作处理。

## 相对旧版的变化

- 删除 `apps/contract-server`（Node 内存契约服务）与 `scripts/` 冒烟脚本，所有页面数据来自根后端真实 MongoDB 数据。
- 删除纯内存演示模块：周挑战/发件箱、关系引擎调参、评分质检（人工重评/回归集/异常）、训练成效、场景库/灰度/沙盒/Prompt、UGC 审核、成本账本、敏感词、举报工单、系统健康、虚拟人物以外的旧内容页。
- 删除对应的 console 路由、API 封装、契约类型与常量；保留并重做了与根后端能力对齐的 4 个模块。
- 按隐私边界移除「会话」「联系人」两个模块及对应根后端接口：管理员不提供查看用户私聊内容、好友关系与关系画像的入口；总览与用户列表同步去掉亲密度、联系人数、预警数等关系维度。审计日志中旧动作文案映射保留用于历史记录展示。
