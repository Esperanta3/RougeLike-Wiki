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

## 记录 7 | 2026-11-25 | 种子数据说明

`db/seed.sql` 中的事件名、藏品名与描述为**演示用占位文本**，由人工按游戏风格撰写，
不是抓取的真实游戏文案。正式提交前需替换为真实数据并注明来源（PRTS 等公开 wiki）。

> 课程明确禁止"用 AI 伪造测试数据"。因此这里如实标注：这批数据仅用于跑通流程，
> 不作为"真实游戏数据"呈现。
