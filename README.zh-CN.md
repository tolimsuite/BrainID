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
  <img alt="Rust 2024" src="https://img.shields.io/badge/Rust-2024-DEA584.svg">
  <img alt="axum 0.8" src="https://img.shields.io/badge/axum-0.8-000000.svg">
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

它将 OpenID Connect 提供方与登录服务、用户中心（UC）、管理控制台、面向业务系统的 Open API
组合在一起。业务应用通过 OIDC、JWT、表单、CAS 或 SAML 协议接入；管理员在同一个控制台里管理用户、组织、
用户组、应用、身份源、会话与审计记录。

后端使用 Rust 实现，是唯一实现：原 Java 后端已移除。仓库根目录的 Cargo workspace 包含四个应用
（`apps/`）及其共享库（`crates/`），前端位于 Bun workspace `brainid-web/`。

## 核心能力

- **单点登录。** auth 服务的统一会话加 OIDC 重定向，让用户中心、管理端与业务应用共享登录态；
  登出通过 RP-initiated 与 back-channel logout 传播。
- **完整的登录链路。** 密码、邮箱 / 短信 OTP、钉钉、飞书与身份绑定使用同一条登录链和同一套
  风控策略。
- **账号与应用管理。** 用户、组织树、用户组、应用与应用分组、应用凭证与访问策略共用一套模型。
- **身份源同步。** 从钉钉、飞书拉取部门与用户，并按来源、身份源与外部标识对账落库。
- **安全与审计。** 密码策略、登录锁定、会话监控、IP 归属地、敏感操作审计与登录分析均为内置能力。

## 架构

<p align="center">
  <img src="assets/brainid-architecture.zh-CN.svg" alt="BrainID 系统架构" width="100%">
</p>

后端是 Rust Cargo workspace：四个基于 Tokio 的 [axum](https://github.com/tokio-rs/axum) 应用
（`apps/brainid-auth`、`apps/brainid-uc`、`apps/brainid-mgt`、`apps/brainid-open-api`）与 `crates/`
下的共享库（support、communal、core、protocol、authentication、application、identity source、audit、
messaging 与 synchronizer）。四个应用在共享父域 Cookie `__Secure-Session-Cookie-44wiygwj` 中各自保存会话 ID
槽位（默认 host-only，设置 `BRAINID_SESSION_COOKIE_DOMAIN` 后为 `.slainc.cn`），SSO 由 auth 会话加
OIDC 重定向完成。PostgreSQL 使用由 `rust/db/schema.sql` 初始化的表结构保存账号与应用数据，Redis 承载会话、缓存与
协议状态，Elasticsearch 索引审计事件，RabbitMQ 负责配置刷新、会话撤销与邮件 / 短信投递。部署镜像
由 supervisord 托管四个 Rust 二进制与 nginx。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `apps/brainid-auth/` | 登录服务与 OIDC Provider，包含登录 SPA |
| `apps/brainid-uc/` | 用户中心（UC）；OIDC Client；Form、JWT、CAS 与 SAML 协议端点 |
| `apps/brainid-mgt/` | 管理控制台 API；OIDC Client |
| `apps/brainid-open-api/` | 面向业务系统的 Open API |
| `crates/` | 共享 Rust 库：`brainid-support`、`brainid-communal`、`brainid-core`、`brainid-rabbitmq`、`brainid-audit`、`brainid-synchronizer`，以及 `brainid-application`、`brainid-authentication`、`brainid-identity-source`、`brainid-protocol` 四个 crate 分组 |
| `brainid-web/` | Bun workspaces：`apps/auth`、`apps/uc`、`apps/mgt`、共享包与 Playwright E2E 套件 |
| `deploy/` | Compose 文件、nginx 模板、supervisord 与运行脚本 |
| `rust/` | Rust workspace 说明、部署指南与已记录的验证证据 |
| `api-docs/` | 已提交的 OpenAPI 契约（`openapi/v3_0/apis_api_<version>.json`） |

## 快速开始

### 使用 Docker Compose 启动完整服务

环境要求：Docker 与 Compose，以及可访问的 PostgreSQL、Redis、RabbitMQ、Elasticsearch。

镜像发布在腾讯云容器镜像服务上，支持 `linux/amd64` 与 `linux/arm64`，拉取前先登录一次。

```bash
docker login ccr.ccs.tencentyun.com
docker compose -f deploy/docker-compose.yml up -d
```

`deploy/docker-compose.yml` 是通用部署栈：只运行应用容器，中间件由外部提供。默认把
PostgreSQL（`SPRING_DATASOURCE_URL` 默认 `jdbc:postgresql://host.docker.internal:5432/brainid`，
Rust 应用同时接受 JDBC 写法与普通 `postgres://` URL）、Redis
（`host.docker.internal:6379`）、RabbitMQ（`host.docker.internal:5672`）与 Elasticsearch
（`http://host.docker.internal:9200`）解析到宿主机；中间件在别处时，用 `SPRING_DATASOURCE_*`、
`SPRING_DATA_REDIS_*`、`SPRING_RABBITMQ_*` 与 `BRAINID_ELASTICSEARCH_URIS` 指向实际地址。应用发布在宿主机 `8080`（HTTP）与
`BRAINID_HTTPS_PUBLIC_PORT`（TLS，默认 `8443`，映射容器 `8443`），默认以纯 HTTP 模式运行在
`*.localhost` 域名上，中间件就绪后直接访问 `http://uc.localhost:8080` 即可（浏览器会把 `*.localhost`
解析到本机；若你的环境不支持，请自行添加 hosts 记录）。所有配置都是带默认值的环境变量，覆盖项放在
compose 文件旁的 `deploy/.env`，并通过 `--env-file deploy/.env` 传入（或在 `deploy/` 下运行 Compose）——
中间件连接配置、域名（`BRAINID_*_DOMAIN`）、OIDC 客户端密钥
（`BRAINID_AUTH_*_SECRET`、`BRAINID_AUTH_CLIENTS_*_SECRET`）、端口（`BRAINID_HTTP_PORT`、
`BRAINID_HTTPS_PUBLIC_PORT`）与公开地址（`BRAINID_SERVER_*PUBLICBASEURL`）。

全新的 PostgreSQL 数据库在应用启动前需要先创建 BrainID 表结构与基础数据。Rust 应用本身不执行数据库
迁移：设置好 `SPRING_DATASOURCE_*`（需要 `psql`，无 `psql` 时回退到 Docker 化 `postgres:17-alpine` 客户端；
创建管理员或 AES 密钥时需要 Node.js 24.7+）以及 `BRAINID_BOOTSTRAP_ADMIN_PASSWORD`
（基线管理员 `parsonbyte` 的密码）后执行 `bash rust/scripts/bootstrap-db.sh`。脚本在表结构不存在时
应用 `rust/db/schema.sql`，通过 `rust/db/seed.sql` 写入基础数据；脚本是幂等的，不会覆盖已有管理员。
新数据库会生成随机的 `security.aes_secret`（可用 `BRAINID_BOOTSTRAP_AES_SECRET` 覆盖），已有密钥
不会被覆盖。完整步骤见 [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md)。

启用 TLS 时，把 `fullchain.pem` 与 `privkey.pem` 放入 `deploy/certs/`，将四个域名解析到
宿主机，设置 `BRAINID_HTTP_ONLY=false`，把 `BRAINID_HTTPS_PUBLIC_PORT` 设为外部可访问的 TLS
端口（默认 `8443`），把公开地址改为对应的 `https://` 地址（非 `443` 时包含该端口），把
`BRAINID_SESSION_COOKIE_DOMAIN` 设为四端共享的父域（如 `.example.com`）。若需要跨站 POST 携带会话
Cookie，再设置 `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=none`。
若要在本地构建其他 tag 的镜像，先执行
`docker build -t ccr.ccs.tencentyun.com/tolim/brainid:<version> .`，
并把 `BRAINID_VERSION` 设为该 tag。本地快速构建可执行 `bash rust/scripts/build-rust-deploy.sh` 生成
`brainid-rust:local`，再通过覆盖文件 `docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d` 启动。HTTP 监听会按 `BRAINID_HTTPS_PUBLIC_PORT` 重定向到
HTTPS；上游代理使用默认 `443` 端口发布 HTTPS 时，把它设为 `443` 即可让重定向省略端口。

`deploy/docker-compose-1panel.yml` 是私有 1Panel 部署：同样只运行应用容器，加入外部
`1panel-network` 网络以容器名解析中间件，发布宿主机 `18080` 端口，不在文件中内联凭据。
先把 `deploy/.env.example` 复制为 `deploy/.env` 并替换所有占位值，再执行
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`。该 env
文件必须定义 `SPRING_DATASOURCE_PASSWORD`、`SPRING_DATA_REDIS_PASSWORD`、
`SPRING_RABBITMQ_PASSWORD`、`SPRING_ELASTICSEARCH_PASSWORD`、
`BRAINID_AUTH_CLIENTS_UC_SECRET`、`BRAINID_AUTH_CLIENTS_MGT_SECRET`、
`BRAINID_AUTH_UC_CLIENT_SECRET` 与 `BRAINID_AUTH_MGT_CLIENT_SECRET`。这七个凭据都曾出现在仓库历史中；
从本版本部署前必须全部轮换，此外还必须替换 RabbitMQ 的新凭据。1Panel 位于外部 TLS 反向代理之后，
必须把实际连接容器的代理网段（如 `172.18.0.0/16`）填入 `BRAINID_SERVER_TRUSTEDPROXYCIDRS`；
compose 会在该变量为空时拒绝启动，否则应用只能解析到代理 IP，按 IP 的登录/OTP 限流会被共享。
私有部署默认在 `1panel-network` 上通过 `rabbitmq-brainid` 访问 RabbitMQ；容器名不同时覆盖
`SPRING_RABBITMQ_HOST`。

### RabbitMQ 消息

四个进程都通过 `brainid-rabbitmq` crate（`lapin` AMQP 客户端）接入 RabbitMQ：配置刷新请求广播到每个实例，
auth 会话销毁时发布会话撤销事件以便客户端应用丢弃本地会话，邮件与短信投递从持久化工作队列消费，
队列带 10 分钟消息 TTL、重试队列与死信队列；投递失败与会话撤销最多每隔 30 秒重试一次，共 3 次。
OIDC 客户端仍使用 OIDC back-channel logout。邮件 / 短信投递与会话撤销需要 broker；未配置任何
`SPRING_RABBITMQ_*` 时应用不启动消费者、也不尝试连接（适用于本地单进程运行）。

| 服务 | 地址 |
| --- | --- |
| 用户中心（UC） | `http://uc.localhost:8080` |
| 管理控制台 | `http://mgt.localhost:8080` |
| 认证服务 | `http://sso.localhost:8080` |
| Open API | `http://openapi.localhost:8080` |
| 健康检查 | 各域名下的 `GET /healthz` |

基线管理员账号是 `parsonbyte`，由数据库引导脚本使用 `BRAINID_BOOTSTRAP_ADMIN_PASSWORD`（或回退的
`BRAINID_E2E_ADMIN_PASSWORD`）创建。已有数据库保留当前管理员；Rust 应用没有首启随机密码生成器。
详见 [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md)。

### 从源码运行

环境要求：`rust-toolchain.toml` 指定的 Rust 工具链（stable，含 `rustfmt` 与 `clippy`）、Node.js 24、
Bun 1.5.0，以及可访问的 PostgreSQL、Redis。邮件 / 短信投递、会话撤销与审计查询还需要 RabbitMQ 与
Elasticsearch。

```bash
docker run -d --name brainid-pgsql \
  -e POSTGRES_DB=brainid \
  -e POSTGRES_USER=brainid \
  -e POSTGRES_PASSWORD=brainid \
  -p 5432:5432 postgres:17-alpine

docker run -d --name brainid-redis -p 6379:6379 redis:7-alpine

docker run -d --name brainid-rabbitmq \
  -e RABBITMQ_DEFAULT_USER=brainid \
  -e RABBITMQ_DEFAULT_PASS=brainid \
  -p 5672:5672 rabbitmq:3.13-alpine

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
export SPRING_DATA_REDIS_HOST=localhost
export SPRING_DATA_REDIS_PORT=6379
export SPRING_DATA_REDIS_DATABASE=9
export SPRING_RABBITMQ_HOST=localhost
export SPRING_RABBITMQ_USERNAME=brainid
export SPRING_RABBITMQ_PASSWORD=brainid
export BRAINID_ELASTICSEARCH_URIS=http://localhost:9200
export BRAINID_AUTH_CLIENTS_UC_SECRET=local-uc-secret
export BRAINID_AUTH_CLIENTS_MGT_SECRET=local-mgt-secret
export BRAINID_AUTH_UC_CLIENT_SECRET=local-uc-secret
export BRAINID_AUTH_MGT_CLIENT_SECRET=local-mgt-secret
export BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990
export BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989
export BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898
export BRAINID_SERVER_OPENAPIPUBLICBASEURL=http://localhost:1988
```

设置 `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` 并执行 `bash rust/scripts/bootstrap-db.sh` 准备好数据库（见 [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md)），然后每个应用单独占用一个终端：

```bash
PORT=1990 cargo run -p brainid-auth
PORT=1898 cargo run -p brainid-mgt
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

在 `brainid-web/` 下安装依赖并启动前端（Bun 管理依赖与脚本，Umi 仍运行在 Node.js 上）：

```bash
bun install --frozen-lockfile
bun run --filter @brainid/auth dev     # http://localhost:4400
bun run --filter @brainid/uc dev       # http://localhost:4200
bun run --filter @brainid/mgt dev      # http://localhost:4300
```

## 配置

Rust 应用直接读取环境变量，并保留既有配置的 Spring 风格变量名（例如 `SPRING_DATASOURCE_URL`、
`SPRING_DATA_REDIS_*` 与 `SPRING_RABBITMQ_*`）。Compose 文件映射以下运行时变量；
标记为仅引导的变量只由 `rust/scripts/bootstrap-db.sh` 使用。

<details>
<summary>环境变量</summary>

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `TZ` | `Asia/Shanghai` | 容器时区 |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://host.docker.internal:5432/brainid` | PostgreSQL 地址；支持 `jdbc:postgresql://` 或普通 `postgres://` URL |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | `brainid` / `brainid` | PostgreSQL 账号 |
| `SPRING_DATA_REDIS_HOST` / `SPRING_DATA_REDIS_PORT` / `SPRING_DATA_REDIS_PASSWORD` | `host.docker.internal` / `6379` / 空 | Redis 连接 |
| `SPRING_DATA_REDIS_DATABASE` | `9` | Redis 数据库编号 |
| `SPRING_RABBITMQ_HOST` / `SPRING_RABBITMQ_PORT` | `host.docker.internal` / `5672` | RabbitMQ broker |
| `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD` | `brainid` / `brainid` | RabbitMQ 账号 |
| `BRAINID_ELASTICSEARCH_URIS` | `http://host.docker.internal:9200` | Elasticsearch 地址 |
| `SPRING_ELASTICSEARCH_USERNAME` / `SPRING_ELASTICSEARCH_PASSWORD` | 空 | Compose 为兼容保留；Rust Elasticsearch 客户端目前只读取 `BRAINID_ELASTICSEARCH_URIS`（不支持 basic auth） |
| `BRAINID_UC_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | `*.localhost` | 对外域名 |
| `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | 必填 | 在认证服务注册的客户端密钥 |
| `BRAINID_AUTH_UC_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | 必填 | 客户端使用的同一密钥 |
| `BRAINID_HTTP_ONLY` | `true` | 仅提供 HTTP；用于外部 TLS 终止场景 |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | 宿主机 TLS 端口，以及推导 HTTPS 地址与重定向时使用的端口 |
| `BRAINID_SESSION_COOKIE_DOMAIN` | 空 | 四个应用共享的父域（为空时 host-only） |
| `BRAINID_AUTH_REMEMBER_ME_KEY` | 空 | 可选的 remember-me token 固定签名密钥；为空时每次启动随机生成 |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | 空 | 额外可信反向代理 CIDR（逗号分隔）；仅当请求来源属于本机回环或该列表时才按 `X-Forwarded-For` 从右向左解析客户端 IP。1Panel 等外层 TLS 代理部署需填写代理网段 |
| `SERVER_SERVLET_SESSION_COOKIE_SECURE` | `true` | 为会话 Cookie 添加 `Secure` |
| `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE` | `lax` | 会话 Cookie 的 `SameSite` 模式 |
| `RUST_LOG` | `info` | 应用日志的 `tracing` 过滤级别 |
| `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` | 新建管理员时必填 | 仅引导：初始 `parsonbyte` 管理员密码；`BRAINID_E2E_ADMIN_PASSWORD` 可作为回退 |
| `BRAINID_BOOTSTRAP_AES_SECRET` | 空（随机生成） | 仅引导：可选的 base64 编码 32 字节初始 `security.aes_secret`；为空时随机生成 |

</details>

各进程通过 `deploy/scripts/run-rust.sh` 由域名与 TLS 模式推导自己的公网地址；对外地址与域名不一致时，
通过 `BRAINID_SERVER_[AUTH|MGT|UC|OPENAPI]PUBLICBASEURL` 覆盖。部署在外部 TLS 反向代理（如
1Panel）之后时，把实际连接容器的代理地址网段填入 `BRAINID_SERVER_TRUSTEDPROXYCIDRS`；应用会从
`X-Forwarded-For` 右侧跳过可信代理并取真实客户端 IP，用于登录限流、审计归属地与安全日志。
敏感信息只放在环境变量或密钥管理服务中，禁止提交到仓库。

可选调优：`BRAINID_SECURITY_RATELIMITLOGIN`、`BRAINID_SECURITY_RATELIMITOTPSEND` 与
`BRAINID_SECURITY_RATELIMITOTPVERIFY`（默认每分钟 20 次登录、5 次 OTP 发送、30 次 OTP 校验）；
`BRAINID_SCHEDULER_ENABLED`（默认启用）与仅用于 E2E 的 `BRAINID_SCHEDULER_CRON_OVERRIDE`；
`BRAINID_MESSAGE_MAIL_MAX_ATTEMPTS`、`BRAINID_MESSAGE_MAIL_RETRY_BACKOFF_MILLIS` 与
`BRAINID_MESSAGE_MAIL_SEND_INTERVAL_MILLIS`。

Open API 访问令牌按应用授权：管理员在「应用 → 应用配置」中为应用选择允许的 Scope（用户、组织、
应用账号的读写）以及可管理的组织范围（含其子组织）；未配置权限的应用调用 Open API 会被拒绝，
已有应用升级后需要在控制台重新配置。邮件和短信投递失败会进入 30 秒延迟重试队列，最多重试 3 次，
仍失败则保留在死信队列并记录错误日志；会话撤销消息使用同样的重试上限。

## 构建与测试

```bash
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
cargo build --workspace
bash rust/scripts/verify-all.sh   # 格式、clippy、workspace 测试与已记录的 HTTP replay
```

`rust/scripts/verify-all.sh` 会先执行格式、lint 与单元测试检查，再借助 `rust-anything` 和本地
PostgreSQL/Redis/RabbitMQ/Elasticsearch 对四个 Rust 二进制回放已记录的 HTTP 套件（314 个用例：auth、
UC、管理端与 Open API）。测试夹具与各组证据见 [rust/README.md](rust/README.md)。

前端检查在 `brainid-web/` 下运行（Umi、Vitest 和 Playwright 仍由 Node.js 执行）：

```bash
bun install --frozen-lockfile
bun run typecheck
bun run test
bun run build:api-client
bun run version:check
```

`@brainid/api-client` 通过 `bun run openapi:generate` 由已提交的 OpenAPI 契约生成（工具 `openapi-generator-cli`
需要 Java 25）；生成结果与契约不一致时 CI 会失败。

应用版本以根目录 `VERSIONS` 为唯一来源，根 `Cargo.toml` 的 `[workspace.package].version` 与之保持一致，
Docker 镜像 tag 与 OpenAPI 文档文件名都由它推导。修改后需要同步更新 Cargo workspace 版本，并在 `brainid-web/` 下执行
`bun run version:sync` 更新全部 workspace 版本与生成的版本模块；CI 会通过 `bun run version:check`
拒绝版本漂移。

Playwright 冒烟套件需要完整栈：

```bash
cd brainid-web
bunx playwright install chromium        # 或使用已安装的浏览器：BRAINID_E2E_BROWSER_CHANNEL=chrome
bun run test:e2e
```

它默认连接 `http://localhost:1990` 的认证服务、`http://localhost:1989` 的用户中心与
`http://localhost:1898` 的管理端；可用 `BRAINID_E2E_AUTH_URL`、`BRAINID_E2E_UC_URL`、
`BRAINID_E2E_MGT_URL` 覆盖，并通过 `BRAINID_E2E_ADMIN_PASSWORD` 与
`BRAINID_E2E_TARGET_PASSWORD` 指定强制改密前后的管理员密码。

每个应用都在自己的端口上暴露 `/actuator/health`、`/actuator/health/readiness` 与
`/actuator/health/liveness`。容器健康检查探测 readiness，nginx 对 `/actuator/` 返回 404，使这些端点
仅限内部访问。Rust 后端不提供原 Java 版本的 actuator metrics 端点。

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
