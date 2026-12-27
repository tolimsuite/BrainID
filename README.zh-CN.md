<p align="center">
  <img src="web/apps/auth/public/ui-assets/BrainID.svg" alt="BrainID" width="88" height="88">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>一个身份，贯通所有系统。</strong>
</p>

<p align="center">
  自建企业统一身份认证、账号管理与单点登录平台。<br>
  四个 Rust 服务与三个 React 前端，组成一个身份平台。
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Rust 1.95" src="https://img.shields.io/badge/Rust-1.95-DEA584.svg">
  <img alt="axum 0.8" src="https://img.shields.io/badge/axum-0.8-000000.svg">
  <img alt="PostgreSQL 17" src="https://img.shields.io/badge/PostgreSQL-17-4169E1.svg">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB.svg">
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.zh-CN.md"><strong>简体中文</strong></a>
</p>

<p align="center">
  <a href="#快速开始">快速开始</a> ·
  <a href="#架构">架构</a> ·
  <a href="#构建与验证">构建与验证</a> ·
  <a href="AGENTS.md">参与贡献</a> ·
  <a href="#安全">安全</a> ·
  <a href="#许可证">许可证</a>
</p>

## 平台简介

BrainID 是面向企业内部系统与业务应用的自建身份与访问管理平台。后端唯一实现为 Rust：
根目录的 Cargo workspace 包含四个基于 axum 与 Tokio 的服务、共享的协议与领域 crate，
以及由 Liquibase 管理的 PostgreSQL 表结构。

- **单点登录与统一退出。** auth 服务是唯一的协议提供方并负责完整登录链路；用户中心（UC）、
  管理控制台与所有业务应用都是普通应用记录，通过 app-scoped OIDC（`/connect/{appCode}/...`）
  完成 SSO。唯一登出入口是 `/connect/logout`：一次退出撤销该账号全部会话，并向所有参与应用
  发送签名退出通知（HTTP POST + RabbitMQ `brainid.logout.notification`）。
- **登录与多因素验证。** 密码、邮箱验证码、短信验证码、钉钉、飞书与身份绑定共享同一条
  登录链和风控；管理员可启用 TOTP、短信或邮箱作为二次认证方式。
- **认证策略。** 可按用户、用户组、组织机构、时间范围与省级登录区域配置策略，决定允许或
  拒绝登录，并可要求二次认证。
- **账号与应用管理。** 在同一个控制台管理用户、组织树、用户组、应用、应用分组、凭证、
  Scope 与权限。
- **身份源同步。** 从钉钉、飞书拉取部门与用户，并按来源、身份源与外部标识对账落库。
- **协议托管。** 除 OIDC 外，还托管 SAML、CAS、JWT 与表单类应用协议，全部收敛在
  `/connect/{appCode}/...` 统一命名空间。业务系统统一登录入口为 `/connect/{appCode}/login`，
  唯一登出入口为 `/connect/logout`；每个应用必须配置退出通知 URL 才能启用和登录。
- **业务系统 Open API。** 开放用户、组织、用户组、应用、认证与身份源、会话、审计统计、
  系统设置、存储，以及 Webhook 事件订阅、SCIM 2.0 增量同步和批量导出能力；管理接口按显式
  scope 授权，用户自助接口使用 auth introspection 校验的用户 OIDC 访问令牌，详见
  [Open API 能力说明](docs/open-api.md)。
- **安全与审计。** 内置密码策略、登录锁定、按 IP 与账号的限流、会话监控、IP 归属地、
  敏感操作审计与登录分析。

## 架构

<p align="center">
  <img src="assets/brainid-architecture.zh-CN.svg" alt="BrainID 系统架构" width="100%">
</p>

仓库根目录是 Rust workspace，四个应用运行在 [axum](https://github.com/tokio-rs/axum) 与 Tokio 上：

- `apps/brainid-auth` —— 登录服务、OIDC Provider 与登录 SPA；
- `apps/brainid-uc` —— 用户中心（UC），普通 OIDC Client；
- `apps/brainid-mgt` —— 管理控制台 API 与 OIDC Client；
- `apps/brainid-open-api` —— 面向业务系统的 Open API。

`crates/` 下的共享库覆盖通用 HTTP、安全与会话、存储、审计、应用协议、身份源、消息与同步。
PostgreSQL 使用 `migrations/` 中由 Liquibase 管理的表结构保存账号与配置数据；Redis 承载
会话、缓存与协议状态；Elasticsearch 索引审计事件；RabbitMQ 负责配置刷新、会话撤销、
邮件 / 短信投递与退出通知广播。部署镜像由 supervisord 托管四个 Rust 二进制与 nginx。

`web/` 中的前端是 React 19 与 Ant Design 的 Bun workspace：登录 SPA（`@brainid/auth`）、
用户中心（`@brainid/uc`）、管理控制台（`@brainid/mgt`），以及共享 UI、国际化、认证与
已提交的 API 客户端包。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `apps/` | Rust 应用：`brainid-auth`、`brainid-uc`、`brainid-mgt`、`brainid-open-api` |
| `crates/` | 共享 Rust crate（core、communal、support、protocol、authentication、application、identity source、audit、messaging、synchronizer） |
| `web/` | Bun workspace：React SPA、共享包与 Playwright E2E 套件 |
| `config/` | 启动时加载的默认运行配置 |
| `migrations/` | PostgreSQL 的 Liquibase changelog |
| `scripts/` | 数据库迁移、验证、E2E 与维护脚本 |
| `deploy/` | Compose 文件、nginx 模板、supervisord、运行脚本与 `.env.example` |
| `api-docs/` | 已提交的 OpenAPI 契约，位于 `openapi/v3_0/` |

## 快速开始

环境要求：Docker 与 Compose v2，以及可访问的 PostgreSQL 17、Redis 7、RabbitMQ 3.13 和
Elasticsearch 9.5。镜像发布支持 `linux/amd64` 与 `linux/arm64`。

### 1. 数据库表结构

四个 BrainID 服务启动时都会通过内置的 Rust 迁移器自动应用尚未执行的 PostgreSQL 迁移，
不需要手动运行 Liquibase。迁移器读取 `migrations/` 中相同的 Liquibase changelog，并沿用
已有的 `brainid_changelog_table` 历史记录，所以现有部署会原地升级，新数据库也会自动创建
完整表结构。

可选的 `scripts/bootstrap-db.sh` 仍然可以在仓库根目录提前应用同样的 changelog（优先使用
`liquibase` 命令行，否则使用固定 digest 的 `liquibase/liquibase` Docker 镜像）；脚本会在
使用前按固定的 SHA-256 校验 PostgreSQL JDBC 驱动。脚本与启动迁移器使用
`brainid_changelog_lock_table` 中的同一把锁，因此不会并发应用迁移。脚本可重复执行，CI 在
全新的数据库上仍会使用它。

首次启动时，`brainid-mgt` 会自动初始化基线数据：根组织、三个默认应用分组、默认 GeoIP
设置、`security.aes_secret` 与 `parsonbyte` 管理员。初始密码随机生成并写入容器内的
`/data/.brainid/secrets/initialAdminPassword`；如需使用固定初始密码，请在启动前设置
`BRAINID_INITIAL_PASSWORD_TYPE=value` 与 `BRAINID_INITIAL_PASSWORD_VALUE`。

### 2. 启动 Docker 服务

通用 Compose 文件不再提供回退密钥，缺少必填值时不会启动。复制示例环境文件并填写所有空白的密钥值；
至少需要设置 `BRAINID_DATASOURCE_PASSWORD`、`BRAINID_RABBITMQ_PASSWORD`、
`BRAINID_AUTH_CLIENTS_UC_SECRET`、`BRAINID_AUTH_CLIENTS_MGT_SECRET`、
`BRAINID_AUTH_UC_CLIENT_SECRET` 与 `BRAINID_AUTH_MGT_CLIENT_SECRET`。客户端自身密钥必须与 auth
服务上登记的值一致。

```bash
docker login ccr.ccs.tencentyun.com
cp deploy/.env.example deploy/.env
docker compose -f deploy/docker-compose.yml up -d
```

`deploy/docker-compose.yml` 只运行 BrainID 容器，中间件由 Docker 宿主机提供。默认把
PostgreSQL、Redis、RabbitMQ 与 Elasticsearch 指向 `host.docker.internal`。Compose 会读取与
文件同级的 `deploy/.env`；从其他目录调用时请传入 `--env-file deploy/.env`。其他设置也可在
该文件中覆盖。默认 HTTP 访问地址如下：

| 服务 | 地址 |
| --- | --- |
| 认证 / SSO | `http://sso.localhost:8080` |
| 用户中心 | `http://uc.localhost:8080` |
| 管理控制台 | `http://mgt.localhost:8080` |
| Open API | `http://openapi.localhost:8080` |
| 容器健康检查 | 各域名的 `GET /healthz` |

浏览器会把 `*.localhost` 解析到本机；如不支持请自行添加 hosts 记录。通用 compose 文件
默认在 `8080` 端口提供纯 HTTP 服务。启用 TLS 时，把 `fullchain.pem` 与 `privkey.pem` 放入
`deploy/certs/`，设置 `BRAINID_HTTP_ONLY=false`，并将公开 base URL 改为 `https://` 地址。
1Panel compose 文件是位于外部 TLS 反向代理之后的私有部署：复制 `deploy/.env.example` 为
`deploy/.env`、填写所有空白的密钥值、设置 `BRAINID_SERVER_TRUSTEDPROXYCIDRS`，然后运行
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`。任何曾出现在
旧公开版本中的凭证都应轮换。

### 从 0.1.9 升级

0.1.10 不再消费 RabbitMQ 共享队列 `brainid.config.refresh`、`brainid.session.revoked` 与旧重试队列
`brainid.config.refresh.retry`，改用每实例独立的持久广播队列与
`brainid.config.refresh.retry.broadcast`。旧队列仍绑定在 `brainid.events` 上，升级后会继续堆积
消息。不要在滚动升级期间删除它们：0.1.9 实例仍在消费，其重试也仍使用旧重试队列。

等所有 0.1.9 实例停止且不再需要回退到 0.1.9 后，在代码检出目录使用与应用相同的
`BRAINID_RABBITMQ_*` 配置运行清理示例。默认是只读检查，不会改动任何队列：

```bash
cargo run -p brainid-rabbitmq --example prune_legacy_queues
```

报告通过被动 `queue_declare` 列出每个旧队列的 `messages` 与 `consumers`。确认后再删除无消费者
的队列：

```bash
cargo run -p brainid-rabbitmq --example prune_legacy_queues -- --apply
```

命令会跳过仍报告有消费者的队列。对零消费者队列，它调用 RabbitMQ `queue.delete` 并设置
`if_unused=true`，因此检查之后才接入的消费者仍会阻止删除。删除旧队列会丢弃其中的存量消息，
不存在的队列会被忽略。执行 `--apply` 时，若有队列因消费者被保留，或 AMQP 操作失败，命令以
非零状态退出。成功后重新运行只读检查，三个旧队列都应显示 `absent`。该工具只处理这三个旧队列，
不会删除 0.1.10 的每实例队列、死信队列和 `brainid.config.refresh.retry.broadcast`；应用启动时
也不会自动执行该清理。

### 从源码运行

环境要求：Rust 1.95（edition 2024）、Node.js 24、Bun 1.5.0，以及可访问的 PostgreSQL 与
Redis。邮件 / 短信投递、会话撤销与审计查询需要 RabbitMQ 与 Elasticsearch。本地开发可用
[deploy/docker-compose.local.yml](deploy/docker-compose.local.yml) 启动一套仅绑定 `127.0.0.1` 的
中间件（PostgreSQL、Redis、RabbitMQ 与 Elasticsearch）：

```bash
docker compose -f deploy/docker-compose.local.yml up -d
```

其凭证与下方环境变量一致。停止：`docker compose -f deploy/docker-compose.local.yml down`
（加 `-v` 同时删除数据卷）。生产部署请使用外部 PostgreSQL、Redis、RabbitMQ 与 Elasticsearch。

```bash
export BRAINID_DATASOURCE_URL=jdbc:postgresql://localhost:5432/brainid
export BRAINID_DATASOURCE_USERNAME=brainid
export BRAINID_DATASOURCE_PASSWORD=brainid
export BRAINID_REDIS_HOST=localhost
export BRAINID_REDIS_PORT=6379
export BRAINID_REDIS_DATABASE=9
export BRAINID_RABBITMQ_HOST=localhost
export BRAINID_RABBITMQ_USERNAME=brainid
export BRAINID_RABBITMQ_PASSWORD=brainid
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

执行一次 `bash scripts/bootstrap-db.sh` 应用表结构迁移，然后在各自终端启动应用。请先启动
管理端：其启动初始化器会创建根组织、默认应用分组、默认设置与 `parsonbyte` 管理员，并将随机
生成的密码写入 `~/.brainid/secrets/initialAdminPassword`。如需固定初始密码，请在启动
`brainid-mgt` 前设置 `BRAINID_INITIAL_PASSWORD_TYPE=value` 与
`BRAINID_INITIAL_PASSWORD_VALUE`。

```bash
PORT=1898 cargo run -p brainid-mgt
PORT=1990 cargo run -p brainid-auth
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

前端在 `web/` 安装依赖并启动开发服务器：

```bash
cd web
bun install --frozen-lockfile
bun run --filter @brainid/auth dev     # http://localhost:4400
bun run --filter @brainid/uc dev       # http://localhost:4200
bun run --filter @brainid/mgt dev      # http://localhost:4300
```

## 配置

所有 BrainID 专属设置都是带 `BRAINID_` 前缀的环境变量，标准运行时变量 `RUST_LOG` 与 `TZ`
同样生效。每个服务启动时会先加载 `config/default.toml` 中的默认值（可用 `BRAINID_CONFIG_FILE`
指定其他路径），同名环境变量优先于文件里的 `[env]` 项。Compose 文件会传递下表设置；
`deploy/.env.example` 列出完整配置。

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `BRAINID_DATASOURCE_URL` | `jdbc:postgresql://host.docker.internal:5432/brainid` | PostgreSQL URL，接受 `jdbc:postgresql://` 或 `postgres://` |
| `BRAINID_DATASOURCE_USERNAME` / `BRAINID_DATASOURCE_PASSWORD` | `brainid` / 必填 | PostgreSQL 凭证 |
| `BRAINID_REDIS_HOST` / `BRAINID_REDIS_PORT` / `BRAINID_REDIS_PASSWORD` | `host.docker.internal` / `6379` / 空 | Redis 连接 |
| `BRAINID_REDIS_DATABASE` | `9` | Redis 数据库编号 |
| `BRAINID_RABBITMQ_HOST` / `BRAINID_RABBITMQ_PORT` | `host.docker.internal` / `5672` | RabbitMQ 代理 |
| `BRAINID_RABBITMQ_USERNAME` / `BRAINID_RABBITMQ_PASSWORD` | `brainid` / 必填 | RabbitMQ 凭证 |
| `BRAINID_ELASTICSEARCH_URIS` | `http://host.docker.internal:9200` | Elasticsearch 地址 |
| `BRAINID_UC_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | `*.localhost` | 公开域名 |
| `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | 必填 | auth 服务登记的客户端密钥 |
| `BRAINID_AUTH_UC_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | 必填 | 客户端使用的同一密钥 |
| `BRAINID_SERVER_*PUBLICBASEURL` | 由域名推导 | OIDC issuer、回调和链接使用的公开 base URL |
| `BRAINID_SERVER_AUTHINTERNALBASEURL` | 默认使用 auth 公开 URL（容器内为 `http://127.0.0.1:1990`） | 服务端 OIDC token 与 JWKS 调用使用的内部 auth base URL；宿主机端口映射到其他端口，或内外网域名分离时需要设置 |
| `BRAINID_HTTP_ONLY` | `true` | 提供纯 HTTP；设为 `false` 并配置 `deploy/certs/` 以启用内置 TLS |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | 推导 HTTPS URL 与重定向时使用的主机端口 |
| `BRAINID_SESSION_COOKIE_DOMAIN` | 空 | 四个应用共享的父域 |
| `BRAINID_SESSION_COOKIE_SECURE` / `BRAINID_SESSION_COOKIE_SAME_SITE` | `true` / `none` | 会话 Cookie 属性 |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | 空 | 额外可信反向代理网段，用于从右向左解析 `X-Forwarded-For` |
| `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` | `false` | 设为开启后，OAuth2 password grant 失败计入账号锁定；默认关闭以兼容 0.1.7，IP 限流仍生效 |
| `BRAINID_OPENAPI_ACCESSTOKENRATELIMIT` / `BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD` | `60` / `5` | 每分钟访问令牌请求上限与触发指数退避的连续失败次数 |
| `BRAINID_AUTH_REMEMBER_ME_KEY` | 每次启动随机 | 可选的稳定“记住我”签名密钥 |
| `BRAINID_INITIAL_PASSWORD_TYPE` | 空 | 仅初始管理员：设为 `value` 时使用 `BRAINID_INITIAL_PASSWORD_VALUE`；否则启动时随机生成密码并写入密码文件 |
| `BRAINID_INITIAL_PASSWORD_VALUE` | 空 | 仅初始管理员：类型为 `value` 时使用的固定初始密码 |
| `RUST_LOG` | `info` | 应用日志的 `tracing` 过滤器 |

运行期调优可使用 `BRAINID_SECURITY_RATELIMITLOGIN`（20）、`BRAINID_SECURITY_RATELIMITOTPSEND`
（5）、`BRAINID_SECURITY_RATELIMITOTPVERIFY`（30）、`BRAINID_SCHEDULER_ENABLED` 以及
`BRAINID_MESSAGE_*` 投递重试设置。

## 构建与验证

```bash
bash scripts/verify-all.sh
```

该脚本依次执行 `cargo fmt --all --check`、`cargo clippy --workspace --all-targets -- -D warnings`、
`cargo test --workspace`、部署与配置回归测试
（`python3 -m unittest discover -s scripts/tests`），然后运行 auth HTTP 契约冒烟测试
（`apps/brainid-auth/tests/http_contract.rs`），需要本地 PostgreSQL 与 Redis。单独构建 workspace：

```bash
cargo build --workspace --locked
```

前端检查在 `web/` 下执行（Umi、Vitest 与 Playwright 由 Node.js 24 运行；Bun 是包管理器与任务
运行器）：

```bash
cd web
bun install --frozen-lockfile
bun run version:check
bun run build:api-client
bun run typecheck
bun run test
```

`@brainid/api-client` 为已提交的 axios 客户端，需与已提交的 OpenAPI 契约同步维护。
在 `web/` 运行 `bun run openapi:check`，会调用 Rust 工具 `openapi-client-check` 校验
每个契约操作都有对应客户端方法，且 `apiBasePath` 一致；不一致时 CI 会失败。

Playwright 冒烟测试需要已启动的完整服务：

```bash
cd web
bunx playwright install chromium
bun run test:e2e
```

默认访问 auth `http://localhost:1990`、UC `http://localhost:1989` 与控制台
`http://localhost:1898`；可用 `BRAINID_E2E_AUTH_URL`、`BRAINID_E2E_UC_URL`、`BRAINID_E2E_MGT_URL`
覆盖。设置 `BRAINID_E2E_BROWSER_CHANNEL` 可使用已安装的浏览器，设置
`BRAINID_E2E_ADMIN_PASSWORD` / `BRAINID_E2E_TARGET_PASSWORD` 用于强制修改密码流程。

`VERSIONS` 是应用版本的唯一来源；根 Cargo workspace 版本镜像它，Docker 镜像 tag 与 OpenAPI
文档名也由它推导。修改版本后，同步 `Cargo.toml`，并在 `web/` 下执行 `bun run version:sync`；
CI 通过 `bun run version:check` 拒绝版本漂移。

容器镜像由本地手动构建并推送，CI 只负责创建 GitHub release/tag 与发送飞书通知。发布版本
合入 `main` 且 CI 通过后：

```bash
docker login ccr.ccs.tencentyun.com
VERSION="$(cat VERSIONS)"
docker buildx build --platform linux/amd64,linux/arm64 --push   --tag "ccr.ccs.tencentyun.com/tolim/brainid:${VERSION}"   --tag ccr.ccs.tencentyun.com/tolim/brainid:latest   --build-arg "BRAINID_VERSION=${VERSION}"   --provenance=false --sbom=false .
```

每个应用都在自己的端口暴露 `/actuator/health`、`/actuator/health/readiness` 与
`/actuator/health/liveness`。容器健康检查探测 readiness，nginx 对 `/actuator/` 返回 404，
使这些端点保持内部使用。未实现 Actuator metrics。

## 参与贡献

修改代码前请阅读 [AGENTS.md](AGENTS.md) 与 [`.agents/rules`](.agents/rules) 下的规则。Pull
Request 使用 rebase 或 squash 合并以保持 `main` 线性；提交信息遵循 Conventional Commits。

## 安全

请不要在公开 issue 中报告安全漏洞。请私下联系仓库维护者，提供复现步骤与受影响版本。
不要提交凭证、令牌、私钥或生产数据。

## 许可证

Copyright (C) 2026 ParsonByte.

BrainID 是自由软件：你可以依据自由软件基金会发布的 GNU 通用公共许可证第 3 版或（任选）
更高版本的条款重新分发和 / 或修改它。

BrainID 的发布是希望它有用，但不提供任何担保，也不包含对适销性或特定用途适用性的默示
担保。完整条款见 [LICENSE](LICENSE)。
