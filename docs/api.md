# 核心接口文档

- **Base URL**：`http://localhost:8080/api`
- **统一返回结构**：

```json
{ "code": 200, "message": "操作成功", "data": {}, "timestamp": 1764072000000 }
```

`code` 约定：`200` 成功 / `400` 参数错误 / `401` 未登录 / `403` 无权限 / `404` 不存在 / `409` 并发冲突 / `500` 服务端异常。
前端只按 `code` 判断业务结果，不依赖 HTTP 状态码。

- **鉴权**：除标注「公开」的接口外，均需请求头 `Authorization: Bearer <token>`。
- **角色**：`ADMIN` 可访问标 🛡 的接口，`USER` 仅可访问其余需登录接口。

---

## 1. 认证 `/auth`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| POST | `/auth/register` | 注册 | 公开 |
| POST | `/auth/login` | 登录，返回 JWT | 公开 |
| GET | `/auth/me` | 当前登录用户 | 登录 |

**POST /auth/login**

```json
// 请求
{ "username": "admin", "password": "admin123" }

// 响应 data
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresIn": 720,
  "user": { "id": 1, "username": "admin", "nickname": "档案室主任", "role": "ADMIN",
            "title": "编年史学者", "contributionScore": 300 }
}
```

---

## 2. 主题 `/themes`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/themes` | 全部开放主题，按 sortOrder 升序，**含各自模块与条目数** | 公开 |
| GET | `/themes/{id}` | 单个主题（含模块），主题页使用 | 公开 |

**GET /themes 响应 data（节选）**

```json
[
  {
    "id": 1, "code": "IS6", "name": "岁的界园志异",
    "coverUrl": "/themes/jieyuan.jpg",
    "modules": [
      { "code": "RELIC", "name": "收藏品", "enabled": true,  "count": 294 },
      { "code": "EVENT", "name": "事件",   "enabled": true,  "count": 39 },
      { "code": "COIN",  "name": "通宝",   "enabled": true,  "count": 40 },
      { "code": "SHISUI","name": "岁时",   "enabled": true,  "count": 12 }
    ]
  }
]
```

> 主题有哪些模块由 `is_theme_module` 表决定，不写死在代码里：
> 新增一期主题只需插几行，前端自动生成页签。
> `enabled=false` 表示该类数据尚未接入，前端展示入口但提示「数据待接入」。

---

## 3. 藏品 `/relics`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/relics` | 藏品池分页 + 筛选 | 公开 |
| GET | `/relics/types` | 可选类型列表 | 公开 |
| GET | `/relics/{id}` | 藏品详情（含相关事件） | 公开 |
| POST | `/relics/{id}/favorite` | 收藏 / 取消收藏，返回最新状态 | 登录 |
| POST | `/relics` | 新增藏品 | 🛡 ADMIN |
| PUT | `/relics/{id}` | 修改藏品（乐观锁） | 🛡 ADMIN |
| DELETE | `/relics/{id}` | 逻辑删除 | 🛡 ADMIN |

**GET /relics 查询参数**

| 参数 | 类型 | 说明 |
|---|---|---|
| `themeId` | long | 主题 |
| `rarity` | string | 稀有度档位 `t0`–`t3`；传 `NONE` 表示筛选「未标注」 |
| `relicType` | string | 多元奇物 / 斗争之物 / 巧用珍藏 …… |
| `keyword` | string | 同时匹配名称、描述、效果 |
| `onlyFavorite` | boolean | 仅看当前用户收藏（需登录） |
| `page` / `size` | long | 默认 1 / 12，size 上限 100 |

**藏品返回字段补充**：`code`（编号）、`price`（行商价格，数值单位为源石锭）、`tradePrice`（易与价格，数值单位为生命值）、
`tradeable`（1 可交换 / 0 不可 / null 未标注）、`remark`、`rarityLabel`（缺失时返回「待补充」）。
`tradePrice` 是「岁的界园志异」特有的易与价格，黑流树海的藏品详情不展示该字段。

**PUT /relics/{id}**：请求体必须带 `version`（当前版本号）。版本不匹配返回 `409`，
说明期间有他人修改，前端应提示"刷新后重试"。成功则 `version` 自动 +1。

---

## 4. 事件 `/events`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/events` | 事件分页 + 筛选 | 公开 |
| GET | `/events/types` | 可选事件类型 | 公开 |
| GET | `/events/{id}` | 详情：事件 + 选项 + 关联藏品 | 公开 |
| POST | `/events` | 新增事件 | 🛡 ADMIN |
| PUT | `/events/{id}` | 修改事件（乐观锁） | 🛡 ADMIN |
| DELETE | `/events/{id}` | 逻辑删除 | 🛡 ADMIN |

**GET /events 查询参数**：`themeId`、`eventType`、`floor`（返回该层可能出现的事件，
即 `floorMin <= floor <= floorMax`；`floor=0` 表示「岁兽残识」事件）、`keyword`、`page`、`size`。

**GET /events/{id} 响应 data（节选）**

```json
{
  "id": 1, "name": "猩红剧团", "eventType": "不期而遇",
  "floorMin": 1, "floorMax": 2, "version": 0,
  "options": [
    { "optionOrder": 1, "content": "买票入场", "resultText": "..." }
  ],
  "relics": [
    { "relicId": 3, "name": "褪色的节目单", "rarity": 1, "rarityLabel": "普通",
      "acquireType": "掉落", "probability": 100.00 }
  ]
}
```

---

## 5. 通宝 / 零件 `/tokens`

两者共用 `is_token` 表，用 `kind` 区分：`COIN`（通宝）、`PART`（零件）。

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/tokens` | 分页 + 筛选（需带 `kind`） | 公开 |
| GET | `/tokens/categories?kind=COIN` | 类别列表 | 公开 |
| GET | `/tokens/{id}` | 详情 | 公开 |
| POST | `/tokens` | 新增 | 🛡 ADMIN |
| PUT | `/tokens/{id}` | 修改（乐观锁） | 🛡 ADMIN |
| DELETE | `/tokens/{id}` | 逻辑删除 | 🛡 ADMIN |

查询参数：`kind`（COIN / PART）、`themeId`、`category`、`rarity`（t0–t3 或 NONE）、`keyword`、`page`、`size`。

类别取值：通宝 `花 / 厉 / 衡`，零件 `自然物 / 加工品 / 概念体`。

> 为什么通宝和零件共用一张表、却和藏品分开：前者字段完全同构（类别、名称、稀有度、描述、效果），
> 后者有编号、行商价格、易与价格、能否交换等专属字段，且「类型」是品目。
> 详见 `db/schema.sql` 中 `is_token` 的注释。

---

## 6. 环境词条 `/modifiers`（乌托邦 / 实托邦 / 岁时）

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/modifiers` | 分页 + 筛选（`kind` 必带） | 公开 |
| GET | `/modifiers/{id}` | 详情（含阶段效果） | 公开 |
| POST | `/modifiers` | 新增（可带 `stages`） | 🛡 ADMIN |
| PUT | `/modifiers/{id}` | 修改（乐观锁；`stages` 为 null 则不调整） | 🛡 ADMIN |
| DELETE | `/modifiers/{id}` | 逻辑删除 | 🛡 ADMIN |

`kind` 取值与阶段：

| kind | 名称 | 阶段 |
|---|---|---|
| `UTOPIA` | 乌托邦 | 效果（1 个） |
| `DYSTOPIA` | 实托邦 | 早期 / 中期 / 晚期 |
| `SHISUI` | 岁时 | 朦胧 / 真切 / 入髓 / 醒觉 |

**GET /modifiers/{id} 响应 data（节选）**

```json
{
  "id": 19, "themeId": 2, "kind": "DYSTOPIA", "name": "黑流地脉",
  "description": "黑流的视线无处不在。",
  "stages": [
    { "stageOrder": 1, "stageName": "早期", "effect": "……攻击+10%，生命+10%" },
    { "stageOrder": 2, "stageName": "中期", "effect": "……攻击+20%，生命+20%" },
    { "stageOrder": 3, "stageName": "晚期", "effect": "……攻击+30%，生命+30%" }
  ]
}
```

> 三类词条统一为 `is_modifier`（主表）+ `is_modifier_stage`（1:N 阶段子表），
> 阶段名取自源表表头，新增一类词条只需加数据、不用改模型。
> 修改申请中环境词条的 `targetType` 为 `MODIFIER`。

---

## 7. 修改申请 `/edit-requests`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| POST | `/edit-requests` | 提交修改申请 | 登录 |
| GET | `/edit-requests/mine` | 我的申请（可按 status 过滤） | 登录 |
| GET | `/edit-requests/mine/stat` | 我的申请状态计数 | 登录 |
| GET | `/edit-requests/pending` | 待审核列表 | 🛡 ADMIN |
| POST | `/edit-requests/{id}/review` | 审核 | 🛡 ADMIN |
| GET | `/edit-requests/revisions` | 某目标的历史版本 | 公开 |
| POST | `/edit-requests/revisions/{revisionId}/rollback` | 回滚到指定历史版本 | 🛡 ADMIN |

**POST /edit-requests**

```json
{
  "targetType": "RELIC",       // RELIC / EVENT / COIN / PART / MODIFIER
  "targetId": 7,               // CREATE 时省略
  "action": "UPDATE",          // CREATE / UPDATE / DELETE
  "after": { "name": "...", "description": "...", "effect": "..." },
  "reason": "实机测试减伤为 12%"
}
```

> `before` 快照由服务端现场读取生成，**不接受前端传入**——否则申请人可以伪造"原内容"
> 来掩盖自己的改动。

**UPDATE 的 `after` 是补丁语义**：

- 只传本次要修改的字段，**未出现的字段保持原值**，不会被清空；
- 显式传 `null` 表示清空该可空字段（例如稀有度、价格、可否交换）；
- 服务端按目标类型过滤白名单字段，`id / version / themeId / status / deleted` 等不能通过修改申请写入；
- 当前允许的字段如下：

| targetType | 可修改字段 |
|---|---|
| `RELIC` | `name`、`code`、`description`、`effect`、`rarity`、`relicType`、`price`、`tradePrice`、`tradeable`、`remark` |
| `EVENT` | `name`、`description`、`floorMin`、`floorMax` |
| `COIN` / `PART` | `description`、`effect` |
| `MODIFIER` | `description`、`stages` |

> 审核抽屉只展示 `after` 中出现的字段；未出现在申请中的字段即使不出现在差异表里，
> 也不会在审核通过时被覆盖。

**POST /edit-requests/{id}/review**

```json
{ "approved": true, "comment": "已核对，采纳" }
```

审核通过时的服务端动作（同一事务）：
1. 条件更新申请状态 `PENDING → APPROVED`，抢不到则返回 `409`（防两个管理员重复通过）；
2. 按白名单把 `after` 的字段合并到主表当前数据上并更新（带乐观锁；显式 `null` 会真正清空字段）；
3. 写入 `is_revision` 版本快照（版本号 = 该目标已有最大版本 + 1）；
4. 申请人贡献分 +10，头衔按分数重算。

驳回则只改状态、记录审核意见，贡献分 -2（不低于 0）。

**GET /edit-requests/revisions**

返回某个目标的历史版本，按 `versionNo` 倒序。每条记录包含 `snapshotJson`（完整数据快照）、
`changeSummary`、`operatorId`、`operatorName`，前端据此渲染版本列表与版本间 diff。
历史版本只会在审核通过（或管理员回滚）后追加，不会修改或删除旧快照。

**POST /edit-requests/revisions/{revisionId}/rollback**

管理员把指定版本的内容写回主表。回滚不会删除后续版本，而是额外追加一个更大的版本号，
因此回滚本身也会留痕，误回滚后还可以再次回滚到回滚前的版本。回滚失败时按业务原因返回
`404`（版本或目标已不存在）或 `409`（并发修改冲突）。

---

## 8. 操作日志 `/operation-logs`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/operation-logs` | 操作日志分页 + 筛选 | 🛡 ADMIN |
| GET | `/operation-logs/recent` | 最近成功的管理员操作（登录公告用） | 登录 |

`GET /operation-logs` 查询参数：

| 参数 | 类型 | 说明 |
|---|---|---|
| `keyword` | string | 匹配用户名、操作描述、模块类名、请求路径、IP 或错误信息 |
| `success` | int | `1` 成功 / `0` 失败；不传为全部 |
| `page` / `size` | long | 默认 1 / 10，size 上限 100 |

管理页返回每条日志的成功状态、请求方法、请求路径、请求参数、IP、耗时与错误信息。
`/recent` 保持精简字段，只用于登录后的管理员动态公告。

> 操作日志由 AOP 切面在标注了 `@LogOperation` 的写入、审核、回滚接口上自动记录；
> 日志写入失败不会影响主业务。

---

## 9. 个人中心 `/profile`

| 方法 | 路径 | 说明 | 权限 |
|---|---|---|---|
| GET | `/profile` | 我的资料 | 登录 |
| PUT | `/profile` | 修改昵称 / 邮箱 / 简介 / 头像 | 登录 |

---

## 10. 错误示例

```json
{ "code": 409, "message": "该藏品已被他人修改，请刷新后重新编辑", "data": null }
{ "code": 401, "message": "登录已失效，请重新登录", "data": null }
{ "code": 403, "message": "该操作仅限管理员", "data": null }
```
