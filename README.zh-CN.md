<p align="center">
  <img src="brainid-web/apps/auth/public/ui-assets/BrainID.svg" alt="BrainID" width="88" height="88">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>一个身份，贯通所有系统。</strong>
</p>

<p align="center">
  登录、账号、应用、身份源、会话与审计共享同一个平台。<br>
  BrainID 是一套自建的企业统一身份认证平台与账号中心。
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-orange.svg">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-6DB33F.svg">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-17-4169E1.svg">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB.svg">
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.zh-CN.md"><strong>简体中文</strong></a>
</p>

<p align="center">
  <a href="#快速开始">快速开始</a> ·
  <a href="#架构">架构</a> ·
  <a href="#构建与测试">构建与测试</a> ·
  <a href="AGENTS.md">参与贡献</a> ·
  <a href="#安全">安全</a> ·
  <a href="#许可证">许可证</a>
</p>

## BrainID 是什么

BrainID 是一个企业身份与访问管理平台。

它将 OpenID Connect 提供方与登录服务、用户门户、管理控制台、面向业务系统的 Open API
组合在一起。业务应用通过 OIDC、JWT、表单、CAS 或 SAML 协议接入；管理员在同一个控制台里管理用户、组织、
用户组、应用、身份源、会话与审计记录。

## 核心能力

- **单点登录。** auth 服务的统一会话加 OIDC 重定向，让门户、管理端与业务应用共享登录态；
  登出通过 RP-initiated 与 back-channel logout 传播。
- **完整的登录链路。** 密码、邮箱 / 短信 OTP、钉钉、飞书与身份绑定使用同一条登录链和同一套
  风控策略。
- **账号与应用管理。** 用户、组织树、用户组、应用与应用分组、应用凭证与访问策略共用一套模型。
- **身份源同步。** 从钉钉、飞书拉取部门与用户，并按来源、身份源与外部标识对账落库。
- **安全与审计。** 密码策略、登录锁定、会话监控、IP 归属地、敏感操作审计与登录分析均为内置能力。

## 架构

```text
浏览器
   │
   ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐
│ auth SPA 1990 │  │portal SPA 1989│  │ mgt SPA  1898 │
└───────┬───────┘  └───────┬───────┘  └───────┬───────┘
        ▼                  ▼                  ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐  ┌────────────────┐
│ brainid-auth  │  │brainid-portal │  │  brainid-mgt  │  │ brainid-open-api│
│ OIDC Provider │  │  OIDC Client  │  │  OIDC Client  │  │ access tokens   │
└───────┬───────┘  └───────┬───────┘  └───────┬───────┘  └───────┬────────┘
        └──────────────────┴──────────────────┴──────────────────┘
                                   │
                     ┌─────────────┼─────────────┐
                     ▼             ▼             ▼
               PostgreSQL        Redis      Elasticsearch
```

四个应用是独立的 Spring Boot 部署单元；它们在共享的父域 Cookie `__Secure-Session-Cookie-44wiygwj`
中各自保存会话 ID 槽位（默认 host-only，设置 `BRAINID_SESSION_COOKIE_DOMAIN` 后为 `.slainc.cn`），
SSO 由 auth 会话加 OIDC 重定向完成。PostgreSQL 通过 Liquibase 迁移保存账号与应用数据，Redis 承载会话、缓存与协议状态，
Elasticsearch 索引审计事件。部署镜像由 supervisord 托管四个 boot jar 与 nginx。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `brainid-auth/` | 登录服务与 OIDC Provider，包含登录 SPA |
| `brainid-portal/` | 用户门户；OIDC Client；Form 与 JWT 协议端点 |
| `brainid-mgt/` | 管理控制台；OIDC Client |
| `brainid-open-api/` | 面向业务系统的 Open API |
| `brainid-core/`、`brainid-communal/`、`brainid-support/`、`brainid-audit/` | 平台共享库 |
| `brainid-authentication/`、`brainid-application/`、`brainid-protocol/`、`brainid-identity-source/`、`brainid-synchronizer/` | 登录、应用、协议与通讯录模块 |
| `brainid-web/` | npm workspaces：`apps/auth`、`apps/portal`、`apps/mgt` 与共享包 |
| `deploy/` | Compose 文件、nginx 模板、supervisord 与运行脚本 |
| `api-docs/` | OpenAPI 聚合与校验 |

## 快速开始

### 使用 Docker Compose 启动完整服务

环境要求：Docker 与 Compose，以及可访问的 PostgreSQL、Redis、Elasticsearch。

镜像发布在腾讯云容器镜像服务上，支持 `linux/amd64` 与 `linux/arm64`，拉取前先登录一次。

```bash
docker login ccr.ccs.tencentyun.com
docker compose -f deploy/docker-compose.yml up -d
```

`deploy/docker-compose.yml` 是通用部署栈：只运行应用容器，中间件由外部提供。默认把
PostgreSQL（`jdbc:postgresql://host.docker.internal:5432/brainid`）、Redis
（`host.docker.internal:6379`）与 Elasticsearch（`http://host.docker.internal:9200`）
解析到宿主机；中间件在别处时，用 `SPRING_DATASOURCE_*`、`SPRING_DATA_REDIS_*`、
`BRAINID_ELASTICSEARCH_URIS` 与 `SPRING_ELASTICSEARCH_*` 指向实际地址。应用发布在宿主机
`8080`（HTTP）与 `BRAINID_HTTPS_PUBLIC_PORT`（TLS，默认 `8443`，映射容器 `8443`），默认以
纯 HTTP 模式运行在 `*.localhost` 域名上，中间件就绪后直接访问
`http://portal.localhost:8080` 即可（浏览器会把 `*.localhost` 解析到本机；若你的环境不支持，
请自行添加 hosts 记录）。所有配置都是带默认值的环境变量，覆盖项放在 compose 文件旁的
`deploy/.env`，并通过 `--env-file deploy/.env` 传入（或在 `deploy/` 下运行 Compose）——
中间件连接配置、域名（`BRAINID_*_DOMAIN`）、OIDC 客户端密钥
（`BRAINID_AUTH_*_SECRET`、`BRAINID_AUTH_CLIENTS_*_SECRET`）、端口（`BRAINID_HTTP_PORT`、
`BRAINID_HTTPS_PUBLIC_PORT`）与公开地址（`BRAINID_SERVER_*PUBLICBASEURL`）。

启用 TLS 时，把 `fullchain.pem` 与 `privkey.pem` 放入 `deploy/certs/`，将四个域名解析到
宿主机，设置 `BRAINID_HTTP_ONLY=false`，把 `BRAINID_HTTPS_PUBLIC_PORT` 设为外部可访问的 TLS
端口（默认 `8443`），把公开地址改为对应的 `https://` 地址（非 `443` 时包含该端口），把
`BRAINID_SESSION_COOKIE_DOMAIN` 设为四端共享的父域（如 `.example.com`）。若需要跨站 POST 携带会话
Cookie，再设置 `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=none`。
若要在本地构建其他 tag 的镜像，先执行
`docker build -t ccr.ccs.tencentyun.com/tolim/brainid:<version> .`，
并把 `BRAINID_VERSION` 设为该 tag。HTTP 监听会按 `BRAINID_HTTPS_PUBLIC_PORT` 重定向到
HTTPS；上游代理使用默认 `443` 端口发布 HTTPS 时，把它设为 `443` 即可让重定向省略端口。

`deploy/docker-compose-1panel.yml` 是私有 1Panel 部署：同样只运行应用容器，加入外部
`1panel-network` 网络以容器名解析中间件，发布宿主机 `18080` 端口，不在文件中内联凭据。
先把 `deploy/.env.example` 复制为 `deploy/.env` 并替换所有占位值，再执行
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`。该 env
文件必须定义 `SPRING_DATASOURCE_PASSWORD`、`SPRING_DATA_REDIS_PASSWORD`、
`SPRING_ELASTICSEARCH_PASSWORD`、`BRAINID_AUTH_CLIENTS_PORTAL_SECRET`、
`BRAINID_AUTH_CLIENTS_MGT_SECRET`、`BRAINID_AUTH_PORTAL_CLIENT_SECRET` 与
`BRAINID_AUTH_MGT_CLIENT_SECRET`。这七个凭据都曾出现在仓库历史中；从本版本部署前必须全部
轮换。此外，1Panel 位于外部 TLS 反向代理之后，必须把实际连接容器的代理网段（如
`172.18.0.0/16`）填入 `BRAINID_SERVER_TRUSTEDPROXYCIDRS`；compose 会在该变量为空时拒绝启动，
否则应用只能解析到代理 IP，按 IP 的登录/OTP 限流会被共享。

| 服务 | 地址 |
| --- | --- |
| 用户门户 | `http://portal.localhost:8080` |
| 管理控制台 | `http://mgt.localhost:8080` |
| 认证服务 | `http://sso.localhost:8080` |
| Open API | `http://openapi.localhost:8080` |
| 健康检查 | 各域名下的 `GET /healthz` |

首次启动会创建管理员 `parsonbyte`，随机初始密码写入容器内
`/data/.brainid/secrets/initialAdminPassword`，首次登录强制修改密码。

### 从源码运行

环境要求：JDK 25、Node.js 24，以及可访问的 PostgreSQL、Redis、Elasticsearch。

```bash
docker run -d --name brainid-pgsql \
  -e POSTGRES_DB=brainid \
  -e POSTGRES_USER=brainid \
  -e POSTGRES_PASSWORD=brainid \
  -p 5432:5432 postgres:17-alpine

docker run -d --name brainid-redis -p 6379:6379 redis:7-alpine

docker run -d --name brainid-es \
  -e discovery.type=single-node \
  -e xpack.security.enabled=false \
  -e ES_JAVA_OPTS=-Xms512m -Xmx512m \
  -p 9200:9200 docker.elastic.co/elasticsearch/elasticsearch:9.5.6
```

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/brainid
export SPRING_DATASOURCE_USERNAME=brainid
export SPRING_DATASOURCE_PASSWORD=brainid
export BRAINID_AUTH_CLIENTS_PORTAL_SECRET=local-portal-secret
export BRAINID_AUTH_CLIENTS_MGT_SECRET=local-mgt-secret
export BRAINID_AUTH_PORTAL_CLIENT_SECRET=local-portal-secret
export BRAINID_AUTH_MGT_CLIENT_SECRET=local-mgt-secret
export BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990
export BRAINID_SERVER_PORTALPUBLICBASEURL=http://localhost:1989
export BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898
export BRAINID_SERVER_OPENAPIPUBLICBASEURL=http://localhost:1988
```

每个应用单独占用一个终端：

```bash
./gradlew :brainid-auth:bootRun
./gradlew :brainid-mgt:bootRun
./gradlew :brainid-portal:bootRun
./gradlew :brainid-open-api:bootRun
```

在 `brainid-web/` 下启动前端：

```bash
npm ci
npm run dev -w @brainid/auth     # http://localhost:4400
npm run dev -w @brainid/portal   # http://localhost:4200
npm run dev -w @brainid/mgt      # http://localhost:4300
```

源码运行时，初始管理员密码写入 `~/.brainid/secrets/initialAdminPassword`。也可以给管理端传
`-Dinitial.password.type=value -Dinitial.password.value=<password>` 指定固定初始密码。

## 配置

各应用使用标准 Spring Boot 配置，Compose 文件映射以下环境变量：

<details>
<summary>环境变量</summary>

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `POSTGRES_HOST` / `POSTGRES_PORT` / `POSTGRES_DB` | 必填 / `5432` / `brainid` | PostgreSQL 连接 |
| `POSTGRES_USER` / `POSTGRES_PASSWORD` | `brainid` / 必填 | PostgreSQL 账号 |
| `POSTGRES_PARAMS` | 空 | 追加 JDBC 参数，例如 `?sslmode=require` |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | 必填 / `6379` / 空 | Redis 连接 |
| `BRAINID_ELASTICSEARCH_URIS` | 必填 | Elasticsearch 地址 |
| `ELASTICSEARCH_USERNAME` / `ELASTICSEARCH_PASSWORD` | 空 | Elasticsearch 账号 |
| `BRAINID_PORTAL_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | 必填 | 对外域名 |
| `BRAINID_AUTH_CLIENTS_PORTAL_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | 必填 | 在认证服务注册的客户端密钥 |
| `BRAINID_AUTH_PORTAL_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | 必填 | 客户端使用的同一密钥 |
| `BRAINID_HTTP_ONLY` | `true` | 仅提供 HTTP；用于外部 TLS 终止场景 |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | 宿主机 TLS 端口，以及推导 HTTPS 地址与重定向时使用的端口 |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | 空 | 额外可信反向代理 CIDR（逗号分隔）；仅当请求来源属于本机回环或该列表时才按 `X-Forwarded-For` 从右向左解析客户端 IP。1Panel 等外层 TLS 代理部署需填写代理网段 |
| `AUTH_JAVA_OPTS` / `MGT_JAVA_OPTS` / `PORTAL_JAVA_OPTS` / `OPENAPI_JAVA_OPTS` | 空 | 各进程的 JVM 参数 |
| `TZ` | `Asia/Shanghai` | 容器时区 |

</details>

各进程会由域名与 TLS 模式推导自己的公网地址；对外地址与域名不一致时，通过
`BRAINID_SERVER_[AUTH|MGT|PORTAL|OPENAPI]PUBLICBASEURL` 覆盖。部署在外部 TLS 反向代理（如
1Panel）之后时，把实际连接容器的代理地址网段填入 `BRAINID_SERVER_TRUSTEDPROXYCIDRS`；应用会从
`X-Forwarded-For` 右侧跳过可信代理并取真实客户端 IP，用于登录限流、审计归属地与安全日志。
敏感信息只放在环境变量或密钥管理服务中，禁止提交到仓库。

Open API 访问令牌按应用授权：管理员在「应用 → 应用配置」中为应用选择允许的 Scope（用户、组织、
应用账号的读写）以及可管理的组织范围（含其子组织）；未配置权限的应用调用 Open API 会被拒绝，
已有应用升级后需要在控制台重新配置。邮件和短信投递失败会进入 30 秒延迟重试队列，最多重试 3 次，
仍失败则保留在死信队列并记录错误日志；会话撤销消息使用同样的重试上限。

## 构建与测试

```bash
./gradlew build                    # 编译、运行全部测试并校验已提交的 OpenAPI 契约
```

前端检查在 `brainid-web/` 下运行：

```bash
npm ci
npm run typecheck
npm test
npm run build:api-client
npm run version:check
```

应用版本以根目录 `VERSIONS` 为唯一来源。修改后，在 `brainid-web/` 下执行
`npm run version:sync` 更新全部 workspace 与生成的版本模块；CI 会通过
`npm run version:check` 拒绝版本漂移。

Playwright 冒烟套件需要完整栈：

```bash
npx playwright install chromium
npm run test:e2e
```

它默认连接 `http://localhost:1990` 的认证服务、`http://localhost:1989` 的门户与
`http://localhost:1898` 的管理端；可用 `BRAINID_E2E_AUTH_URL`、`BRAINID_E2E_PORTAL_URL`、
`BRAINID_E2E_MGT_URL` 覆盖，并通过 `BRAINID_E2E_ADMIN_PASSWORD` 与
`BRAINID_E2E_TARGET_PASSWORD` 指定强制改密前后的管理员密码。

每个应用都在自己的端口上暴露 `/actuator/health`、`/actuator/health/readiness`（就绪状态、
PostgreSQL、Redis、Elasticsearch）与 `/actuator/metrics`。容器健康检查探测 readiness，nginx
对 `/actuator/` 返回 404，使这些端点仅限内部访问。

## 参与贡献

修改代码前请阅读 [AGENTS.md](AGENTS.md) 与 [`.agents/rules`](.agents/rules)。Pull Request 以
rebase 或 squash 方式合入，保持 `main` 线性。

## 安全

请不要在公开 Issue 中报告安全漏洞。请私下联系仓库所有者，并提供复现步骤与受影响版本。禁止
提交凭据、令牌、私钥或生产数据。

## 许可证

Copyright (C) 2026 ParsonByte。

BrainID 是自由软件：你可以依据自由软件基金会发布的 GNU 通用公共许可证第 3 版（或你选择的
任何更新版本）的条款重新分发和 / 或修改它。

BrainID 分发时希望它有用，但不提供任何担保，甚至不提供适销性或特定用途适用性的默示担保。
详情见 [LICENSE](LICENSE) 中的 GNU 通用公共许可证原文；如有歧义，以英文原文为准。
