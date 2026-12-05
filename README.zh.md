<p align="center">
  <img src="assets/BrainID.svg" alt="BrainID" width="128">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>统一身份、单点登录与细粒度授权。</strong>
</p>

<p align="center">
  一个 Java 25 平台：集中处理登录、OAuth 2.0 / OIDC、SAML 2.0、CAS 与 SCIM，<br>
  统一管理应用、角色与数据策略，并为每个应用给出可审计的授权决策 —— 应用不再自带登录页。
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-orange.svg">
  <img alt="Gradle 9.9.3" src="https://img.shields.io/badge/Gradle-9.9.3-02303A.svg">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-6DB33F.svg">
  <img alt="Version 0.1.0-alpha.1" src="https://img.shields.io/badge/version-0.1.0--alpha.1-success.svg">
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.zh.md"><strong>简体中文</strong></a>
</p>

<p align="center">
  <a href="#快速开始">快速开始</a> ·
  <a href="#架构">架构</a> ·
  <a href="#仓库结构">模块</a> ·
  <a href="#应用接入">应用接入</a> ·
  <a href="CONTRIBUTING.zh.md">参与贡献</a> ·
  <a href="LICENSE">许可证</a>
</p>

## BrainID 是什么

BrainID 是一个可自托管的企业身份与权限管理平台。它为整套应用提供统一登录、统一用户目录与统一
授权模型。应用只负责跳转到 BrainID，不再实现登录页，也不保存密码或维护自己的用户表。

应用在 BrainID 管理后台注册。每个应用通过 manifest 声明自己的 API、菜单、按钮与数据集权限；
BrainID 自动拉取这份目录，再由管理员决定哪些用户、用户组或组织获得哪些角色与数据策略。

BrainID 不是开发者门户：应用、角色、角色成员与数据策略只在管理后台配置。

## 为什么选择 BrainID

- **一次登录，全部应用。** 账号密码、图形验证码、OTP、社交登录、Passkey 与记住登录都由
  BrainID 统一处理。
- **协议标准化。** OAuth 2.0、OpenID Connect、SAML 2.0、CAS、JWT、Token-based 协议与 SCIM
  共用同一套用户目录和会话模型。
- **权限目录由应用维护。** 每个应用在 `brainid-manifest.yaml` 中声明 API、菜单、按钮与数据集
  权限，BrainID 自动拉取。
- **授权策略集中管理。** 应用只声明「有哪些权限点」；角色、角色成员、行过滤与列脱敏由管理员
  在 BrainID 中配置。
- **数据级决策。** 权限检查可以同时返回行过滤与列脱敏规则，应用可把同一份决策应用到查询、导出
  与缓存。
- **租户隔离。** 机构、用户、应用、角色与策略都按 `instId` 隔离。
- **运维可见。** 登录历史、在线会话、应用访问、定时同步与 manifest 同步状态都在管理后台中。
- **真正的平台 SDK。** 应用通过 OIDC SSO 过滤器、PDP 客户端与 manifest 端点接入，不需要复制
  BrainID 内部实现。

## 架构

```text
                    ┌──────────────────────────────┐
   浏览器 / 应用 ──▶│ brainid-gateway        :9000 │
                    │ Spring Cloud Gateway         │
                    └───────┬───────────────┬──────┘
                            │               │
              ┌─────────────▼──────┐   ┌────▼──────────────────┐
              │ brainid-sso        │   │ brainid-mgpt          │
              │ :9525              │   │ :9526                 │
              │ 统一登录            │   │ 管理后台               │
              │ OAuth2 · OIDC      │   │ 应用 · 用户 · 角色     │
              │ SAML · CAS · JWT   │   │ 数据策略 · 定时任务    │
              └─────────┬──────────┘   └──────────┬────────────┘
                        │                         │
              ┌─────────▼─────────────────────────▼────────────┐
              │ brainid-communal                               │
              │ 数据 · 加密 · Web · 安全 · 认证方式             │
              │ 协议 · 同步器 · 分布式锁 · 存储                 │
              └──────────────────────┬─────────────────────────┘
                                     │
                          PostgreSQL + Redis
```

`brainid-gateway` 只负责转发带前缀的业务路径。`brainid-sso` 负责交互登录与协议端点。
`brainid-mgpt` 负责管理 API、manifest 同步与定时任务。`brainid-communal` 是供两个服务复用的
共享库。平台 SDK 不随 BrainID 部署，而是嵌入到业务应用中。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `brainid-sso` | 统一登录、OAuth 2.0 / OIDC 授权服务器、撤销、授权决策 API、SAML 2.0 / CAS / JWT / Token-based 端点 |
| `brainid-mgpt` | 管理后台：应用、身份、组织、用户组、权限、角色、数据策略、访问、配置、仪表盘、文件、历史、会话、同步与定时任务 |
| `brainid-gateway` | 端口 `9000` 的 Spring Cloud Gateway；把 OAuth 与管理路径转发到对应服务 |
| `brainid-communal` | 共享数据模型、加密、数据源、Web、锁、幂等、存储与安全库 |
| `brainid-communal-authentications` | 认证核心、验证码、OTP、社交登录与认证 Provider SPI |
| `brainid-communal-identitys` | 身份 REST 与 SCIM 端点 |
| `brainid-communal-protocol` | Authorize、OAuth 2.0、CAS、SAML 2.0、JWT、Token-based 与扩展 API 协议适配 |
| `brainid-communal-synchronizers` | LDAP / Active Directory / JDBC 同步，以及钉钉、飞书、企业微信连接器 |
| `brainid-platform` | 应用 SDK：`brainid-platform-sdk-core`、`-sso`、`-manifest` 与 `-spring` |
| `api-docs` | 自动生成的 OpenAPI 文档，以及生成与校验任务 |
| `gradle/libs.versions.toml` | 依赖版本唯一来源 |
| `assets/BrainID.svg` | 项目 Logo |

## 环境要求

- JDK 25
- Gradle Wrapper 9.9.3（仓库自带）
- PostgreSQL，需在启动前完成数据库结构初始化（不再内置迁移）
- 每个服务实例都可访问的 Redis；默认 `SERVER_PERSISTENCE=2` 把会话、congress 票据、OTP 验证码
  与 OTP 限流计数保存在 Redis 中，使单点登录服务与管理服务、多个副本之间共享登录状态
- Docker（可选，用于数据库集成测试中的 Redis 容器）

## 快速开始

```bash
git clone https://github.com/tolimsuite/BrainID.git
cd BrainID
```

配置 PostgreSQL 与 Redis。默认连接本机 `localhost:5432` 上的 `brainid` 数据库和用户，以及
`localhost:6379` 上的 Redis；可通过 `DATABASE_*` 与 `REDIS_*` 环境变量覆盖。Redis 连接使用
`REDIS_HOST`、`REDIS_PORT` 与 `REDIS_PWD`。

`SERVER_PERSISTENCE` 选择登录状态后端：`2`（默认）使用 Redis，是单点登录服务与管理服务、
多个副本之间唯一共享的模式；`0` 把状态放在进程内存中，仅用于单节点开发，禁止用于生产；
`1`（JDBC）在启动时会被拒绝，因为 congress 票据、刷新令牌与 OTP 状态在该模式下无法持久化。
Redis 不可达时服务会在启动阶段直接失败，并给出所配置的 Redis 地址，而不是退回进程内存储。

SSO 与管理端的 MFA 开关相互独立：`SSO_LOGIN_MFA` 控制登录服务，`MGPT_LOGIN_MFA` 控制管理后台。
旧版共享的 `LOGIN_MFA` 仍会作为两者的回退值读取，但已废弃。

文件上传默认允许图片、SAML 元数据 XML 与信任证书。`FILE_UPLOAD_MAX_SIZE` 设置上传大小上限
（字节，默认 `2097152`），`FILE_UPLOAD_ALLOWED_TYPES` 使用逗号分隔的内容类型列表（默认
`image/png,image/jpeg,image/gif,image/webp,application/xml,text/xml,application/x-x509-ca-cert,application/pkix-cert,application/x-pem-file`）。
如需覆盖 `FILE_UPLOAD_ALLOWED_TYPES`，在需要上传 SAML 元数据或证书时必须保留上述 XML 与证书类型。
XML 与证书类型用于 SAML 元数据与信任证书：XML 必须是良构文档（拒绝 DTD 与外部实体），证书必须能
解析为 X.509 证书；所有上传仍受大小上限约束。

启动服务前先配置必需的密钥。JWT、互加密、邮件与 SAML 配置见
[`brainid-mgpt/src/main/resources/config/README-SECRETS.md`](brainid-mgpt/src/main/resources/config/README-SECRETS.md)。
禁止提交这些值。

在三个终端中分别启动：

```bash
./gradlew :brainid-sso:bootRun
./gradlew :brainid-mgpt:bootRun
./gradlew :brainid-gateway:bootRun
```

启动前需先完成数据库结构初始化，BrainID 不再自动建表或迁移。从旧版本升级（上传记录尚未按机构
隔离）时，还需执行
[`db/ddl/brainid_file_upload_instid.sql`](db/ddl/brainid_file_upload_instid.sql)，该脚本新增并索引
`brainid_file_upload.instid`，并说明可选的回填策略。网关健康检查地址为
`http://localhost:9000/actuator/health`。

## 前端

三个单页应用位于 `brainid-web`（npm workspaces，Node.js 24）：

```bash
cd brainid-web
npm ci
npm run dev:sso     # http://localhost:4200
npm run dev:mgpt    # http://localhost:4201
npm run dev:portal  # http://localhost:4202
npm run mock:api    # 可选的界面联调 mock API，http://localhost:9000
```

Vite 从环境变量或 `brainid-web/apps/*/.env.local` 读取配置：

| 变量 | 应用 | 必填 | 用途 |
| --- | --- | --- | --- |
| `VITE_SSO_LOGIN_URL` | 管理控制台、门户 | 生产构建 | SSO 登录页绝对地址，例如 `https://sso.example.com/login`。开发环境默认回退到 `http://localhost:4200/login`。 |
| `VITE_PORTAL_URL` | SSO 门户、管理控制台 | 生产构建 | 门户 origin，例如 `https://portal.example.com`。SSO 用于缺少跳转目标的登录，管理控制台用于门户入口；该 origin 同时视为可信跳转来源。开发环境默认回退到 `http://localhost:4202`。 |
| `VITE_MGPT_URL` | 门户 | 生产构建 | 管理控制台地址，例如 `https://mgpt.example.com`。开发环境默认回退到 `http://localhost:4201`。 |
| `VITE_ALLOWED_REDIRECT_ORIGINS` | SSO 门户 | 生产构建 | 逗号分隔的可信跳转 origin，例如 `https://sso.example.com,https://mgpt.example.com`。必须包含管理控制台 origin，否则 `redirect_uri=https://mgpt.example.com/login/callback` 会被拒绝。同源跳转与门户 origin 始终允许。 |
| `VITE_API_PROXY_TARGET` | 三者 | 否 | 开发服务器 `/apis` 代理目标，默认 `http://localhost:9000`。 |

生产构建（`npm run build --workspace @brainid/sso`、`@brainid/mgpt` 或 `@brainid/portal`）在必填
变量缺失或格式错误时会以明确错误失败；开发环境不做阻断。

登录完成后，SSO 门户在登录请求携带 `redirect_uri` 时直接跳转到目标应用；否则通过一次性
congress 票据跳转到门户首页。

应用门户面向所有已登录用户。管理员还会在门户中看到管理控制台，并可直接进入而无需再次登录；
管理控制台也可以同样打开门户。两个方向都使用与当前会话绑定、带受众隔离的一次性 congress
票据，门户受众的票据不能兑换成管理端 token。任一应用退出都会经过 SSO 退出路由，清理
remember-me 后返回门户。

BrainID 对每个用户只保留一个活跃会话。新登录成功会结束该用户之前的会话；任一客户端退出
（管理台、门户、SAML 登出或 OIDC RP-initiated logout）都会结束该用户的全部会话。签发给用户的
access/refresh token 与会话绑定，会话结束后即被拒绝；client-credentials token 属于应用凭据，
不代表用户会话。

## 授权流程

1. 应用把浏览器重定向到 BrainID 授权端点，并携带 OIDC `client_id`、PKCE challenge、`state`、
   `nonce` 与请求的 scope。
2. BrainID 完成用户认证（默认账号密码加图形验证码；按配置可启用 OTP、社交登录、Passkey 或
   MFA），然后签发授权码。
3. 应用用授权码换取令牌，并使用 BrainID JWKS 校验 ID Token。
4. 每个受保护请求由应用调用 BrainID PDP，或由 SDK 过滤器代为调用，得到允许或拒绝的决策。
5. 决策带有数据义务时，应用必须在查询、导出或缓存前应用行过滤与列脱敏规则。

PDP 端点：

```text
POST /apis/brainid.tolim.cn/v1alpha1/oauth/v20/authorizations/check
```

## 应用接入

所有应用都在 BrainID 管理后台注册，没有独立的开发者门户。OIDC `client_id` 就是应用身份：

- 机密 Web 应用配置 `client_id` 与 `client_secret`；
- 公共 SPA 或移动应用只配置 `client_id`，使用 Authorization Code + PKCE；
- manifest 的 `appId` 必须等于 `client_id`；
- manifest 永不包含 client secret。

应用在以下地址发布权限目录：

```text
GET /.well-known/brainid-manifest
```

BrainID 从应用 `loginUrl` 的 origin 拉取 manifest：

- 应用创建或更新后自动同步；
- `brainid.job.cron.enable=true` 时，由管理后台定时任务每五分钟同步一次；
- 通过 `POST /apis/brainid.tolim.cn/v1alpha1/apps/{id}/manifest/sync` 手动同步。

Manifest 只声明权限目录：

```yaml
appId: order
appName: Order
version: "1"

apiPermissions:
  - code: api:order:read
    name: Read orders
    method: GET
    path: /api/orders

menuPermissions:
  - code: menu:order
    name: Orders
    path: /orders

buttonPermissions:
  - code: feature:order:refund
    name: Refund order
    parent: menu:order

dataPermissions:
  - code: dataset:order
    name: Order dataset
    dataset: order
    actions: [read, export]
    fields: [owner_id, department_id, phone]
```

应用通过四个 SDK 模块接入。先把它们发布到自己的 Maven 仓库：

```groovy
implementation 'cn.tolim.brainid:brainid-platform-sdk-spring:0.1.0-SNAPSHOT'
```

Spring Boot Starter 会自动装配 OIDC 客户端、SSO Servlet 过滤器、PDP 客户端与 manifest 端点：

```yaml
brainid:
  platform:
    enabled: true
    discovery-uri: https://sso.example.com/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/.well-known/openid-configuration
    client-id: order
    redirect-uri: https://app.example.com/brainid/callback
    pdp-base-url: https://sso.example.com
    manifest-location: classpath:brainid-manifest.yaml
    permission-rules:
      - method: GET
        path: /api/orders
        permission: api:order:read
```

完整的 SDK 契约、本地发布方式与数据请求解析器示例见
[`brainid-platform/README.md`](brainid-platform/README.md)。

## 权限模型

| 层级 | 归属 | 示例 |
| --- | --- | --- |
| API 权限 | 应用 manifest | `api:order:read` |
| 菜单权限 | 应用 manifest | `menu:order` |
| 按钮权限 | 应用 manifest | `feature:order:refund` |
| 数据集与字段 | 应用 manifest | `dataset:order`、`owner_id` |
| 角色 | BrainID 管理后台 | `ORDER_READER` |
| 角色成员 | BrainID 管理后台 | 用户、用户组或组织 |
| 数据策略 | BrainID 管理后台 | 行过滤、列脱敏、条件 |

Manifest 回答**有哪些权限点**；角色回答**谁获得这些权限**；数据策略回答**能看到哪些行和列**。
如果把角色或数据策略放进应用，每个应用都能自行发明授权模型，集中管控就会失效。

## 构建与测试

```bash
./gradlew test                     # 全部模块测试
./gradlew clean build              # 编译、测试与打包
./gradlew :api-docs:generateOpenApiDocs  # 重新生成仓库中的 OpenAPI 文档
./gradlew :api-docs:validateOpenApiDocs  # 校验仓库中的 OpenAPI 文档
```

`api-docs/openapi/v3_0/apis_api_v1alpha1.json` 由 `brainid-mgpt` 与 `brainid-sso` 的应用上下文
自动生成。修改 Controller、请求类型或响应类型后，请重新生成并提交该文件。`./gradlew check`
会校验仓库中的文档。

数据库集成测试带有 `database` 标签，默认跳过。可通过 Docker（Testcontainers）或测试数据库
地址启用：

```bash
./gradlew test -Pdb=true
BRAINID_TEST_DATABASE_URL=... ./gradlew test -Pdb=true
```

测试不会访问外部身份提供商。协议与同步测试使用确定性 fixture 或 loopback 服务。

## 项目状态

BrainID 当前版本为 `0.1.0-alpha.1`。在 `1.0` 之前，API、数据库结构与 manifest 格式仍可能
变化。生产部署请固定发布 tag，并在升级前阅读迁移说明。

## 安全

请勿在公开 Issue 中披露安全漏洞。请通过 <https://github.com/tolimsuite/BrainID> 的私密安全
公告，或私下联系 TOLIM Technologies Pte. Ltd.，并提供复现步骤与受影响版本。

禁止提交凭据、私钥、生产 keystore 或生产数据。仓库中的 keystore 仅用于测试；部署密钥必须来自
环境变量或密钥管理系统。

## 参与贡献

提交 Pull Request 前请阅读 [CONTRIBUTING.zh.md](CONTRIBUTING.zh.md)。使用短生命周期分支与
Conventional Commits，依赖版本统一维护在 [`gradle/libs.versions.toml`](gradle/libs.versions.toml)。

## 许可证

Copyright (C) 2026 TOLIM Technologies Pte. Ltd.

BrainID 是自由软件：你可以依据自由软件基金会发布的
[GNU 通用公共许可证第 3 版](LICENSE) 重新分发和/或修改它。

BrainID 的分发是希望它有用，但**不提供任何担保**；甚至不提供适销性或特定用途适用性的默示担保。
详情见 [GNU 通用公共许可证](LICENSE)。

GPL-3.0 是 copyleft 许可证：分发修改版本时，必须以相同许可证提供对应的源代码。
