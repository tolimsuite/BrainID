# 统一的跨协议退出通知（issue #139）设计

目标：任何模板（OIDC、SAML、CAS、JWT、Form）的应用都配置同一个 `logout_notification_url`，BrainID 中央会话结束时都会收到同一个签名退出事件；不依赖某个协议或发起退出的应用。该 URL 为强制配置，缺失时应用配置与登录均被拒绝。

当前实现已统一为 `/connect` 公共协议命名空间：OIDC/SAML/CAS/JWT/Form 的协议绑定都位于 `/connect/{appCode}/...`，唯一登出入口为 `/connect/logout`；UC 与 MGT 由 auth 启动时登记为普通 `brainid_app` 应用并走同一契约。auth 退出通知 worker 将同一签名 JWT 同时 POST 到 `logout_notification_url` 并发布到 RabbitMQ `brainid.events` 交换机的 `brainid.logout.notification` 路由键；`/connect/jwks` 提供全局退出通知验签公钥。

## 统一原则（所有实现必须遵守）

- **统一登录态**：以 brainid-auth 的中央会话为唯一登录态来源。用户从认证页、用户中心、管理台还是任一业务应用（OIDC、SAML、CAS、JWT、Form）登录，最终都落在同一个中央会话上；UC 和 MGT 不是特例，不另建登录态、登记表或退出事件。
- **一处登录到处通行**：任一入口登录得到的中央会话，可被所有应用复用（现有 OIDC SSO / 共享会话）；任何成功认证都只在同一个 session_application 登记表里记录参与应用。
- **一处退出到处下线**：任何入口的退出（`/connect/logout`、任一应用发起的 RP-initiated logout / 协议 SLO、管理台强制下线、改密等会话吊销）都必须走同一个中央退出流程：结束中央会话 → 按同一份 session_application 登记表向所有参与应用发送同一个签名退出事件。不能有 UC 专用或 MGT 专用的退出通知分支/事件格式。
- 协议或产品适配层只做两件事：成功认证时调用同一个登记函数；触发退出时调用同一个中央退出流程。除此之外不应有各自的通知或退出逻辑。

## 数据库（lead 在 1.7.0 迁移里写入）

- `brainid_app` 新增 `logout_notification_url VARCHAR(500)`（必填，配置与登录时校验非空）。
- `brainid_session_application`：
  - `id_ VARCHAR(64)` 主键，`session_hash VARCHAR(128) NOT NULL`，`app_id VARCHAR(64) NOT NULL`，`user_id VARCHAR(64) NOT NULL`，`protocol VARCHAR(32)`，`create_time`，`update_time`。
  - 唯一索引 `uk_session_application (session_hash, app_id)`；索引 `idx_session_application_app_id (app_id)`。
  - `session_hash` 用 `brainid_core::security::session_termination::hash_session_id(raw_session_id)`（和 OIDC 的 `sid`/UC 的 `provider_session_id` 同一个值，不要另写哈希）。
- `brainid_logout_notification`（delivery outbox）：
  - `id_ VARCHAR(64)` 主键，`jti VARCHAR(64) NOT NULL UNIQUE`，`app_id`，`session_hash`，`user_id`，`status VARCHAR(16) NOT NULL DEFAULT 'pending'`（pending/delivered/failed），`attempts INTEGER NOT NULL DEFAULT 0`，`next_attempt_time TIMESTAMP NOT NULL`，`last_attempt_time TIMESTAMP`，`delivered_time TIMESTAMP`，`last_error TEXT`，`create_time`，`update_time`。
  - 唯一索引 `uk_logout_notification_session_app (session_hash, app_id)`；索引 `idx_logout_notification_due (status, next_attempt_time)`。

## 共享模块（`crates/brainid-core/src/logout_notification.rs`，mod 加进 lib.rs）

建议公开接口（可微调，但要通知调用方）：
```rust
pub async fn register_session_application(pool: &PgPool, session_hash: &str, app_id: &str, user_id: &str, protocol: &str) -> Result<(), sqlx::Error>;
pub async fn enqueue_logout_notifications(pool: &PgPool, raw_session_id: &str) -> Result<usize, sqlx::Error>;
// 已有 hash 的场合（UC 的 provider_session_id）：
pub async fn enqueue_logout_notifications_by_hash(pool: &PgPool, session_hash: &str) -> Result<usize, sqlx::Error>;
```
- `enqueue_*`：查该 session 的 `brainid_session_application`，连接 `brainid_app`（未删除）并只挑 `logout_notification_url` 非空的应用；每个应用写一条 delivery（jti 用 UUID），若 (session_hash, app_id) 已有记录则不重复插入（INSERT ... ON CONFLICT DO NOTHING）。它只入队，不做 HTTP；要快、幂等。
- 触发器在中央会话被删除/过期后调用 enqueue；**任何失败只 tracing 记录，不阻断 logout 响应**。

### brainid-auth 的发送 worker（建议 `apps/brainid-auth/src/logout_notification.rs`，mod 在 lib.rs）

- 在 auth main 里随服务启动一个后台循环（约 1s 一次）调用 `process_due_logout_notifications(pool, issuer, jwk_source)`；也可循环连续取到期记录直到没有。
- 领取：事务内 `SELECT ... FROM brainid_logout_notification WHERE status='pending' AND next_attempt_time <= now ORDER BY next_attempt_time LIMIT 1 FOR UPDATE SKIP LOCKED`（没有就返回）；HTTP 请求期间保持该行锁，失败/成功后再提交，崩溃会回滚重试。
- 组装 JWT（RS256，使用 `InternalJwkSource::signing_key()` + `brainid_auth::oidc::sign_rs256_jwt`）：
  - header：`{"alg":"RS256","typ":"logout+jwt","kid": jwk.kid}`。
  - claims：`iss` = auth public base URL；`aud` = [app.id_, app.client_id]（包含应用 id 与 client_id）；`iat` = 当前 unix 秒；`jti` = delivery.jti；`event` = "logout"；`sub` = user_id；`sid` = session_hash；`events` = {"http://schemas.openid.net/event/backchannel-logout": {}}（使 OIDC 标准客户端也可当 back-channel logout token 用）。不要加 nonce。
  - 重新发送时 jti 不变（幂等键）。
- HTTP：POST 到 `app.logout_notification_url`，`Content-Type: application/jwt`，body 为 JWT 原始字符串；reqwest 超时 5 秒；任意 2xx 算成功。
- 重试：失败时 attempts+1、记录 last_attempt_time / last_error（截断，禁止放 token），并设 next_attempt_time 退避（例如 5s、30s、2min、10min，共最多 5 次）；超过后 status='failed'。成功 status='delivered'、delivered_time。所有结果 tracing（结构化字段 app_id、delivery_id，不记录 token/邮箱等）。
- 测试：签名可用公开 JWK 验证（或复用现有验证工具）；aud/iss/event/sid 符合；失败会重试且 jti 不变；不同 app 失败互不影响；成功 2xx 标记 delivered。可用本地 axum 测试服务器或 trait 化的 HTTP 发送器。

## 记录参与应用（registry）

- **OIDC**：auth 在成功发出授权码 / implicit token 的位置，用当前 auth session 的 hash + 该客户端的 app_id 调用 registry。可从 OIDC client 的 client_id 反查 `brainid_app.id_`（或复用现有 client→app 解析）。带上 user_id 和 protocol="oidc"。
- **auth 的 SAML / CAS / JWT / Form**：hosting 层在 `crates/brainid-protocol/brainid-protocol-hosting`，由 `apps/brainid-auth` 托管，共享 auth bd-token `sso` 会话。在四个协议各自“认证成功、准备回跳/发断言/发 ticket”的位置，用当前 auth session 的 hash 调用 registry（app_id 用该应用 id、user_id、protocol=saml/cas/jwt/form）。不要在失败路径记录；业务系统（UC/MGT/open-api）不托管这些协议。
- 其它已有 OIDC 授权成功路径（如 UC/MGT 自己的登录）也应是同一机制；如果只影响了内部 client，可选，不强制。

## 触发点（会话结束时 enqueue）

必须在以下中央会话结束处调用 enqueue（直接调用或统一 helper；失败只 log）：
1. auth `main.rs` 的 `/apis/.../logout`（先删除会话，收到 session_id）。
2. auth `oidc_http.rs` 的 `/connect/logout` 成功并 `remove_session` 后。
3. auth `main.rs` 的 `expired_session_middleware` 删除过期会话后。
4. auth `session_termination::revoke_and_expire`（密码/密码重置等批量吊销会话；函数拿得到 session id）。
5. mgt 的 `terminate_auth_and_mgt_sessions`、`handlers/session.rs` 里的管理员踢出/会话撤销 —— 在删除 auth session 前先 `find_sessions_for_username` 或该处已有的 session id，然后逐一 enqueue。
6. mgt 的其它注销/停用/删除用户/修改密码路径若调用上述函数，自动覆盖。`notification` 必须在删除 auth session 之后调用（避免会话还在时收到通知又重登）。
7. auth 上由 `brainid-protocol-hosting` 托管的 SAML/CAS/JWT SLO（`saml_hosting.rs`、`jwt_hosting.rs`、`cas_hosting.rs` 的 logout 等）成功时，用该 auth 会话的 hash 调用 enqueue；如果该路径同时直接结束 auth 会话也一并做。
8. 其它你发现的删除 auth session 的地方都补上。

注意：不要把浏览器 session cookie 分享给应用；通知是服务端 HTTP POST。

## 管理端配置

- `brainid_app` 读取/更新路径（APP_GET/APP_UPDATE）返回/接受 `logoutNotificationUrl`；AppGetResult、AppUpdateParam 加字段。任何模板都允许。
- 校验：空字符串视为清空；非空必须是 http/https URL 且长度 ≤500；只允许 https，除非 host 是 localhost/127.0.0.1（开发用）。失败返回校验错误。
- OpenAPI + api-client 同步（可由 lead 做，或与 mgt-api 协调）；mg app UI 如时间允许，加一个「退出通知 URL」输入框；不改也可以先只做 API 并告知 lead。
- OIDC discovery（.well-known/openid-configuration）可以加 `backchannel_logout_supported: true`、`backchannel_logout_session_supported: true`（可选，做了更好）。

## 文件边界建议

- `logout-core`：crates/brainid-core/src/logout_notification.rs + lib.rs；apps/brainid-auth/src/logout_notification.rs + lib.rs；apps/brainid-auth/src/main.rs（worker 启动、logout/过期中间件钩子）、oidc_http.rs、session_termination.rs、OIDC authorize 记录。
- `logout-wiring`：`crates/brainid-protocol/brainid-protocol-hosting/src/**`（四种协议记录 + SLO 钩子，运行于 auth）、apps/brainid-mgt/src/session_termination.rs、handlers/session.rs、app 配置 API（handlers/app.rs、models/app.rs）。不动 i18n。
- `lead`：1.7.0 迁移、i18n 合并、OpenAPI、api-client 小改动、文档/变更日志。需要的新 i18n key 请列出 name + 中英文文本发给 lead。
- 若 `logout-core` 需要新的 auth 字段/状态构造，自行修改 auth main 中构造点并告知 lead。

## 本次做到/暂不做

做：统一 logout notification URL（全模板）、会话-应用 registry、签名 JWT、DB outbox + worker bounded retry/timeout、所有主要退出路径触发、管理 API 配置、测试。
暂不做：generic front-channel URL（iframe）、SAML SLO 标准适配、每个应用的「仅某些事件」配置、管理界面 delivery 日志页（DB 表可查询）。
