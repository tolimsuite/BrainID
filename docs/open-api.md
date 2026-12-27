# Open API 能力说明

BrainID 的 Open API 由 `apps/brainid-open-api` 提供，统一前缀为
`/apis/brainid.tolim.cn/v1`，完整 HTTP 契约见
`api-docs/openapi/v3_0/apis_api_<version>.json`。

## 身份与鉴权

### 应用访问令牌

业务系统通过 `POST /auth/access_token` 使用应用 `client_id` 与 `client_secret` 获取
access token，并在后续请求中通过 `x-brainid-access-token` 请求头传递；也支持
`Authorization: Bearer <access_token>`。

应用令牌只用于管理类接口。管理能力使用显式 scope 隔离，未授予任何 scope 的应用不能调用
对应接口。组织允许范围（`openApiOrganizationIds`）继续约束原有的用户、组织与应用账号接口；
`directory:*` 等新增管理 scope 表示显式授予完整管理权限。

令牌管理接口均要求当前应用访问令牌：

- `POST /auth/access_token/introspect`：自省当前令牌或请求体中的自身令牌，返回是否有效、
  `expiresIn` 与 `expiresAt`；其他应用的令牌一律返回 `active: false`。
- `POST /auth/access_token/revoke`：吊销当前令牌或请求体中的自身令牌。
- `POST /auth/access_token/renew`：轮换当前应用令牌，旧令牌立即失效并返回新的
  `access_token` 与 `expires_in`。

### 用户委托令牌

用户自助接口（`/account/*`、`/user/profile/*`、`/session/current_user`、
`/app/count`、`/app/list`、`/app/group_list`、`/app/account/{appId}`）必须使用用户在
BrainID auth 登录后获得的 OIDC 自包含（JWT）访问令牌，同样通过
`x-brainid-access-token` 或 `Authorization: Bearer` 传递。Open API 会使用应用凭据调用
auth 的 `/connect/{appCode}/introspect` 校验令牌有效性、类型与用户状态，普通应用访问令牌
不能冒充用户访问这些接口。

### 公开接口

`/login/config`、`/public_secret`、`/session/current_status`、
`/account/forget_password_code`、`/account/prepare_forget_password`、
`/account/forget_password` 与 `/synchronizer/event_receive/{code}` 不要求 access token。
忘记密码的 prepare/forget 流程通过 Open API 会话 Cookie 关联。

## Scope 列表

| Scope | 说明 |
| --- | --- |
| `user:read` / `user:write` | 原有用户接口，受组织允许范围约束 |
| `organization:read` / `organization:write` | 原有组织接口，受组织允许范围约束 |
| `app_account:read` / `app_account:write` | 应用账号接口 |
| `directory:read` / `directory:write` | 完整目录管理：用户、组织、用户组及其成员、规则、例外、历史 |
| `application:read` / `application:write` | 完整应用管理：应用、协议配置、证书、模板、分组、访问策略 |
| `authn:read` / `authn:write` | 认证策略、MFA 配置与身份提供方 |
| `identity_source:read` / `identity_source:write` | 身份源、校验、同步执行、同步历史与记录 |
| `session:read` / `session:write` | 会话查询与强制下线 |
| `audit:read` | 系统审计列表与审计类型 |
| `statistics:read` | 总览、登录统计、登录区域、认证提供方排行、应用访问排行 |
| `setting:read` / `setting:write` | 安全配置、密码策略、GeoIP、邮件/短信提供商与模板、存储配置 |
| `system:read` / `system:write` | 管理员管理与管理员密码重置 |
| `storage:read` / `storage:write` | 存储文件地址查询与上传 |
| `account:read` / `account:write` | 用户委托令牌使用的自助能力 |
| `integration:read` / `integration:write` | 集成配置、Webhook、SCIM 与批量导出 |

## 已开放的能力

- 原有 20 个 Open API 接口保持不变，继续返回 `OpenApiResponse`。
- MGT 的全部用户、用户组、组织、应用、认证、身份源、会话、审计、统计、设置、存储与管理员
  接口以原路径开放，返回 `ApiRestResult`。动态用户组的规则预览/历史/例外、手动刷新、
  启用停用、重算状态均由 Open API 直接可用；后台刷新 worker 在 open-api 进程内运行。
- UC 的用户自助资料、改邮箱/手机/密码、忘记密码、身份提供方绑定、当前用户应用列表与应用
  账号接口已开放；`/app/list` 同时兼容应用令牌的管理列表与用户令牌的当前用户应用列表。
- Auth 的登录配置、忘记密码与密码重置能力已开放。
- 身份源同步运行时会随 open-api 启动，同步执行、历史与记录接口可直接调用。

## 统一登录与统一登出

- 业务系统统一登录入口：`GET|POST /connect/{appCode}/login`。auth 根据应用协议把请求内部
  分派到 OIDC、SAML、CAS、JWT 或表单协议的规范处理器，保留查询参数、协议 POST 的会话确认
  与 CSRF 校验，并沿用各自协议配置与强制退出通知校验。
- 协议规范端点仍为 `/connect/{appCode}/...`；发现文档、SAML metadata、CAS 校验等都保留。
- 唯一登出入口：`/connect/logout`。结束中央会话时撤销该账号全部会话与授权，并通过 HTTP
  POST 与 RabbitMQ 向所有参与应用发送签名的 `logout+jwt`。

## 事件订阅、SCIM 与导出

以下接口需要 `integration:read` 或 `integration:write`，由应用令牌调用：

- `GET|PUT /integration/config`：读取或更新当前应用的集成开关（Webhook、SCIM、导出）；
  返回 SCIM 基址、支持的事件与导出资源。
- `GET|POST /integration/webhooks`、
  `PUT|DELETE /integration/webhooks/{id}`：Webhook 订阅管理。URL 仅允许 HTTPS（localhost
  允许 HTTP）；未提供密钥时自动生成，密钥使用 `security.aes_secret` 加密保存。
- `POST /integration/webhooks/{id}/test` 与
  `GET /integration/webhooks/{id}/deliveries`：测试投递与最近 100 条投递记录。
- Webhook 事件来自全服务的审计事件：用户、组织、用户组的创建/更新/删除、启停、合并、
  解锁与成员变化会映射为 `user.*`、`organization.*`、`user_group.*` 事件，支持
  `*` 订阅。投递请求包含 `X-BrainID-Event`、`X-BrainID-Delivery`、
  `X-BrainID-Timestamp`、`X-BrainID-Signature`，签名为
  `HMAC-SHA256(secret, "{timestamp}.{payload}")`，失败按指数退避重试最多 8 次。
- `GET /integration/scim/v2/ServiceProviderConfig`、
  `GET /integration/scim/v2/Users`、`GET /integration/scim/v2/Users/{id}`、
  `GET /integration/scim/v2/Groups`、`GET /integration/scim/v2/Groups/{id}`：
  SCIM 2.0 风格的只读与增量同步接口，支持 `filter`（`userName eq`、`externalId eq`、
  `displayName eq`、`meta.lastModified gt/ge`）、`startIndex` 与 `count`。
- `GET /integration/export/{resource}`：批量导出与全量同步，`resource` 为 `users`、
  `organizations` 或 `user_groups`，支持 `updatedSince`、`offset` 与 `limit`
  （最大 500），返回总量与 `hasMore`。

Webhook 订阅、投递与游标表以及集成配置表由 1.8.0 数据库迁移创建。
