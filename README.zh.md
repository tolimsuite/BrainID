<p align="center">
  <img src="assets/BrainID.svg" alt="BrainID" width="128">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>统一身份、单点登录与集中授权。</strong>
</p>

<p align="center">
  一个 Java 25 平台：集中处理登录、OAuth 2.0 / OIDC、SAML 2.0、CAS 与 SCIM，<br>
  统一管理应用、角色与资源权限，并为每个应用给出可审计的授权清单。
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

## BrainID 是什么

BrainID 是一个可自托管的企业身份与权限管理平台。它为整套应用提供统一登录、统一用户目录与集中的应用授权。应用只负责跳转到 BrainID，不再实现登录页，也不保存密码或维护自己的用户表。

授权采用集中式 RBAC：应用在管理后台注册并维护资源与权限码，管理员通过角色、角色成员与组-应用访问清单完成授权。BrainID 不是开发者门户：应用、角色、权限与访问清单只在管理后台配置。

## 为什么选择 BrainID

- **一次登录，全部应用。** 账号密码、图形验证码、OTP、社交登录、Passkey 与记住登录都由 BrainID 统一处理。
- **协议标准化。** OAuth 2.0、OpenID Connect、SAML 2.0、CAS、JWT、Token-based 协议与 SCIM 共用同一套用户目录和会话模型。
- **集中式 RBAC。** 资源与权限码归应用，角色、角色成员与组-应用访问由管理员在 BrainID 中配置。
- **租户隔离。** 机构、用户、应用、角色与权限都按 `instId` 隔离。
- **运维可见。** 登录历史、在线会话、应用访问、定时同步与系统日志都在管理后台中。
- **PostgreSQL 与 Redis。** 关系数据只支持 PostgreSQL；会话、票据与限流状态存放在 Redis。

## 架构

```text
                    ┌──────────────────────────────┐
   浏览器 / 应用 ──▶│ brainid-gateway        :9000 │
                    │ Spring Cloud Gateway         │
                    └───────┬───────────────┬──────┘
                            │               │
        ┌───────────────────┼───────────────┼────────────────────┐
        │                   │               │                    │
┌───────▼────────┐  ┌───────▼────────┐  ┌───▼─────────────┐  ┌───▼──────────────┐
│ brainid    │  │ brainid-mgpt   │  │ brainid-openapi │  │ brainid-web       │
│ :9527          │  │ :9526          │  │ :9525           │  │ oauth/mgpt/uc       │
│ 统一登录       │  │ 管理后台       │  │ REST 与 SCIM    │  │ React 单页应用    │
│ OAuth2 · OIDC  │  │ 应用 · 用户    │  │ 应用凭据 Basic  │  │                   │
│ SAML · CAS     │  │ 角色 · 权限    │  │ 认证            │  │                   │
└─────────┬──────┘  └───────┬────────┘  └───────┬─────────┘  └──────────────────┘
          │                 │                   │
          └─────────────────┴───────────────────┘
                            │
              brainid-communal（数据 · 加密 · Web · 认证 · 协议 · 同步器）
                            │
                   PostgreSQL + Redis
```

`brainid-gateway` 只负责转发带前缀的业务路径。`brainid` 负责交互登录、个人中心 API 与协议端点。`brainid-mgpt` 负责管理 API 与定时任务。`brainid-openapi` 提供应用凭据保护的 REST 与 SCIM 接口。`brainid-communal` 是共享库。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `brainid` | 统一登录、OAuth 2.0 / OIDC 授权服务器、撤销、SAML 2.0 / CAS / JWT / Token-based 端点、个人中心 API |
| `brainid-mgpt` | 管理后台：应用、身份、组织、用户组、角色、权限、资源、访问、配置、仪表盘、文件、历史、会话、同步与定时任务 |
| `brainid-openapi` | 应用凭据认证的 REST 与 SCIM 接口 |
| `brainid-gateway` | 端口 `9000` 的 Spring Cloud Gateway |
| `brainid-communal` | 共享数据模型、加密、数据源、Web、锁、幂等、存储、认证、协议与同步器 |
| `brainid-platform` | 应用侧 OIDC OAuth 过滤器 SDK（`brainid-platform-sdk-oauth`、`-spring`） |
| `brainid-web` | 三个 React 应用：`oauth`、`mgpt`、`uc` |
| `api-docs` | 自动生成的 OpenAPI 文档，以及生成与校验任务 |

## 环境要求

- JDK 25
- Gradle Wrapper 9.9.3（仓库自带）
- PostgreSQL，需在启动前完成数据库结构初始化（不再内置迁移；初始化脚本见 `deploy/database/init`）
- 每个服务实例都可访问的 Redis；默认 `SERVER_PERSISTENCE=2` 把会话、congress 票据、OTP 验证码与 OTP 限流计数保存在 Redis 中
- Docker（可选，用于数据库集成测试中的 Redis 容器）

## 快速开始

```bash
git clone https://github.com/tolimsuite/BrainID.git
cd BrainID
```

配置 PostgreSQL 与 Redis。默认连接本机 `localhost:5432` 上的 `brainid` 数据库和用户，以及 `localhost:6379` 上的 Redis；可通过 `DATABASE_*` 与 `REDIS_*` 环境变量覆盖。

启动服务前先配置必需的密钥。JWT、互加密、邮件与 SAML 配置见
[`brainid-mgpt/src/main/resources/config/README-SECRETS.md`](brainid-mgpt/src/main/resources/config/README-SECRETS.md)。
禁止提交这些值。

在四个终端中分别启动：

```bash
./gradlew :brainid:bootRun      # 9527
./gradlew :brainid-mgpt:bootRun     # 9526
./gradlew :brainid-openapi:bootRun  # 9525
./gradlew :brainid-gateway:bootRun  # 9000
```

网关健康检查地址为 `http://localhost:9000/actuator/health`。

## 前端

三个单页应用位于 `brainid-web`（npm workspaces，Node.js 24）：

```bash
cd brainid-web
npm ci
npm run dev:oauth     # http://localhost:4200
npm run dev:mgpt    # http://localhost:4201
npm run dev:uc      # http://localhost:4202
npm run mock:api    # 可选的界面联调 mock API，http://localhost:9000
```

Vite 从环境变量或 `brainid-web/apps/*/.env.local` 读取配置：

| 变量 | 应用 | 必填 | 用途 |
| --- | --- | --- | --- |
| `VITE_OAUTH_LOGIN_URL` | 管理控制台、个人中心 | 生产构建 | OAuth 登录页绝对地址，例如 `https://oauth.example.com/login`。开发环境默认回退到 `http://localhost:4200/login`。 |
| `VITE_UC_URL` | OAuth 登录页、管理控制台 | 生产构建 | 个人中心 origin，例如 `https://uc.example.com`。OAuth 登录页用于缺少跳转目标的登录，管理控制台用于打开个人中心。 |
| `VITE_MGPT_URL` | 个人中心 | 生产构建 | 管理控制台地址，例如 `https://mgpt.example.com`。 |
| `VITE_ALLOWED_REDIRECT_ORIGINS` | OAuth 登录页 | 生产构建 | 逗号分隔的可信跳转 origin。必须包含管理控制台与个人中心 origin。 |
| `VITE_API_PROXY_TARGET` | 三者 | 否 | 开发服务器 `/apis` 代理目标，默认 `http://localhost:9000`。 |

## 登录与会话

- OAuth 登录页在登录请求携带 `redirect_uri` 时直接跳转到目标应用；否则通过一次性 congress 票据跳转到个人中心（受众 `UC`）。
- 管理控制台拥有独立的登录页，直接使用账号密码与图形验证码登录，不经过 OAuth 登录页。
- 会话语义：同一用户可以同时保有多个活跃会话；从任一客户端退出只结束当前会话；签发给用户的 access/refresh token 仍与会话绑定。

## 授权

1. 应用在管理后台注册，配置 OIDC `client_id` 与 `client_secret`（公共应用使用 PKCE）。
2. 管理员在「资源」中维护权限码，在「角色」与「角色成员」中绑定用户，在「访问」中维护组-应用访问清单。
3. 应用通过标准 OIDC 登录后，依据 BrainID 返回的身份与角色权威信息完成本地鉴权。
4. 管理后台提供 `functionList` 等资源清单接口，供前端渲染菜单与按钮。

## 应用接入

应用使用标准 OIDC / SAML / CAS / SCIM 协议接入；需要内嵌登录过滤器的应用可以使用平台 SDK：

```groovy
implementation 'cn.tolim.brainid:brainid-platform-sdk-spring:0.1.0-SNAPSHOT'
```

SDK 的本地发布方式与配置示例见 [`brainid-platform/README.md`](brainid-platform/README.md)。

## 构建与测试

```bash
./gradlew test                     # 全部模块测试
./gradlew clean build              # 编译、测试与打包
./gradlew :api-docs:generateOpenApiDocs  # 重新生成仓库中的 OpenAPI 文档
./gradlew :api-docs:validateOpenApiDocs  # 校验仓库中的 OpenAPI 文档
```

数据库集成测试带有 `database` 标签，默认跳过。可通过 Docker（Testcontainers）或测试数据库地址启用：

```bash
./gradlew test -Pdb=true
BRAINID_TEST_DATABASE_URL=... ./gradlew test -Pdb=true
```

## 项目状态

BrainID 当前版本为 `0.1.0-alpha.1`。在 `1.0` 之前，API、数据库结构仍可能变化。生产部署请固定发布 tag，并在升级前阅读迁移说明。

## 安全

请勿在公开 Issue 中披露安全漏洞。请通过 <https://github.com/tolimsuite/BrainID> 的私密安全公告，或私下联系 TOLIM Technologies Pte. Ltd.，并提供复现步骤与受影响版本。

禁止提交凭据、私钥、生产 keystore 或生产数据。仓库中的 keystore 仅用于测试；部署密钥必须来自环境变量或密钥管理系统。

## 许可证

Copyright (C) 2026 TOLIM Technologies Pte. Ltd.

BrainID 是自由软件：你可以依据自由软件基金会发布的
[GNU 通用公共许可证第 3 版](LICENSE) 重新分发和/或修改它。