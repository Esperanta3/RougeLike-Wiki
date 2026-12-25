# 明日方舟 · 集成战略 Wiki

> Spring Boot 3 + Vue 3 前后端分离课程大作业
> 面向《明日方舟》肉鸽玩法「集成战略」（Integrated Strategies）的玩家协作文档站

## 1. 项目定位

集成战略的攻略信息长期散落在直播录像、贴吧长帖和零散 wiki 页里：事件怎么触发、选项选哪个、
这个藏品哪几层能刷到——玩家缺一个**结构化的、可协作维护的**数据站。

本项目把「主题 → 事件 → 选项」与「藏品」两条数据线做成可筛可选的结构化模型，并在此之上实现
**管理员录入 + 玩家提交修改申请 + 审核落库 + 版本留痕**的协作闭环。

## 2. 技术栈

| 层次 | 选型 |
|---|---|
| 后端 | Spring Boot 3.5.16 / JDK 17 / MyBatis-Plus 3.5.18 |
| 数据库 | MySQL 8.0（utf8mb4） |
| 鉴权 | JWT（无状态，见 `docs/auth-design.md` 中的取舍说明） |
| 前端 | Vue 3 + Vite + Element Plus + Axios + Pinia |

## 3. 目录结构

```
Rougelike_wiki/
├── db/
│   ├── schema.sql          # 建表脚本（16 张表）
│   ├── seed.sql            # 基础数据：主题 / 账号 / 字典
│   ├── real_data.sql       # 业务数据（脚本生成，勿手改）
│   └── source/             # 两份原始数据表（xlsx）
├── scripts/
│   ├── import_xlsx.py      # xlsx → real_data.sql
│   └── smoke_test.py       # 102 项接口冒烟测试
├── backend/                # Spring Boot 后端
│   └── src/main/java/com/arknights/wiki/
│       ├── common/         # 统一返回、异常、分页
│       ├── config/         # MyBatis-Plus、Web、跨域
│       ├── security/       # JWT 工具、拦截器、当前用户上下文
│       ├── entity/         # 实体
│       ├── mapper/         # Mapper
│       ├── service/        # 业务
│       ├── controller/     # 接口
│       ├── dto/            # 入参/出参
│       └── aop/            # 操作日志切面
├── frontend/               # Vue 3 前端
└── docs/                   # 设计文档、接口文档、AI 使用记录
```

## 4. 本地启动

### 4.1 数据库

```bash
mysql -u root -p < db/schema.sql
mysql -u root -p < db/seed.sql       # 主题、账号、字典
mysql -u root -p < db/real_data.sql  # 真实业务数据（脚本生成）
```

`db/source/` 下是两份原始数据表，`db/real_data.sql` 由它们转换而来：

```bash
python scripts/import_xlsx.py        # 读取 db/source/*.xlsx，重新生成 real_data.sql
```

> 转换规则：源表里的「待补充」「null」「-」一律转成 `NULL`，不写入数据库；
> 界面统一渲染成灰色的「待补充」。事件表的合并单元格会向下填充，
> 「区域III至区域V」会解析成 floor_min / floor_max，「岁兽残识」记为 0/0。
> 事件表的「获取藏品」列会生成 `event_relic` 多对多关联；
> 黑流标注为粉红的新藏品也会一并导入。

首次运行前请先创建业务账号（避免应用直接用 root），把 `<你的密码>` 换成自己的：

```sql
CREATE USER IF NOT EXISTS 'wiki'@'localhost' IDENTIFIED BY '<你的密码>';
GRANT ALL PRIVILEGES ON arknights_wiki.* TO 'wiki'@'localhost';
FLUSH PRIVILEGES;
```

### 4.2 后端

先准备本地配置：

```bash
cd backend/src/main/resources
cp application-local.yml.example application-local.yml
# 编辑 application-local.yml，填入上一步设置的数据库密码
```

> `application-local.yml` 已在 `.gitignore` 中，不会被提交。
> 仓库里的 `application.yml` 只包含占位值，也可以改用环境变量
> `WIKI_DB_PASSWORD` / `WIKI_JWT_SECRET` 覆盖。

然后启动：

```bash
cd backend
mvn spring-boot:run
```

默认端口 `8080`，统一前缀 `/api`。

### 4.3 前端

```bash
cd frontend
npm install
npm run dev
```

默认端口 `5173`，开发环境通过 Vite 代理转发 `/api` 到后端。

## 5. 内置账号

| 账号 | 密码 | 角色 |
|---|---|---|
| `admin` | `admin123` | ADMIN（可录入数据、审核申请） |
| `chronicler` | `123456` | USER（可提交修改申请、收藏） |
| `kuranta` | `123456` | USER |
| `sarkaz_momo` | `123456` | USER |

## 6. 验证

后端启动后执行冒烟测试（不依赖第三方库）：

```bash
python scripts/smoke_test.py
```

覆盖 102 项断言：主题模块与条目数、环境词条阶段效果、事件-藏品关联（含反查）、通宝/零件类别校验、
401/403 鉴权边界、提交修改申请、字段白名单、可空字段清空、重复提交拦截、审核落库、字段不被误清空、
版本快照、历史版本对比数据、管理员回滚、重复审核 409、乐观锁版本冲突 409、操作日志分页与筛选。

## 7. 文档

- `docs/auth-design.md` — 鉴权方案取舍（JWT vs Session）
- `docs/api.md` — 核心接口文档
- `docs/ai-usage-log.md` — AI 使用记录（作业要求）
