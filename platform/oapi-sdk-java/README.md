# BrainID OAPI Java SDK

`oapi-sdk-java` 是 BrainID 开放平台/统一身份平台的官方 Java SDK，面向接入 BrainID 的业务系统，完整实现：

- **五种应用协议**：`oidc`、`saml`、`cas`、`jwt`、`form`，统一通过 `Config.protocol` 配置与分派
- **统一登录**：OIDC 授权码 + PKCE（S256）；SAML 2.0 HTTP-Redirect AuthnRequest + HTTP-POST ACS；CAS `p3/serviceValidate`；JWT 信任 id_token；Form 表单登录
- **统一登出**：OIDC Back-Channel Logout 接收端点（`application/jwt` 裸 JWT、表单 `logout_token`、JSON 与 query），本地 `/logout` 接管
- **L1 挑战应答**：识别测试退出 token 并返回 `HMAC-SHA256(client_secret, jti)` 证明
- **L2 会话检查**：`session_check` 真实反映本地会话状态（退出/吊销/introspection 失效后必须 401）
- **无状态 JWT 防护**：Bearer 校验支持本地验签 + `sid`/`sub`/`jti` 吊销检查，可选强制 introspection
- **可选 RabbitMQ 退出通知消费者**（`brainid.events` / `brainid.logout.notification`）
- **Open API 客户端**：应用 token 获取/缓存/401 自动刷新/自省/吊销/轮换 + 通用鉴权请求
- **框架适配**：JDK `HttpServer`、Jakarta Servlet 6、Spring Boot 3.5 自动配置

坐标：group `cn.tolim.brainid`，artifact `oapi-sdk-java`，version `1.0.1+R2027.1`。根包名：`cn.tolim.brainid.oapi.sdk`。

## 目录结构

源码按职责分层，禁止平铺；测试按模块子包组织：

```
platform/oapi-sdk-java/
  build.gradle
  settings.gradle
  gradlew / gradlew.bat / gradle/wrapper/
  README.md
  src/main/java/cn/tolim/brainid/oapi/sdk/
    config/          Config、ProtocolType
    error/           BaseException 及 ConfigError / InvalidRequest / InvalidToken /
                     TokenExchangeError / ServerError / StorageError / OpenApiError / InvalidMessage
    model/           Session、PendingLogin、Request、HttpResponse、AuthResult、LoginStartResult、
                     LogoutOutcome、LogoutTokenOutcome、AuthenticatedPrincipal、AccessToken
    crypto/          Crypto、Json、UrlCodec、HttpSupport、JwtCodec、JwksClient、PemSupport、XmlSecurity
    store/           SessionStore、RevocationStore、PendingLoginStore 及 InMemory 实现
    protocol/        Protocol、ProtocolContext、ProtocolSupport、ProtocolRegistry、
                     OidcProtocol、SamlProtocol、CasProtocol、JwtProtocol、FormProtocol
    auth/            Auth
    openapi/         OpenApiClient
    adapter/         HttpHandler、ServletFilter
    autoconfigure/   Properties、AutoConfiguration
    rabbitmq/        RabbitMQLogoutConsumer
  src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
  src/test/java/cn/tolim/brainid/oapi/sdk/
    config/ crypto/ protocol/ auth/ openapi/ adapter/ autoconfigure/ rabbitmq/ testsupport/
```

公开类导入示例：

```java
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.openapi.OpenApiClient;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.adapter.HttpHandler;
import cn.tolim.brainid.oapi.sdk.adapter.ServletFilter;
import cn.tolim.brainid.oapi.sdk.autoconfigure.AutoConfiguration;
import cn.tolim.brainid.oapi.sdk.autoconfigure.Properties;
```

## 构建与测试

要求 JDK 17 及以上（在 JDK 25 上构建，编译目标 `options.release = 17`）。项目自带 Gradle Wrapper，无需本机安装 Gradle/Maven。

```bash
cd platform/oapi-sdk-java

# 运行全部测试（JUnit 5）
./gradlew test

# 强制重跑全部测试
./gradlew test --rerun-tasks

# 也可以使用本机 Gradle
gradle test

# 构建 jar
./gradlew jar
# 产物：build/libs/oapi-sdk-java-1.0.1+R2027.1.jar
```

测试报告位于 `build/reports/tests/test/index.html`。

依赖策略：

| 依赖 | 作用域 | 说明 |
| --- | --- | --- |
| 无（纯 JDK） | 核心 | HTTP 使用 `java.net.http.HttpClient`，验签/XML DSig/C14N/加密使用 `java.security`/`javax.crypto`/`javax.xml`，JSON 为内置最小实现 |
| `com.rabbitmq:amqp-client:5.21.0` | `implementation` | 仅 RabbitMQ 消费者使用 |
| `jakarta.servlet:jakarta.servlet-api:6.0.0` | `compileOnly` | `ServletFilter` 适配 |
| `org.springframework.boot:spring-boot` / `spring-boot-autoconfigure:3.5.16` | `compileOnly` | Spring Boot 自动配置适配 |
| `org.junit.jupiter:junit-jupiter:5.11.4` | `testImplementation` | 单元测试 |

## 配置项

通过 `Config.builder()`、`Config.fromMap(...)` 或 Spring Boot `brainid.*` 属性（`Properties`）构造。所有字段语义与 `platform/SDK_CONTRACT.md` 一致：

| 字段（Builder） | 配置键（snake_case / Spring） | 必填 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `authBaseUrl` | `auth_base_url` / `brainid.auth-base-url` | 是 | - | auth 公网基址，去除尾部 `/` |
| `authInternalBaseUrl` | `auth_internal_base_url` / `brainid.auth-internal-base-url` | 否 | 同 `authBaseUrl` | 服务端调用 token/jwks/introspect/CAS/metadata 使用的内网基址 |
| `appCode` | `app_code` / `brainid.app-code` | 是 | - | 应用编码，用于 `/connect/{appCode}/...` |
| `clientId` | `client_id` / `brainid.client-id` | 是 | - | OAuth2 client_id |
| `clientSecret` | `client_secret` / `brainid.client-secret` | 是 | - | OAuth2 client_secret（Basic 认证与挑战应答 HMAC） |
| `redirectUri` | `redirect_uri` / `brainid.redirect-uri` | 是 | - | OIDC 回调地址，须与 BrainID 应用配置一致 |
| `postLogoutRedirectUri` | `post_logout_redirect_uri` / `brainid.post-logout-redirect-uri` | 是 | - | 已登记的退出后跳转地址 |
| `scopes` | `scopes` / `brainid.scopes` | 否 | `openid profile email phone` | OIDC 授权 scope |
| `appId` | `app_id` / `brainid.app-id` | 否 | 空 | RabbitMQ 消息 `appId` 过滤 |
| `protocol` | `protocol` / `brainid.protocol` | 否 | `oidc` | 应用协议：`oidc`、`saml`、`cas`、`jwt`、`form`（大小写不敏感） |
| `casServiceUrl` | `cas_service_url` / `brainid.cas-service-url` | 否 | `redirectUri` | CAS `service` URL |
| `samlSpEntityId` | `saml_sp_entity_id` / `brainid.saml-sp-entity-id` | 否 | `redirectUri` | SAML SP EntityID |
| `samlAcsUrl` | `saml_acs_url` / `brainid.saml-acs-url` | 否 | `redirectUri` | SAML ACS 回调地址 |
| `samlIdpEntityId` | `saml_idp_entity_id` / `brainid.saml-idp-entity-id` | 否 | `{authBaseUrl}/connect/{appCode}/saml` | 期望的 IdP EntityID（与 BrainID SAML 元数据 `entityID` 一致） |
| `samlIdpSsoUrl` | `saml_idp_sso_url` / `brainid.saml-idp-sso-url` | 否 | `{authBaseUrl}/connect/{appCode}/saml/sso` | IdP SSO 地址（AuthnRequest Destination） |
| `samlIdpMetadataUrl` | `saml_idp_metadata_url` / `brainid.saml-idp-metadata-url` | 否 | `{authInternalBaseUrl}/connect/{appCode}/saml/metadata` | 未配置证书时获取 IdP 元数据/证书 |
| `samlIdpCertificate` | `saml_idp_certificate` / `brainid.saml-idp-certificate` | 否 | 空 | IdP 签名证书（PEM 或裸 base64 DER）；空则从元数据获取并缓存 |
| `samlSpPrivateKey` | `saml_sp_private_key` / `brainid.saml-sp-private-key` | 否 | 空 | SP RSA 私钥 PEM（PKCS#1/PKCS#8）；配置后对 Redirect AuthnRequest 签名 |
| `samlSpEncryptionPrivateKey` | `saml_sp_encryption_private_key` / `brainid.saml-sp-encryption-private-key` | 否 | 空 | SP RSA 私钥 PEM；用于解密 `EncryptedAssertion` |
| `samlNameIdFormat` | `saml_name_id_format` / `brainid.saml-name-id-format` | 否 | `urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified` | NameIDPolicy Format |
| `samlAllowUnsolicited` | `saml_allow_unsolicited` / `brainid.saml-allow-unsolicited` | 否 | `false` | 是否接受 IdP-initiated（无 InResponseTo/pending）SAMLResponse |
| `samlRequireSignature` | `saml_require_signature` / `brainid.saml-require-signature` | 否 | `true` | 是否强制要求 SAMLResponse/Assertion 有效 XML 签名 |
| `jwtPublicKey` | `jwt_public_key` / `brainid.jwt-public-key` | 条件 | 空 | JWT 应用签名公钥（PEM 公钥/证书或 RSA JWK JSON）；`protocol=jwt` 时必填 |
| `formUsernameField` | `form_username_field` / `brainid.form-username-field` | 否 | `username` | Form 用户名字段名 |
| `formPasswordField` | `form_password_field` / `brainid.form-password-field` | 否 | `password` | Form 密码字段名（禁止写入会话/claims/日志） |
| `formSubjectField` | `form_subject_field` / `brainid.form-subject-field` | 否 | 空（取用户名） | Form 本地会话 subject 字段名 |
| `loginPath` | `login_path` / `brainid.login-path` | 否 | `/auth/login` | 登录入口路径 |
| `callbackPath` | `callback_path` / `brainid.callback-path` | 否 | `/auth/callback` | 回调路径（支持 GET 与 POST 表单） |
| `logoutPath` | `logout_path` / `brainid.logout-path` | 否 | `/logout` | 本地退出接管路径 |
| `logoutNotificationPath` | `logout_notification_path` / `brainid.logout-notification-path` | 否 | `/logout/connect/back-channel/{appCode}` | 退出通知接收路径（支持 `{app_code}` 占位符） |
| `sessionCheckPath` | `session_check_path` / `brainid.session-check-path` | 否 | `/auth/session-check` | L2 会话检查路径 |
| `sessionCookieName` | `session_cookie_name` / `brainid.session-cookie-name` | 否 | `brainid_session` | 本地会话 Cookie 名 |
| `loginStateCookieName` | `login_state_cookie_name` / `brainid.login-state-cookie-name` | 否 | `brainid_login_state` | 浏览器绑定登录状态 Cookie 名（HttpOnly、SameSite=Lax） |
| `sessionTtlSeconds` | `session_ttl_seconds` / `brainid.session-ttl-seconds` | 否 | `18000` | 本地会话绝对有效期 |
| `pendingLoginTtlSeconds` | `pending_login_ttl_seconds` / `brainid.pending-login-ttl-seconds` | 否 | `600` | 登录 state/pending 有效期 |
| `clockSkewSeconds` | `clock_skew_seconds` / `brainid.clock-skew-seconds` | 否 | `60` | 时间校验容忍偏差 |
| `jwksCacheTtlSeconds` | `jwks_cache_ttl_seconds` / `brainid.jwks-cache-ttl-seconds` | 否 | `300` | JWKS / SAML 元数据证书缓存时间 |
| `revocationTtlSeconds` | `revocation_ttl_seconds` / `brainid.revocation-ttl-seconds` | 否 | `86400` | 吊销黑名单/jti 去重保留时间 |
| `httpTimeoutSeconds` | `http_timeout_seconds` / `brainid.http-timeout-seconds` | 否 | `10` | 服务端 HTTP 调用超时 |
| `cookieSecure` | `cookie_secure` / `brainid.cookie-secure` | 否 | `authBaseUrl` 为 https 时 true | 会话 Cookie 是否带 `Secure` |
| `introspectionEnabled` | `introspection_enabled` / `brainid.introspection-enabled` | 否 | `false` | 本地会话/Bearer 校验是否强制 introspect |
| `logoutJwksUri` | `logout_jwks_uri` / `brainid.logout-jwks-uri` | 否 | `{auth_internal_base_url}/connect/jwks` | 显式覆盖退出通知验签 JWKS 地址；配置后忽略消息 `jwksUri` |
| `jwtAllowUnsolicited` | `jwt_allow_unsolicited` / `brainid.jwt-allow-unsolicited` | 否 | `false` | 是否接受未匹配 pending 的 JWT 回调 |
| `openapiBaseUrl` | `openapi_base_url` / `brainid.openapi-base-url` | 否 | `{auth_base_url}/apis/brainid.tolim.cn/v1` | Open API 基址 |
| `rabbitmqUrl` | `rabbitmq_url` / `brainid.rabbitmq-url` | 否 | 空 | 配置后启用 RabbitMQ 消费者（`amqp://` / `amqps://`） |
| `rabbitmqExchange` | `rabbitmq_exchange` / `brainid.rabbitmq-exchange` | 否 | `brainid.events` | topic exchange |
| `rabbitmqRoutingKey` | `rabbitmq_routing_key` / `brainid.rabbitmq-routing-key` | 否 | `brainid.logout.notification` | routing key |
| `rabbitmqQueue` | `rabbitmq_queue` / `brainid.rabbitmq-queue` | 否 | `brainid.logout.{app_code}` | 持久化队列名 |

派生地址：`getIssuer()`=`{authBaseUrl}/connect/{appCode}`、`getAuthorizationEndpoint()`=`.../authorize`、`getTokenEndpoint()`=`{authInternalBaseUrl}/connect/{appCode}/token`、`getAppJwksUri()`=`.../jwks`、`getIntrospectionEndpoint()`=`.../introspect`、`getRevocationEndpoint()`=`.../revoke`、`getEndSessionEndpoint()`=`{authBaseUrl}/connect/logout`、`getLogoutJwksUri()` 默认 `{authInternalBaseUrl}/connect/jwks`、`getOpenApiBaseUrl()` 默认 `{authBaseUrl}/apis/brainid.tolim.cn/v1`。`protocol=jwt` 时 `jwtPublicKey` 缺失或无法解析会在构造 `Config` 时抛出 `ConfigError`。

## 核心 API 与五种协议

### 初始化

```java
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.auth.Auth;

Config config = Config.builder()
        .authBaseUrl("https://auth.example.com")
        .appCode("orders")
        .clientId("orders-client")
        .clientSecret(System.getenv("BRAINID_CLIENT_SECRET"))
        .redirectUri("https://orders.example.com/auth/callback")
        .postLogoutRedirectUri("https://orders.example.com/")
        .protocol("oidc") // oidc / saml / cas / jwt / form
        .build();

Auth auth = new Auth(config); // 默认线程安全内存 Store + 系统时钟
// 测试或分布式部署可注入 Store / Clock：
// Auth auth = Auth.builder(config)
//         .clock(Clock.systemUTC())
//         .sessionStore(sessionStore)
//         .revocationStore(revocationStore)
//         .pendingLoginStore(pendingLoginStore)
//         .build();
```

`ProtocolRegistry` 按 `ProtocolType` 创建 `OidcProtocol`、`SamlProtocol`、`CasProtocol`、`JwtProtocol`、`FormProtocol`；`Auth.startLogin` / `Auth.handleCallback` 自动分派。

### 1. OIDC（默认）

```java
LoginStartResult start = auth.startLogin("/dashboard");
AuthResult result = auth.handleCallback(Map.of("code", code, "state", state));
Session session = result.getSession();
```

- 生成 `state`、`nonce`、PKCE verifier/challenge（S256），授权 URL 包含 `response_type`、`client_id`、`redirect_uri`、`scope`、`state`、`nonce`、`code_challenge`、`code_challenge_method=S256`
- token 交换：Basic 认证 + 表单；校验 ID Token（RS256、iss/aud/sub/exp/iat/nonce、app JWKS 缓存/刷新）
- 回调成功建立本地会话并维护 `sid -> 会话`、`sub -> 会话` 索引
- 本地退出带 `id_token_hint` 等参数跳转 BrainID `/connect/logout`

### 2. SAML 2.0

```java
Config samlConfig = Config.builder()
        .authBaseUrl("https://auth.example.com")
        .authInternalBaseUrl("http://brainid-auth:1990")
        .appCode("demo-app")
        .clientId("demo-client")
        .clientSecret("demo-secret")
        .redirectUri("https://app.example.com/auth/callback")
        .postLogoutRedirectUri("https://app.example.com/")
        .protocol("saml")
        .samlSpEntityId("https://app.example.com/saml/metadata")
        .samlAcsUrl("https://app.example.com/auth/callback")
        .samlIdpEntityId("https://auth.example.com/connect/demo-app")
        .samlIdpMetadataUrl("http://brainid-auth:1990/connect/demo-app/saml/metadata")
        .samlSpPrivateKey(spPrivateKeyPem)            // 可选：Redirect AuthnRequest 签名
        .samlSpEncryptionPrivateKey(spEncryptionKeyPem) // 可选：解密 EncryptedAssertion
        .build();
Auth samlAuth = new Auth(samlConfig);
```

- `startLogin("/dash")`：生成 `_<uuid>` Request ID 与随机 `state` 并保存 pending；构造 AuthnRequest XML（Issuer、NameIDPolicy、Destination、ACS、ProtocolBinding），原始 DEFLATE -> base64 -> URL 编码生成 `SAMLRequest`，附 `RelayState`；配置 `samlSpPrivateKey` 时追加 `SigAlg` 与 RSA-SHA256 `Signature`
- `handleCallback(Map.of("SAMLResponse", ..., "RelayState", ...))`：
  - 标准 base64 解码（上限 2 MiB）-> 安全 XML 解析（禁用 DTD/外部实体）
  - 支持 `EncryptedAssertion`：RSA-OAEP(SHA-1) 解密 32 字节 AES 密钥 + AES-256-CBC PKCS7 解密（`IV(16) || ciphertext`）
  - 验证 Enveloped XML DSig（Response 或 Assertion 签名均可；支持 Reference URI `""`/`#ID`、Exc-C14N、EnvelopedSignature、SHA-256/384/512 Digest、RSA-SHA256/384/512 与 ECDSA 验签；拒绝重复 ID/多签名/包装/篡改）
  - 验证 Status=Success、Response/Assertion Issuer、Destination、Conditions（NotOnOrAfter 必填、NotBefore 可选）、Audience、Subject NameID、SubjectConfirmationData（Recipient/NotOnOrAfter）、`InResponseTo` 一次性 pending 匹配与 `RelayState`、IdP-initiated（无 InResponseTo）处理、Response/Assertion 重放去重
  - IdP 证书优先取 `samlIdpCertificate`（PEM 或裸 base64 DER）；否则 GET `samlIdpMetadataUrl` 解析 `md:EntityDescriptor`（校验 `entityID`）与 `ds:X509Certificate`，按 `jwksCacheTtlSeconds` 缓存；网络/HTTP 失败抛 `ServerError`（HTTP 500），证书缺失/无效抛 `InvalidToken`
  - 解析 AttributeStatement，生成 claims：`sub = userId（去空白）否则 username 否则 NameID`、`username/preferred_username`、`name`、`email`、`phone`、`name_id`、`sid = SessionIndex`，其余属性平铺；会话 `sid = SessionIndex`、`sub = userId`、`id_token=""`、`access_token=""`、`redirect_after` 来自 pending
  - 通过 `saml_require_signature=false` 可允许未签名响应（仍校验 claims）

### 3. CAS

```java
Config casConfig = Config.builder()
        // ... 必填项
        .protocol("cas")
        .casServiceUrl("https://app.example.com/cas/service") // 默认 redirectUri
        .build();
```

- `startLogin(redirectAfter)`：`{authBaseUrl}/connect/{appCode}/login?service=<urlencoded service>`，返回随机 `state`
- `handleCallback(Map.of("ticket", ticket))`：`GET {authInternalBaseUrl}/connect/{appCode}/cas/p3/serviceValidate?service=...&ticket=...`（`Accept: application/xml`）
  - 网络/非 2xx -> `ServerError`；XML 解析失败或 `cas:authenticationFailure` -> `InvalidToken`；缺少 ticket -> `InvalidRequest`
  - 解析 `cas:authenticationSuccess`：`cas:user`、`cas:attributes/*`（`userId`、`username`、`email`、`phone`、`displayName`、`nickName` 及其余属性平铺）
  - claims：`sub = attributes.userId 否则 cas:user`、`username/preferred_username = attributes.username 否则 cas:user`、`name = displayName`、`email`、`phone`、`cas_user`；无 `sid`；会话 `id_token=""`、`access_token=""`、`redirect_after="/"`

### 4. JWT

```java
Config jwtConfig = Config.builder()
        // ... 必填项
        .protocol("jwt")
        .jwtPublicKey("-----BEGIN PUBLIC KEY-----\n...\n-----END PUBLIC KEY-----") // 也可为证书 PEM 或 RSA JWK JSON
        .build();
```

- `jwtPublicKey` 在 `protocol=jwt` 时必填且须可解析，否则构造 `Config` 抛 `ConfigError`
- `startLogin("/app")`：`{authBaseUrl}/connect/{appCode}/login`；合法安全相对路径时附加 `?target_url=<urlencoded>`，否则不带查询参数
- `handleCallback`：query 或 POST 表单中的 `id_token` 非空；使用 `jwtPublicKey` 验签（header `alg=RS256`）；校验 `iss`（去尾 `/`）= `{authBaseUrl}/connect/{appCode}/jwt/sso`、`aud`（字符串/数组）包含 `app_code`、`sub` 非空、`exp` 必填未过期、`iat` 若存在 `<= now+skew`
- 会话：`sid = claims.sid`（可缺失）、`id_token = token`、`access_token=""`、`redirect_after = 安全化后的 target_url` 否则 `/`

### 5. Form（表单协议）

```java
Config formConfig = Config.builder()
        // ... 必填项
        .protocol("form")
        .formUsernameField("username") // 自定义字段名
        .formPasswordField("password")
        .formSubjectField("uid")       // 可选：本地会话 subject 字段
        .build();
```

- `startLogin(redirectAfter)`：`{authBaseUrl}/connect/{appCode}/login`
- `handleCallback(formParams)`：要求 `formUsernameField` 去空白非空（否则 `InvalidRequest`）；`subject = formSubjectField 值（配置且非空）否则用户名`；claims 复制所有表单参数但删除 `formPasswordField`，并写入 `sub`、`username`；会话 `sid=null`、`id_token=""`、`access_token=""`、`redirect_after="/"`
- 密码字段不会出现在会话、claims、日志或错误消息中

### 本地会话、Bearer、会话检查、统一退出

```java
Session session = auth.authenticateSession(sessionId); // 过期/吊销/失效返回 null

Map<String, Object> claims = auth.verifyBearerToken(bearerToken);
// JWT：app JWKS 验签 + iss/aud/exp/nbf + sid/sub/jti 吊销检查
// 不透明 token：仅 introspectionEnabled=true 时 introspect active=true 才有效

HttpResponse check = auth.handleSessionCheck(Map.of(
        "Cookie", List.of("brainid_session=" + sessionId)));
// 200 {"authenticated":true,"subject":"...","sid":"...","session_id":"..."}
// 401 {"authenticated":false}；非 GET/POST -> 405 Allow: GET, POST

HttpResponse logout = auth.handleLocalLogout(sessionId);
// OIDC 且会话有 id_token：
// 302 {authBaseUrl}/connect/logout?id_token_hint=...&client_id=...&post_logout_redirect_uri=...&state=...
// 其他协议或空 id_token：
// 302 {authBaseUrl}/connect/logout
// Set-Cookie: brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax[; Secure]
```

退出通知处理（所有协议通用）：

```java
HttpResponse notification = auth.handleLogoutNotification(
        Request.builder()
                .method("POST")
                .header("Content-Type", "application/jwt")
                .body(rawLogoutJwt)
                .build());
// 200 {"ok":true} / {"ok":true,"duplicate":true} / {"proof":"...","test":true}
// 400 {"error":"invalid_request","error_description":"..."}
// 500 {"error":"server_error","error_description":"..."}

LogoutTokenOutcome outcome = auth.processLogoutToken(token, jwksUriOverride);
```

L1 挑战证明：

```java
String proof = auth.computeTestProof(jti);
boolean ok = auth.verifyTestProof(proof, jti);
// 静态版本
String proof2 = Auth.computeTestProof(jti, clientSecret);
boolean ok2 = Auth.verifyTestProof(proof2, jti, clientSecret);
```

## 框架适配与路由

所有适配器挂载：

| 方法 | 路径 | 行为 |
| --- | --- | --- |
| GET | `loginPath` | 调 `startLogin(redirect_after)`；302 到协议登录 URL，`Cache-Control: no-store` |
| GET/POST | `callbackPath` | 合并 query 与 POST `application/x-www-form-urlencoded` 表单参数后调 `handleCallback`；成功 302 到 `redirect_after` 并设置会话 Cookie；失败 400 JSON（`ServerError`/`StorageError` 返回 500 JSON） |
| POST | `logoutNotificationPath` | 调 `handleLogoutNotification` |
| GET/POST | `logoutPath` | 调本地退出：清除 Cookie（`Max-Age=0`）并 302 到统一登出地址 |
| GET/POST | `sessionCheckPath` | 调 `handleSessionCheck`，返回 200/401 JSON |

### JDK `HttpServer`

```java
import cn.tolim.brainid.oapi.sdk.adapter.HttpHandler;

HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
server.createContext("/", new HttpHandler(auth));
server.start();
```

`HttpHandler` 支持 GET/POST 回调表单体读取，非 SDK 路径返回 404 JSON，所有响应带 `Cache-Control: no-store` 等要求头。

### Jakarta Servlet

```java
import cn.tolim.brainid.oapi.sdk.adapter.ServletFilter;

ServletFilter filter = new ServletFilter(auth, List.of("/app", "/admin"));
// 在 Servlet 容器注册到 /*；非 SDK 路径透传 FilterChain
```

- 注入 request attribute：`brainid.session`（本地 `Session` 或 `null`）、`brainid.principal`（`AuthenticatedPrincipal`）
- 可选 `protectedPrefixes` 未认证访问返回 `401 {"error":"unauthorized"}`
- 正确读取 POST 回调表单 body（form-urlencoded）与退出通知 body

### Spring Boot 3.5 自动配置

```yaml
brainid:
  auth-base-url: https://auth.example.com
  auth-internal-base-url: http://brainid-auth:1990
  app-code: demo-app
  client-id: demo-client
  client-secret: ${BRAINID_CLIENT_SECRET}
  redirect-uri: https://app.example.com/auth/callback
  post-logout-redirect-uri: https://app.example.com/
  protocol: saml
  saml-sp-entity-id: https://app.example.com/saml/metadata
  saml-acs-url: https://app.example.com/auth/callback
  saml-idp-entity-id: https://auth.example.com/connect/demo-app
  saml-idp-certificate: ${BRAINID_SAML_IDP_CERT}
  protected-prefixes:
    - /app
    - /admin
```

`cn.tolim.brainid.oapi.sdk.autoconfigure.AutoConfiguration` 通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册：

- 注册 `Auth` Bean（`@ConditionalOnMissingBean`，可自定义覆盖）
- 注册 `FilterRegistrationBean<ServletFilter>`（`/*`，高优先级，Bean 名 `brainIDServletFilterRegistration`）
- 绑定类 `cn.tolim.brainid.oapi.sdk.autoconfigure.Properties`（前缀 `brainid`，`@ConfigurationProperties`），支持上述全部配置项与 `brainid.protected-prefixes`

## 安全与运维说明

### L1 / L2 上线验收

- **L1（退出通知真伪挑战）**：合法退出 token 满足 `brainid_test === true`（布尔 true）或 `sub == "brainid:slo-verification"` 时，不删除会话、不写 jti 去重，返回 `200 {"proof":"<lowercase_hex(HMAC_SHA256(client_secret, jti))>","test":true}`；平台端用同样 secret 校验 proof。
- **L2（会话检查实测）**：`session_check` 必须真实反映本地会话状态：登录后 200；本地退出、收到退出通知、`sid`/`sub` 被吊销、会话过期、introspection 返回 inactive 或失败时必须 401 `{"authenticated":false}`。

### 退出通知校验

- 仅接受 `alg=RS256`、`typ=logout+jwt` 三段式 JWT；`iss` 去尾 `/` 等于 issuer、`aud` 包含 `client_id`、`iat` 未超未来偏差、可选 `exp` 未过期、`jti` 非空、禁止 `nonce`、`events` 包含 backchannel-logout 对象、`sub`/`sid` 至少一个非空字符串
- JWKS 默认 `{auth_internal_base_url}/connect/jwks`，可显式 `logout_jwks_uri` 覆盖；消息 `jwksUri` 仅在未显式配置时生效，且必须是带 host 的绝对 http/https URL（明文 http 仅限回环主机，拒绝 `data:`/`file:`/相对地址）；支持 `{"keys":[...]}` 与单个 JWK，仅 RSA；kid 未命中/no-kid 验签失败强制刷新重试一次
- 按 `sid` 退出仅删除并吊销该 `sid`（不吊销 `sub`）；仅 `sub` 时删除该用户全部本地会话并吊销 `sub`；重复 `jti` 返回 `{"ok":true,"duplicate":true}`；未知 `sid` 但 token 合法返回 200

### 无状态 JWT 吊销限制与 introspect 建议

- 本地吊销依赖 `RevocationStore`（TTL 黑名单），`sid`/`sub`/`jti` 被吊销后在 TTL 内失效；无状态 JWT 自然过期仍取决于 `exp`，TTL 后黑名单清理。
- 默认 `InMemory*` Store 仅单进程有效；多实例/重启需使用共享实现（如 Redis/数据库）或确保 `revocationTtlSeconds` 覆盖 token 生命周期。
- 高安全场景建议开启 `introspectionEnabled=true`，会话与 Bearer 均需 introspect `active == true`，网络/HTTP/JSON 失败 fail closed。
- 本地退出记录 `sid` 与 `sub` 吊销；非 OIDC 协议本地退出跳转纯 `{authBaseUrl}/connect/logout`。

### RabbitMQ 退出通知（可选）

```java
import cn.tolim.brainid.oapi.sdk.rabbitmq.RabbitMQLogoutConsumer;

RabbitMQLogoutConsumer consumer = new RabbitMQLogoutConsumer(auth);
if (consumer.isEnabled()) {
    consumer.start();
}
// 关闭时 consumer.close();
```

- 声明 durable topic exchange（默认 `brainid.events`）与 durable queue（默认 `brainid.logout.{appCode}`），绑定 routing key（默认 `brainid.logout.notification`）
- 消息 JSON（camelCase）：`{"appId":"...","clientId":"...","token":"...","jwksUri":"..."}`
- 纯函数 `auth.handleLogoutMessage(payload)` 返回 `LogoutOutcome`：非法 JSON/缺少 token -> `INVALID_MESSAGE`；`clientId` 缺失或不等于配置 -> `IGNORED`（`client_id_mismatch`）；配置 `appId` 且消息 `appId` 存在不等 -> `IGNORED`（`app_id_mismatch`）；token 非法 -> `INVALID_TOKEN`；JWKS 等传输错误 -> `SERVER_ERROR`；其余转发协议校验并返回 `deletedSessions`/`duplicate`/`test`/`proof`
- 消费策略：忽略/成功/永久校验失败 ack；传输类失败 nack 并重新入队（`shouldAck()==false`）

## Open API 客户端

```java
import cn.tolim.brainid.oapi.sdk.openapi.OpenApiClient;

OpenApiClient client = new OpenApiClient(config); // baseUrl 默认 {authBaseUrl}/apis/brainid.tolim.cn/v1

AccessToken token = client.getAccessToken();          // 自动缓存；并发只请求一次；支持 forceRefresh
Map<String, Object> info = client.introspectAccessToken("target-token"); // 无参数 body={}
boolean revoked = client.revokeAccessToken("target-token");
AccessToken renewed = client.renewAccessToken();       // 带当前应用 token，替换缓存

Object list = client.request("GET", "/account/user/list",
        Map.of("page", 1, "size", 20, "tags", List.of("a", "b")),
        null, null, "app", null);
Object created = client.request("POST", "/account/user/create",
        null, Map.of("username", "alice"), null, "app", null);
Object me = client.request("GET", "/account/me", null, null, null, "user", userJwtToken);
```

- `getAccessToken`：POST `/auth/access_token`，JSON `{"client_id","client_secret"}`；`access_token` 非空且 `code` 缺失/空/`"0"` 成功，否则 `OpenApiError`（含 code/msg/HTTP 状态）；缓存过期 `expires_in<=60 ? now+expires_in : now+expires_in-60`
- `introspectAccessToken` / `revokeAccessToken`：带 `x-brainid-access-token`；body 提供 token 时 `{"token":"..."}` 否则 `{}`；`revoke` 返回布尔 `result`
- `renewAccessToken`：POST `/auth/access_token/renew`（带当前 token），解析同 access_token 并替换缓存
- `request`：`auth="app"`（默认）带应用 token，HTTP 401 强制刷新并重试一次；`auth="user"` 要求非空 bearer_token；`auth="none"` 不加认证头；支持绝对 URL、query 编码（字符串/数字/布尔/列表，跳过 null）、JSON body、大小写不敏感自定义头覆盖；非 2xx 抛含状态码与响应体的 `OpenApiError`；尽量解析任意 JSON，否则返回文本

## 错误体系

`BaseException`（带 `errorCode`）为基类：

| 异常 | 语义 |
| --- | --- |
| `ConfigError` | 配置缺失或非法（含 invalid protocol、JWT 公钥缺失/非法等） |
| `InvalidRequest` | 请求参数/登录 state/回调请求非法 |
| `InvalidToken` | JWT/SAML/CAS 验签、claims、条件、证书、解密、重放等校验失败 |
| `TokenExchangeError` | OIDC token 端点非 2xx 或响应缺少 `id_token`（不泄露 secret/token） |
| `ServerError` | 可重试的服务端/网络失败（JWKS、metadata、CAS 校验服务不可用等，HTTP 500） |
| `OpenApiError` | Open API 失败（含 HTTP 状态、code、msg、responseBody） |
| `StorageError` | Store 读写失败 |
| `InvalidMessage` | 非法退出通知消息类型 |

错误消息与响应体不会输出 `client_secret`、token 原文、Cookie 值或 Form 密码；验签与校验全部 fail closed。

## 测试

```bash
cd platform/oapi-sdk-java
./gradlew test --rerun-tasks
```

JUnit 5 测试按子包覆盖契约 10 类清单与五种协议：

- `config/ConfigTest`：配置校验、派生 URL、协议配置/默认值/校验
- `protocol/LoginFlowTest`、`LogoutNotificationTest`、`ConformanceVectorsTest`：OIDC 全流程、PKCE、回调验签、退出通知、L1 挑战、共享向量
- `protocol/SamlProtocolTest`：共享 BrainID SAML fixtures（Response 签名、Assertion 签名、EncryptedAssertion）固定时钟验证、AuthnRequest 压缩/签名验证、metadata 获取与缓存、时间/Issuer/Audience/Status/Destination/NameID/Subject 校验、InResponseTo/RelayState 一次性与 IdP-initiated、重放/重复 ID/包装/坏签名/错误证书/缺签名/篡改密文拒绝
- `protocol/CasProtocolTest`：`p3/serviceValidate` 成功/属性/回退、XXE/坏 XML/失败/HTTP 错误分类、退出通知
- `protocol/JwtProtocolTest`：JWT 公钥必填与 PEM/JWK/证书格式、target_url、GET/POST 回调、验签/claims/算法拒绝、退出
- `protocol/FormProtocolTest`：默认与自定义字段、POST 表单、密码不泄漏、session_check/退出
- `auth/SessionAndBearerTest`、`LocalLogoutTest`：会话过期/吊销/introspection、Bearer JWT/不透明 token、session_check、本地退出
- `openapi/OpenApiClientTest`：token 缓存/并发/401 重试、introspect/revoke/renew、通用请求与错误
- `adapter/AdapterTest`、`autoconfigure/AutoConfigurationTest`：JDK HttpServer 路由与 GET/POST 回调、Servlet Filter、Spring Boot 自动配置绑定
- `rabbitmq/RabbitMessageTest`：消息解析/过滤/分类/ack 策略与消费者禁用
- `crypto/PemSupportTest`：PEM PKCS#1/PKCS#8/证书/JWK 解析与安全 XML 解析
