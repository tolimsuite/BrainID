# BrainID OAPI SDK（Rust）

BrainID 业务系统接入 SDK：完整实现「统一登录 + 统一登出 + Open API」，支持五种应用协议：

- **OIDC**：授权码 + PKCE(S256)，本地会话与 `sid -> 会话` 映射
- **SAML 2.0**：AuthnRequest（HTTP-Redirect + 原始 DEFLATE + 可选 RSA-SHA256 签名），ACS POST 响应
  （XML DSig 校验、EncryptedAssertion 解密、Issuer/Destination/Conditions/Audience/Subject/InResponseTo/RelayState）
- **CAS**：统一登录入口 + `p3/serviceValidate` 票据校验与属性映射
- **JWT**：应用公钥 RS256 `id_token` 校验与 `target_url` 跳转
- **Form**：表单回调建会话（密码字段永不进入会话/claims/日志）

此外包含：Back-Channel Logout 接收与校验、L1 挑战应答、L2 会话检查、本地退出接管、无状态
Bearer/JWT 防护（吊销 + 可选强制 introspection）、可选 RabbitMQ 消费者、Open API 客户端、axum 适配。

- 包名：`brainid-oapi-sdk`，lib 名：`brainid_oapi_sdk`，版本 `1.0.1+R2027.1`，Edition 2021
- 独立 Cargo package（`Cargo.toml` 内含 `[workspace]`，不属于仓库根 workspace）
- 模块目录：`config.rs` / `error.rs` / `model/` / `crypto/`（`jwt.rs`、`jwks.rs`、`xml_security.rs`、`keys.rs`）/
  `store/` / `protocol/`（`oidc.rs`、`saml.rs`、`cas.rs`、`jwt.rs`、`form.rs`）/
  `auth/`（`mod.rs`、`session.rs`、`login.rs`、`logout.rs`）/ `openapi/` / `adapter/`（`axum.rs`）/
  `rabbitmq/`；公共导入路径由 `lib.rs` 统一重导出。

## 安装与构建

在业务系统 `Cargo.toml` 中按路径或 Git 依赖引入（默认开启 `axum` 与 `rabbitmq` feature）：

```toml
[dependencies]
brainid-oapi-sdk = { path = "../BrainID/platform/oapi-sdk-rust", version = "1.0.1+R2027.1" }
tokio = { version = "1", features = ["macros", "rt-multi-thread"] }
```

只使用核心能力时可关闭默认 feature：

```toml
brainid-oapi-sdk = { path = "...", default-features = false }
```

### Feature flags

| Feature | 默认 | 说明 |
| --- | --- | --- |
| `axum` | 开启 | 提供 `axum_adapter`：`router(auth)` / `BrainIDRouter`、`AuthSession` / `RequireAuth` 提取器、认证中间件与辅助函数 |
| `rabbitmq` | 开启 | 提供 `rabbitmq`：基于 `lapin` 的退出通知消费者与拓扑声明（核心 `handle_logout_message` 不依赖 broker） |

核心能力（五种协议登录、登出通知校验、Bearer 校验、Open API）不依赖 Web 框架。

## 配置

`BrainIDConfig` 字段与统一契约一致（snake_case，可用 `BrainIDConfig::new(...)`、
`BrainIDConfig::from_json_str(...)`、serde 反序列化或 `..Default::default()`）。

| 字段 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `auth_base_url` | 是 | - | auth 公网基址，如 `https://auth.example.com`（末尾 `/` 自动去除） |
| `auth_internal_base_url` | 否 | 同 `auth_base_url` | 服务端调用 token/jwks/introspect/metadata 的内网基址 |
| `app_code` | 是 | - | 应用编码，用于拼接 `/connect/{appCode}/...` |
| `client_id` | 是 | - | OAuth2 client_id |
| `client_secret` | 是 | - | OAuth2 client_secret（Basic 认证与 L1 挑战 HMAC） |
| `redirect_uri` | 是 | - | 业务系统 OIDC 回调地址（也作为 CAS service / SAML SP EntityID / ACS 默认值） |
| `post_logout_redirect_uri` | 是 | - | 已登记到 BrainID 应用的退出后跳转地址 |
| `scopes` | 否 | `["openid","profile","email","phone"]` | OIDC scope |
| `app_id` | 否 | 空 | RabbitMQ 消息 `appId` 过滤（配置后校验相等） |
| `protocol` | 否 | `oidc` | 应用协议：`oidc`、`saml`、`cas`、`jwt`、`form`（大小写不敏感） |
| `cas_service_url` | 否 | `redirect_uri` | CAS service URL |
| `saml_sp_entity_id` | 否 | `redirect_uri` | SAML SP EntityID（AuthnRequest Issuer / Audience 校验） |
| `saml_acs_url` | 否 | `redirect_uri` | SAML ACS 回调地址（AuthnRequest / Destination / Recipient） |
| `saml_idp_entity_id` | 否 | `{auth_base_url}/connect/{app_code}/saml` | 期望的 IdP EntityID（与真实 BrainID metadata/Response Issuer 一致） |
| `saml_idp_sso_url` | 否 | `{auth_base_url}/connect/{app_code}/saml/sso` | SAML IdP SSO 地址（AuthnRequest Destination） |
| `saml_idp_metadata_url` | 否 | `{auth_internal_base_url}/connect/{app_code}/saml/metadata` | 未显式配置证书时获取 IdP 元数据/证书的地址 |
| `saml_idp_certificate` | 否 | 空 | IdP 签名证书（PEM 或裸 base64 DER）；空则从元数据获取并缓存 |
| `saml_sp_private_key` | 否 | 空 | SP RSA 私钥（PEM PKCS#8/PKCS#1）；配置后对 AuthnRequest Redirect 签名 |
| `saml_sp_encryption_private_key` | 否 | 空 | SP RSA 私钥（PEM）；配置后支持解密 `EncryptedAssertion` |
| `saml_name_id_format` | 否 | `urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified` | SAML NameIDPolicy Format |
| `saml_require_signature` | 否 | `true` | 是否强制要求 SAMLResponse/Assertion 带有效 XML 签名 |
| `saml_allow_unsolicited` | 否 | `false` | 是否接受无 `InResponseTo`/pending 的 IdP-initiated SAMLResponse |
| `jwt_public_key` | 否 | 空 | JWT 协议应用公钥（PEM 公钥 / PEM 证书 / RSA JWK JSON）；`protocol=jwt` 时必填 |
| `jwt_allow_unsolicited` | 否 | `false` | 是否接受未匹配 pending 的 JWT 协议回调 |
| `form_username_field` | 否 | `username` | Form 协议用户名字段名 |
| `form_password_field` | 否 | `password` | Form 协议密码字段名（禁止写入会话/claims/日志） |
| `form_subject_field` | 否 | 空（取用户名字段） | Form 协议本地会话 subject 字段名 |
| `login_path` | 否 | `/auth/login` | 框架适配登录入口 |
| `callback_path` | 否 | `/auth/callback` | 框架适配回调路径（GET/POST 表单均支持） |
| `logout_path` | 否 | `/logout` | 本地退出接管路径 |
| `logout_notification_path` | 否 | `/logout/connect/back-channel/{app_code}` | 退出通知接收路径 |
| `session_check_path` | 否 | `/auth/session-check` | L2 会话检查路径 |
| `session_cookie_name` | 否 | `brainid_session` | 本地会话 Cookie 名 |
| `login_state_cookie_name` | 否 | `brainid_login_state` | 浏览器绑定登录状态 Cookie 名（HttpOnly、SameSite=Lax） |
| `session_ttl_seconds` | 否 | `18000` | 本地会话有效期（自创建起绝对过期） |
| `pending_login_ttl_seconds` | 否 | `600` | 登录 state / pending 有效期 |
| `clock_skew_seconds` | 否 | `60` | JWT / SAML 时间校验容忍偏差 |
| `jwks_cache_ttl_seconds` | 否 | `300` | JWKS 与 SAML metadata 证书缓存时间 |
| `revocation_ttl_seconds` | 否 | `86400` | 吊销黑名单 / jti 去重保留时间 |
| `http_timeout_seconds` | 否 | `10` | 服务端 HTTP 调用超时 |
| `cookie_secure` | 否 | `auth_base_url` 为 https 时 true | 会话 Cookie 是否带 `Secure` |
| `introspection_enabled` | 否 | `false` | 本地会话 / Bearer 校验是否强制调用 introspect |
| `logout_jwks_uri` | 否 | 空（默认 `{auth_internal_base_url}/connect/jwks`） | 显式覆盖退出通知验签 JWKS 地址；配置后忽略 RabbitMQ 消息中的 `jwksUri` |
| `openapi_base_url` | 否 | `{auth_base_url}/apis/brainid.tolim.cn/v1` | Open API 基址 |
| `rabbitmq_url` | 否 | 空 | 配置后启用 RabbitMQ 退出通知消费者 |
| `rabbitmq_exchange` | 否 | `brainid.events` | durable topic exchange |
| `rabbitmq_routing_key` | 否 | `brainid.logout.notification` | routing key |
| `rabbitmq_queue` | 否 | `brainid.logout.{app_code}` | durable queue 名 |

派生地址 getter：`issuer()`、`authorization_endpoint()`、`token_endpoint()`、`app_jwks_uri()`、
`userinfo_endpoint()`、`introspection_endpoint()`、`revocation_endpoint()`、`end_session_endpoint()`、
`logout_jwks_uri()`、`openapi_base_url()`、`logout_notification_path()`、`rabbitmq_queue()`、
`cookie_secure()`；协议相关：`protocol_kind()`、`cas_service_url()`、`cas_service_validate_endpoint()`、
`saml_sp_entity_id()`、`saml_acs_url()`、`saml_idp_entity_id()`、`saml_idp_sso_url()`、
`saml_idp_metadata_url()`、`saml_name_id_format()`、`jwt_issuer()`。

构造 `BrainIDAuth` 时会校验必填字段、URL 合法性、`protocol` 取值及 `protocol=jwt` 时
`jwt_public_key` 非空且可解析；失败返回 `BrainIDError::ConfigError`。`Debug` 输出已对
`client_secret`、`rabbitmq_url`、`saml_sp_private_key`、`saml_sp_encryption_private_key` 脱敏。

## 核心 API 与五种协议

`BrainIDAuth::start_login(redirect_after)` 与 `handle_callback(params)` 按 `config.protocol`
自动分派；统一返回 `LoginStart { url, state }` 与 `CallbackResult { session, redirect_after }`。
会话模型统一为 `Session { session_id, subject, sid, id_token, access_token, refresh_token,
claims, created_at, last_accessed_at, expires_at }`。

### OIDC（默认）

```rust
use std::collections::HashMap;
use brainid_oapi_sdk::{BrainIDAuth, BrainIDConfig, BrainIDError};

fn oidc_auth() -> Result<BrainIDAuth, BrainIDError> {
    let config = BrainIDConfig::new(
        "https://auth.example.com",
        "my-app",
        "client-id",
        "client-secret",
        "https://app.example.com/auth/callback",
        "https://app.example.com/after-logout",
    );
    BrainIDAuth::new(config)
}

async fn oidc_login(auth: &BrainIDAuth) -> Result<(), BrainIDError> {
    let start = auth.start_login(Some("/dashboard")).await?;
    // 浏览器 302 到 start.url；回调时解析 query/表单参数
    let mut params = HashMap::new();
    params.insert("code".to_string(), "code".to_string());
    params.insert("state".to_string(), start.state);
    let result = auth.handle_callback(&params).await?;
    let _ = (result.session, result.redirect_after);
    Ok(())
}
```

- 授权 URL 含 `response_type=code`、`client_id`、`redirect_uri`、`scope`、`state`、`nonce`、
  `code_challenge`、`code_challenge_method=S256`；pending login 一次性消费。
- 回调以 Basic 认证 POST token endpoint，验签并校验 ID Token（`iss`/`aud`/`sub`/`exp`/`iat`/`nonce`）。
- `authenticate_session(session_id)` 检查过期、`sid`/`subject` 吊销与可选 introspection，并更新
  `last_accessed_at`。

### CAS

```rust
let mut config = BrainIDConfig::new(
    "https://auth.example.com", "cas-app", "client-id", "client-secret",
    "https://app.example.com/auth/callback", "https://app.example.com/after-logout",
);
config.protocol = "cas".into();
config.cas_service_url = "https://app.example.com/cas/service".into(); // 默认 redirect_uri
let auth = BrainIDAuth::new(config)?;

let start = auth.start_login(None).await?;
// URL: {auth_base_url}/connect/cas-app/login?service=<urlencoded service>
let mut params = std::collections::HashMap::new();
params.insert("ticket".into(), "ST-...".into());
let result = auth.handle_callback(&params).await?;
```

- 回调 GET `{auth_internal_base_url}/connect/{app_code}/cas/p3/serviceValidate?service=...&ticket=...`
  （`Accept: application/xml`）；网络/非 2xx 返回 `ServerError`，XML 解析失败或
  `cas:authenticationFailure` 返回 `InvalidToken`。
- 解析 `cas:user` 与 `cas:attributes`：`sub = userId || cas:user`，`username` /
  `preferred_username = username || cas:user`，`cas_user = cas:user`，`name = displayName`，
  `email`、`phone`，其余属性平铺到 `claims`；本地会话 `sid=None`、`id_token=""`、
  `access_token=""`、`redirect_after="/"`。

### SAML 2.0

```rust
let mut config = BrainIDConfig::new(
    "https://auth.example.com", "saml-app", "client-id", "client-secret",
    "https://app.example.com/auth/callback", "https://app.example.com/after-logout",
);
config.protocol = "saml".into();
config.saml_sp_entity_id = "https://app.example.com/saml/metadata".into();
config.saml_idp_certificate = std::fs::read_to_string("idp-cert.pem")?;
config.saml_sp_private_key = std::fs::read_to_string("sp-key.pem")?; // 可选：AuthnRequest 签名
config.saml_sp_encryption_private_key = std::fs::read_to_string("sp-enc-key.pem")?; // 可选：解密 EncryptedAssertion
let auth = BrainIDAuth::new(config)?;

let start = auth.start_login(Some("/saml-home")).await?;
// start.url: {auth_base_url}/connect/saml-app/login?SAMLRequest=...&RelayState=...(&SigAlg=...&Signature=...)
let mut params = std::collections::HashMap::new();
params.insert("SAMLResponse".into(), "<base64 SAMLResponse>".into());
params.insert("RelayState".into(), start.state);
let result = auth.handle_callback(&params).await?;
```

- `start_login` 生成 `_<uuid>` 请求 ID 并保存 pending `{state, request_id, redirect_after}`；构造
  AuthnRequest XML（ID/Version/IssueInstant/Destination/ProtocolBinding/ACS URL/Issuer/NameIDPolicy），
  原始 DEFLATE → 标准 base64 → URL 编码 `SAMLRequest`；配置 `saml_sp_private_key` 时追加
  `SigAlg=http://www.w3.org/2001/04/xmldsig-more#rsa-sha256` 与 RS256 `Signature`。
- `handle_callback` 解码 `SAMLResponse`（上限 2 MiB），支持 Response 签名、Assertion 签名（独占 C14N、
  EnvelopedSignature、RSA-SHA256/384/512、SHA-256/384/512，Reference `""` 或 `#ID`），拒绝重复 ID、
  签名包装、非法签名；`saml_require_signature=true` 时必须有有效签名。
- `EncryptedAssertion`：`EncryptedKey` 使用 SP 私钥 RSA-OAEP(SHA-1) 解密 32 字节 AES 密钥，
  `CipherValue` 为 `IV(16) || AES-256-CBC(PKCS7)`，解密得到 Assertion 后继续验签与校验；明文与
  加密 Assertion 同时存在或解密/解析失败返回 `InvalidToken`。
- `saml_idp_entity_id` 默认 `{auth_base_url}/connect/{app_code}/saml`，与 BrainID 真实
  `/connect/{app_code}/saml/metadata` 返回的 `EntityDescriptor/@entityID` 及 SAML Response/Assertion
  Issuer 一致。
- IdP 证书优先取 `saml_idp_certificate`（PEM 或裸 base64 DER）；为空时 GET
  `saml_idp_metadata_url` 并缓存 `jwks_cache_ttl_seconds`，解析 `EntityDescriptor/@entityID`
  与 `ds:X509Certificate`；获取失败 `ServerError`，证书缺失/无效 `InvalidToken`。
- 校验 `StatusCode=Success`、Response/Assertion Issuer、Destination、Conditions
  （NotOnOrAfter/NotBefore/AudienceRestriction）、Subject NameID/SubjectConfirmationData、
  `InResponseTo`（匹配并消费 pending）、`RelayState`（非空须等于 pending state）；IdP-initiated
  （无 InResponseTo）允许，RelayState 命中 pending 时取其 `redirect_after`，否则 `/`。
- claims：AttributeStatement 属性平铺；`sub = userId || username || NameID`，`username` /
  `preferred_username`，`name`、`email`、`phone`、`name_id`，`sid = AuthnStatement/@SessionIndex`
  （同时作为本地会话 `sid`，供退出通知按 SessionIndex 删除会话）。

### JWT 协议

```rust
let mut config = BrainIDConfig::new(
    "https://auth.example.com", "jwt-app", "client-id", "client-secret",
    "https://app.example.com/auth/callback", "https://app.example.com/after-logout",
);
config.protocol = "jwt".into();
config.jwt_public_key = std::fs::read_to_string("app-public.pem")?; // PEM 公钥/证书或 RSA JWK JSON
let auth = BrainIDAuth::new(config)?;

let start = auth.start_login(Some("/after")).await?;
// URL: {auth_base_url}/connect/jwt-app/login[?target_url=%2Fafter]
let mut params = std::collections::HashMap::new();
params.insert("id_token".into(), "<jwt>".into());
params.insert("target_url".into(), "/after".into());
let result = auth.handle_callback(&params).await?;
```

- 登录入口 URL 始终携带随机 `nonce` 查询参数（`target_url` 仅安全相对路径时附加），pending 绑定浏览器状态 Cookie。
- 回调从 query 或 POST 表单读取 `id_token`（空 -> `InvalidRequest`），用 `jwt_public_key` 做 RS256
  验签，校验 `iss = {auth_base_url}/connect/{app_code}/jwt/sso`、`aud` 包含 `app_code`、`sub` 非空、
  `exp` 未过期、`iat`（若存在）不在未来；`sid` 可选；会话 `id_token=token`、`access_token=""`、
  `redirect_after` 为安全化后的 `target_url`（否则 `/`）。

### Form 协议

```rust
let mut config = BrainIDConfig::new(
    "https://auth.example.com", "form-app", "client-id", "client-secret",
    "https://app.example.com/auth/callback", "https://app.example.com/after-logout",
);
config.protocol = "form".into();
config.form_username_field = "username".into();
config.form_password_field = "password".into();
config.form_subject_field = "uid".into(); // 可选；空则取用户名
let auth = BrainIDAuth::new(config)?;

let start = auth.start_login(None).await?;
// URL: {auth_base_url}/connect/form-app/login
let mut params = std::collections::HashMap::new();
params.insert("username".into(), "alice".into());
params.insert("password".into(), "secret".into());
params.insert("uid".into(), "u-123".into());
let result = auth.handle_callback(&params).await?;
```

- `username` 字段去空白非空，否则 `InvalidRequest`；`subject` 取 `form_subject_field`（配置非空且值
  非空）否则用户名；`claims` 复制所有表单参数但**删除 `form_password_field` 键**，并写入
  `sub`/`username`；密码永不进入会话、claims、日志或错误消息。
- 会话 `sid=None`、`id_token=""`、`access_token=""`、`redirect_after="/"`。

### 统一登出、会话检查与 L1/L2

- 退出通知 HTTP 端点 `handle_logout_notification(SdkRequest)` 支持 `application/jwt` 裸 JWT、
  `application/x-www-form-urlencoded` 的 `logout_token`（query 回退）、`application/json`；
  仅 POST（其余 405 `Allow: POST`）、body 上限 128 KiB；统一返回
  `Content-Type: application/json` 与 `Cache-Control: no-store`。
- 退出 token 校验：header `alg=RS256`、`typ=logout+jwt`；JWKS 验签（kid 缺失/签名失败强制刷新一次）；
  `iss`、`aud`、`iat`、`exp`、`jti`、禁止 `nonce`、`events` 含 backchannel-logout、`sub`/`sid`
  至少一个；`sid` 删除对应会话并仅吊销 `sid`，仅 `sub` 时删除该 subject 全部会话并吊销 `subject`；
  重复 `jti` 返回 `duplicate:true`；未知/已删除仍 200。
- **L1 挑战**：`brainid_test === true` 或 `sub === "brainid:slo-verification"` 时不删会话、不做 jti
  去重，返回 `{"proof": lowercase_hex(HMAC_SHA256(client_secret, jti)), "test": true}`；暴露
  `compute_test_proof(jti, client_secret)` 与 `verify_test_proof(proof, jti, client_secret)`（常量时间）。
- **L2 会话检查**：`handle_session_check(cookie, authorization)` 先 Cookie 会话（过期/吊销/introspection
  inactive 即 401），无效时回退 Bearer；`handle_session_check_for_method(method, ...)` 仅允许 GET/POST
  （其他 405 `Allow: GET, POST`）；返回 `200 {"authenticated":true,"subject":...,"sid":...,"session_id":...}`
  或 `401 {"authenticated":false}`，均 no-store JSON。
- **本地退出**：读取本地会话、删除并记录 `sid` 吊销（无 `sid` 时记录 `subject`），清 Cookie
  （`Max-Age=0`）。OIDC 且存在 `id_token` 时 302 到带 `id_token_hint`/`client_id`/
  `post_logout_redirect_uri`/随机 `state` 的 `/connect/logout`；**非 OIDC 协议（SAML/CAS/JWT/Form）
  或无 id_token 时直接 302 到 `{auth_base_url}/connect/logout`**。
- 会话 Store 的 `sid`/`subject` 索引对五种协议通用，退出通知可按 SAML `SessionIndex` / OIDC `sid`
  或 CAS/JWT/Form 的 `sub`（如 CAS/SAML `userId`）删除会话。

### 无状态 Bearer / JWT 校验与 introspection

```rust
match auth.verify_bearer_token(token).await {
    Ok(claims) => { /* 有效：claims map */ }
    Err(_) => { /* 无效（fail closed） */ }
}
```

- 三段式 JWT：`app_jwks_uri` RS256 验签 + `iss`/`aud`/`exp`/`nbf` + `sid`/`sub`/`jti` 吊销检查 +
  `introspection_enabled` 时强制 introspect。
- 不透明 token：仅 `introspection_enabled=true` 时调用 introspect（`active === true` 才有效）。
- **吊销限制与建议**：默认吊销依赖内存（或自定义 `LogoutStore`）中的 `sid`/`subject`/`jti` 黑名单，
  保留 `revocation_ttl_seconds`；多实例必须共享 Store 或消费 RabbitMQ 退出通知，否则其他实例上的
  退出不会立即可见；高安全场景建议开启 `introspection_enabled` 或缩短 JWT 有效期。

## Axum 挂载（feature `axum`，默认启用）

```rust
use std::sync::Arc;
use axum::{Router, routing::get};
use brainid_oapi_sdk::{BrainIDAuth, AuthResult};
use brainid_oapi_sdk::axum_adapter::{router, BrainIDRouter, RequireAuth};

fn app(auth: Arc<BrainIDAuth>) -> Router {
    router(auth) // 挂载 login/callback/logout_notification/logout/session_check
}

fn custom_routes(auth: Arc<BrainIDAuth>) -> Router {
    // 方式一：同一 State 使用提取器
    let protected = Router::new()
        .route("/api/me", get(|RequireAuth(user): RequireAuth| async move { axum::Json(user.subject) }))
        .with_state(auth.clone());
    // 方式二：合并到主 Router 后用中间件注入 Extension<AuthResult>
    let root = router(auth.clone()).merge(
        Router::new().route(
            "/api/other",
            get(|axum::Extension(user): axum::Extension<AuthResult>| async move { axum::Json(user.subject) }),
        ),
    );
    brainid_oapi_sdk::attach_auth_layer(root, auth)
}

fn wrapper(auth: Arc<BrainIDAuth>) -> Router {
    BrainIDRouter::new(auth).into_router()
}
```

| 方法 | 路径 | 行为 |
| --- | --- | --- |
| GET | `login_path` | 调 `start_login`（query 可带 `redirect_after`）；302 到协议登录地址，`Cache-Control: no-store` |
| GET/POST | `callback_path` | 合并 query 与 POST `application/x-www-form-urlencoded` 表单参数后调 `handle_callback`；成功 302 到 `redirect_after` 并设置会话 Cookie；失败 400 JSON 错误，`ServerError` 返回 500 |
| POST | `logout_notification_path` | 调 `handle_logout_notification` |
| GET/POST | `logout_path` | 本地退出：清 Cookie 并 302 到 BrainID `/connect/logout`（非 OIDC 不带 RP 参数） |
| GET/POST | `session_check_path` | 调 `handle_session_check`；200/401 JSON，其他方法 405 `Allow: GET, POST` |

- 提取器：`AuthSession(pub Option<AuthResult>)`、`RequireAuth(pub AuthResult)`（需要 Router state 为
  `Arc<BrainIDAuth>`；未认证返回 `401 {"authenticated":false}`，带 no-store）。
- 辅助：`authenticate_request_headers(&auth, &HeaderMap)`、`auth_middleware` /
  `attach_auth_layer(router, auth)`（将 `AuthResult` 写入请求 extensions）、`sdk_response_to_axum`。
- 所有路由使用 `url::form_urlencoded` 解码 query/form；未知路径在独立 Router 返回 404。

## RabbitMQ 退出通知消费者（feature `rabbitmq`，默认启用）

配置 `rabbitmq_url` 后启动消费者；未配置时 `run()` 返回 `ConfigError`。

```rust
use std::sync::Arc;
use brainid_oapi_sdk::BrainIDAuth;
use brainid_oapi_sdk::rabbitmq::RabbitMqLogoutConsumer;

async fn start(auth: Arc<BrainIDAuth>) {
    if auth.rabbitmq_enabled() {
        let _ = RabbitMqLogoutConsumer::new(auth).run().await;
        // 或: let handle = brainid_oapi_sdk::rabbitmq::spawn_logout_consumer(auth);
    }
}
```

- 声明 durable topic exchange（`rabbitmq_exchange`）、durable queue（`rabbitmq_queue`，默认
  `brainid.logout.{app_code}`），绑定 `rabbitmq_routing_key`。
- 消息体 JSON（camelCase）：`{"appId":"...","clientId":"...","token":"...","jwksUri":"..."}`。
- 纯处理函数 `auth.handle_logout_message(payload)`：非法 JSON/缺少非空 `token` -> `InvalidMessage`；
  `clientId` 缺失或不等于配置 -> `Ignored { reason: "client_id_mismatch" }`；配置了 `app_id` 且消息
  `appId` 存在且不等 -> `Ignored { reason: "app_id_mismatch" }`；否则校验退出 token（`jwksUri` 仅在
  未显式配置 `logout_jwks_uri` 时生效；覆盖地址必须是带 host 的绝对 http/https URL，明文 http 仅允许回环主机，`data:`/`file:`/相对地址/非回环 http 会在抓取前被拒；空值视为未提供并回退默认地址）。`LogoutOutcome` 提供 `handled()`、
  `ignored_reason()`、`deleted_sessions()`、`is_duplicate()`、`is_test_challenge()`、`proof()`。
- 手动 ack：成功/忽略/永久校验失败（`InvalidMessage`、`InvalidToken`、`InvalidRequest` 等）ack；
  `ServerError`/`StorageError` nack 重新入队。

## Open API 客户端

```rust
use std::collections::HashMap;
use brainid_oapi_sdk::{BrainIDOpenApiClient, OpenApiAuth, QueryParams};
use serde_json::{Map, json};

async fn openapi(config: &brainid_oapi_sdk::BrainIDConfig) -> Result<(), brainid_oapi_sdk::BrainIDError> {
    let client = BrainIDOpenApiClient::from_config(config)?; // 默认 {auth_base_url}/apis/brainid.tolim.cn/v1
    let token = client.get_access_token(false).await?;
    let info = client.introspect_access_token(None).await?;
    let revoked = client.revoke_access_token(None).await?;
    let renewed = client.renew_access_token().await?;
    let _ = (token, info, revoked, renewed);

    let mut query = Map::new();
    query.insert("page".into(), json!(1));
    query.insert("enabled".into(), json!(true));
    query.insert("tag".into(), json!(["a", "b"]));
    let mut headers = HashMap::new();
    headers.insert("x-trace-id".into(), "trace-1".into());
    let _ = client
        .request("GET", "/users", Some(&query as &QueryParams), None, Some(&headers), OpenApiAuth::App, None)
        .await?;
    let _ = client
        .request("POST", "/users", None, Some(&json!({"name": "alice"})), None, OpenApiAuth::User, Some("user-token"))
        .await;
    Ok(())
}
```

- `get_access_token` 缓存（`expires_at = now + expires_in - 60`，`<=60` 用 `now + expires_in`）、并发只请求一次、
  `force_refresh` 强制刷新；`POST /auth/access_token` 裸 JSON `{"client_id","client_secret"}`。
- `introspect_access_token` / `revoke_access_token`：`POST /auth/access_token/{introspect|revoke}`，
  header `x-brainid-access-token`，body `{"token":"..."}` 或 `{}`；`renew_access_token`：
  `POST /auth/access_token/renew` 并替换缓存。错误统一 `OpenApiError { status, code, msg, body }`。
- `request`：绝对 `http(s)://` 路径直用，否则与 `base_url` 单斜杠拼接；查询参数支持字符串/数字/布尔/
  数组（跳过 null）；`auth=App` 自动带应用 token 且 401 时强制刷新重试一次；`auth=User` 需
  `bearer_token`；`auth=None` 不加认证头；自定义 headers 大小写不敏感覆盖默认头；响应尽量解析任意
  JSON，非 JSON 返回文本，非 2xx 抛 `OpenApiError`。

## 存储扩展与并发

- 默认实现：`InMemorySessionStore`、`InMemoryPendingLoginStore`、`InMemoryLogoutStore`（线程安全
  `Arc<Mutex<...>>`，访问时清理过期项；会话 Store 维护 `sid`/`subject` 索引）。
- 自定义 Store 实现 trait：`SessionStore`、`PendingLoginStore`、`LogoutStore`（`async_trait`），通过
  `BrainIDAuth::with_stores` 注入；`PendingLoginStore` 另含默认方法
  `consume_pending_login_by_request_id`（SAML 无 RelayState 时按 request_id 消费，内存实现已支持）。
- 可注入时钟：`BrainIDAuth::with_clock` 与 `InMemory*Store::with_clock`（协议时间校验使用认证时钟）；
  JWKS 与 SAML metadata 证书按 URI 缓存 `jwks_cache_ttl_seconds`。
- SAML replay 防护：pending 一次性消费，同时按 Response ID / Assertion ID 记录短期重放缓存
  （`revocation_ttl_seconds`）。
- 安全：`Debug` 输出与错误消息不包含 secret、token 原文、Cookie 值；验签失败/解析失败/时间校验失败
  全部 fail closed；退出通知与回调错误响应只给简短 reason。

## 测试与验证

在 `platform/oapi-sdk-rust` 目录执行：

```bash
cargo test --all-features
cargo check --all-targets --all-features
cargo clippy --all-targets --all-features -- -D warnings
cargo check --no-default-features --lib
```

测试使用本地 axum mock HTTP server（token/app JWKS/logout JWKS/introspect/CAS serviceValidate/SAML
metadata/Open API）与运行时/固定测试 RSA 密钥；SAML 测试直接使用 `platform/contract-fixtures/` 中由
BrainID 真实响应生成器生成的 `saml-response-signed`、`saml-response-assertion-signed`、
`saml-response-encrypted`、`saml-test-cert.pem`、`saml-test-key.pem` 等夹具，并注入固定时钟
`1798441600 + 60`。覆盖：

1. 配置校验、派生 URL、协议解析与分派；OIDC `start_login`/PKCE/state 一次性；CAS/SAML/JWT/Form 登录 URL
2. OIDC 回调成功/失败、JWKS kid 轮换
3. 退出通知各格式、按 sid/sub 删除、重复 jti、非法 claims、kid 轮换、L1 挑战 proof、JWKS 失败、限制
4. `handle_session_check` 登录/退出/吊销/introspection/Bearer
5. 本地退出 302 参数、清 Cookie、非 OIDC 普通 `/connect/logout` 跳转
6. `verify_bearer_token` JWT/不透明 token 与 introspection 开关
7. RabbitMQ 纯消息处理、过滤、错误分类与 ack/nack 策略
8. Open API 客户端 access_token 缓存/并发/401 刷新、introspect/revoke/renew/OpenApiError
9. axum 路由：登录重定向、GET/POST 回调 Set-Cookie（各协议）、logout_notification、logout、session_check、提取器/中间件
10. CAS 成功/失败/XML 错误/HTTP 错误与按 sub 退出；JWT 验签/claims/多格式公钥与退出；Form 自定义字段/密码过滤/缺用户名
11. SAML AuthnRequest（deflate/XML/Redirect 签名验证）、三个共享夹具（Response 签名/Assertion 签名/EncryptedAssertion 解密）、metadata 获取与缓存、InResponseTo/RelayState/时间/Issuer/Destination/Audience/Status/NameID/属性校验、坏签名/篡改/错误证书/缺签名/过期/重放/重复 ID/签名包装拒绝

## 已知边界

- 内存 Store 仅适用于单实例或开发测试；多实例请实现共享 Store（保证 `consume_pending_login` 原子性）
  或至少共享吊销表/通过 RabbitMQ 消费退出通知。
- RabbitMQ 消费者需要可用 broker；测试不连接真实 broker。
- SAML IdP metadata 取首个 signing 证书（或回退首个证书），不支持同一 metadata 中多证书轮换回退；
  XML DSig 仅支持 RSA-SHA256/384/512（不支持 ECDSA）。
- JWKS、metadata 证书、Open API token、SAML replay 缓存均为进程内缓存。
