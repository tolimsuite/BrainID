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
组合在一起。业务应用通过 OIDC、JWT 或表单协议接入；管理员在同一个控制台里管理用户、组织、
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

四个应用是独立的 Spring Boot 部署单元，彼此不共享 HTTP 会话；SSO 由 auth 会话加 OIDC 重定向
完成。PostgreSQL 通过 Liquibase 迁移保存账号与应用数据，Redis 承载会话、缓存与协议状态，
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

镜像发布在阿里云容器镜像服务上，拉取前先登录一次。

```bash
docker login crpi-phd3cqbfis9wt0gb.cn-hongkong.personal.cr.aliyuncs.com
cp deploy/.env.example deploy/.env
# 填写四个域名、两个 OIDC 客户端密钥以及中间件连接信息
docker compose -f deploy/docker-compose.yml up -d
```

在 `deploy/.env` 中把 `BRAINID_VERSION` 设为任意已发布的 tag。若要在本地构建镜像，先执行
`docker build -t crpi-phd3cqbfis9wt0gb.cn-hongkong.personal.cr.aliyuncs.com/tolim/brainid:<version> .`。

`deploy/docker-compose.yml` 只运行应用容器，中间件由外部提供。应用容器会加入中间件容器所在的
外部 Docker 网络 `1panel-network`，从而可用容器名解析中间件。把 `fullchain.pem` 与
`privkey.pem` 放入 `deploy/certs/` 以启用 TLS；若由外部代理终止 TLS，请设置
`BRAINID_HTTP_ONLY=true`，此时容器发布在宿主机 `18080`（`ports: "18080:8080"`），
四个域名反代到该端口，并把四个 `BRAINID_SERVER_*PUBLICBASEURL` 变量显式设为 https 地址
（默认会推导成 http://，导致 OIDC redirect 校验失败）。

| 服务 | 地址 |
| --- | --- |
| 用户门户 | `https://<BRAINID_PORTAL_DOMAIN>`（反代到宿主机 `18080`） |
| 管理控制台 | `https://<BRAINID_MGT_DOMAIN>` |
| 认证服务 | `https://<BRAINID_AUTH_DOMAIN>` |
| Open API | `https://<BRAINID_OPENAPI_DOMAIN>` |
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
| `BRAINID_HTTP_ONLY` | `false` | 仅提供 HTTP；用于外部 TLS 终止场景 |
| `AUTH_JAVA_OPTS` / `MGT_JAVA_OPTS` / `PORTAL_JAVA_OPTS` / `OPENAPI_JAVA_OPTS` | 空 | 各进程的 JVM 参数 |
| `TZ` | `Asia/Shanghai` | 容器时区 |

</details>

各进程会由域名与 TLS 模式推导自己的公网地址；对外地址与域名不一致时，通过
`BRAINID_SERVER_[AUTH|MGT|PORTAL|OPENAPI]PUBLICBASEURL` 覆盖。敏感信息只放在环境变量或密钥
管理服务中，禁止提交到仓库。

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
```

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
