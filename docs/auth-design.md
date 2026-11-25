# 鉴权方案：为什么选 JWT 而不是 Session

课程要求「登录鉴权使用 JWT 或 Session 均可，但需在文档中说明取舍」。本文记录选型过程与代价。

## 1. 两种方案在本项目中的真实差异

| 维度 | Session | JWT（本项目采用） |
|---|---|---|
| 状态存放 | 服务端（内存 / Redis） | 客户端持有的签名令牌 |
| 水平扩展 | 多实例需共享会话存储（Redis 或粘性会话） | 无需共享，任意实例都能校验 |
| 跨域成本 | 需 `JSESSIONID` Cookie 跨站传递：前端 `withCredentials`、后端 `allowCredentials` + 精确 Origin，且浏览器默认 `SameSite=Lax` 会拦截跨站 Cookie | 令牌放在 `Authorization` 头，**不受 Cookie 同源策略限制** |
| 主动失效 | 删除服务端会话即可，立刻生效 | **做不到**，只能等过期或维护黑名单 |
| 携带体积 | Cookie 很小 | 每次请求都带完整令牌（本项目约 300 字节） |

## 2. 决定

采用 **JWT（HS256）**，理由按权重排序：

1. **前后端完全分离部署**。开发期前端 `5173`、后端 `8080`，属于不同源。用 Session 意味着要
   同时调通 Cookie 跨域的三处配置，且上线后换域名 / 加 CDN 还要再来一遍；JWT 只在请求头里带一个字符串。
2. **课程项目不需要"踢人下线"**。JWT 唯一的硬伤是主动注销，而 Wiki 场景没有强制下线的业务需求。
3. **答辩可讲清楚**。整个鉴权链路只有「签发 → 拦截器校验 → ThreadLocal 传递」三步，
   不依赖 Spring Security 的过滤链黑盒。

## 3. 代价与缓解

| 代价 | 缓解措施 |
|---|---|
| 无法主动注销 | 有效期设为 **12 小时**（`wiki.jwt.expire-minutes=720`）；前端退出登录直接丢弃令牌 |
| 令牌泄露即身份泄露 | 密钥不写死在代码里，改由配置项注入，生产环境用环境变量覆盖；密码本身只存 BCrypt 密文 |
| 无法即时封禁账号 | 登录时校验 `sys_user.status`，被禁用账号在令牌过期后即无法再进入；如需即时生效，可加 Redis 黑名单，本项目未实现，如实记录 |

## 4. 实现结构

```
security/
├── JwtUtil.java          # 签发与解析（HS256，密钥 >= 256 bit）
├── JwtInterceptor.java   # 拦截器：解析 token、写入 UserContext、校验注解权限
├── UserContext.java      # ThreadLocal 保存当前用户，afterCompletion 必须清理
├── LoginUser.java        # 登录态载体（id / username / role）
├── PublicApi.java        # 标注允许匿名访问的接口（Wiki 浏览侧）
└── AdminOnly.java        # 标注仅管理员可用的接口（录入、审核）
```

## 5. 三个容易踩的坑（已处理）

1. **ThreadLocal 泄漏 / 串号**：Tomcat 复用线程，若不在 `afterCompletion` 里 `remove()`，
   下一个请求可能读到上一个用户的身份。已在 `JwtInterceptor#afterCompletion` 中清理。
2. **公开接口的 token 处理**：Wiki 列表页允许匿名访问，但登录用户需要看到"已收藏"标记。
   因此 `@PublicApi` 接口仍尝试解析 token，解析失败不报错、按未登录处理。
3. **密码错误提示**：账号不存在与密码错误统一返回「用户名或密码错误」，避免被用来枚举用户名。
