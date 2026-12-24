# AI 使用记录

> 课程要求：凡使用 AI 工具，须在报告附录提交本记录，包含「遇到的问题 / 需求描述」「设计的 Prompt」
> 「AI 生成的初始代码」「人工审查或修改记录」。
>
> 本文件**按开发时间顺序持续追加**，不做事后补写。每次 AI 参与后立刻记录，
> 包括 AI 给错、被人工改掉的部分——这部分恰恰是答辩时最容易被追问的。

---

## 记录 1 | 2026-11-25 | 需求分析与数据库建模

### 1. 问题 / 需求描述

选题确定为《明日方舟》集成战略 Wiki 后，我最初设计的表结构是 6 张：
`sys_user`、`user_profile`、`is_relic`、`is_event`、`event_relic`、`is_edit_request`。
需要确认这套结构是否满足课程要求的「不少于 6 张核心业务表」以及「至少三种关联关系」。

### 2. 使用的 Prompt

```
我的大作业要求是：表数量不少于 6 张、必须体现 1:1 / 1:N / M:N 至少三种关系、
禁止简单的"主-子"两级表设计。我的初版设计是：
sys_user、user_profile（1:1）、is_relic、is_event、event_relic（M:N）、is_edit_request（1:N）。
请指出这套设计中会导致扣分或实现困难的问题，并给出修改建议。
不要直接给我建表语句，先讲清楚每个问题为什么是问题。
```

### 3. AI 给出的判断（原文要点）

1. 表数量刚好卡在 6 张，且 `sys_user`/`user_profile` 有一半会被算作系统基础表，存在被判定为"核心表不足"的风险；
2. `is_edit_request` 的修改目标同时可能是藏品或事件，属于**多态关联**，`target_id` 无法建真外键，约束合理性会失分；
3. 缺少"审核通过后落库的版本表"，协同编辑只能改不能回滚，也无法对比差异；
4. "出现层数"脱离主题没有参照系——同一个"第 3 层"在不同集成战略主题里含义不同。

### 4. 人工审查与修改

| 结论 | 说明 |
|---|---|
| 采纳 | 新增 `is_theme`（主题）表，事件与藏品都挂在主题下；"层数"变成主题内的相对概念 |
| 采纳 | 新增 `is_revision`（版本快照）表，审核通过时写入，支持 diff 与回滚 |
| 采纳 | 新增 `is_event_option`（事件选项）表，`is_event` 1:N，详情页才讲得清"选哪个" |
| 采纳 | 新增 `is_favorite`（收藏）表，user ↔ relic 再补一个 M:N |
| 部分采纳 | 多态关联**没有**拆成两张申请表（那会让审核端写两套几乎相同的代码），而是保留 `target_type + target_id`，用联合索引 `(target_type, target_id)` + 应用层校验兜底，并在报告中说明这一取舍 |
| 自行补充 | 主表增加 `version` 字段做乐观锁，AI 未提及；这是"两个人同时提交"场景的必要防护 |
| 最终结果 | 10 张核心表 + 2 张辅助表（`sys_operation_log`、`sys_dict`） |

### 5. 落地文件

- `db/schema.sql` — 全部建表语句与索引
- `docs/ai-usage-log.md` — 本记录

---

## 记录 2 | 2026-11-25 | 后端依赖选型与版本确认

### 1. 问题 / 需求描述

课程要求 Spring Boot 3.x + JDK 17 + MyBatis/MyBatis-Plus + MySQL 8。
需要确认三件事：Spring Boot 具体用哪个 3.x 小版本、MyBatis-Plus 与 Boot 3 的配套 starter 是哪个、
JWT 库选型。

### 2. 使用的 Prompt

```
Spring Boot 3.5.x + MyBatis-Plus 的组合，请给出当前可用的稳定版本，
并说明 mybatis-plus-boot-starter 与 mybatis-plus-spring-boot3-starter 的区别。
另外 JJWT 0.12.x 的 API 和 0.11 有什么不兼容变化？
```

### 3. AI 给出的初始方案

- Spring Boot `3.5.16`
- `com.baomidou:mybatis-plus-spring-boot3-starter:3.5.18`
- `io.jsonwebtoken:jjwt-api / jjwt-impl / jjwt-jackson` `0.12.7`

### 4. 人工审查与修改

| 问题 | 处理 |
|---|---|
| AI 未提及 MyBatis-Plus 3.5.9 起把依赖 JSqlParser 的插件（含分页 `PaginationInnerInterceptor`）拆到了独立模块 | 首次 `mvn compile` 报 `找不到符号: 类 PaginationInnerInterceptor`，人工排查后补 `mybatis-plus-jsqlparser` 依赖 |
| AI 建议引入 `spring-boot-starter-security` | 未采纳。整套 Security 过滤链对本项目过重，答辩时也难以讲透；改为只引 `spring-security-crypto` 用其 `BCryptPasswordEncoder`，鉴权由自写拦截器完成 |
| JJWT 0.12 的 `parserBuilder()` 已废弃 | 按新 API 改写为 `Jwts.parser().verifyWith(key).build().parseSignedClaims(token)` |

### 5. 编译验证

`mvn -DskipTests compile` → BUILD SUCCESS。

---

## 记录 3 | 2026-11-25 | 鉴权方案取舍（JWT vs Session）

### 1. 问题 / 需求描述

课程要求"登录鉴权使用 JWT 或 Session 均可，但需在文档中说明取舍"。
需要一份能写进报告、也能在答辩时讲清楚的对比。

### 2. 使用的 Prompt

```
前后端分离 + Vue3 + Spring Boot 3 的课程项目，JWT 和 Session 各自的真实代价是什么？
不要只列优缺点表格，讲清楚"如果用 Session，我在部署和跨域上具体会多做什么事"。
```

### 3. AI 输出要点

- Session：需要 `JSESSIONID` Cookie，前后端跨域（5173 → 8080）时要配 `withCredentials` +
  服务端 `allowCredentials` + 精确 `allowedOrigin`，且浏览器对 `SameSite=Lax` 的默认策略会拦住跨站 Cookie；
- JWT：无状态，天然适合前后端分离；代价是无法主动失效，只能靠短有效期 + 前端丢弃。

### 4. 人工审查与修改

- 采纳 JWT，有效期定为 **12 小时**（`wiki.jwt.expire-minutes: 720`）；
- 采纳"无法主动注销"这一缺点，并在文档中如实写明，而不是回避；
- 自行补充：注册/登录返回同一句"用户名或密码错误"，避免被用来枚举账号（AI 未提及）；
- 自行补充：ThreadLocal 存用户身份后，必须在 `afterCompletion` 清理，否则线程池复用会串号。

### 5. 落地文件

- `docs/auth-design.md`
- `backend/src/main/java/com/arknights/wiki/security/`

---

## 记录 4 | 2026-11-25 | 初始化数据的密码哈希

### 1. 问题 / 需求描述

`seed.sql` 里要写入内置账号，但数据库里只能存 BCrypt 密文。
直接在网上抄一个 `$2a$10$...` 的哈希无法验证它对应的明文是不是 `admin123`。

### 2. 使用的 Prompt

```
我需要给 seed.sql 准备 admin123 和 123456 两个密码的 BCrypt 哈希，
要求能验证哈希与明文确实匹配，不要直接给网上的示例哈希。
```

### 3. AI 给出的方案

用项目自身的 `spring-security-crypto` 生成，并当场回验：

```java
BCryptPasswordEncoder enc = new BCryptPasswordEncoder(10);
String hash = enc.encode(raw);
System.out.println(enc.matches(raw, hash));   // 必须为 true
```

### 4. 人工审查与修改

| 问题 | 处理 |
|---|---|
| 先尝试 `pip install bcrypt`，沙箱环境安装失败 | 改用 Java 方案，直接复用项目依赖，避免引入额外环境 |
| 首次运行报 `NoClassDefFoundError: org/apache/commons/logging/LogFactory` | 补上 `spring-jcl` 到 classpath |
| PowerShell `Set-Content -Encoding UTF8` 写出的文件带 BOM，`javac` 报"非法字符 '\ufeff'" | 改用 `[System.IO.File]::WriteAllText` + `UTF8Encoding($false)` |

### 5. 验证结果

两个哈希的 `matches` 均返回 `true`，再写入 `db/seed.sql`。

---

## 记录 5 | 2026-11-25 | 前端骨架与协同编辑交互

### 1. 问题 / 需求描述

需要 Vue3 + Vite + Element Plus 的前端骨架，重点是"藏品池筛选 + 详情抽屉 + 提交修改申请 + 审核页 diff"这条链路。

### 2. 使用的 Prompt

```
用 Vue3 组合式 API + Element Plus 写前端结构，注意三点：
1) axios 拦截器要统一拆 Result 外壳，401 要跳登录；
2) 藏品卡片上用左侧 4px 色条表示稀有度，不要用整卡背景色；
3) 审核页要把 before_json / after_json 逐字段对比渲染成红绿差异，
   只展示真正变化的字段。
给出目录结构与关键代码，不要写成一个巨型组件。
```

### 3. AI 给出的初始代码

- `api/request.js` 拦截器 + `api/index.js` 按模块分组的接口函数；
- `stores/user.js` 只存 token 与用户信息；
- `components/EditRequestDialog.vue`（提交申请）、`components/RequestDetailDrawer.vue`（审核 diff）；
- 页面：藏品池、事件、我的申请、审核、个人中心。

### 4. 人工审查与修改

| 问题 | 处理 |
|---|---|
| AI 在 axios 拦截器里直接 `import router`，会形成 `request → router → 页面 → api → request` 的循环依赖 | 改为在 401 分支内 `await import('@/router')` 动态引入 |
| AI 把登录请求写进了 pinia store | 移到视图层，store 只保留状态与持久化，避免 `store → api → store` 循环 |
| AI 在审核页把整条 JSON 原样 `pre` 输出 | 改为按字段名映射中文标签、只渲染差异项，答辩时更直观 |
| AI 未处理"未登录用户点收藏" | 补 `ElMessage.warning('登录后才能收藏')` 的前置判断 |

### 5. 落地文件

`frontend/src/` 下共 14 个文件；`npm run build` 通过（1700 模块，8.77s）。

---

## 记录 6 | 2026-11-25 | 联调与冒烟测试

### 1. 问题 / 需求描述

功能写完不等于跑通，需要一套可重复执行、能贴进报告的联调证据。

### 2. 使用的 Prompt

```
写一个不依赖第三方库的 Python 冒烟测试脚本，覆盖：
公开查询、401/403 边界、提交申请、重复提交拦截、审核落库、
版本快照、重复审核 409、乐观锁冲突 409。
每步打印 PASS/FAIL，最后汇总。
```

### 3. 人工审查与修改

| 问题 | 处理 |
|---|---|
| AI 的第一版把"超稀有藏品数"写死为 4，实际种子数据是 5 条 | 改为按真实数据校正断言 |
| 中文关键词直接拼进 URL，`urllib` 报 `UnicodeEncodeError` | 补 `urllib.parse.quote` |
| Windows 控制台中文乱码 | 脚本内 `sys.stdout.reconfigure(encoding='utf-8')` |

### 4. 结果

21 项断言全部通过，脚本落在 `scripts/smoke_test.py`。

---

## 记录 7 | 2026-12-12 | 真实数据接入：藏品与通宝的建表取舍

### 1. 问题 / 需求描述

拿到两份真实数据表（岁的界园志异 294 件藏品 + 40 枚通宝；沉沦者的黑流树海 96 件藏品），
需要决定：藏品和通宝是合成一张表，还是各建一张。

### 2. 使用的 Prompt

```
我的两份数据表里，藏品有「类型」（多元奇物、斗争之物…），通宝也有「类型」（花、厉、衡）。
是不是可以合并成一张表，用一个 category 字段区分？请结合字段差异说明利弊，
不要直接给建表语句。
```

### 3. AI 给出的判断

建议分表，理由是同名列语义冲突：藏品的「类型」是品目，通宝的「类型」是五行属性；
合并后所有查询都要靠 `if category='通宝'` 绕开，且通宝没有编号/价格/交换等字段，
会带来大量 NULL。同时指出通宝应属于同一层级（都挂在主题下），彼此之间不需要外键。

### 4. 人工审查与修改

| 决策 | 说明 |
|---|---|
| 采纳分表 | 新增 `is_coin`，与 `is_relic` 并列挂在 `is_theme` 下 |
| 自行补充 | `is_relic.rarity` 从 `TINYINT` 改成 `VARCHAR(8)` 存 `t0`–`t3`——数据源就是档位记号，不做无依据的数值映射 |
| 自行补充 | 增加 `code / price / trade_price / tradeable / remark`，两个主题字段不同，用可空列承载 |
| 修正 | AI 初版把「待补充」当作普通字符串入库；改为统一转 `NULL`，前端渲染灰色「待补充」，避免污染筛选与统计 |
| 修正 | 事件表是合并单元格，AI 未提及；在导入脚本里做向下填充，否则 5 个事件会变成 1 个 + 4 个空名 |
| 用户反馈 | 通宝只有「花 / 厉 / 衡」三类，原表 `历` 是笔误；据此修正了类型白名单、字典与前端单选框 |

### 5. 落地文件

- `db/schema.sql`（is_relic 改造 + is_coin 新增）
- `scripts/import_xlsx.py`（xlsx → SQL，可重复执行）
- `db/real_data.sql`（生成产物，390 藏品 / 40 通宝 / 5 事件 / 17 选项）

---

## 记录 8 | 2026-12-12 | 联调与冒烟测试

### 1. 问题 / 需求描述

功能写完不等于跑通，需要一套可重复执行、能贴进报告的联调证据。

### 2. 使用的 Prompt

```
写一个不依赖第三方库的 Python 冒烟测试脚本，覆盖：
公开查询与筛选、401/403 边界、提交申请、重复提交拦截、审核落库、
版本快照、通宝审核链路、重复审核 409、乐观锁冲突 409。
每步打印 PASS/FAIL，最后汇总。
```

### 3. 人工审查与修改

| 问题 | 处理 |
|---|---|
| 第一版把藏品数量写死成 24 条，换成真实数据后全部失效 | 改为断言真实总量（390 件 / 40 枚 / 5 个事件） |
| 第一版用固定 id=8 的藏品做审核测试 | 改为先查列表取第一条，避免数据重建后脚本失效 |
| 中文关键词直接拼进 URL，`urllib` 报 `UnicodeEncodeError` | 补 `urllib.parse.quote` |
| Windows 控制台中文乱码 | 脚本内 `sys.stdout.reconfigure(encoding='utf-8')` |

### 4. 结果

30 项断言全部通过，脚本落在 `scripts/smoke_test.py`。

---

## 记录 9 | 2026-12-12 | 通宝与零件合并为 is_token

### 1. 问题 / 需求描述

我提出："黑流树海的零件和界园的通宝是相似的，都是玩家节点行动的依据，可以按通宝的做法处理。"

### 2. 我的判断

零件表 5 列（名称 / 种类 / 稀有度 / 描述 / 效果），通宝表 5 列（类别 / 名称 / 稀有度 / 描述 / 效果），
**字段完全同构**，只是类别词表不同（自然物·加工品·概念体 vs 花·厉·衡），且永不同时出现在同一主题。
如果照搬通宝再建一张 `is_part`，会出现两张一模一样的表、两套 Service/Controller/前端页面。

### 3. 落地做法

改为单表 `is_token`，用 `kind`（COIN / PART）区分，类别列 `category` 由 `kind` 限定词表：

```sql
is_token(theme_id, kind, category, name, rarity, description, effect, ...)
UNIQUE KEY (theme_id, kind, name)
KEY (theme_id, kind, category)
```

后端一个 `TokenService` 同时服务两类；前端一个 `TokenPoolView` 组件，
`/coins` 与 `/parts` 两条路由通过 `props: { kind }` 复用，切换路由时 watch 重新拉数据。

### 4. 审核链路的兼容

`is_edit_request.target_type` 新增 `PART`，与已有的 `COIN` 一起映射到 `is_token`；
`EditRequestService` 里用一个 `isTokenType()` 判断，避免为两类再写一遍落库逻辑。

### 5. 人工审查

| 问题 | 处理 |
|---|---|
| 一开始我建议"照通宝的做法新建 is_part" | 复盘后否掉：字段同构时建两张表是重复，改为单表 + kind |
| 合并后 `is_coin` 的 40 条数据要迁移 | 由导入脚本重新生成 `real_data.sql`，不做手工迁移 |
| 同一组件复用于两条路由 | 加 `watch(() => props.kind)` 重新加载，否则切到零件页仍显示通宝数据 |

### 6. 验证

冒烟测试新增 4 项（零件总量 / 零件种类 / 零件详情 / 通宝与零件不串号）
和 1 条零件审核链路，共 **39 项断言全部通过**。

---

## 记录 11 | 2026-12-12 | 导航重构：主题 → 模块

### 1. 问题 / 需求描述

实际点开界面后发现：两个主题的藏品混在一个池子里，通宝、零件又各自占一个一级菜单。
主题一多，左侧导航会失控，而且「通宝」只属于界园、「零件」只属于黑流，放在一级入口不合逻辑。

目标：一级导航只留「主题」，点进主题后再看该主题专属的模块
（黑流：收藏品 / 事件 / 零件 / 乌托邦 / 实托邦）。

### 2. 使用的 Prompt

```
我的 wiki 现在把藏品池、事件、通宝、零件都做成一级菜单，两个肉鸽主题的数据混在一起。
我想改成：点「主题」先看到全部主题卡片，点进去再显示这个主题自己的模块。
哪些模块属于哪个主题，不要写死在代码里，以后加主题不要再改前端。
```

### 3. 方案与落点

新增 `is_theme_module` 表（`is_theme` 1:N），把「主题拥有哪些模块」变成数据：

```sql
is_theme_module(theme_id, module_code, module_name, sort_order, enabled)
UNIQUE KEY (theme_id, module_code)
```

- 后端 `GET /themes` 直接返回主题 + 模块 + 每个模块的条目数（COUNT 按 code 分派）
- 前端 `/themes/:id` 按模块动态生成页签，模块 code 映射到对应组件
- 一级导航只剩「主题 / 我的申请 / 申请审核 / 个人中心」

### 4. 人工审查与修改

| 问题 | 处理 |
|---|---|
| 三个池子页面原本是路由页，现在要被主题页内嵌 | 改成接收 `themeId` + `embedded` 两个 prop：内嵌时隐藏页面标题与主题选择器，避免出现"页中页" |
| 组件在 `/themes/1` 与 `/themes/2` 间切换时不会重建 | 父组件给每个子组件加 `:key="theme.id"`，强制重新挂载 |
| 乌托邦/实托邦/岁时还没有数据 | 模块表里 `enabled=0`，前端照常展示页签但提示「数据待接入」，不做假页面 |
| 详情页会被菜单生成逻辑误当成菜单项 | 路由 meta 加 `hideInMenu`，菜单过滤掉 |

### 5. 验证

冒烟测试新增 4 项（主题模块顺序、模块条目数、disabled 标记、黑流模块组合），
共 **43 项断言全部通过**。

---

## 记录 13 | 2026-12-15 | 环境词条：乌托邦 / 实托邦 / 岁时

### 1. 问题 / 需求描述

主题页还有三个「待接入」页签：黑流的乌托邦（8 条）、实托邦（10 条，早期/中期/晚期），
界园的岁时（12 条，朦胧/真切/入髓/醒觉）。要求先把这三类做出来，事件↔藏品的关联等
用户把表整理好再说。

### 2. 分析

三张源表结构一致：第一列名称、第二列描述、后面的列是阶段效果，阶段名就在表头里。
差异只是阶段数不同（1 / 3 / 4）。因此可以统一成一个模型：

```
is_modifier(theme_id, kind, name, description)     -- kind: UTOPIA/DYSTOPIA/SHISUI
   └── 1:N is_modifier_stage(modifier_id, stage_order, stage_name, effect)
```

这样不需要为三类各写一套表和服务，前端也只需要一个带阶段渲染的组件。

### 3. 关键实现点

| 点 | 做法 |
|---|---|
| 阶段写入 | 每次整体替换（先删后插），`stage_order` 按数组顺序重排，避开唯一键冲突 |
| 审核快照 | 词条的 before/after 快照需要带上阶段数组，否则审核后看不到阶段变化 |
| 审核落库 | `EditRequestService` 新增 `MODIFIER` 目标分支，阶段通过 `replaceModifierStages()` 整体替换 |
| 前端复用 | 一个 `ModifierView` 组件，`kind` 决定标题与默认阶段名，`/themes/:id` 按模块 code 挂载 |
| 审核页 diff | 阶段效果是数组，`String()` 会变成 `[object Object]`，改为逐行文本对比 |

### 4. 人工审查与修改

| 问题 | 处理 |
|---|---|
| 一审：AI 最初想把乌托邦的单效果单独放主表列，实托邦/岁时才用子表 | 否绝，三类的差异只在阶段数，统一用子表，避免两种读取路径 |
| 词条修改后阶段数量能否丢失 | 冒烟测试专门断言「阶段数量未丢失」，并在前端编辑框禁用删除最后一个阶段 |
| 模块表里三个词条仍是 disabled | 接入后同步把 `is_theme_module.enabled` 改为 1，否则页签仍显示「待接入」 |

### 5. 数据与验证

- 导入：词条 30 条（乌托邦 8 / 实托邦 10 / 岁时 12），阶段效果 86 条
- 冒烟测试增至 **63 项**，全部通过（含词条审核链路与管理员 CRUD）

---

## 记录 14 | 2026-11-25 | 种子数据说明（历史）

`db/seed.sql` 早期版本中的事件名、藏品名与描述为演示用占位文本，已随真实数据接入删除。
当前 `db/seed.sql` 只保留主题、账号与字典；业务数据全部来自 `db/source/` 下的两份真实数据表，
由 `scripts/import_xlsx.py` 转换生成。

> 课程明确禁止"用 AI 伪造测试数据"。因此数据来源、转换规则与「待补充」的处理方式
> 都写在上面的记录里，可追溯到原始表格。

---

## 记录 15 | 2026-12-23 | 事件-藏品 M:N 关联接入

### 1. 问题 / 需求描述

更新后的两份 Excel：黑流树海新增了粉红标亮的 16 件收藏品，并增加了「事件_藏品表」；
两个主题的事件表都新增了「获取藏品」列。需要把事件与藏品的多对多关联真正导进 event_relic。

### 2. 分析

- 黑流收藏品 96→112 件（新增 16 件），界园 294 件，总藏品 406 件
- 事件表：黑流 27 个、界园 39 个，共 66 个；其中界园「传说 / 岁兽残识」14 个
- 界园事件名在不同事件类型下重复（传讯、石山、集印等），原唯一键 (theme_id,name) 会冲突，
  改为 (theme_id,event_type,name)
- 事件层数「岁兽残识」不是数字层，统一记为 floor_min=floor_max=0，前端显示「岁兽残识」
- 「获取藏品」列可能有多个藏品（顿号分隔）、书名号/引号变体；
  黑流《事件_藏品表》的获取渠道还包含节点渠道（诡意行商等），只取其中标注为「事件」的渠道
- 「四时丹青亳」与收藏品表「四时丹青毫」差一字，作为已知错别字别名处理

### 3. 实现

- scripts/import_xlsx.py：
  · 同时解析两个主题的事件表，合并单元格向下填充
  · 解析「获取藏品」列生成 event_relic；《事件_藏品表》中的事件渠道补充关联
  · 事件表空选项行拼接到上一个选项的结果文本
  · 输出未匹配名称清单（仅「同行者」不在收藏品表中）
- db/schema.sql：is_event 唯一键改为 (theme_id, event_type, name)
- 前端：岁兽残识显示与筛选，事件类型补充「传说」

### 4. 结果

- 藏品 406（界园 294 / 黑流 112，含 16 件新标高亮藏品）
- 事件 66 / 选项 200 / event_relic 78 条
- 冒烟测试增至 66 项，全部通过（含事件↔藏品正反查）

---

## 记录 16 | 2026-12-24 | 界园事件模块 + 事件→藏品跳转

### 1. 问题 / 需求描述

用户更新了源表：黑流树海新增“同行者”，四时丹青毫错字已修正，且删除了未完成的《事件_藏品表》；
同时界园主题页面目前只有收藏品/通宝/岁时，没有事件展示；事件详情里关联藏品只能看，不能跳转。

### 2. 修改

- db/seed.sql：界园主题增加 EVENT 模块（排序：收藏品 1、事件 2、通宝 3、岁时 4）
- scripts/import_xlsx.py：
  · 《事件_藏品表》改为可选 sheet，不存在时只从事件表「获取藏品」列生成关联
  · 当前数据：藏品 407（黑流 113，含同行者）、事件 66、关联 79 条
- EventListView.vue：事件详情里关联藏品可点击，跳转到 /themes/:id?module=RELIC&relicId=xxx
- ThemeDetailView.vue：监听 query.module 同步页签
- RelicPoolView.vue：根据 query.relicId 自动打开藏品详情，并监听路由变化

### 3. 验证

- 冒烟测试 68 项全过；新增“界园事件模块”“同行者已关联独活事件”断言
- 前端构建通过

---

## 记录 17 | 2026-12-24 | 历史版本、版本 diff 与管理员回滚

### 1. 问题 / 需求描述

协同编辑已经能“提交申请 → 审核 → 落库 → 写版本快照”，但还缺计划中的最后一段：
用户看不到一条数据的历史版本，不能比较两个版本的内容，也没有管理员回滚入口。
另外此前冒烟测试发现两个边界问题：非管理员访问审核页会跳到不存在的路由；
编辑“岁兽残识”事件时，层数输入把 0 当成空值会变成 1。

### 2. 使用的 Prompt

```
补一下历史版本查看 + 版本 diff + 管理员回滚，然后修复之前分析出的 bug。
要求：
1. 历史版本列表展示版本号、操作人、时间和来源申请；
2. 版本之间按字段做 diff，字段名称与审核页保持一致；
3. 回滚不能删除旧版本，而是生成一个新的版本号，保留完整版本链；
4. 回滚只能管理员操作，后端也必须有权限校验；
5. 同时修复审核页跳转和岁兽残识 0 层被改成 1 层的问题。
```

### 3. AI 给出的初始方案

- 新增 `RevisionVO`，在原有快照字段上补 `operatorName`，不改变快照 JSON 结构；
- `EditRequestService` 增加回滚事务：读取指定版本快照 → 写回对应的藏品/事件/通宝/词条 →
  追加一条新的版本记录；版本表只增不减；
- 新增 `POST /edit-requests/revisions/{revisionId}/rollback`，加 `@AdminOnly` 与操作日志切面；
- 前端抽出 `utils/diff.js` 共用审核页和版本历史页的字段映射；
- 新增 `VersionHistoryDrawer.vue`，在藏品、事件、通宝/零件、词条的详情抽屉中提供入口。

### 4. 审查与修改

| 问题 | 处理 |
|---|---|
| 回滚时直接 `updateById` 无法清空字段 | MyBatis-Plus 默认忽略 null 字段；改用 `UpdateWrapper` 逐字段 `set`，确保旧版本里为空的描述能真正清空 |
| 版本号、实体乐观锁版本号是两套编号 | 回滚时实体 `version` 在旧版本内容 +1，同时 `is_revision.version_no` 也追加下一个号，二者都递增但各自用于不同目的 |
| 回滚是否应删除后续版本 | 否；追加新版本，保证版本链可追溯，也允许再次回滚 |
| 词条快照是否包含阶段效果 | 回滚时必须连 `is_modifier_stage` 一起恢复，否则只回滚主表会出现“阶段错位” |
| 普通用户能否调用回滚接口 | 不能；前端隐藏按钮只是交互层，后端仍用 `@AdminOnly` 强制校验 |
| 版本 diff 字段名出现两套 | 抽出 `frontend/src/utils/diff.js`，审核抽屉和版本抽屉共用同一字段映射 |
| 岁兽残识事件被改成 1 层 | 输入框最小值为 1 且使用了 `floorMin || 1`；改为最小值 0、`?? 1`，同时统一事件层数显示函数 |
| 非管理员访问 `/review` 跳转失败 | 路由守卫里指向已删除的 `relics` 命名路由，改为 `themes` |

### 5. 验证

- 后端 `mvn -DskipTests compile` 通过；
- 冒烟测试扩展到 **87 项**，全部通过，新增覆盖：两个历史版本、操作人昵称、快照内容差异、
  普通用户回滚的 403 边界、回滚不存在版本 404、回滚恢复旧内容、回滚后版本号继续递增、
  词条阶段效果回滚；
- 前端 `npm run build` 通过；
- 单独运行 `frontend/src/utils/diff.js` 的 Node 检查，验证字段顺序、空值与阶段数组的展示。

---

## 记录 18 | 2026-12-24 | 藏品详情反向跳转到事件

### 1. 问题 / 需求描述

事件详情里的关联藏品已经可以点击跳转到藏品页并自动打开详情，但藏品详情里的
“出现在这些事件中”仍然只是静态列表。两个方向中只有一个方向可跳，交互不完整。

### 2. 使用的 Prompt

```
事件详情点击关联藏品可以跳转到藏品详情，那么藏品详情里的相关事件也应该可以点击，
跳回事件页并自动打开对应的事件详情。沿用之前的 query 参数方案，保持主题内上下文。
```

### 3. 实现

- `RelicPoolView.vue`：相关事件条目加悬停态、箭头图标和 `goToEvent(event)`，
  点击后关闭藏品详情抽屉，携带 `module=EVENT&eventId=事件id` 跳转到当前主题页；
- `EventListView.vue`：从路由查询参数读取 `eventId`，在页面挂载或参数变化时自动调用
  `openDetail()`，与之前 `relicId` 自动打开藏品详情的做法保持一致；
- `ThemeDetailView.vue` 已有对 `route.query.module` 的同步逻辑，复用即可完成页签切换；
- 两个方向都只改变当前主题页的 query，不新增接口，也不改变数据结构。

### 4. 验证

- 前端 `npm run build` 通过；
- 检查导航参数：事件 → 藏品使用 `module=RELIC&relicId=...`，藏品 → 事件使用
  `module=EVENT&eventId=...`，两个方向的 query 不会互相残留。
