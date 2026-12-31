# 阅谈智伴答辩 PPT · 视觉与内容设计

## 全局视觉约定

### ① 画布与安全区
- 画布 1280×720；padding 左右 60、上下 60；内容区 1160×600（y 60–660）
- 页眉模式 A3：主色顶条 y 0–72，主标 34px Bold 白色并入顶条；内容区 y 88–650；页脚 y 670（左单位与课程，右页码）
- 封面、结束页省略页眉页脚；其余 6 页锁定同一 A3 顶条与页脚位置

### ② 配色方案（学术蓝，全篇锁定）
- 主色 `#1E4FA8`，深色 `#0E3F8C`，浅色 `#E8EFF8` / `#F0F5FC`，中色 `#3D7BD9`
- 警示/对比 `#D9534F`（单页 ≤3%），数据黄 `#FFC107`（单页 ≤3%），金色 0
- 文本 `#1A2230` / `#4A5568` / `#8B97A8`，线框 `#D6DCE5`，背景 `#FFFFFF` / `#F7F9FC`
- 主色占比：封面与结束页 15–20%，内容页 ≤5%；浅底卡为主，深色实色卡全篇 0

### ③ 字体系统
- 中文 `Microsoft YaHei`，西文 `Arial`（≤2 套）；封面英文副标用 `Arial`
- 字号阶梯：封面主标 72 / 封面英文 26 / 页面主标 34 / 卡内标题 26 / 正文 22 / 表格 18 / 注释页脚 15
- 正文行高 1.45，标题行高 1.2

### ④ 视觉母题
- 主色实色顶条（y 0–72）+ 页脚左侧「阅谈智伴 · Java Web 应用开发与系统集成」与右侧两位页码
- 编号方块：浅蓝底 `#E8EFF8` + 主色粗体数字，用于卡片/流程节点编号

### ⑤ 配图清单（全篇 L1 统一为结构化流程/架构 SVG；L2 为真实界面截图）
| 文件 | 级别 | 来源 | 真实内容 | 使用页 |
|---|---|---|---|---|
| 架构 SVG | L1 | SVG | 用户端 / 后台 / 根后端 / 数据库分层与协作 | P2 |
| 功能映射 SVG | L1 | SVG | 用户端 5 模块与后端 6 控制器映射 | P3 |
| 训练链路 SVG | L1 | SVG | 模拟→评分→画像→计划→周报闭环 | P4 |
| admin_dashboard.png | L2 | material | 管理后台平台总览真实界面（3200×1800） | P5 |
| admin_users.png | L2 | material | 管理后台用户列表真实界面（3200×1800） | P5 |
| 鉴权流程 SVG | L1 | SVG | 登录签发→拦截器校验→401 跳转 | P6 |
| admin_governance.png | L2 | material | 审计日志真实界面（3200×1800） | P7 |

所有 L2 截图已按英文重命名并逐张核对内容、比例 16:9、清晰度足够。

## 逐页字段表

### P1 封面（cover / hero / peak）
- title：阅谈智伴 · 基于多智能体协同的社交能力提升平台
- layout：主色顶带 + 论文式居中标题 + 底部信息条
- visual：L3 主色编号徽标「阅」，无 L1 大图
- density：字数约 90 / 图片 0 张 / 留白约 35%
- anti_pattern：禁金装饰、人物照、烟花
- description：中文主标、英文长题、课程名称、小组分工（用户端由队友完成、管理后台由本人完成）、汇报日期

### P2 项目背景与总体架构（content / supporting / valley）
- title：项目背景与总体架构
- layout：左侧背景与分工卡 + 右侧分层架构 SVG + 底部结论条
- visual：L1 分层架构 SVG（占右 58%）
- density：字数约 260 / 图 1 张 / 留白约 15%
- anti_pattern：禁等宽三卡横排、禁把架构缩在角落
- description：真实痛点（社交表达训练缺少可复盘闭环）与系统目标；用户端 user/（uni-app + 独立 Spring Boot/H2/LLM）、管理后台 admin-zbb（Vue 3 调用根后端 /api/admin/**）、统一根后端与 MongoDB 三层协作；说明本人与队友分工边界

### P3 用户端功能与实现（content / supporting / valley）
- title：用户端：训练与关系运维（队友负责）
- layout：左 5 模块编号列表 + 右后端控制器映射矩阵 + 底部技术栈胶囊行
- visual：L1 功能映射 SVG（占右 50%）
- density：字数约 280 / 图 1 张 / 留白约 12%
- anti_pattern：禁只列页面名词不写能力、禁与 P5 版式雷同
- description：首页、社交记录、关系图谱、情景模拟、个人中心五个 Tab 与聊天记录页；后端 ContactController / ProfileController / PlanController / SimulationController / RelationCoachController / DemoController 的职责；uni-app 3 + Vue 3 + TS 与 Spring Boot + JPA + H2 + 硅基流动 Qwen3.5-4B（失败降级本地模板）

### P4 用户端核心链路（content / supporting / valley）
- title：情景模拟、评分与提升闭环
- layout：F1 横向流程链 SVG（5 节点）+ 下部两段实现要点卡 + 底部判断条
- visual：L1 训练闭环流程 SVG（占内容区 55%）
- density：字数约 250 / 图 1 张 / 留白约 15%
- anti_pattern：禁 3 类以上同高并列卡片、禁无数据支撑的夸大表述
- description：开始模拟→多轮对话（累计 3 条自动评分）→五维 16 项子技能评分→画像与证据→周目标/提升计划与周报；后端 PromptBuilder、ScoringService、PlanService 分工与离线降级策略

### P5 管理后台功能与实现（content / hero / peak）
- title：管理后台：运营与治理（本人负责）
- layout：左侧六大模块清单 + 右侧两张真实界面截图上下叠放 + 底部技术栈条
- visual：L2 真实界面截图 admin_dashboard.png 与 admin_users.png（合计占右 52%）
- density：字数约 240 / 图 2 张 / 留白约 12%
- anti_pattern：禁把截图压在文字下、禁截图拉伸变形
- description：总览、活跃分析、用户、管理员、内容配置、平台治理六大模块；Vue 3 + Vite 5 + Element Plus + ECharts + Pinia + Axios，直接调用根后端 /api/admin/**；指标卡、雷达、子技能、漏斗、留存热力等可视化与账号管理能力

### P6 管理后台核心设计（content / supporting / valley）
- title：鉴权、隐私边界与操作审计
- layout：上部鉴权流程 SVG + 下部三张浅底卡（令牌吊销 / 隐私边界 / 审计与配置）
- visual：L1 鉴权流程 SVG（占上部 42%）
- density：字数约 290 / 图 1 张 / 留白约 12%
- anti_pattern：禁深色实色卡、禁三卡内容不足靠留白撑高
- description：带 tokenVersion 的 HMAC 令牌，退出/改密/停用/重置即自增版本使旧令牌 401；管理端仅平台级匿名聚合，不开放私聊与好友关系入口；审计日志记录关键操作，内容配置保存后用户端即时读取

### P7 系统测试与验证（content / supporting / valley）
- title：测试与验证结果
- layout：左侧三项 KPI（254 / 34 / 3）+ 右侧 6 行验证矩阵 + 底部结论条
- visual：L2 真实界面截图 admin_governance.png（左下证据缩略）+ 结构化验证表
- density：字数约 270 / 图 1 张 / 留白约 12%
- anti_pattern：禁只摆数字不写判断、禁虚构测试数据
- description：后端 254 项单测与 Web 集成测试通过，管理后台 34 条功能用例与 17 张界面截图，type-check/build 全通过；退出登录 401、停用用户会话失效、改密旧口令失效、配置即时生效、审计留痕、LLM 离线降级逐项验证

### P8 总结与致谢（ending / hero / peak）
- title：总结与展望
- layout：主色顶带 + 双栏总结卡 + 底部致谢条
- visual：L3 编号徽标，无 L1 大图
- density：字数约 180 / 图片 0 张 / 留白约 30%
- anti_pattern：禁烟花、印章、金装饰
- description：完成用户端训练闭环与管理后台运营治理两部分协作；不足与展望（多用户生产化部署、评分模型与话术推荐优化）；致谢
