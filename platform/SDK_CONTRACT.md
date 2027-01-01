# BrainID OAPI SDK 统一契约（Python / Java / Rust）

本契约是 `oapi-sdk-python`、`oapi-sdk-java`、`oapi-sdk-rust` 三个 SDK 的唯一行为基准。
三个语言实现对外 API 命名按语言习惯调整，但**配置语义、协议流程、校验规则、HTTP 状态码、
JSON 结构、错误语义必须逐条一致**，并通过各自测试覆盖。所有 SDK 均为零业务框架强依赖：
核心库不依赖 Web 框架（Java 额外提供 Spring Boot / Jakarta Servlet 可选适配，Rust 通过 feature
提供 axum 适配），但核心能力必须开箱可用。

## 0. 定位与强制接入能力

SDK 面向接入 BrainID 的业务系统，完整实现“统一登录 + 统一登出 + Open API”：

1. 标准 OIDC 授权码 + PKCE（S256）登录，回调后本地会话建立并建立 `sid -> 本地会话` 映射。
2. OIDC Back-Channel Logout 接收端点：兼容 `application/jwt` 裸 JWT 与 `logout_token` 表单两种格式。
3. 服务端验签（`/connect/jwks`）、完整 claims 校验、幂等处理。
4. L1 上线挑战应答：识别测试 token 并返回 `HMAC-SHA256(client_secret, jti)` 证明，假接口过不了。
5. L2 会话检查端点 `session_check`：真实反映本地会话是否仍有效（已退出/被吊销必须 401）。
6. 本地 `/logout` 接管：清理本地会话 + 带全参数 302 到 BrainID `/connect/logout`。
7. 本地会话存储与服务端吊销：`sid`（中央会话哈希）删除对应本地会话；仅 `sub` 时删除该用户全部本地会话。
8. 无状态 JWT 防护：Bearer 校验支持本地验签 + `sid`/`sub`/`jti` 吊销检查；可选强制 introspect。
9. 可选的 RabbitMQ 退出通知消费者（`brainid.events` / `brainid.logout.notification`）。
10. Open API 客户端：应用 token 获取/缓存/401 自动刷新/轮换/自省/吊销 + 通用鉴权请求。
11. 框架适配：Python 提供 WSGI/ASGI/标准库 HTTP 适配；Java 提供 JDK HttpServer + Jakarta Servlet/Spring Boot 自动配置；Rust 提供 axum Router（feature）。

## 1. 配置（所有语言字段语义一致，命名可转 camelCase/snake_case）

| 字段 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `auth_base_url` | 是 | - | auth 公网基址，如 `https://auth.example.com`，去除尾部 `/` |
| `auth_internal_base_url` | 否 | 同 `auth_base_url` | 服务端调用 token/jwks/introspect 使用的内网基址 |
| `app_code` | 是 | - | 应用编码，用于拼接 `/connect/{appCode}/...` |
| `client_id` | 是 | - | OAuth2 client_id |
| `client_secret` | 是 | - | OAuth2 client_secret（同时用于 Basic 认证与挑战应答 HMAC） |
| `redirect_uri` | 是 | - | 业务系统 OIDC 回调地址，必须与 BrainID 应用配置一致 |
| `post_logout_redirect_uri` | 是 | - | 已登记到 BrainID 应用的退出后跳转地址 |
| `scopes` | 否 | `["openid","profile","email","phone"]` | 授权 scope |
| `app_id` | 否 | 空 | RabbitMQ 消息 `appId` 过滤（配置后校验相等） |
| `protocol` | 否 | `oidc` | 应用协议：`oidc`、`saml`、`cas`、`jwt`、`form`（大小写不敏感） |
| `cas_service_url` | 否 | `redirect_uri` | CAS 协议 service URL（必须已在 BrainID CAS 配置登记） |
| `saml_sp_entity_id` | 否 | `redirect_uri` | SAML SP EntityID |
| `saml_acs_url` | 否 | `redirect_uri` | SAML ACS 回调地址 |
| `saml_idp_entity_id` | 否 | `{auth_base_url}/connect/{app_code}/saml` | 期望的 IdP EntityID（与 BrainID 元数据/响应 Issuer 一致） |
| `saml_idp_sso_url` | 否 | `{auth_base_url}/connect/{app_code}/saml/sso` | SAML IdP SSO 地址（写入 AuthnRequest Destination） |
| `saml_idp_metadata_url` | 否 | `{auth_internal_base_url}/connect/{app_code}/saml/metadata` | 未显式配置证书时获取 IdP 元数据/证书的地址 |
| `saml_idp_certificate` | 否 | 空 | IdP 签名证书（PEM 或裸 base64 DER）；空则从元数据获取并缓存 |
| `saml_sp_private_key` | 否 | 空 | SP RSA 私钥（PEM）；配置后对 AuthnRequest 的 Redirect 绑定签名 |
| `saml_sp_encryption_private_key` | 否 | 空 | SP RSA 私钥（PEM）；配置后支持解密 EncryptedAssertion |
| `saml_name_id_format` | 否 | `urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified` | SAML NameIDPolicy Format |
| `saml_require_signature` | 否 | `true` | 是否强制要求 SAMLResponse/Assertion 带有有效 XML 签名 |
| `saml_allow_unsolicited` | 否 | `false` | 是否接受无 `InResponseTo` 且无匹配 pending 的 IdP-initiated SAMLResponse |
| `jwt_public_key` | 否 | 空 | JWT 协议应用签名公钥（PEM 公钥/证书或 RSA JWK JSON）；`protocol=jwt` 时必填 |
| `jwt_allow_unsolicited` | 否 | `false` | 是否接受未匹配本 SDK 发起 pending 登录的 JWT 回调（门户/IdP 发起） |
| `form_username_field` | 否 | `username` | Form 协议用户名表单字段名 |
| `form_password_field` | 否 | `password` | Form 协议密码表单字段名（禁止写入会话/日志） |
| `form_subject_field` | 否 | 空（取用户名字段） | Form 协议用于本地会话 subject 的表单字段名 |
| `login_path` | 否 | `/auth/login` | 框架适配的登录入口路径 |
| `callback_path` | 否 | `/auth/callback` | 框架适配的回调路径 |
| `logout_path` | 否 | `/logout` | 本地退出接管路径 |
| `logout_notification_path` | 否 | `/logout/connect/back-channel/{app_code}` | 退出通知接收路径（框架适配） |
| `session_check_path` | 否 | `/auth/session-check` | L2 会话检查路径（框架适配） |
| `session_cookie_name` | 否 | `brainid_session` | 本地会话 Cookie 名 |
| `login_state_cookie_name` | 否 | `brainid_login_state` | 浏览器绑定登录状态 Cookie 名 |
| `session_ttl_seconds` | 否 | `18000` | 本地会话有效期（秒，自创建起绝对过期） |
| `pending_login_ttl_seconds` | 否 | `600` | 登录 state 有效期 |
| `clock_skew_seconds` | 否 | `60` | JWT 时间校验容忍偏差 |
| `jwks_cache_ttl_seconds` | 否 | `300` | JWKS 缓存时间 |
| `revocation_ttl_seconds` | 否 | `86400` | 吊销黑名单/jti 去重保留时间 |
| `http_timeout_seconds` | 否 | `10` | 服务端 HTTP 调用超时 |
| `cookie_secure` | 否 | `auth_base_url` 以 `https://` 开头则为 true | 会话 Cookie 是否带 `Secure` |
| `introspection_enabled` | 否 | `false` | 本地会话/Bearer 校验是否强制调用 introspect |
| `logout_jwks_uri` | 否 | 空 | 显式覆盖退出通知验签 JWKS 地址（通常指向内网 `/connect/jwks`）；配置后忽略 RabbitMQ 消息中的 `jwksUri` |
| `openapi_base_url` | 否 | `{auth_base_url}/apis/brainid.tolim.cn/v1` | Open API 基址 |
| `rabbitmq_url` | 否 | 空 | 配置后启用 RabbitMQ 退出通知消费者 |
| `rabbitmq_exchange` | 否 | `brainid.events` | topic exchange |
| `rabbitmq_routing_key` | 否 | `brainid.logout.notification` | routing key |
| `rabbitmq_queue` | 否 | `brainid.logout.{app_code}` | 持久化队列名 |

派生地址（所有基址先去尾部 `/`）：

- `issuer` = `{auth_base_url}/connect/{app_code}`
- `authorization_endpoint` = `{auth_base_url}/connect/{app_code}/authorize`
- `token_endpoint` = `{auth_internal_base_url}/connect/{app_code}/token`
- `app_jwks_uri` = `{auth_internal_base_url}/connect/{app_code}/jwks`
- `userinfo_endpoint` = `{auth_internal_base_url}/connect/{app_code}/userinfo`
- `introspection_endpoint` = `{auth_internal_base_url}/connect/{app_code}/introspect`
- `revocation_endpoint` = `{auth_internal_base_url}/connect/{app_code}/revoke`
- `end_session_endpoint` = `{auth_base_url}/connect/logout`
- `logout_jwks_uri`（默认）= `{auth_internal_base_url}/connect/jwks`

配置校验：必填缺失或为空、`auth_base_url` 非 http/https、URL 非法时构造失败（抛配置错误）。

## 2. 登录流程

### 2.1 `start_login(redirect_after=None)`

- 生成随机 `state`、`nonce`、`code_verifier`（PKCE，UTF-8 字符集 `[A-Za-z0-9-._~]`，长度 43..128；可用 32 字节 base64url 无填充），
  `code_challenge = BASE64URL_NOPAD(SHA256(ASCII(code_verifier)))`。
- `redirect_after` 仅允许安全的站内相对路径（以单个 `/` 开头且不以 `//` 开头，不含 scheme）；不合法则回退 `/`。
- 保存 pending login：`{state, nonce, code_verifier, redirect_after, created_at, state_cookie_hash}`，其中
  `state_cookie_hash = lowercase_hex(SHA256(UTF8(cookie_value)))`，`cookie_value = state`；TTL
  `pending_login_ttl_seconds`，按 `state` 索引且**一次性消费**（原子 get+delete）。所有五种协议
  （OIDC/SAML/CAS/JWT/Form）的 pending login 都绑定浏览器登录状态 Cookie。
- 返回 `{url, state}`，`url` 为 `authorization_endpoint` 加查询参数（URL 编码）：
  `response_type=code`、`client_id`、`redirect_uri`、`scope`（空格连接）、`state`、`nonce`、
  `code_challenge`、`code_challenge_method=S256`。
- 框架适配器在登录响应上设置状态 Cookie：`Set-Cookie: <login_state_cookie_name>=<state>; Path=/;
  Max-Age=<pending_login_ttl_seconds>; HttpOnly; SameSite=Lax`（`cookie_secure=true` 时追加 `; Secure`）。

### 2.2 `handle_callback(params)`

输入 query 参数 map（`code`、`state`、`error`、`error_description`）以及浏览器登录状态 Cookie 原始值
（`handle_callback(params, login_state_cookie=...)`；框架适配器自动从 `Cookie` 头读取
`login_state_cookie_name`）。

1. 若存在 `error` -> 抛出/返回 `InvalidRequest`（描述包含 `error`）。`code`、`state` 为空 -> `InvalidRequest`。
2. 消费 pending login（`state` 不存在/过期/重复使用 -> `InvalidRequest`），并校验浏览器状态 Cookie：
   缺失、为空或哈希与 pending 的 `state_cookie_hash` 不一致 -> `InvalidRequest`（跨浏览器回调/登录 CSRF 被拒）。
3. 调 token endpoint：`POST token_endpoint`，头 `Authorization: Basic base64_standard(client_id + ":" + client_secret)`、
   `Content-Type: application/x-www-form-urlencoded`、`Accept: application/json`，表单：
   `grant_type=authorization_code`、`code`、`redirect_uri`、`code_verifier`。
   非 2xx -> `TokenExchangeError`（包含 HTTP 状态与 `error`/`error_description`，不得包含 secret/token）。
4. 解析 JSON：要求 `id_token` 非空；`access_token` 可为空字符串；`expires_in` 缺省 `3600`；`refresh_token` 可选。
5. 验签并校验 `id_token`（见 4.1，期望 nonce = pending.nonce）。
6. 创建本地会话并保存：
   - `session_id`：随机 UUID v4 字符串
   - `subject`：id_token `sub`
   - `sid`：id_token `sid`（可选）
   - `id_token`、`access_token`、`refresh_token`（可选）
   - `claims`：id_token 全部 payload claims
   - `created_at` / `last_accessed_at` = 当前 unix 秒，`expires_at` = now + `session_ttl_seconds`
7. 返回 `{session, redirect_after}`（`redirect_after` 来自 pending login，默认 `/`）。

### 2.3 本地会话认证 `authenticate_session(session_id)`

- 不存在、已过期（`now >= expires_at`）-> 返回空。
- 吊销检查：若 `session.sid` 存在且 `revoked_sid(sid)`；或 `revoked_subject(subject)` -> 删除该本地会话并返回空。
- 若 `introspection_enabled`：调用 introspect（见 4.3），`active != true` 或请求失败 -> 删除该本地会话并返回空。
- 成功时更新 `last_accessed_at` 并保存，返回 session。
- 从认证请求提取凭据（供 session_check / 框架适配）：
  - 读 Cookie 请求头中 `session_cookie_name` 的值；若有效走 `authenticate_session`。
  - 否则若 `Authorization: Bearer <token>` 存在，走 `verify_bearer_token(token)` 并返回主体信息。

## 3. 统一登出

### 3.1 退出通知 token 校验（HTTP 与 RabbitMQ 共用）

- 输入原始 JWT 字符串和可选 `jwks_uri_override`。
- 解析三段式 JWT，header：`alg` 必须为 `RS256`，`typ` 必须为 `logout+jwt`；payload 必须为 JSON 对象。
- 验签：JWKS 默认使用配置 `logout_jwks_uri`（优先显式配置）或 `{auth_internal_base_url}/connect/jwks`。
  显式配置 `logout_jwks_uri` 时**忽略**消息内 `jwksUri`（即使其格式非法）。未显式配置时，消息内非空
  `jwksUri` 作为覆盖地址，但必须先通过校验：必须是带非空 host 的绝对 `http`/`https` URL（不得含 userinfo）；
  `http` 仅允许回环开发主机（`localhost`、`127.0.0.1`、`::1`、`*.localhost`）；`data:`、`file:`、相对地址、
  非回环明文 `http` 一律拒绝（HTTP 入口 400 / RabbitMQ 永久消息错误 `InvalidMessage`）；空/缺失视为未提供，
  回退默认地址。（消息 `jwksUri` 属于契约设计，但不再是未校验的 SSRF/信任覆盖面。）
  JWKS 文档兼容 `{"keys":[...]}` 与单个 JWK 对象。仅接受 `kty=RSA` 的 JWK（`n`、`e` base64url 无填充）。
  - header 有 `kid`：必须为非空字符串，`kid` 为 `null`、空字符串或其他类型时直接判定为无效 token，不请求 JWKS；匹配该 `kid` 的 key 均无法验签（含未找到 `kid`）则强制刷新 JWKS 重试一次，仍失败 -> 校验失败。
  - header 无 `kid`：尝试全部 RSA key；签名不匹配则强制刷新 JWKS 重试一次。
  - 验签算法：RSASSA-PKCS1-v1_5 + SHA-256，签名输入为 `header_b64 + "." + payload_b64`。
  - JWKS 获取分页/缓存按 `jwks_cache_ttl_seconds`；网络/HTTP 失败返回可重试的服务端错误。
- claims 校验（任一不满足 -> `InvalidToken`）：
  - `iss` 字符串，去尾部 `/` 后必须等于 `issuer`；
  - `aud` 字符串或字符串数组，必须包含 `client_id`（精确匹配）；
  - `iat` 必须存在且为数字，且 `iat <= now + clock_skew_seconds`；
  - 若 `exp` 存在（数字），必须 `now - clock_skew_seconds < exp`；
  - `jti` 必须存在且为非空字符串；
  - **不得包含 `nonce` 字段**；
  - `events` 必须是对象，且包含键 `http://schemas.openid.net/event/backchannel-logout`，其值必须是对象；
  - `sub` 与 `sid` 至少一个存在且为非空字符串（若存在但类型非字符串 -> 无效）。
- 校验通过后语义：
  - **L1 测试挑战**：若 `brainid_test === true` 或 `sub === "brainid:slo-verification"`：
    - 不删除任何会话、不做 jti 去重；
    - `proof = lowercase_hex(HMAC_SHA256(key=UTF8(client_secret), message=UTF8(jti)))`（64 位十六进制）；
    - 返回 `TestChallenge` 结果，HTTP 端点响应 `200` JSON `{"proof":"<proof>","test":true}`。
  - **L2 正常退出**：
    - jti 去重：`mark_jti_seen(jti, revocation_ttl_seconds)`；若此前已见 -> 返回 `Duplicate`（仍 200）；
    - 若 `sid` 存在：先 `delete_sessions_by_sid(sid)` 并 `mark_revoked_sid(sid, revocation_ttl_seconds)`；
      若按 `sid` **匹配删除 0 个本地会话**（CAS/Form/JWT 等协议本地会话无 sid）且 `sub` 存在，则**同时**
      `delete_sessions_by_subject(sub)` 并 `mark_revoked_subject(sub, revocation_ttl_seconds)`；
      若按 `sid` 命中了本地会话，则**不要吊销 `sub`**，避免影响新登录；
    - 否则（仅 `sub`）：`delete_sessions_by_subject(sub)`，并 `mark_revoked_subject(sub, revocation_ttl_seconds)`；
    - 主体匹配必须同时考虑 `session.subject` 以及会话 `claims` 中的身份别名 `sub`、`userId`、`username`
      （去空白、非空），使 CAS/Form 等 `subject` 与中心 `user_id` 不同的协议也能被统一登出吊销；
      会话认证（`authenticate_session` / Bearer 校验）同样检查这些别名的吊销状态；
    - 返回 `Ok` 结果含 `deleted_sessions` 数量。
- 附：`compute_test_proof(jti, client_secret)` 与 `verify_test_proof(proof, jti, client_secret)`（常量时间比较）所有语言均暴露。

### 3.2 退出通知 HTTP 端点 `handle_logout_notification(request)`

请求抽象：`method`、`content_type`、`query`（参数 map/原始 query）、`body`（字节）。

- 仅允许 `POST`；其他方法 -> `405`，响应头 `Allow: POST`，JSON `{"error":"method_not_allowed"}`。
- body 超过 128 KiB -> `400` JSON `{"error":"invalid_request","error_description":"body too large"}`。
- 提取 token：
  1. `Content-Type` 基础类型（去 `;` 参数、trim、小写）等于 `application/jwt`：body UTF-8 trim 作为裸 JWT；为空 -> 400。
  2. `application/x-www-form-urlencoded`：按 form 解码 body，取 `logout_token`；空则回退 query 参数 `logout_token`。
  3. `application/json`：解析 `{"logout_token": "..."}`。
  4. 其他/缺失：尝试 form 解析取 `logout_token`，再回退 query；仍空 -> 400。
- 调用 3.1 校验流程：
  - `TestChallenge` -> `200` JSON `{"proof":"...","test":true}`
  - `Ok` -> `200` JSON `{"ok":true}`
  - `Duplicate` -> `200` JSON `{"ok":true,"duplicate":true}`
  - `InvalidToken`/请求错误 -> `400` JSON `{"error":"invalid_request","error_description":"<reason>"}`
  - JWKS 网络/服务端错误 -> `500` JSON `{"error":"server_error","error_description":"<reason>"}`
- 所有响应：`Content-Type: application/json`、`Cache-Control: no-store`。响应体 UTF-8 紧凑 JSON（键顺序不强制）。
- 幂等：重复 jti、会话已被删除、未知 sid 但 token 合法均返回 200。

### 3.3 本地退出接管 `handle_local_logout(session_id/cookie)`

- 读取本地会话（若存在）取得 `id_token` 与 `sid`/`subject`；删除该本地会话；`sid` 非空时记录 `sid` 吊销，`subject` 非空时同时记录 `subject` 吊销（两者均存在时两者都记录；TTL `revocation_ttl_seconds`，用于无状态 JWT 立即失效）。
- 构造跳转地址 `logout_redirect_url(id_token)`：
  - `id_token` 非空：`{auth_base_url}/connect/logout?id_token_hint=<urlencoded>&client_id=<urlencoded>&post_logout_redirect_uri=<urlencoded>&state=<随机 state>`（`state` 32 位 URL 安全字符随机串）。
  - 否则：`{auth_base_url}/connect/logout`。
- HTTP 响应：`302`，`Location` 为上述地址，`Cache-Control: no-store`，清除 Cookie：
  `Set-Cookie: <session_cookie_name>=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax`（按配置可加 `; Secure`）。

### 3.4 会话检查端点 `handle_session_check(headers)`

- 支持 `GET`/`POST`（其他方法 405 `Allow: GET, POST`）。
- 从 `Cookie` 头读取 `session_cookie_name`，或 `Authorization: Bearer <token>`：
  - 有效 -> `200` JSON `{"authenticated":true,"subject":"...","sid":"..."|null,"session_id":"..."|null}`
  - 无效/无凭据 -> `401` JSON `{"authenticated":false}`
- 所有响应 `Cache-Control: no-store`、`Content-Type: application/json`。
- 后端会话已被退出通知删除、或 sid/sub 被吊销、或 introspect 返回 inactive 时**必须返回 401**。

## 4. Bearer / JWT 校验

### 4.1 ID Token 校验（回调）

- 使用 `app_jwks_uri` 验签（同 JWKS 缓存与强制刷新逻辑）；header `alg` 必须 `RS256`。
- `iss` 去尾部 `/` 等于 `issuer`；`aud` 包含 `client_id`；`sub` 非空字符串；`exp` 必须存在且 `now - skew < exp`；
  `iat` 若存在必须 `<= now + skew`；`nonce` 必须存在且等于 pending login 的 nonce。
- 通过后返回 payload claims map。`sid` 可选。

### 4.2 `verify_bearer_token(token)`

- 若 token 为三段式 JWT：
  - 使用 `app_jwks_uri` 验签，header `alg` 必须 `RS256`；校验 `iss`、`aud` 包含 `client_id`、`exp` 存在且未过期、`nbf` 若存在须 `<= now + skew`。
  - 吊销检查：claims 有 `sid` 且 `revoked_sid(sid)` -> 无效；`sub` 且 `revoked_subject(sub)` -> 无效；`jti` 且 `revoked_jti(jti)` -> 无效。
  - 若 `introspection_enabled`：必须 introspect 且 `active == true`，否则无效。
  - 返回 claims map。
- 若为不透明 token（非三段式 JWT）：
  - 未开启 `introspection_enabled` -> 无效；
  - 开启则 introspect，`active == true` 才有效，返回 introspect 结果 map。
- 任何验签失败/解析失败/时间失败均返回无效（不抛未处理异常）。

### 4.3 Introspection 调用

`POST introspection_endpoint`，头 `Authorization: Basic base64_standard(client_id + ":" + client_secret)`，
`Content-Type: application/x-www-form-urlencoded`，表单 `token=<token>&token_type_hint=access_token`。
非 2xx/网络失败/非 JSON -> 视为失败（fail closed）。`active === true` 为有效。

## 5. RabbitMQ 消费者（可选）

- 仅在配置了 `rabbitmq_url` 时启用；声明 durable topic exchange `rabbitmq_exchange`（默认 `brainid.events`）与 durable queue
  `rabbitmq_queue`（默认 `brainid.logout.{app_code}`），绑定 routing key `rabbitmq_routing_key`（默认 `brainid.logout.notification`）。
- 消息体为 JSON（camelCase）：`{"appId":"...","clientId":"...","token":"...","jwksUri":"..."}`。
- 纯处理函数 `handle_logout_message(payload)`（可测试，不依赖 broker）：
  - JSON 无效/缺少非空 `token` -> 永久错误 `InvalidMessage`；
  - `clientId` 缺失或不等于 `client_id` -> **忽略**（`handled=false, ignored_reason="client_id_mismatch"`），不处理 token；
  - 若配置了 `app_id` 且消息 `appId` 存在且不等于 `app_id` -> 忽略（`ignored_reason="app_id_mismatch"`）；
  - 通过则调用 3.1（`jwks_uri_override` 取消息 `jwksUri`：显式配置 `logout_jwks_uri` 时忽略消息值；否则按 3.1
    校验，空串视为未提供，校验失败为永久错误 `InvalidMessage`），返回其 outcome（含
    `deleted_sessions`/`duplicate`/`test`/`proof`）。
- 消费确认策略：忽略/成功/永久校验失败（非法消息/非法 token）-> ack，避免毒消息循环；
  传输类失败（JWKS 拉取失败等 `ServerError`）-> nack 重新入队。
- 消费实现：Python 可选 `pika`（`pip install brainid-oapi-sdk[rabbitmq]`），Java 使用 `com.rabbitmq:amqp-client`，Rust 使用 `lapin`（feature `rabbitmq`，默认开启或显式说明）。核心消息处理逻辑必须可脱离 broker 单测。

## 6. Open API 客户端

配置：`base_url`（默认 `{auth_base_url}/apis/brainid.tolim.cn/v1`）、`client_id`、`client_secret`、`http_timeout_seconds`（默认 10）。

- `get_access_token(force_refresh=false) -> AccessToken{access_token, expires_in, expires_at_unix}`：
  - 缓存有效（`now < expires_at`，`expires_at = now + expires_in - 60`，若 `expires_in <= 60` 则 `now + expires_in`）直接返回；
  - 否则 `POST {base_url}/auth/access_token`，JSON body `{"client_id":"...","client_secret":"..."}`，`Content-Type: application/json`；
  - 响应为裸 `{"access_token":"...","expires_in":7200,"code":"0","msg":"成功"}`（无外层 result）；`access_token` 非空且
    `code` 为空或 `"0"` 才算成功，否则抛 `OpenApiError`（含 `code`、`msg`、HTTP 状态）；
  - 线程安全（并发生成只请求一次）。
- `introspect_access_token(token=None) -> dict`：
  `POST {base_url}/auth/access_token/introspect`，头 `x-brainid-access-token: <当前应用 token>`；
  body：`token` 提供时 `{"token":"..."}`，否则 `{}`；解析 `result` 对象（`{"active": bool, "clientId":..., "expiresIn":..., "expiresAt":...}`）；
  `code` 存在且非 `"0"` 或 HTTP 非 2xx 抛 `OpenApiError`；返回 result map。
- `revoke_access_token(token=None) -> bool`：同上调用 `/auth/access_token/revoke`，返回 `result` 布尔值。
- `renew_access_token() -> AccessToken`：`POST /auth/access_token/renew`（带当前应用 token），解析同 access_token 响应，**替换缓存**并返回。
- 通用请求 `request(method, path, query=None, json_body=None, headers=None, auth="app", bearer_token=None)`：
  - `path` 以 `http://`/`https://` 开头时直接使用，否则拼接 `base_url + path`（确保单斜杠）；
  - `query` map 值可为字符串/数字/布尔/列表，自动 URL 编码，跳过 None；
  - `auth="app"`（默认）：自动获取应用 token，加头 `x-brainid-access-token: <token>`；若收到 HTTP 401，强制刷新 token 后重试**一次**；
  - `auth="user"`：要求 `bearer_token` 非空，加头 `Authorization: Bearer <token>`；
  - `auth="none"`：不加认证头；
  - `json_body` 非 None 时序列化为 JSON 并加 `Content-Type: application/json`；自定义 `headers` 可覆盖默认头（大小写不敏感）；
  - 响应：尽量解析 JSON（任意 JSON 值），非 JSON 返回文本；HTTP 非 2xx 抛 `OpenApiError`（含 status 与响应体）；
  - 返回解析后的 JSON/文本（不强制检查业务 `code`，通用请求保持透明；token 管理方法按上文检查）。

## 7. 框架适配与路由

所有适配器挂载以下路由（路径取配置）：

| 方法 | 路径 | 行为 |
| --- | --- | --- |
| GET | `login_path` | 调 `start_login`；query 可带 `redirect_after`；`302` 到 authorize URL，`Set-Cookie` 浏览器登录状态 Cookie（`<login_state_cookie_name>=<state>; Path=/; Max-Age=<pending_login_ttl_seconds>; HttpOnly; SameSite=Lax`），`Cache-Control: no-store` |
| GET/POST | `callback_path` | 合并 query 与 POST `application/x-www-form-urlencoded` 表单参数，并从 `Cookie` 头读取 `login_state_cookie_name`，携带状态 Cookie 原始值调 `handle_callback`；成功 `302` 到 `redirect_after` 并 `Set-Cookie` 会话 Cookie（`Path=/; Max-Age=<session_ttl_seconds>; HttpOnly; SameSite=Lax`，按 `cookie_secure` 加 `; Secure`），同时追加清除状态 Cookie（`<login_state_cookie_name>=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax`）；失败 `400` JSON 错误（`ServerError` 返回 500） |
| POST | `logout_notification_path` | 调 `handle_logout_notification` |
| GET/POST | `logout_path` | 调本地退出：清除 Cookie（`Max-Age=0`）并 `302` 到 BrainID `/connect/logout` 地址 |
| GET/POST | `session_check_path` | 调 `handle_session_check`；返回 200/401 JSON |

- 适配器还应提供“认证中间件/辅助函数”：
  - Python：WSGI 中间件（`environ["brainid.session"]` 注入会话对象或 None；可选 `protected_prefixes` 无会话返回 401/302）、ASGI 中间件（`scope["brainid.session"]`），以及标准库 `http.server` 适配/测试用 handler。
  - Java：`BrainIDHttpHandler`（`com.sun.net.httpserver.HttpHandler` 路由上述路径）、`BrainIDServletFilter`（`jakarta.servlet.Filter`，拦截上述路径并注入 request attribute `brainid.session`，可选保护前缀）、Spring Boot `BrainIDAutoConfiguration` + `BrainIDProperties`（`brainid.*` 配置，注册 Auth bean 与 FilterRegistrationBean；`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`）。
  - Rust：feature `axum` 提供 `BrainIDRouter`/`router(auth)` 返回 `axum::Router`，含上述路由及提取器/辅助函数（从 `Cookie`/`Authorization` 头认证并扩展请求）。
- 路由/中间件必须正确 URL 解码 query、设置 `Cache-Control: no-store`；对非目标路径透传（中间件）或 404（独立 router/handler）。

## 8. 统一错误语义与安全要求

- 错误类型至少区分：`ConfigError`、`InvalidRequest`、`InvalidToken`、`TokenExchangeError`、`ServerError`（可重试的 JWKS/网络失败）、`OpenApiError`、`StorageError`。语言可按习惯封装为枚举/异常层次。
- 日志/错误信息与响应体中**禁止输出** `client_secret`、access/id/refresh token 原文、Cookie 值。响应错误只给简短 reason。
  `Session`、`PendingLogin`、`AccessToken` 及配置模型的 `Debug`/`repr`/`toString` 必须脱敏 token/code_verifier/状态哈希（显示 `<redacted>`）。
- 所有验签拒绝必须 fail closed；网络失败区分 400（token 无效）与 500（JWKS 不可用）。
- 线程/并发安全：token 缓存、JWKS 缓存、内存 Store 在并发访问下必须安全。
- 内存实现需做 TTL 过期清理（访问时清理即可，避免无限增长）。
- 时间基准使用当前 UTC unix 秒（测试可注入时钟/now 便于确定性测试，建议核心函数接受可选 now）。

## 9. 交付物与测试要求（每个 SDK 必须全部满足）

目录：

- `platform/oapi-sdk-python`：`pyproject.toml`（包名 `brainid-oapi-sdk`，模块 `brainid_oapi_sdk`，Python >= 3.10，**核心零第三方依赖**；`rabbitmq` 为可选 extra `pika`）、`README.md`（中英均可，给出配置、路由、框架接入、L1/L2 挑战说明、安全注意）、源码、`tests/`（标准库 `unittest`，`python3 -m unittest discover -s tests` 可跑）。
- `platform/oapi-sdk-java`：Gradle 项目（含 wrapper 或可用 `gradle test`；Java 17 兼容，本机 JDK 25）、`build.gradle`/`settings.gradle`、`README.md`、`src/main/java/cn/tolim/brainid/oapi/sdk/...`、`src/test/java/...`。纯 JDK 核心（`java.net.http`、`java.security`、`com.sun.net.httpserver`）；JSON 解析可自实现最小实现或使用 Jackson（若网络可用；最小依赖优先）。额外 Jakarta Servlet/Spring Boot 适配可使用 `compileOnly`/可选依赖（Spring Boot 3.5.x、jakarta.servlet-api 6.0），RabbitMQ 消费使用 `amqp-client`。测试用 JUnit 5（Gradle `test` 通过）。
- `platform/oapi-sdk-rust`：独立 Cargo package（含 `[workspace]` 避免加入根 workspace），包名 `brainid-oapi-sdk`、lib `brainid_oapi_sdk`、edition 2021；`Cargo.toml` 依赖尽量使用本机已缓存 crates（`tokio`、`reqwest`、`serde`、`serde_json`、`sha2`、`hmac`、`base64`、`rsa`、`uuid`、`url`、`async-trait`、`axum`、`tower`、`lapin` 等；axum/rabbitmq 用 feature，默认包含二者或清晰说明）、`README.md`、`src/lib.rs` 及模块、`tests/`。`cargo test --all-features`（或默认 features）通过；`cargo clippy --all-targets --all-features -- -D warnings` 尽量通过（至少无错误，不强制 clippy 若依赖限制；但代码需干净）。

测试清单（三个 SDK 均需覆盖，用本地 mock HTTP server 模拟 auth/openapi；测试 RSA 密钥可运行时生成本地密钥或内嵌测试 JWK）：

1. 配置校验与派生 URL；`start_login` URL 参数完整、PKCE S256 验证正确、state 一次性消费、非法 `redirect_after` 回退 `/`。
2. `handle_callback`：mock token endpoint + app JWKS，成功建会话并设 sid/sub 索引；错误 state/重复 state/nonce 不匹配/aud 不匹配/过期 token/坏签名均失败。
3. 退出通知 `handle_logout_notification`：
   - `application/jwt` 裸 body 合法 -> 200 `{"ok":true}`，按 sid 删除对应本地会话，其他会话不受影响；
   - `application/x-www-form-urlencoded` 的 `logout_token` -> 200；query fallback 亦可；
   - 仅 `sub` -> 删除该 subject 全部会话；重复 jti -> 200 `{"ok":true,"duplicate":true}`；
   - 非法：坏签名、错 iss、错 aud、缺 jti、带 nonce、缺 events、错 typ、未来 iat、过期 exp -> 400；
   - kid 轮换/未知 kid 触发 JWKS 刷新后成功；
   - 测试挑战（`brainid_test:true` 或 `sub=brainid:slo-verification`）-> 200 `{"proof":HMAC_SHA256_hex(client_secret,jti),"test":true}` 且不删会话；proof 校验函数正确。
4. `handle_session_check`：登录后 200；本地退出/退出通知后 401；Bearer 有效/无效/被吊销。
5. 本地退出 `handle_local_logout`：302 位置参数完整正确、清 Cookie；无 id_token 时跳 `/connect/logout`；退出后会话不可用。
6. `verify_bearer_token`：JWT 验签+claims+吊销检查；不透明 token 在 introspection 关闭时失败、开启且 active 成功、inactive 失败。
7. `handle_logout_message`：camelCase 消息解析、clientId/appId 过滤、正确 token 处理、非法消息分类。
8. Open API 客户端：access_token 请求体 snake_case 与缓存、401 自动刷新一次、introspect/revoke/renew 路径与头、OpenApiError。
9. 路由/适配器：至少覆盖登录重定向、回调 Set-Cookie、logout_notification 400/200、logout 302、session_check 401/200（Python WSGI + ASGI；Java JDK HttpHandler 至少，Servlet/Spring 适配可编译验证；Rust axum Router）。
10. 可选 RabbitMQ 消费：核心消息处理必测；实际 broker 连接不要求联网测试，但代码需可编译且接口完整。

README 要求：安装/构建、配置项表、核心 API 示例、如何挂载路由/中间件、L1 挑战应答与 L2 实测接入说明、无状态 JWT 的吊销限制与 introspect 建议、RabbitMQ 接入、Open API 用法、测试命令；必须包含五种协议的配置与接入示例。

## 10. 五种协议全量支持（OIDC / SAML / CAS / JWT / Form）

`BrainIDAuth.start_login`、`handle_callback` 按 `config.protocol` 分派。除 OIDC 保持第 2 节行为外，其余协议语义如下（三语言一致）：

### 10.1 CAS
- `start_login(redirect_after)`：`service = cas_service_url`（默认 `redirect_uri`）；保存绑定浏览器状态 Cookie 的
  pending（`state` 为随机串，亦为 Cookie 值，`redirect_after="/"`）；返回 URL
  `{auth_base_url}/connect/{app_code}/login?service=<urlencoded service>`（统一登录入口）与 `state`。
- `handle_callback(params, login_state_cookie)`：要求 `ticket` 非空（否则 `InvalidRequest`）并消费与
  `login_state_cookie` 哈希匹配的 pending（缺失/不匹配/过期 -> `InvalidRequest`）；调
  `GET {auth_internal_base_url}/connect/{app_code}/cas/p3/serviceValidate?service=<urlencoded service>&ticket=<urlencoded ticket>`，
  头 `Accept: application/xml`。网络/非 2xx -> `ServerError`；XML 解析失败或 `cas:authenticationFailure` -> `InvalidToken`。
- 解析 `cas:serviceResponse/cas:authenticationSuccess`：`cas:user` 文本为 CAS 用户名；`cas:attributes` 下各子元素 localName -> 文本（`userId`、`username`、`email`、`phone`、`displayName`、`nickName`）；构造 claims：
  `sub` = `attributes.userId`（去空白非空）否则 CAS 用户名；`username`/`preferred_username` = `attributes.username` 否则 CAS 用户名；`name` = `displayName`；`email`、`phone`；`cas_user` = CAS 用户名；其余 attributes 平铺键值。无 `sid`。
- 若按上述规则计算出的 `sub` 为空（`cas:user` 缺失或空白且 `attributes.userId` 缺失或空白）-> `InvalidToken`；`cas:user` 缺失时 `cas_user` 与回退用户名为 `""`。
- 建立本地会话：`subject = claims["sub"]`，`sid=None`，`id_token=""`，`access_token=""`，`claims=claims`，`redirect_after=pending.redirect_after`（默认 `/`）。

### 10.2 SAML 2.0
- `start_login(redirect_after)`：
  - 生成请求 ID `_<uuid>` 与随机 `state`；保存 pending `{state, request_id, redirect_after, created_at, state_cookie_hash=SHA256_hex(state)}`（一次性消费，TTL `pending_login_ttl_seconds`），状态 Cookie 值为 `state`。
  - 构造 AuthnRequest XML（命名空间 `urn:oasis:names:tc:SAML:2.0:protocol` / `...:assertion`）：
    `ID`、`Version="2.0"`、`IssueInstant`（UTC `yyyy-MM-ddTHH:mm:ssZ`）、`Destination = saml_idp_sso_url`、
    `ProtocolBinding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect"`、`AssertionConsumerServiceURL = saml_acs_url`；
    子元素 `<saml:Issuer>{saml_sp_entity_id}</saml:Issuer>` 与 `<samlp:NameIDPolicy Format="{saml_name_id_format}" AllowCreate="true"/>`。
  - 原始 DEFLATE（无 zlib 头）-> 标准 base64 -> URL 编码 `SAMLRequest`；`RelayState=<state>`；
    若 `saml_sp_private_key` 非空：拼 `&SigAlg=http%3A%2F%2Fwww.w3.org%2F2001%2F04%2Fxmldsig-more%23rsa-sha256`，对签名前的
    ASCII 查询串（`SAMLRequest=...&RelayState=...&SigAlg=...`）做 RSASSA-PKCS1-v1_5 SHA-256 签名，再附 `&Signature=<urlencoded base64>`。
  - 返回 URL `{auth_base_url}/connect/{app_code}/login?<query>` 与 `state`。
- `handle_callback(params)`：
  - 要求 `SAMLResponse` 非空（标准 base64，POST 绑定）；解码上限 2 MiB；UTF-8 XML。
  - **加密断言**：若存在 `EncryptedAssertion`，要求 `saml_sp_encryption_private_key` 非空，否则 `InvalidToken`；按 BrainID 格式解密：
    `EncryptedData/CipherData/CipherValue` base64 解码为 `IV(16 字节) || AES-256-CBC(PKCS7) 密文`；
    `EncryptedKey/CipherValue` base64 为使用 SP 私钥 RSA-OAEP(SHA-1) 加密的 32 字节 AES 密钥；解密得到 Assertion XML 后继续校验。若明文 Assertion 与 EncryptedAssertion 同时存在或解析失败 -> `InvalidToken`。
  - **XML 签名校验**：IdP 证书取 `saml_idp_certificate`（PEM 或裸 base64 DER），为空则 GET `saml_idp_metadata_url`（缓存 `jwks_cache_ttl_seconds`），解析 `md:EntityDescriptor` 的 `entityID`（存在时须等于 `saml_idp_entity_id`）与 `ds:X509Certificate`；获取失败 -> `ServerError`，证书缺失/无效 -> `InvalidToken`。
    按 BrainID `xml_security` 语义验证 enveloped XML DSig：支持签名位于 Response 或 Assertion（Reference URI `""` 或 `#ID`）、独占 C14N、EnvelopedSignature + Exclusive C14N transforms、Digest SHA-256/384/512、Signature RSA-SHA256/384/512；必须拒绝签名被篡改、重复 ID/签名包装。`saml_require_signature=true` 时未签名 -> `InvalidToken`。
  - **断言校验**（任一失败 -> `InvalidToken`）：
    - StatusCode 为 `urn:oasis:names:tc:SAML:2.0:status:Success`；
    - Response/Assertion Issuer 等于 `saml_idp_entity_id`（默认 `{auth_base_url}/connect/{app_code}/saml`）；Response `Destination` 若存在等于 `saml_acs_url`；
    - Conditions 必须存在：`NotOnOrAfter` 存在且 `now - skew < NotOnOrAfter`，`NotBefore` 若存在则 `now + skew >= NotBefore`；`AudienceRestriction/Audience` 包含 `saml_sp_entity_id`；
    - Subject NameID 非空；`SubjectConfirmationData` 若存在：`Recipient` 等于 `saml_acs_url`，`NotOnOrAfter` 若存在未过期；
    - `InResponseTo` 取自 Response 根属性或 `SubjectConfirmationData/@InResponseTo` 的非空值（多处非空值必须一致，不一致 -> `InvalidToken`）：若存在，必须匹配 pending `request_id` 并消费该 pending，`RelayState` 非空时须等于 pending `state`，且必须校验 `login_state_cookie` 与 pending `state_cookie_hash` 匹配（缺失/不匹配 -> `InvalidRequest`）；无匹配 pending -> `InvalidToken`。两处均无（非空）`InResponseTo`（IdP-initiated）：仅当 `saml_allow_unsolicited=true` 才允许；若 `RelayState` 匹配 pending `state` 则校验状态 Cookie 并消费、取其 `redirect_after`，否则（opt-in 下）`redirect_after="/"`；未开启 opt-in 的 IdP-initiated 响应（无匹配 pending）-> `InvalidToken`。
    - 重放保护通过可配置的吊销存储（`RevocationStore` / `LogoutStore.mark_jti_seen`）记录 `saml:response:<Response ID>`（无 ID 时 `saml:response:sha256:<hex digest>`）与 `saml:assertion:<Assertion ID>`，TTL `revocation_ttl_seconds`；重复 -> `InvalidToken`。
    - AttributeStatement 解析 `Attribute/@Name` -> 首个 `AttributeValue` 文本，存入 claims；`sub = attributes.userId`（去空白非空）否则 `attributes.username` 否则 NameID；`username/preferred_username = attributes.username` 否则 NameID；`name = displayName`、`email`、`phone`；`name_id` = NameID；`sid` = AuthnStatement `SessionIndex`（非空）。
  - 会话：`subject = claims["sub"]`，`sid = claims.get("sid")`（BrainID 的 SessionIndex 即 `hash_session_id(auth session)`），`id_token=""`，`access_token=""`，`claims=claims`，`redirect_after` 取自 pending（默认 `/`）。

### 10.3 JWT
- `jwt_public_key` 必须非空（PEM 公钥、PEM 证书或 RSA JWK JSON），否则构造配置时报 `ConfigError`。
- `start_login(redirect_after)`：URL `{auth_base_url}/connect/{app_code}/login?nonce=<urlencoded nonce>`；若传入合法安全相对 `redirect_after`，再附加 `&target_url=<urlencoded>`。保存绑定浏览器状态 Cookie 的 pending `{state, nonce, redirect_after, state_cookie_hash=SHA256_hex(state)}`，`state` 为随机串（同时为 Cookie 值）。
- `handle_callback(params, login_state_cookie)`：从 query 或 POST 表单取 `id_token`（非空，否则 `InvalidRequest`）；用 `jwt_public_key` 做 RS256 验签（header `alg=RS256`）；claims 校验：
  - `iss`（去尾 `/`）= `{auth_base_url}/connect/{app_code}/jwt/sso`；
  - `aud`（字符串或数组）包含 `app_code`；
  - `sub` 非空；`exp` 必填且 `now - skew < exp`；`iat` 若存在须 `<= now + skew`；
  - `jti` 必须存在且为非空字符串；通过可配置吊销存储 `mark_jti_seen(jti, revocation_ttl_seconds)` 去重，重复使用 -> `InvalidToken`（重放 id_token 被拒）。
- 浏览器绑定：使用 `login_state_cookie` 哈希消费匹配 pending；有 pending 时要求 `id_token` 的 `nonce` claim 与 pending `nonce` 一致（缺失/不匹配 -> `InvalidToken`），`redirect_after` 优先取安全化后的 `params["target_url"]`，否则 pending `redirect_after`（默认 `/`）。无匹配 pending 的回调（门户/IdP 发起）默认拒绝（`InvalidRequest`），仅当 `jwt_allow_unsolicited=true` 时允许且此时 `id_token` 不得携带 `nonce` claim（否则 `InvalidToken`）。
- 本地会话：`subject = claims["sub"]`，`sid = claims.get("sid")`（存为会话 sid，允许缺失），`id_token=token`，`access_token=""`，`claims=claims`。

### 10.4 Form（表单协议）
- `start_login(redirect_after)`：URL `{auth_base_url}/connect/{app_code}/login`（BrainID 将按 Form 配置自动提交表单到应用的 `login_url`，通常指向 SDK `callback_path`）；保存绑定浏览器状态 Cookie 的 pending（`state` 为随机串且为 Cookie 值）。
- `handle_callback(params, login_state_cookie)`：消费与状态 Cookie 哈希匹配的 pending（缺失/不匹配/过期 -> `InvalidRequest`）；要求 `form_username_field != form_password_field` 且 `params[form_username_field]` 去空白非空（否则 `InvalidRequest`）；`subject_value = params[form_subject_field]`（`form_subject_field` 配置非空、不等于 `form_password_field` 且对应值去空白非空）否则用户名；构造 claims：复制所有表单参数但**删除 `form_password_field` 键**，并写入 `sub=subject_value`、`username=用户名`；建立会话：`subject=subject_value`、`sid=None`、`id_token=""`、`access_token=""`、`claims`、`redirect_after=pending.redirect_after`（默认 `/`）。严禁将密码写入会话、claims、日志或错误消息。
- 说明：Form 协议本身不向应用传递 BrainID 用户 ID，若需要按 `sub` 匹配统一退出通知，可在 `form_subject_field` 指向应用收到的用户标识字段（或依赖本地 `/logout` 与浏览器统一登出）。

### 10.5 本地退出与非 OIDC 协议
- 所有协议统一登出入口仍为 `{auth_base_url}/connect/logout`；本地退出清理本地会话并记录 sid/sub 吊销后：
  - OIDC 且 session 有 `id_token`：按第 3.3 节拼接 `id_token_hint` 等参数；
  - 其他情况（非 OIDC 或没有 id_token）：直接 302 到 `{auth_base_url}/connect/logout`。
- `logout_redirect_url(None)` 返回 `{auth_base_url}/connect/logout`。
- 统一退出通知/会话检查/RabbitMQ/Open API 逻辑对五种协议通用；通知按 `sid`（SAML SessionIndex / OIDC sid / JWT id_token sid）删除对应本地会话；`sid` 缺失或未命中任何本地会话时回退按 `sub` 删除，并匹配会话 subject 与 claims 别名（`sub`/`userId`/`username`），同时写入相应吊销表。
- 所有协议的 `start_login` 都生成浏览器绑定的 pending 与状态 Cookie；所有协议的回调（OIDC/SAML/CAS/JWT/Form）都必须校验状态 Cookie 与 pending 的绑定，跨浏览器回调被拒。IdP-initiated SAML（`saml_allow_unsolicited`）与未匹配 pending 的 JWT（`jwt_allow_unsolicited`）必须显式配置 opt-in。
- XML 解析（SAML Response/Assertion/元数据、CAS 响应与解密后断言）统一拒绝 DOCTYPE/DTD 与实体声明，限制节点数（≤20,000）与嵌套深度（≤64）。

## 11. 目录结构规范（禁止平铺）

三个 SDK 必须按职责分层目录组织源码（公开导入路径保持不变，在包/模块根 `__init__` / `lib.rs` / 包入口重导出）。测试按模块分文件。

Python 必须至少包含：
```
platform/oapi-sdk-python/src/brainid_oapi_sdk/
  __init__.py
  config/         # 配置模型、协议枚举、URL 派生
  errors/         # 异常层次
  core/           # crypto、jwt、jwks、http、utils
  models/         # 数据模型与结果类型
  store/          # Store 接口与内存实现
  protocol/       # base、oidc、saml、cas、jwt、form、registry
  auth/           # BrainIDAuth、登录/登出/会话协调
  openapi/        # OpenAPI 客户端
  rabbitmq/       # 可选消费者
  adapter/        # router、wsgi、asgi、http_server
```
Java 必须按子包组织：`config/`、`error/`、`model/`、`crypto/`、`store/`、`protocol/`（含 `OidcProtocol`/`SamlProtocol`/`CasProtocol`/`JwtProtocol`/`FormProtocol`/`Protocol` 相关类）、`auth/`、`openapi/`、`adapter/`、`autoconfigure/`、`rabbitmq/`（测试同样按子包组织）。

Rust 必须按模块目录组织：`src/config.rs`、`src/error.rs`、`src/model/`、`src/crypto/`（jwt、jwks、xml_security、rsa/pem）、`src/store/`、`src/protocol/`（`mod.rs` + `oidc.rs`/`saml.rs`/`cas.rs`/`jwt.rs`/`form.rs`）、`src/auth/`（mod + session/login/logout）、`src/openapi/`、`src/adapter/`（axum）、`src/rabbitmq/`；`tests/` 按协议/能力分文件。

## 12. 新增协议测试要求（每语言都必须覆盖）

1. **协议分派**：`protocol` 配置解析/校验；`start_login` 按协议生成正确 URL（CAS `service`、SAML `SAMLRequest`+`RelayState`+可选 `SigAlg`/`Signature` 可验证、JWT `target_url`、Form 统一入口）；SAML AuthnRequest 解压后 XML 含正确 ID/Issuer/Destination/ACS/NameIDPolicy。
2. **CAS**：mock `p3/serviceValidate` 返回成功 XML（含 attributes）-> 建会话 subject=userId；无 userId 用 cas:user；failure/坏 XML/HTTP 500 分类错误；session_check 200；退出通知按 sub 删除会话并 401。
3. **SAML**：使用测试 RSA 密钥与 X.509 证书生成/签名 SAMLResponse（Response 签名、Assertion 签名、EncryptedAssertion 场景各至少一例）；验证成功建会话（sid=SessionIndex、sub=userId）；校验 InResponseTo 一次性匹配、RelayState、Issuer、Destination、Audience、时间条件、Status、NameID、属性；拒绝坏签名、篡改、错误证书、缺签名、错误 Audience、过期、重放、签名包装/重复 ID；metadata 获取证书与缓存（mock HTTP）；`saml_sp_private_key` 配置时 start_login URL 的 Redirect 签名可用证书验证；SP 私钥加密场景解密成功与失败。
4. **JWT**：`jwt_public_key` 必填校验；start_login target_url；回调 GET query 与 POST 表单均可验签成功；拒绝错误 iss/aud/exp/签名/alg；建会话 sid 缺省；退出通知按 sub 删除。
5. **Form**：start_login URL；POST 表单（含自定义字段名/`form_subject_field`）建会话；密码字段不进入 claims/session；缺用户名字段报 400；session_check 与退出流程。
6. **统一登出/路由**：callback 路由支持 GET 与 POST 表单（各协议）；logout 对非 OIDC 302 到 `/connect/logout`；L1 挑战、L2 session_check、RabbitMQ、OpenAPI 原测试保持通过。
7. **加固项**：SAML/CAS/解密断言拒绝 DOCTYPE/DTD、实体、超深/超宽 XML；`sid` 缺失或未命中回退 `sub`（含 `userId`/`username` 别名）删除 CAS/Form/JWT 会话；伪造 RabbitMQ `jwksUri`（`data:`/`file:`/相对/非回环 http）被拒且显式 `logout_jwks_uri` 时被忽略；五种协议的跨浏览器回调因状态 Cookie 缺失/不匹配被拒，IdP-initiated SAML/JWT 需显式 opt-in；JWT `nonce` 校验与 `jti` 重放拒绝；模型输出脱敏；Rust SDK SAML 重放走可配置 `LogoutStore`。
