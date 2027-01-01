# OAPI SDK for Python（BrainID 平台接入 SDK）

Python SDK（发行包名 `oapi-sdk-python`，导入模块 `oapi_sdk`，版本 `1.0.1+R2027.1`），用于业务系统接入 BrainID 的**统一登录（五种协议：OIDC / SAML 2.0 / CAS / JWT / Form）**、**统一登出（OIDC Back-Channel Logout）**、L1/L2 上线验证以及 Open API 客户端。

- 要求 Python >= 3.10。
- **核心零第三方依赖**：仅使用 Python 标准库（`urllib`、`hashlib`、`hmac`、`http.server`、`json`、`base64`、`threading` 等）。
- 纯 Python 实现 RSA（ASN.1/PEM 解析、PKCS#1 v1.5 SHA-256/384/512、RSA-OAEP-SHA1）与 AES-256-CBC/PKCS#7 解密，无需 `cryptography` 或第三方 JWT/XML 库。
- 纯 Python 实现 XML 独占规范化（Exclusive C14N）与 Enveloped XML DSig 验签，兼容 BrainID 实际输出的 SAMLResponse（Response 签名、Assertion 签名、EncryptedAssertion）。
- 提供 WSGI、ASGI 和标准库 `http.server` 适配器；回调路由支持 GET query 与 POST `application/x-www-form-urlencoded` 表单合并。
- RabbitMQ 退出通知消费为可选能力，需要额外安装 `pika`（`oapi-sdk-python[rabbitmq]`），核心消息处理逻辑不依赖 broker 或 `pika`。

## 安装

```bash
cd platform/oapi-sdk-python

# 开发/本地安装
pip install -e .

# 需要 RabbitMQ 消费者时
pip install -e '.[rabbitmq]'
```

也可以直接把 `src/` 加入 `PYTHONPATH` 使用。

## 目录结构

```text
src/oapi_sdk/
  __init__.py
  config/                 # BrainIDConfig、ProtocolType、URL 派生
  errors/                 # 异常层次
  core/                   # crypto、jwt、jwks、http、utils、rsa、aes、xml_security
  models/                 # Session、HttpRequest/Response、AuthResult、LogoutOutcome 等
  store/                  # Store 接口与内存实现（TTL/线程安全）
  protocol/
    base.py               # LoginProtocol、ProtocolContext
    registry.py           # ProtocolRegistry / create_protocol
    oidc.py               # OIDC 授权码 + PKCE(S256)
    saml.py               # SAML 2.0（Redirect AuthnRequest + POST Response/加密断言）
    cas.py                # CAS p3/serviceValidate
    jwt.py                # JWT 协议
    form.py               # Form 表单协议
  auth/                   # BrainIDAuth：协议分派、会话、登出、Bearer、RabbitMQ 消息
  openapi/                # BrainIDOpenApiClient
  rabbitmq/               # 可选 RabbitMQ 消费者
  adapter/
    router.py             # BrainIDRouter / route_request
    wsgi.py               # BrainIDWSGIMiddleware
    asgi.py               # BrainIDASGIMiddleware
    http_server.py        # make_http_handler / BrainIDHTTPRequestHandler
```

顶层 `oapi_sdk` 重导出全部公共 API（`BrainIDConfig`、`BrainIDAuth`、`BrainIDOpenApiClient`、各协议类、模型、错误、适配器与辅助函数）。

## 配置

使用 `BrainIDConfig` 构造配置（字段名均为 snake_case）。必填字段缺失/为空、URL 非法、数值非法、`protocol` 非法、`protocol=jwt` 缺少或非法 `jwt_public_key` 时构造会抛出 `ConfigError`。

```python
from oapi_sdk import BrainIDConfig, BrainIDAuth

config = BrainIDConfig(
    auth_base_url="https://auth.example.com",
    auth_internal_base_url="http://brainid-auth:1990",  # 可选，默认同 auth_base_url
    app_code="my-app",
    client_id="my-client",
    client_secret="my-secret",
    redirect_uri="https://app.example.com/auth/callback",
    post_logout_redirect_uri="https://app.example.com/",
    protocol="oidc",  # oidc | saml | cas | jwt | form（大小写不敏感）
)
auth = BrainIDAuth(config)
```

| 字段 | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `auth_base_url` | 是 | - | auth 公网基址（去除尾部 `/`） |
| `auth_internal_base_url` | 否 | 同 `auth_base_url` | 服务端调用 token/jwks/introspect/CAS validate/metadata 的内网基址 |
| `app_code` | 是 | - | 应用编码，拼接 `/connect/{appCode}/...` |
| `client_id` | 是 | - | OAuth2/JWT/CAS/SAML/Form 应用标识 |
| `client_secret` | 是 | - | 客户端密钥（Basic 认证与 L1 挑战应答 HMAC） |
| `redirect_uri` | 是 | - | 业务系统回调地址，须与 BrainID 应用配置一致 |
| `post_logout_redirect_uri` | 是 | - | 已登记到 BrainID 应用的退出后跳转地址 |
| `scopes` | 否 | `["openid","profile","email","phone"]` | OIDC 授权 scope |
| `app_id` | 否 | 空 | RabbitMQ 消息 `appId` 过滤（配置后校验相等） |
| `protocol` | 否 | `oidc` | 应用协议：`oidc`、`saml`、`cas`、`jwt`、`form`（大小写不敏感） |
| `cas_service_url` | 否 | `redirect_uri` | CAS 协议 service URL（必须已在 BrainID CAS 配置登记） |
| `saml_sp_entity_id` | 否 | `redirect_uri` | SAML SP EntityID |
| `saml_acs_url` | 否 | `redirect_uri` | SAML ACS 回调地址 |
| `saml_idp_entity_id` | 否 | `{auth_base_url}/connect/{app_code}/saml` | 期望的 IdP EntityID（与真实 BrainID 元数据/Response Issuer 一致） |
| `saml_idp_sso_url` | 否 | `{auth_base_url}/connect/{app_code}/saml/sso` | SAML IdP SSO 地址（写入 AuthnRequest Destination） |
| `saml_idp_metadata_url` | 否 | `{auth_internal_base_url}/connect/{app_code}/saml/metadata` | 未显式配置证书时获取 IdP 元数据/证书的地址 |
| `saml_idp_certificate` | 否 | 空 | IdP 签名证书（PEM 或裸 base64 DER）；空则从元数据获取并缓存 |
| `saml_sp_private_key` | 否 | 空 | SP RSA 私钥（PEM PKCS#1/PKCS#8）；配置后对 AuthnRequest 的 Redirect 绑定签名 |
| `saml_sp_encryption_private_key` | 否 | 空 | SP RSA 私钥（PEM PKCS#1/PKCS#8）；配置后支持解密 EncryptedAssertion |
| `saml_name_id_format` | 否 | `urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified` | SAML NameIDPolicy Format |
| `saml_require_signature` | 否 | `True` | 是否强制要求 SAMLResponse/Assertion 带有有效 XML 签名 |
| `jwt_public_key` | 否 | 空 | JWT 协议应用签名公钥（PEM 公钥/证书或 RSA JWK JSON）；`protocol=jwt` 时必填 |
| `form_username_field` | 否 | `username` | Form 协议用户名表单字段名 |
| `form_password_field` | 否 | `password` | Form 协议密码表单字段名（禁止写入会话/日志） |
| `form_subject_field` | 否 | 空（取用户名字段） | Form 协议用于本地会话 subject 的表单字段名 |
| `login_path` | 否 | `/auth/login` | 框架适配的登录入口路径 |
| `callback_path` | 否 | `/auth/callback` | 框架适配的回调路径 |
| `logout_path` | 否 | `/logout` | 本地退出接管路径 |
| `logout_notification_path` | 否 | `/logout/connect/back-channel/{app_code}` | 退出通知接收路径 |
| `session_check_path` | 否 | `/auth/session-check` | L2 会话检查路径 |
| `session_cookie_name` | 否 | `brainid_session` | 本地会话 Cookie 名 |
| `login_state_cookie_name` | 否 | `brainid_login_state` | 浏览器绑定登录状态 Cookie 名（HttpOnly、SameSite=Lax，值为 `start_login` 的 `state`） |
| `session_ttl_seconds` | 否 | `18000` | 本地会话有效期（秒，绝对过期） |
| `pending_login_ttl_seconds` | 否 | `600` | 登录 state / SAML RequestID 有效期（秒） |
| `clock_skew_seconds` | 否 | `60` | JWT/SAML 时间校验容忍偏差（秒） |
| `jwks_cache_ttl_seconds` | 否 | `300` | JWKS 与 SAML 元数据缓存时间（秒） |
| `revocation_ttl_seconds` | 否 | `86400` | 吊销黑名单 / jti 去重 / SAML 响应防重放保留时间（秒） |
| `http_timeout_seconds` | 否 | `10` | 服务端 HTTP 调用超时（秒） |
| `cookie_secure` | 否 | `auth_base_url` 以 `https://` 开头则为 `True` | 会话 Cookie 是否带 `Secure` |
| `introspection_enabled` | 否 | `False` | 本地会话/Bearer 校验是否强制调用 introspect |
| `logout_jwks_uri` | 否 | 空（派生为 `{auth_internal_base_url}/connect/jwks`） | 显式覆盖退出通知验签 JWKS 地址；配置后忽略 RabbitMQ 消息中的 `jwksUri` |
| `saml_allow_unsolicited` | 否 | `False` | 是否接受无 `InResponseTo`/pending 的 IdP-initiated SAMLResponse |
| `jwt_allow_unsolicited` | 否 | `False` | 是否接受未匹配本 SDK 发起 pending 登录的 JWT 回调 |
| `openapi_base_url` | 否 | `{auth_base_url}/apis/brainid.tolim.cn/v1` | Open API 基址 |
| `rabbitmq_url` | 否 | 空 | 配置后启用 RabbitMQ 退出通知消费者 |
| `rabbitmq_exchange` | 否 | `brainid.events` | topic exchange |
| `rabbitmq_routing_key` | 否 | `brainid.logout.notification` | routing key |
| `rabbitmq_queue` | 否 | `brainid.logout.{app_code}` | 持久化队列名 |

派生地址（自动去除基址尾部 `/`）：

- `issuer` = `{auth_base_url}/connect/{app_code}`
- `authorization_endpoint` = `{auth_base_url}/connect/{app_code}/authorize`（OIDC）
- `token_endpoint` = `{auth_internal_base_url}/connect/{app_code}/token`（OIDC）
- `app_jwks_uri` = `{auth_internal_base_url}/connect/{app_code}/jwks`
- `userinfo_endpoint` / `introspection_endpoint` / `revocation_endpoint` = 内网基址下对应 `/connect/{app_code}/...`
- `end_session_endpoint` = `{auth_base_url}/connect/logout`（所有协议统一登出入口）
- `logout_jwks_uri`（默认）= `{auth_internal_base_url}/connect/jwks`
- `unified_login_endpoint` = `{auth_base_url}/connect/{app_code}/login`
- `cas_validate_endpoint` = `{auth_internal_base_url}/connect/{app_code}/cas/p3/serviceValidate`
- `jwt_issuer` = `{auth_base_url}/connect/{app_code}/jwt/sso`

也可以从映射构造：`BrainIDConfig.from_mapping({...})`。`ProtocolType` 枚举导出 `OIDC`/`SAML`/`CAS`/`JWT`/`FORM`。

## 五种协议

`BrainIDAuth.start_login` 与 `handle_callback` 按 `config.protocol` 分派到对应协议实现；统一登出通知、会话检查、Bearer 校验、RabbitMQ 与 Open API 对五种协议通用。

### 1. OIDC（默认）

标准授权码 + PKCE（S256）：

- `start_login(redirect_after)` 生成 `state`/`nonce`/`code_verifier`，保存绑定浏览器状态 Cookie 的 pending login（`state_cookie_hash=SHA256_hex(state)`，TTL、一次性消费），返回 `{authorization_endpoint}?response_type=code&client_id=...&redirect_uri=...&scope=...&state=...&nonce=...&code_challenge=...&code_challenge_method=S256`；框架适配器在登录响应设置 `Set-Cookie: brainid_login_state=<state>; Path=/; Max-Age=600; HttpOnly; SameSite=Lax`。
- `handle_callback(params, login_state_cookie=...)` 校验 `error`/`code`/`state`，消费 pending 并校验状态 Cookie（缺失/不匹配 -> `InvalidRequest`，跨浏览器回调被拒），调用 token endpoint（Basic 认证 + `code_verifier`），使用 `app_jwks_uri` 验签 `id_token`（`iss`/`aud`/`sub`/`exp`/`iat`/`nonce`），建立本地会话（`subject=sub`，`sid=sid` 可选）。
- `verify_id_token(id_token, expected_nonce, now=None)` 可用于单独校验。

```python
result = auth.start_login("/dashboard")          # {"url": "...", "state": "..."}
outcome = auth.handle_callback({"code": "...", "state": "..."})
session = outcome["session"]; redirect_after = outcome["redirect_after"]
```

### 2. CAS

依赖配置：`protocol="cas"`、`cas_service_url`（默认 `redirect_uri`）。

- `start_login(redirect_after)`：返回 `{auth_base_url}/connect/{app_code}/login?service=<urlencoded service>`，`state` 为随机串（仅信息性质）。
- `handle_callback(params)`：要求 `ticket` 非空；服务端 GET
  `{auth_internal_base_url}/connect/{app_code}/cas/p3/serviceValidate?service=...&ticket=...`
  （`Accept: application/xml`）。网络/非 2xx -> `ServerError`；XML 解析失败或 `cas:authenticationFailure` -> `InvalidToken`。
- 解析 `cas:authenticationSuccess/cas:user` 与 `cas:attributes`：`sub = attributes.userId`（去空白非空）否则 CAS 用户名；`username`/`preferred_username = attributes.username` 否则 CAS 用户名；`name = displayName`、`email`、`phone`、`cas_user`，其余 attributes 平铺进 claims；无 `sid`（`session.sid = None`）。
- 本地会话：`subject=claims["sub"]`、`id_token=""`、`access_token=""`、`redirect_after="/"`。

```python
cas_config = BrainIDConfig(..., protocol="cas",
    cas_service_url="https://app.example.com/auth/callback")
auth = BrainIDAuth(cas_config)
url = auth.start_login()["url"]
outcome = auth.handle_callback({"ticket": request_ticket})
```

### 3. SAML 2.0

依赖配置：`protocol="saml"`，以及以下可选/常用项：
`saml_sp_entity_id`、`saml_acs_url`、`saml_idp_entity_id`、`saml_idp_sso_url`、`saml_idp_metadata_url`、`saml_idp_certificate`、`saml_sp_private_key`、`saml_sp_encryption_private_key`、`saml_name_id_format`、`saml_require_signature`。

- `start_login(redirect_after)`：
  - 生成请求 ID `_<uuid>` 与随机 `state`，保存 pending（`state`、`request_id`、`redirect_after`、`created_at`，TTL `pending_login_ttl_seconds`，一次性消费）。
  - 生成 AuthnRequest XML（`urn:oasis:names:tc:SAML:2.0:protocol` / `...:assertion` 命名空间，`ID`、`Version="2.0"`、`IssueInstant` UTC、`Destination`、`ProtocolBinding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect"`、`AssertionConsumerServiceURL`、`Issuer`、`NameIDPolicy Format/AllowCreate="true"`）。
  - 原始 DEFLATE（无 zlib 头）-> 标准 base64 -> URL 编码为 `SAMLRequest`，`RelayState=<state>`。
  - 若配置 `saml_sp_private_key`（PKCS#1/PKCS#8 PEM）：追加 `SigAlg=http%3A%2F%2Fwww.w3.org%2F2001%2F04%2Fxmldsig-more%23rsa-sha256`，对签名前 ASCII 查询串做 RSASSA-PKCS1-v1_5 SHA-256 签名，追加 `Signature`。
  - 返回 URL `{auth_base_url}/connect/{app_code}/login?<query>` 与 `state`。
- `handle_callback(params)`（ACS，POST 绑定；adapter 自动解析 POST form）：
  - 要求 `SAMLResponse` 非空，标准 base64 解码（上限 2 MiB）、UTF-8 XML。
  - **EncryptedAssertion**：需配置 `saml_sp_encryption_private_key`；按 BrainID 格式 `EncryptedData/CipherData/CipherValue = IV(16) || AES-256-CBC(PKCS7)`，`EncryptedKey/CipherValue` 为 RSA-OAEP(SHA-1) 加密的 32 字节 AES 密钥；解密后得到 Assertion XML 继续校验。明文与加密断言同时存在或解析失败 -> `InvalidToken`。
  - **XML 签名**：IdP 证书取 `saml_idp_certificate`（PEM 或裸 base64 DER），为空则 GET `saml_idp_metadata_url` 并缓存 `jwks_cache_ttl_seconds`，解析 `md:EntityDescriptor`（`entityID` 存在时须等于 `saml_idp_entity_id`）与 `ds:X509Certificate`。获取失败 -> `ServerError`，证书缺失/无效 -> `InvalidToken`。验签移植 BrainID `xml_security.rs` 语义：签名可位于 Response 或 Assertion，支持 Reference URI `""` 或 `#ID`、独占 C14N、EnvelopedSignature + Exclusive C14N transforms、Digest SHA-256/384/512、Signature RSA-SHA256/384/512；拒绝篡改、坏签名、重复 ID、签名包装。`saml_require_signature=True` 时未签名 -> `InvalidToken`。
  - **XML 安全**：解析响应/断言/元数据前拒绝 `<!DOCTYPE`/`<!ENTITY`，限制节点数 20,000 与嵌套深度 64；规范化递归深度 ≤64。
  - **断言校验**：StatusCode 必须为 `Success`；Response/Assertion Issuer 等于 `saml_idp_entity_id`；Response Destination 若存在等于 `saml_acs_url`；Conditions 必须存在且 `NotOnOrAfter` 未过期（`now - skew < NotOnOrAfter`）、`NotBefore` 若存在未生效则拒绝、AudienceRestriction/Audience 包含 `saml_sp_entity_id`；NameID 非空；SubjectConfirmationData 若存在则 Recipient 等于 `saml_acs_url`、NotOnOrAfter 未过期；`InResponseTo` 若存在必须匹配 pending `request_id` 并消费（`RelayState` 非空时须等于 pending `state`），无匹配 -> `InvalidToken`；`InResponseTo` 不存在（IdP-initiated）仅在 `saml_allow_unsolicited=True` 时允许，`RelayState` 匹配 pending `state` 时校验状态 Cookie、消费并取 `redirect_after`，否则 `/`。
  - **Claims**：AttributeStatement 首个 AttributeValue 文本平铺进 claims；`sub = userId` 否则 `username` 否则 NameID；`username/preferred_username = username` 否则 NameID；`name=displayName`、`email`、`phone`、`name_id=NameID`；`sid = AuthnStatement SessionIndex`（非空）。
  - **会话**：`subject=claims["sub"]`、`sid=claims.get("sid")`、`id_token=""`、`access_token=""`、`claims`、`redirect_after` 取自 pending（默认 `/`）。Response/Assertion ID 还会记入吊销表防重放。

```python
saml_config = BrainIDConfig(
    ..., protocol="saml",
    saml_sp_entity_id="https://app.example.com/saml/metadata",
    saml_acs_url="https://app.example.com/auth/callback",
    saml_idp_certificate=open("idp-cert.pem").read(),   # 或留空走 metadata
    saml_sp_private_key=open("sp-key.pem").read(),       # 可选 Redirect 签名
    saml_sp_encryption_private_key=open("sp-key.pem").read(),  # 可选解密断言
)
auth = BrainIDAuth(saml_config)
url = auth.start_login("/welcome")["url"]
outcome = auth.handle_callback({"SAMLResponse": form["SAMLResponse"],
                                "RelayState": form.get("RelayState")})
```

### 4. JWT

依赖配置：`protocol="jwt"`、`jwt_public_key`（必填；PEM 公钥、PEM 证书或 RSA JWK JSON/字典）。

- `start_login(redirect_after)`：URL `{auth_base_url}/connect/{app_code}/login`；若 `redirect_after` 是合法安全站内相对路径（单个 `/` 开头且非 `//`），附加 `?target_url=<urlencoded>`；`state` 为随机串。
- `handle_callback(params)`：从 query 或 POST 表单取 `id_token`（非空否则 `InvalidRequest`）；用 `jwt_public_key` 做 RS256 验签（header `alg=RS256`）；校验 `iss`（去尾 `/` = `{auth_base_url}/connect/{app_code}/jwt/sso`）、`aud`（字符串或数组包含 `app_code`）、`sub` 非空、`exp` 必填且未过期、`iat` 若存在 `<= now + skew`。
- 会话：`subject=sub`、`sid=claims.get("sid")`（可选）、`id_token=token`、`access_token=""`、`claims`、`redirect_after` 为安全化后的 `target_url` 否则 `/`。

```python
jwt_config = BrainIDConfig(..., protocol="jwt",
    jwt_public_key=open("app-public.pem").read())
auth = BrainIDAuth(jwt_config)
url = auth.start_login("/dashboard")["url"]
outcome = auth.handle_callback({"id_token": token_from_redirect})
```

### 5. Form（表单协议）

依赖配置：`protocol="form"`，可选 `form_username_field`（默认 `username`）、`form_password_field`（默认 `password`）、`form_subject_field`（默认空，取用户名）。

- `start_login(redirect_after)`：URL `{auth_base_url}/connect/{app_code}/login`（BrainID 按 Form 配置自动提交表单到应用的 `login_url`，通常指向 SDK `callback_path`）；`state` 为随机串。
- `handle_callback(params)`：要求 `params[form_username_field]` 去空白非空（否则 `InvalidRequest`）；`subject_value = params[form_subject_field]`（配置非空且值非空）否则用户名；复制所有表单参数到 claims 但**删除 `form_password_field` 键**，写入 `sub=subject_value`、`username=用户名`。
- 会话：`subject=subject_value`、`sid=None`、`id_token=""`、`access_token=""`、`claims`、`redirect_after="/"`。密码字段绝不进入 claims、session、日志或错误消息。

```python
form_config = BrainIDConfig(..., protocol="form",
    form_username_field="user", form_password_field="pass",
    form_subject_field="uid")
auth = BrainIDAuth(form_config)
url = auth.start_login()["url"]
outcome = auth.handle_callback({"user": "alice", "pass": "***", "uid": "user-42"})
```

### 本地退出与非 OIDC 协议

所有协议统一登出入口均为 `{auth_base_url}/connect/logout`。本地退出会删除本地会话并记录 `sid`/`sub` 吊销，然后：

- OIDC 且会话有非空 `id_token`：302 到 `{auth_base_url}/connect/logout?id_token_hint=...&client_id=...&post_logout_redirect_uri=...&state=<32位随机>`；
- 其他情况（非 OIDC 或没有 `id_token`）：直接 302 到 `{auth_base_url}/connect/logout`。

`logout_redirect_url(None)` 始终返回纯 `{auth_base_url}/connect/logout`。

## 核心 API 示例

### 本地会话与请求认证

```python
session = auth.authenticate_session(session_id)
# 过期/被吊销/introspect inactive 时返回 None 并删除本地会话

result = auth.resolve_authenticated_session(headers)
# headers 可为 {"Cookie": "...", "Authorization": "Bearer ..."}（大小写不敏感）
# 优先 Cookie 中的 session_cookie_name；否则 Bearer token
# 返回 AuthResult: authenticated / subject / sid / session_id / session / claims / token_type

if result.authenticated:
    print(result.subject, result.sid, result.session_id)
```

核心函数支持可选 `now` 参数；也可在构造 `BrainIDAuth(config, clock=callable)` 时注入时钟（便于确定性测试）。

### 退出通知端点（Back-Channel Logout）

```python
response = auth.handle_logout_notification(request)
# 或直接传参：
response = auth.handle_logout_notification(
    method="POST", content_type="application/jwt", query=None, body=raw_bytes,
)
# response 为 HttpResponse(status, headers, body)
```

- 仅允许 `POST`，其他方法 `405` + `Allow: POST`；body 超过 128 KiB 返回 `400 {"error":"invalid_request","error_description":"body too large"}`。
- 兼容 `application/jwt` 裸 JWT、`application/x-www-form-urlencoded`（`logout_token`，可回退 query）、`application/json`（`{"logout_token":"..."}`）及其他类型时的 form/query 回退。
- 使用 `/connect/jwks` 验签（`alg=RS256`、`typ=logout+jwt`），校验 `iss`/`aud`/`iat`/`exp`/`jti`/`events`/`sub`/`sid`，禁止 `nonce`。
- 幂等：重复 `jti` 返回 `200 {"ok":true,"duplicate":true}`；未知 `sid`、会话已删除均返回 `200 {"ok":true}`。
- L1 测试挑战（`brainid_test: true` 或 `sub === "brainid:slo-verification"`）返回 `200 {"proof":"<hmac>","test":true}`，不删除会话、不做 jti 去重。
- 所有响应均带 `Content-Type: application/json` 与 `Cache-Control: no-store`。

### 本地退出接管与 L2 会话检查

```python
# 本地 /logout：删除本地会话、把 sid/sub 记入吊销黑名单、302 到 BrainID /connect/logout
response = auth.handle_local_logout(headers={"Cookie": "brainid_session=..."})
# 也可直接指定 session_id 或 cookie_header
auth.handle_local_logout(session_id="...")
url = auth.logout_redirect_url(id_token)

# L2 会话检查端点：200 / 401
check_response = auth.handle_session_check(
    headers={"Cookie": "brainid_session=..."}, method="GET"
)
# GET/POST 均支持，其他方法 405 + Allow: GET, POST
# 200 JSON: {"authenticated":true,"subject":"...","sid":"..."|null,"session_id":"..."|null}
# 401 JSON: {"authenticated":false}
```

### Bearer / JWT 校验

```python
claims = auth.verify_bearer_token(token)
# 三段式 JWT：本地 JWKS 验签 RS256，校验 iss/aud/exp/nbf，检查 sid/sub/jti 吊销黑名单；
# introspection_enabled=True 时还必须 introspect 且 active == True，返回 claims。
# 不透明 token：仅在 introspection_enabled=True 时 introspect，active == True 时返回 introspect 结果。
# 任何验签/解析/时间/网络失败均返回 None（fail closed，不抛异常）。
```

### L1 挑战应答辅助函数

```python
from oapi_sdk import compute_test_proof, verify_test_proof

proof = compute_test_proof(jti, client_secret)
# 小写十六进制 HMAC-SHA256(key=UTF8(client_secret), message=UTF8(jti))，共 64 位
ok = verify_test_proof(proof, jti, client_secret)  # 常量时间比较
```

### 存储接口与内存实现

默认使用线程安全的内存实现（访问时清理过期项）：

- `PendingLoginStore` / `MemoryPendingLoginStore`（别名 `InMemoryPendingLoginStore`）
- `SessionStore` / `MemorySessionStore`（别名 `InMemorySessionStore`）
- `RevocationStore` / `MemoryRevocationStore`（别名 `InMemoryRevocationStore`）

接口方法：

- `PendingLoginStore`: `save(pending, ttl_seconds, now=None)`、`consume(state, now=None)`（原子 get+delete）、`consume_by_request_id(request_id, now=None)`（SAML InResponseTo 匹配）、`consume_by_state_cookie_hash(cookie_hash, now=None)`（CAS/JWT/Form 按状态 Cookie 哈希定位 pending）
- `SessionStore`: `save`、`get`、`delete`、`delete_sessions_by_sid`、`delete_sessions_by_subject`
- `RevocationStore`: `mark_revoked_sid`/`is_revoked_sid`（别名 `revoked_sid`）、`mark_revoked_subject`/`is_revoked_subject`（别名 `revoked_subject`）、`mark_jti_seen`/`is_revoked_jti`（别名 `revoked_jti`）、`mark_revoked_jti`

多实例部署请替换为共享存储（如 Redis/数据库）并传给 `BrainIDAuth`：

```python
auth = BrainIDAuth(
    config,
    session_store=my_session_store,
    pending_login_store=my_pending_store,
    revocation_store=my_revocation_store,
    clock=my_clock,
)
```

## 路由与框架接入

适配器自动挂载以下路由（路径均取配置）：

| 方法 | 路径 | 行为 |
| --- | --- | --- |
| GET | `login_path` | 调 `start_login`（query 可带 `redirect_after`，SAML/JWT 等按协议处理），302 到登录地址，`Cache-Control: no-store` |
| GET/POST | `callback_path` | 合并 query 与 POST `application/x-www-form-urlencoded` 表单参数后调 `handle_callback`；成功 302 到 `redirect_after` 并 `Set-Cookie: <name>=<sid>; Path=/; Max-Age=<session_ttl_seconds>; HttpOnly; SameSite=Lax[; Secure]`；请求/令牌错误 400 JSON，`ServerError` 500 JSON |
| POST | `logout_notification_path` | 调 `handle_logout_notification` |
| GET/POST | `logout_path` | 调本地退出，清 Cookie（`Max-Age=0`）并 302 到 BrainID `/connect/logout` 地址 |
| GET/POST | `session_check_path` | 调 `handle_session_check`，返回 200/401 JSON |

中间件对非目标路径透传，正确处理 URL 解码的 query，并为所有路由响应设置 `Cache-Control: no-store`；独立 router / 标准库 handler 对未知路径返回 404 JSON。

### WSGI

```python
from oapi_sdk import BrainIDWSGIMiddleware

app = BrainIDWSGIMiddleware(
    app, auth,
    protected_prefixes=["/dashboard", "/api"],  # 可选
    unauthorized_mode="json",                   # "json"(默认 401) 或 "redirect"(302 到登录)
    # redirect_to_login=True,
)
```

- 向 `environ["brainid.session"]` 注入 `Session` 对象或 `None`（同时提供 `environ["brainid.auth_result"]` 为 `AuthResult`）。
- 受保护路径无有效会话时：`json` 模式 401 `{"error":"unauthorized"}`；`redirect` 模式 302 到 `login_path?redirect_after=<当前路径>`。
- SDK 自身路由优先处理，不受 `protected_prefixes` 影响，避免登录死循环。
- POST 回调（Form/JWT 表单/SAML ACS）会自动读取并合并 form body。

### ASGI

```python
from oapi_sdk import BrainIDASGIMiddleware

app = BrainIDASGIMiddleware(
    app, auth,
    protected_prefixes=["/dashboard"],
    unauthorized_mode="json",
)
```

- 向 `scope["brainid.session"]` 注入 `Session` 或 `None`（同时 `scope["brainid.auth_result"]` 为 `AuthResult`）。
- 非 HTTP scope（`lifespan`、`websocket`）直接透传。
- POST 回调支持 `http.request` 分块 body 读取。

### 标准库 `http.server`

```python
from http.server import ThreadingHTTPServer
from oapi_sdk import HttpResponse, make_http_handler

handler_cls = make_http_handler(
    auth,
    # delegate=lambda req: HttpResponse(200, {"Content-Type": "application/json"}, b'{"ok":true}'),
    # protected_prefixes=["/app"],
    # unauthorized_mode="json",
)
server = ThreadingHTTPServer(("127.0.0.1", 8080), handler_cls)
server.serve_forever()
```

- `BrainIDHTTPRequestHandler` 为基类，`make_http_handler(auth, ...)` 返回绑定配置的 handler 类。
- 未知路径默认返回 404 `{"error":"not_found"}`；传入 `delegate` 可接管非 SDK 路径（接收 `HttpRequest`，返回 `HttpResponse` 或 `None`）。

也可使用框架无关路由：`BrainIDRouter(auth).route(HttpRequest(...))` 或 `route_request(auth, request)`。

## L1 / L2 上线验证说明

### L1 挑战应答（防止假接口）

平台向应用的退出通知端点发送带有 `brainid_test: true`（或 `sub: "brainid:slo-verification"`）的合法 `logout+jwt`。SDK 验签并校验完整 claims 后：

- 不删除任何会话、不做 jti 去重；
- 计算 `proof = lowercase_hex(HMAC-SHA256(key=UTF8(client_secret), message=UTF8(jti)))`；
- HTTP 端点返回 `200 {"proof":"<64位hex>","test":true}`。

本地也可用 `compute_test_proof` / `verify_test_proof` 验证。

### L2 会话检查（真实反映本地会话）

平台在登录后调用 `session_check_path`（`GET` 或 `POST`）：

- 带会话 Cookie 或 `Authorization: Bearer <token>` 且本地会话有效时返回 `200 {"authenticated":true,"subject":"...","sid":"..."|null,"session_id":"..."|null}`；
- 本地退出（`/logout`）、退出通知删除会话（按 `sid`：OIDC sid / SAML SessionIndex；或按 `sub`：CAS/SAML/Form/JWT 的 userId/用户名）、`sid`/`sub` 进入吊销黑名单、会话过期或 introspect inactive 时**必须返回 401** `{"authenticated":false}`。

## 统一错误类型

所有异常继承自 `BrainIDError`：

- `ConfigError`：配置缺失/非法（含 `protocol`、`jwt_public_key`、SAML URL 等）
- `InvalidRequest`：登录请求非法（`error` 参数、缺少 code/state/ticket/SAMLResponse/id_token/username、state 无效/过期/重复等）
- `InvalidToken`：token/断言/CAS 响应验签或 claims 校验失败
- `TokenExchangeError`：OIDC token 端点非 2xx 或响应非法（含 `status_code`、`error`、`error_description`，不包含 secret/token）
- `InvalidMessage`：RabbitMQ 消息永久无效
- `ServerError`：可重试的服务端错误（JWKS/metadata/CAS 校验/网络/HTTP 失败等）
- `OpenApiError`：Open API 调用失败（含 `status_code`、`code`、`msg`、`body`）
- `StorageError`：存储操作失败

日志与错误响应不会输出 `client_secret`、access/id/refresh token 原文、Form 密码或 Cookie 值；退出通知端点错误只返回简短 `error_description`。

## 无状态 JWT 与吊销注意事项

- `verify_bearer_token` 对三段式 JWT 执行本地验签（RS256）+ `iss`/`aud`/`exp`/`nbf` 校验 + 本地吊销检查（`sid` / `sub` / `jti` 黑名单）。
- 退出通知的 `sid` 吊销只吊销该 `sid`，不吊销 `sub`，避免影响之后的新登录；仅带 `sub` 的退出通知会删除该用户全部本地会话并吊销 `sub`；`jti` 去重防止重复处理；SAML Response/Assertion ID 同样写入去重表防重放。
- **限制**：吊销黑名单只包含本应用实际消费到的退出通知与本地退出记录。如果退出通知漏收、跨实例存储未共享，或 token 在吊销记录写入前已被使用，无状态 JWT 在 `exp` 过期前仍可能被接受；`revocation_ttl_seconds` 到期后记录也会清理（应不小于 token 最长有效期）。SAML 会话使用 `SessionIndex` 作为 `sid`，CAS/Form 无 `sid` 时依赖 `sub` 匹配。
- 对安全性要求更高的场景建议开启 `introspection_enabled=True`，让本地会话/Bearer 校验每次都向 BrainID introspect（fail closed）。不透明 token 在未开启 introspection 时一律无效。
- 多实例部署请使用共享的 `SessionStore` / `PendingLoginStore` / `RevocationStore`（如 Redis/数据库），内存实现仅适合单实例。

## RabbitMQ 退出通知消费者（可选）

配置 `rabbitmq_url` 后启用，声明持久化 topic exchange `brainid.events`（可配置）、持久化队列 `brainid.logout.{app_code}`（可配置）并绑定 routing key `brainid.logout.notification`（可配置）。

消息体为 camelCase JSON：

```json
{"appId":"...","clientId":"...","token":"<logout+jwt>","jwksUri":"https://..."}
```

纯处理函数（不依赖 broker / `pika`，可单测）：

```python
result = auth.handle_logout_message(payload_bytes_or_str_or_dict, now=None)
# 或模块级：handle_logout_message(auth, payload)
```

- JSON 无效或缺少非空 `token`：抛出 `InvalidMessage`（永久错误）；
- `clientId` 缺失或不等于 `client_id`：忽略，返回 `handled=False, ignored_reason="client_id_mismatch"`，不处理 token；
- 配置了 `app_id` 且消息 `appId` 存在且不等于 `app_id`：忽略，`ignored_reason="app_id_mismatch"`；
- 否则调用退出 token 校验流程（`jwksUri` 仅在未显式配置 `logout_jwks_uri` 时作为覆盖地址，且必须是带 host 的绝对 http/https URL；明文 http 仅允许回环主机；`data:`/`file:`/相对地址/非回环 http 作为永久消息错误 `InvalidMessage` 拒绝），返回 `LogoutMessageResult`，包含 `handled`、`outcome`、`deleted_sessions`、`duplicate`、`test`、`proof`、`kind`、`ignored_reason`。

消费者 ack/nack 策略：忽略、成功、永久校验失败（非法消息 / 非法 token）返回 `ack`，避免毒消息循环；可重试的服务端/传输失败（如 JWKS 拉取失败 `ServerError`）返回 `nack` 并 `requeue=True`。

```python
from oapi_sdk import start_rabbitmq_consumer

config = BrainIDConfig(..., rabbitmq_url="amqp://user:pass@rabbitmq:5672/%2F")
auth = BrainIDAuth(config)

consumer = start_rabbitmq_consumer(auth)                 # 后台守护线程，默认 background=True
# consumer = start_rabbitmq_consumer(auth, background=False)  # 阻塞当前线程
# 退出时：
consumer.stop()
consumer.join(timeout=5)
# 或通过 auth.start_rabbitmq_consumer() 启动；未安装 pika 或未配置 rabbitmq_url 会抛出明确 RuntimeError。
```

拓扑参数可在启动时覆盖：`start_rabbitmq_consumer(auth, exchange=..., routing_key=..., queue=...)`。核心 `handle_logout_message` 始终可用，不依赖 `pika`。

## Open API 客户端

```python
from oapi_sdk import BrainIDConfig, BrainIDOpenApiClient, OpenApiError

client = BrainIDOpenApiClient(config)  # 默认 base_url = config.openapi_base_url
# 或：
client = BrainIDOpenApiClient(
    base_url="https://auth.example.com/apis/brainid.tolim.cn/v1",
    client_id="...", client_secret="...", http_timeout_seconds=10,
)
```

### 应用 access token 获取 / 缓存 / 刷新

```python
token = client.get_access_token()            # AccessToken{access_token, expires_in, expires_at_unix}
token = client.get_access_token(force_refresh=True)
```

- 请求 `POST {base_url}/auth/access_token`，JSON body `{"client_id":"...","client_secret":"..."}`；
- 响应为裸 `{"access_token":"...","expires_in":7200,"code":"0","msg":"成功"}`（无外层 `result`）；`access_token` 非空且 `code` 为空或 `"0"` 才成功，否则抛 `OpenApiError`（含 `status_code`、`code`、`msg`、`body`）；
- 缓存有效期：`expires_at = now + expires_in - 60`（`expires_in <= 60` 时为 `now + expires_in`），缓存有效条件 `now < expires_at`；线程安全（并发生成只请求一次）。

### 自省、吊销、轮换

```python
result = client.introspect_access_token()             # 返回 result 对象 dict
result = client.introspect_access_token(token="...")  # body {"token":"..."}
revoked = client.revoke_access_token()                # 返回 result 布尔值
revoked = client.revoke_access_token(token="...")
new_token = client.renew_access_token()               # 调用 /renew，替换缓存并返回新 AccessToken
```

`introspect` / `revoke` / `renew` 均携带头 `x-brainid-access-token: <当前应用 token>`，路径分别为 `/auth/access_token/introspect`、`/auth/access_token/revoke`、`/auth/access_token/renew`。

### 通用鉴权请求

```python
data = client.request(
    "GET", "/users",
    query={"page": 1, "active": True, "tag": ["a", "b"], "skip": None},
)  # auth="app" 默认：自动获取并加 x-brainid-access-token，HTTP 401 强制刷新 token 后重试一次

me = client.request("GET", "/me", auth="user", bearer_token=user_access_token)
health = client.request("GET", "https://other.example.com/health", auth="none")
created = client.request("POST", "/items", json_body={"name": "示例"},
                        headers={"X-Trace-Id": "abc"})
```

- `path` 以 `http://`/`https://` 开头时直接使用，否则拼接 `base_url`（确保单斜杠）；
- `query` 支持字符串/数字/布尔/列表，自动 URL 编码并跳过 `None`；
- `json_body` 非 None 时序列化为 JSON 并加 `Content-Type: application/json`；自定义 `headers` 大小写不敏感覆盖默认头；
- 响应尽量解析 JSON（任意 JSON 值），非 JSON 返回文本；HTTP 非 2xx 抛 `OpenApiError`（含 `status_code` 与 `body`）；通用请求对业务 `code` 透明，不强检。

## 安全注意

- 所有验签拒绝均为 fail closed；JWKS/metadata 不可用返回 500 `server_error`，token/断言本身非法返回 400 `invalid_request`。
- 生产环境请使用 HTTPS（`cookie_secure=True` 自动启用），确保 `redirect_uri` / `saml_acs_url` / `cas_service_url` / `post_logout_redirect_uri` 与 BrainID 应用登记完全一致。
- 登录回调必须携带浏览器绑定状态 Cookie（`login_state_cookie_name`，HttpOnly + SameSite=Lax）；`handle_callback` 直接调用时需传入 `login_state_cookie`。`Session`/`PendingLogin`/`AccessToken` 的 `repr` 对 token、code_verifier 与状态哈希做脱敏。
- RabbitMQ 可选依赖固定为 `pika>=1.3.0,<2`（见 `constraints.txt`），可重复安装锁定在 `requirements-rabbitmq.txt`（`pika==1.5.2` 含 SHA-256 哈希）。
- `start_login(redirect_after=...)` 仅接受安全站内相对路径（单个 `/` 开头且不以 `//` 开头、不含 scheme），否则回退 `/`。
- 会话 Cookie 使用 `HttpOnly; SameSite=Lax`；本地退出立即清除 Cookie 并把 `sid`/`sub` 记入吊销黑名单。
- Form 协议密码字段不会进入 claims/session/日志/错误消息；请勿在业务日志中打印 `Session` 内的 token 字段。
- SAML 签名校验要求前后端一致：不要使用非独占 C14N/非 Enveloped 签名，不要跳过 `saml_require_signature`（除非受控测试）。

## 测试

在 `platform/oapi-sdk-python` 目录下运行：

```bash
python3 -m unittest discover -s tests -v
```

测试仅使用标准库 `unittest` 与本地 mock HTTP 服务（`http.server.ThreadingHTTPServer`），包含：

- 原有 OIDC 登录/回退、退出通知、会话检查、本地退出、Bearer/introspect、RabbitMQ 消息与 ack 策略、Open API 客户端、WSGI/ASGI/`http.server` 适配器、存储 TTL/并发与密码学测试；
- 新增协议测试：协议配置与分派、CAS 成功/属性/失败/按 sub 退出、JWT 验签与退出、Form 自定义字段与密码隔离；
- SAML 兼容性测试：直接使用 `platform/contract-fixtures/` 中 BrainID 真实生成的 `saml-response-signed` / `saml-response-assertion-signed` / `saml-response-encrypted` 测试夹具（固定时钟）验证 Response 签名、Assertion 签名与 EncryptedAssertion 解密；同时覆盖 AuthnRequest XML/DEFLATE/Redirect 签名、metadata 拉取与缓存、篡改/错误证书/未签名/过期/错误 Audience/重放/签名包装/重复 ID、IdP-initiated、SHA-384/512、空 URI Reference 等场景；
- 适配器测试：WSGI/ASGI/`http.server` 的 GET/POST 表单回调（Form/JWT/SAML）、query+form 参数合并、非 OIDC 本地退出跳转。

源码语法检查：

```bash
python3 -m py_compile $(find src tests -name '*.py')
```
