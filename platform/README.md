# BrainID 平台 SDK

`platform/` 存放接入 BrainID 业务系统的官方开发包，强制接入统一登录（SSO）与统一登出（SLO），
并提供 Open API 客户端。所有 SDK 以 [`SDK_CONTRACT.md`](SDK_CONTRACT.md) 为唯一行为契约：

| SDK | 目录 | 语言 | 说明 |
| --- | --- | --- | --- |
| Python | [`oapi-sdk-python/`](oapi-sdk-python/) | Python >= 3.10 | 核心零第三方依赖；WSGI/ASGI/标准库 HTTP 适配；`pika` 可选 RabbitMQ |
| Java | [`oapi-sdk-java/`](oapi-sdk-java/) | Java 17+ | 纯 JDK 核心；JDK HttpServer、Jakarta Servlet、Spring Boot 自动配置；RabbitMQ 消费 |
| Rust | [`oapi-sdk-rust/`](oapi-sdk-rust/) | Rust 2021 | async 核心；axum feature 路由；lapin feature RabbitMQ |

## 每个 SDK 都完整实现的能力

1. **五种协议统一登录**：
   - OIDC：授权码 + PKCE(S256)，回调换 token、本地验签 ID Token；
   - SAML 2.0：SP AuthnRequest（HTTP-Redirect，可选签名）、ACS 响应验签（含 EncryptedAssertion 解密）；
   - CAS：CAS login 跳转 + `p3/serviceValidate` 票据校验与属性解析；
   - JWT：JWT SSO 跳转 + `id_token` RS256 验签；
   - Form：统一登录入口 + 表单登录参数接收建会话（密码字段不落库）。
   所有协议统一建立本地会话并维护 `sid -> 本地会话` 映射。
2. **统一登出接收端点**：兼容 BrainID outbox 的 `application/jwt` 裸 JWT 与标准 `logout_token` 表单，
   使用 `/connect/jwks` 验签并校验完整 claims，幂等返回 200。
3. **L1 挑战应答**：收到测试退出 token 时返回 `HMAC-SHA256(client_secret, jti)` 证明，防止假接口通过上线验收。
4. **L2 会话检查**：`session_check` 端点真实反映本地会话状态，退出/吊销后必须 401，供平台端到端实测。
5. **本地退出接管**：清理本地会话并带完整 RP-initiated logout 参数 302 到 `/connect/logout`。
6. **无状态 JWT 防护**：Bearer 校验内置 `sid`/`sub`/`jti` 吊销黑名单，可选强制 introspection。
7. **RabbitMQ 退出通知消费**（可选）：消费 `brainid.events` / `brainid.logout.notification`，按 `clientId`/`appId` 过滤。
8. **Open API 客户端**：应用 access token 获取/缓存/401 自动刷新/自省/吊销/轮换与通用鉴权请求。

## 快速验证

```bash
# Python
cd platform/oapi-sdk-python && python3 -m unittest discover -s tests

# Java
cd platform/oapi-sdk-java && ./gradlew test   # 或 gradle test

# Rust
cd platform/oapi-sdk-rust && cargo test --all-features
```

各 SDK 的详细配置与接入示例见各自目录的 `README.md`。`contract-fixtures/vectors.json`
提供三个 SDK 共用的测试专用 RSA 密钥、JWKS、退出 token、ID token 与挑战应答期望值，用于
跨语言行为一致性校验（不可用于生产）。
