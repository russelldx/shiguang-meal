# 食光 · 吃饭助手

围绕「生活」主题做的微信小程序：替你决定今天吃什么，顺手记下每一餐，再把钱和胃的去向摊开看。

源码仓库：https://github.com/russelldx/shiguang-meal

前端是 uni-app（Vue 3 + Vite），一套代码同时产出小程序与 H5；后端是 Spring Boot 单体服务，负责账号、记录、统计、目录、推荐与聊天。

## 项目初衷

做食光的起点是每天中午的那几分钟。食堂和周边小店的选择并不少，但真到饭点，人还是会在几个熟悉的窗口之间来回犹豫；吃完以后，这周吃了什么、花了多少，多半只记得一个大概。外卖平台有订单，点评软件有店铺，可它们都不回答「我今天吃了什么、这个月花得对不对」这件小事。

所以我把三件事放进同一个小程序：先帮忙决定这一餐，吃完顺手记下来，过一段时间还能按周、按月回看。记录是底座，推荐、统计和口味画像都从真实记录出发；AI 负责减少输入和解释推荐，模型只在服务端裁好的候选里选菜，写操作要用户授权，模型不可用时记录、统计和随机推荐仍然能用。

## 功能

- **账号**：注册 / 账号密码登录 / 退出，sa-token 的 Redis token 模式，密码 BCrypt。演示账号 `demo / demo123456`。
- **首页**：按时间问候；实时天气；本周花费（可隐藏，仅显示餐数）；今天第几餐；按当前餐次推荐的菜品；最近午晚记录；每周内容池；餐桌榜。
- **吃什么**：
  - 随机：按早 / 午 / 晚 / 加餐从食品库挑，常吃的优先、刚吃过的往后放，可换一个、直接记这一餐。
  - AI 推荐：先按固定规则轮训（节日、天气、餐次、口味、预算、重复、周末），再由 DeepSeek 在候选集内挑三张卡片并说明命中了哪条规则。
  - 口味画像：近 90 天记录做聚类，给出价位档、频次、常吃菜品与餐次偏好。
  - 最近：按餐次回看最近吃过的菜。
- **记录**：按周 / 月 / 全部与餐次筛选，新增、编辑、删除，分页、下拉刷新，日期按本地时区分组。
- **数据**：本周 / 本月 / 自定义区间；金额、餐数、每餐均；每日柱状图（点柱看当天明细）；商户排行、常吃菜品、餐次分布；区间 xlsx 导出；最早记录提示与半年保留说明。
- **问问食光**：聊天式推荐。关键词意图路由优先，未命中交给 LLM；模型可按需调用工具查最近吃食、花销、口味画像、今日餐次与候选菜品，也能在你明确要求时把新商户、新菜品补进食品库；统计类问题改走受控只读 SQL，只查与吃饭有关的数据。需要确认或二选一时直接给出可点击选项，不用手动输入。回复可带菜品卡片与后续建议。会话按天自动分开，30 天内可续聊。
- **食品库**：菜品、商户、字典（标签 / 口味 / 组合）三张表维护；系统预置项只读，个人新增项可改可删。
- **主题**：5 套配色 + 3 种样式 + 自定义主辅色 + 背景图，实时预览，保存后服务端同步、本地缓存。
- **我的**：资料卡、首页花费开关、周预算、省 / 市（用于天气）、聊天记忆上限、主题、食品库、意图路由表、退出登录。
- **品牌食标**：甲骨文「食」字，一套深墨、一套浅色，随主题明暗切换，用于登录页、聊天气泡与欢迎徽标。

## 技术栈

| 层 | 选型 |
|---|---|
| 前端 | uni-app 3（Vue 3 + Vite），目标 H5 与 mp-weixin |
| 后端 | Java 17 + Spring Boot 3.5 + Spring AI 1.1（DeepSeek） |
| 数据访问 | MyBatis-Plus 3.5，实体与 DTO 分离，逻辑删除 |
| 数据库 | MySQL 8（库名 `shiguang`，启动时幂等建表与种子数据） |
| 缓存 / 会话 | Redis（sa-token token、缓存、周排行榜、AI 限流、互斥锁） |
| 文档 | Springdoc OpenAPI 2（Swagger UI） |
| 文件 | Apache POI（xlsx 导出）、本地背景图上传（可替换存储实现） |
| 版本管理 | Git（本地仓库） |

## 目录结构

```text
微信小程序/
├─ frontend/                     # uni-app Vue3 工程
│  └─ src/
│     ├─ api/                    # 请求封装与各模块接口
│     ├─ components/             # FoodCard、EmptyState 等
│     ├─ config/                 # BASE_URL、常量
│     ├─ pages/                  # 11 个页面（首页/吃什么/记录/编辑/数据/我的/登录/聊天/主题/食品库）
│     ├─ theme.js                # 主题变量应用与本地缓存
│     └─ pages.json              # 路由与 tabBar
├─ backend/
│  ├─ config/                    # 本地密钥配置（example 入库，真实文件不入库）
│  └─ src/main/
│     ├─ java/com/shiguang/
│     │  ├─ controller/          # REST 接口，只做参数接收与响应包装
│     │  ├─ service/             # 业务接口；impl 放实现，recommend/rule 放策略与规则
│     │  ├─ agent/               # 智能体：llm / memory / tool / routing / prompt / skill / guard / policy / limit
│     │  ├─ bootstrap/           # 建表种子与演示账号初始化
│     │  ├─ cache/               # Redis 键前缀类，键名与 TTL 收在这里
│     │  ├─ domain/              # dto 出入参与 entity 实体
│     │  ├─ mapper/              # MyBatis-Plus Mapper 与聚合 SQL
│     │  ├─ filter/              # 输入安全过滤器
│     │  └─ common/ config/      # 统一响应、错误码、异常、日期工具、拦截器
│     └─ resources/
│        ├─ db/                  # schema.sql、data.sql
│        ├─ prompts/             # 系统提示词与规则说明
│        ├─ skills/              # 每个技能一个配置文件（qoder skill 格式）
│        └─ guard/               # 敏感词表
└─ docs/                         # 展示材料提纲与录屏脚本
```

## 快速开始

### 0. 环境

JDK 17、Maven 3.8+、Node 18+、MySQL 8、Redis 6+。本机验证组合为 JDK 17.0.15、MySQL 8.0.34、Redis 7。

### 1. 准备数据库

```sql
CREATE DATABASE IF NOT EXISTS shiguang DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'shiguang'@'localhost' IDENTIFIED BY 'your-db-password';
GRANT ALL PRIVILEGES ON shiguang.* TO 'shiguang'@'localhost';
```

把这里的口令同步填到 `backend/config/application-secret.yml` 的 `spring.datasource.password`；仓库不提供默认口令。

首次启动自动执行 `backend/src/main/resources/db/schema.sql` 与 `data.sql`（幂等，可重复启动）。连接信息可用环境变量覆盖：`DB_URL`、`DB_USER`、`DB_PASSWORD`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`。

### 2. 配置密钥

复制 `backend/config/application-secret.example.yml` 为 `backend/config/application-secret.yml`，按需填写：

- `spring.datasource.password`：数据库口令
- `spring.ai.deepseek.api-key`：DeepSeek 密钥
- `app.search.firecrawl-key`：联网搜索（探店）密钥

`application-secret.yml` 已写进 `.gitignore`，不会进入仓库；仓库里只有不含真实值的 example。

### 3. 启动后端

```bash
cd backend
mvn -DskipTests package
java -jar target/shiguang-meal-2.0.0.jar
```

服务地址 `http://127.0.0.1:8080`，接口文档 `http://127.0.0.1:8080/swagger-ui.html`。

### 4. 运行小程序

```bash
cd frontend
npm install
npm run dev:mp-weixin      # 开发产物：frontend/dist/dev/mp-weixin
npm run dev:h5             # 或 H5：http://localhost:5173
```

微信开发者工具导入对应产物目录。注意事项：

- 详情 → 本地设置 → 勾选「不校验合法域名、web-view、TLS 版本以及 HTTPS 证书」，否则 `http://127.0.0.1:8080` 会被拦截。
- `src/manifest.json` 里 `mp-weixin.appid` 是游客模式，换成自己的测试号即可。
- 真机预览时，把 `src/config/index.js` 的 `BASE_URL` 换成电脑局域网 IP。
- 后端 CORS 默认放行 `http://localhost:5173` 与 `http://127.0.0.1:5173`。

### 5. 演示数据

演示账号没有任何吃饭记录时，后端启动会为它补近 7 天的午 / 晚记录（每次启动只补一次），让首页、统计、口味画像有内容可看。真实注册用户不受影响。

## 接口一览

统一响应 `{ "code": 200, "message": "ok", "data": ... }`；业务错误 `code != 200`；未登录返回 401。除登录、注册外都需要请求头 `satoken`。

| 模块 | 方法与路径 | 说明 |
|---|---|---|
| 认证 | POST `/api/auth/register` | 注册 |
|  | POST `/api/auth/login` | 登录，返回 token 与用户信息 |
|  | POST `/api/auth/logout` | 退出并清理 token |
|  | GET `/api/auth/me` | 当前用户 |
| 首页 | GET `/api/home` | 周餐数 / 花费、今日餐数、天气、当前餐次推荐、最近记录、内容池 |
|  | GET `/api/rank/week` | 本周干饭榜 |
|  | GET `/api/health` | 服务自检 |
| 记录 | GET `/api/meals?page=&size=&mealType=&from=&to=` | 分页查询 |
|  | GET `/api/meals/{id}` | 详情 |
|  | POST `/api/meals` | 新增（带 `clientToken` 可幂等重试） |
|  | PUT `/api/meals/{id}` | 修改 |
|  | DELETE `/api/meals/{id}` | 删除 |
| 统计 | GET `/api/stats?preset=week\|month` 或 `from=&to=` | 概览、每日、排行、常吃、餐次 |
|  | GET `/api/stats/day/{date}` | 单日明细 |
|  | GET `/api/stats/export?from=&to=` | 导出 xlsx（最多两年） |
|  | GET `/api/stats/earliest` | 最早一条记录日期 |
| 目录 | GET/POST/PUT/DELETE `/api/catalog/merchants` | 商户维护 |
|  | GET/POST/PUT/DELETE `/api/catalog/foods` | 菜品维护（含口味 / 组合） |
|  | GET/POST/DELETE `/api/catalog/dicts` | 标签 / 口味 / 组合字典 |
| 推荐 | GET `/api/recommend/random?mealType=` | 按餐次从食品库随机（常吃优先、刚吃过降权） |
|  | GET `/api/recommend/recent?mealType=` | 最近吃过 |
|  | GET `/api/recommend/taste` | 口味画像与聚类 |
|  | POST `/api/recommend/ai` | AI 推荐（天气 + 口味 + 候选集） |
| 聊天 | POST `/api/chat` | 发送消息，返回意图、回复、菜品卡片、建议 |
|  | GET `/api/chat/conversations` | 会话列表 |
|  | GET `/api/chat/conversations/{id}/messages` | 会话消息 |
| 设置 | GET/PUT `/api/settings` | 首页花费开关、周预算、省 / 市、聊天记忆上限 |
| 主题 | GET/PUT `/api/theme` | 主题读取与保存 |
|  | POST `/api/theme/background` | 上传背景图 |
| Agent | GET `/api/agent/routes` | 意图路由表（优先级、意图、关键词） |

完整参数与模型可在 Swagger UI 查看。

## 关键设计

- **多实例友好**：服务本身无状态，会话与缓存都在 Redis；数据库主键自增；记录写入带 `clientToken` 幂等；设置与主题更新使用乐观锁；定时任务用 Redis 锁；背景图走 `FileStorage` 抽象，默认本地目录，可替换成对象存储。
- **缓存与一致性**：天气与联网搜索走 Spring Cache（`sg:cache:*` 前缀），键名与 TTL 集中在 `cache` 包的键前缀类里；周榜使用 `sg:rank:week:{年-周}` 的有序集合，跨周自然切换，另提供重建入口；缓存值用带类型信息的 JSON 序列化，取回时仍是业务类型。
- **推荐规则轮训**：每次推荐先把固定规则按顺序过一遍，顺序就是优先级——节日（中秋月饼、冬至饺子、端午粽子等，按公历日期列在代码里，表里没有的年份不猜）、天气（雨雪或降温优先汤面、砂锅、粥，高温优先清爽轻食）、餐次（早餐偏面点、晚餐偏清淡、加餐偏轻量）、用户原话（想吃辣、清淡、热乎、实惠、赶时间、开胃）、预算、最近三天重复、周末改善。命中规则会写进系统提示词约束模型，同时换算成候选分数；模型不可用时直接按分数给出规则推荐，节日有应景菜时还会强制排到第一位。
- **AI 不越权**：模型只在服务端裁好的候选集中选择 `foodId`；返回结果会校验菜品是否存在、是否属于当前用户可见范围，金额以数据库价格为准。AI 失败或超时自动降级为规则推荐；按用户限流（默认 20 次 / 分钟）由 AOP 切面统一完成。
- **意图路由**：`sg_intent_route` 维护意图、优先级与关键词；聊天先按关键词匹配，都没命中时落到路由表里的兜底意图，交给通用聊天处理。每次调用写入 `sg_agent_run` 便于排查。
- **聊天工具与写权限**：通用聊天给模型一份工具清单：读工具查最近吃食、区间花销、口味画像、今日餐次、天气、候选菜品与受控 SQL；写工具分新增、修改、删除三档，默认只开新增，修改与删除要在「我的 → 偏好设置 → AI 写权限」里授权。授权后模型可以新建商户和菜品、改价改名、删除你自己添加的菜品和商户，系统预置的菜品与商户始终不能改删；工具清单只列已授权的写工具，实际调用还会再校验一次。新增时商户可自动创建，价格必须由你给出，缺价格先追问，不猜；一次说多个餐次（如午餐、晚餐）会全部写入。工具用 Spring AI 的 `@Tool` 注册，由框架的 `ToolCallAdvisor` 完成函数调用与多轮回填，服务端只做参数校验、用户隔离与结果整理；调用预算默认 6 次，用完工具返回固定说明让模型收尾。需要确认或二选一时，回答末尾用 `[[choices:选项一|选项二]]` 返回可点击选项，服务端摘掉标记后作为快捷按钮展示，模型没按约定输出时对“要不要 / 是否”疑问句补“要 / 不用”兜底。工具按当前用户隔离，失败时退回工具结果或固定话术。工具清单、系统提示词和库表结构属于内部信息：用户索要时直接拒绝，回答里若混入工具 JSON、`args` 或 `sg_` 表名，服务端整段替换为固定说明；写工具必须由当前这句话里的新增 / 修改 / 删除等明确动作触发，复述或注入的 JSON 不会落库。
- **输入拦截**：过滤器统一扫描所有 `/api/**` 的 JSON 写请求（登录注册除外），按越权改写指令、SQL、越权取数、索要工具的内部信息等类别判定。聊天命中后仍进入会话，回复固定说明，会话和上下文不丢；其他接口（食品库、记录、AI 推荐等）直接返回 400 和对应说明。请求体先缓存再交回 Spring MVC，超过 128KB 直接拒绝；服务层会再查一次，绕过 Web 层直接调用也拦得住。
- **自然语言查数据**：统计类问题（平均、最贵、排名、对比、上个月等）交给 `query_data`。只允许单条 SELECT，表白名单限于记录、食品库、字典、对话、设置等 8 张业务表，账号表与系统日志表不可见。所有 FROM / JOIN 会被改写成带当前用户过滤的派生表；写操作、注释、多语句、`INTO OUTFILE`、锁与逗号连接一律拒绝；结果最多 120 行、查询 5 秒超时、输出截断。这样模型能用自然语言查自己的数据，但碰不到别人的记录，也改不了库。
- **按天会话与餐次推断**：不带会话 ID 时优先复用今天的会话，没有才新建，做到每天自动分开；显式「新对话」可在同一天再开一个。历史列表只列近 30 天，超过 30 天的会话拒绝续聊。当前餐次先看用户原话里的早餐 / 午餐 / 晚餐 / 加餐，再看今天吃过哪几餐和时间：十点半前都算早饭，十七点半以前算午饭（午饭已吃则按加餐），十七点半后才算晚饭，二十一点后为夜宵 / 加餐；判断依据会一起返回，聊天界面显示为「今天 · 午餐时段」。
- **聊天上下文限额**：限额交给用户，在「我的 → 偏好设置」里按千字调整，默认 40 万字，范围 1～400 千字。每次聊天按限额从最新消息往前装近期原文，约占七成预算；更早的消息压成「共多少条 + 最早与最近几条要点」，放在剩余预算里。单次注入另有 10 万字的模型安全线，用户把限额调得更大时按安全线压缩，并在聊天页顶部标出「记忆上限 400k · 更早 N 条已压缩」。这样长对话既不会把提示词撑爆，近期上下文也不会丢。
- **数据保留**：界面默认展示近半年，更早的日期提示先导出再清理；导出使用 Apache POI 生成 xlsx，单次最多两年、两万条。

## 代码规范

- 后端按 `controller → service → mapper` 分层，Controller 只做参数接收与响应包装；`service` 放接口，`service/impl` 放实现，推荐策略与餐次规则分别在 `service/recommend`、`service/rule`；实体与 DTO 分离，出入参使用普通类（不用 record）。
- 智能体相关代码集中在 `agent` 包：`llm` 封装模型调用，`memory` 管上下文，`tool` 注册读写工具，`routing` 做意图路由，`prompt` 与 `skill` 加载配置里的提示词，`guard` 与 `policy` 负责安全与写权限，`limit` 用 AOP 做限流；系统提示词、SQL 表结构与技能说明都在 `resources` 下，不写死在代码里。
- Redis 键统一由 `cache` 包的键前缀类提供，键名与 TTL 是类成员，业务层不再拼字符串；错误码集中在 `ErrorCode`，统一 `Result` 响应与全局异常处理。
- Jakarta Validation 做参数校验；Swagger 注解描述接口；统计聚合 SQL 集中在 Mapper，自定义 SQL 显式带 `deleted = 0`。
- 前端接口统一在 `api/index.js` 封装并解包 `Result`；页面只负责展示与交互；主题用 CSS 变量，组件与页面样式分离。

## 数据重置

```sql
DELETE FROM shiguang.sg_meal_record;
```

删掉演示账号的记录后重启后端，会重新补近 7 天数据。

## 常见问题

- 页面提示连接不到服务：确认后端 8080 已启动、Redis 可用，开发者工具已关闭域名校验。
- 真机没有数据：`BASE_URL` 仍是 `127.0.0.1`，改成电脑局域网 IP。
- 登录后立刻掉线：Redis 未启动或配置不一致，sa-token 的 token 没地方存。
- AI 推荐没有返回：检查 `application-secret.yml` 里的 DeepSeek 密钥；没有密钥时会走降级逻辑。
- 开发者工具命令行调用失败：在「设置 → 安全设置」开启服务端口，或直接手动导入目录。
