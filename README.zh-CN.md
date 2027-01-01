<p align="center">
  <img src="web/apps/auth/public/ui-assets/BrainID.svg" alt="BrainID" width="88" height="88">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>一个身份，贯通所有系统。</strong>
</p>

<p align="center">
  自建企业统一身份认证、账号管理与单点登录平台。<br>
  四个 Rust 服务、三个 React 前端与三套官方 SDK，组成一个身份平台。
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Rust 1.95" src="https://img.shields.io/badge/Rust-1.95-DEA584.svg">
  <img alt="axum 0.8" src="https://img.shields.io/badge/axum-0.8-000000.svg">
  <img alt="PostgreSQL 17" src="https://img.shields.io/badge/PostgreSQL-17-4169E1.svg">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB.svg">
  <img alt="SDK Python, Java, Rust" src="https://img.shields.io/badge/SDK-Python%20%7C%20Java%20%7C%20Rust-4E60D4.svg">
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.zh-CN.md"><strong>简体中文</strong></a>
</p>

<p align="center">
  <a href="#快速开始">快速开始</a> ·
  <a href="#架构">架构</a> ·
  <a href="#平台-sdk">平台 SDK</a> ·
  <a href="#构建与验证">构建与验证</a> ·
  <a href="AGENTS.md">参与贡献</a> ·
  <a href="#安全">安全</a> ·
  <a href="#许可证">许可证</a>
</p>

## 平台简介

BrainID 是面向企业内部系统与业务应用的自建身份与访问管理平台。后端唯一实现为 Rust：根目录
的 Cargo workspace 包含四个基于 axum 与 Tokio 的服务、共享协议与领域 crate、自研 BD-Token
认证内核，以及由 Liquibase 管理的 PostgreSQL 表结构。

- **单点登录与统一退出。** 认证中心（AUTH，`brainid-auth`）是唯一的协议提供方并负责完整
  登录链路；用户中心（UC）、管理后台（MGT）与所有业务应用都是普通应用记录，通过
  `/connect/{appCode}/...` 下按应用
  隔离的协议端点（OIDC、SAML 2.0、CAS、JWT 与表单）完成 SSO。统一登录入口是
  `/connect/{appCode}/login`，唯一登出入口是 `/connect/logout`：结束中央会话时撤销该账号
  全部设备与全部应用的会话和授权，再通过 HTTP POST 与 RabbitMQ `brainid.logout.notification`
  向每个参与应用发送 RS256 签名的 `logout+jwt`。所有应用都必须登记退出通知 URL。
- **登录与多因素验证。** 密码、邮箱验证码、短信验证码、钉钉、飞书与身份绑定共享同一条登录链
  和风控；管理员可要求 TOTP、短信验证码或邮箱验证码作为二次认证方式。
- **认证策略。** 策略可作用于用户、用户组与组织机构（支持排除项），并组合 UTC 时间范围、
  省级登录区域、允许或拒绝决策以及强制二次认证；启用的策略按优先级匹配、首条命中生效，
  未命中时默认允许登录。
- **账号、组织、岗位与动态用户组。** 统一管理用户、组织树、岗位及其成员、用户组（含按属性、
  账号状态、时间、部门、第三方身份、岗位与嵌套用户组筛选的动态用户组，支持异步重算、例外名单
  与变更历史）、组织与用户的扩展字段、应用、应用分组、凭证、Scope 与权限；岗位与扩展字段可参与
  授权及认证/密码策略。
- **身份源同步。** 从钉钉、飞书拉取部门与用户，并按来源、身份源与外部身份标识对账落库。
- **开放平台与集成能力。** 开放平台（Open-API，`brainid-open-api`）提供业务系统 Open API 与
  集成能力。已提交的 OpenAPI 契约位于 `api-docs/openapi/v3_0/`，
  覆盖管理、自助与集成接口：用户、组织、用户组、应用与协议配置、认证策略 / MFA / 身份提供方、
  身份源、会话与令牌、审计与统计、设置与存储、管理员、签名 Webhook 订阅、只读 SCIM 2.0 同步
  以及目录导出。管理接口要求显式 Open API scope 授权；用户自助接口要求用户 OIDC JWT 访问
  令牌，并由认证中心 introspection 校验。
- **官方平台 SDK。** `platform/` 下的 Python、Java 与 Rust SDK 帮助业务系统接入同一身份平台。
  三套 SDK 均实现五种协议的统一登录、Back-Channel Logout 接收与校验、L1 挑战应答与 L2 会话
  检查上线验证、本地退出接管、带吊销检查的无状态 Bearer 防护、可选的 RabbitMQ 退出通知消费、
  Open API 客户端以及框架适配。
- **安全与审计。** BD-Token 内核在 `brainid:bdtoken:v1:` 前缀下统一存储应用会话、
  OAuth2/OIDC 令牌、Cookie 槽位信封与 SSO/SLO 状态。内置密码策略、登录锁定、按 IP 与账号的
  限流、会话监控、IP 归属地、敏感操作审计与登录分析。

## 架构

<p align="center">
  <img src="assets/brainid-architecture.zh-CN.svg" alt="BrainID 系统架构" width="100%">
</p>

仓库根目录是 Rust workspace，四个应用运行在 [axum](https://github.com/tokio-rs/axum) 与 Tokio
上：

- `apps/brainid-auth` —— 认证中心（AUTH），唯一协议提供方（OIDC、SAML 2.0、CAS、JWT 与表单）
  与登录 SPA 后端；
- `apps/brainid-uc` —— 用户中心（UC），账号自助管理的普通 OIDC 客户端；
- `apps/brainid-mgt` —— 管理后台（MGT）API 与 OIDC 客户端；
- `apps/brainid-open-api` —— 开放平台（Open-API），提供业务系统 Open API、令牌管理、签名
  Webhook、SCIM 与导出接口，以及身份源同步、动态用户组重算与 Webhook 投递后台 worker。

`crates/` 下的共享库覆盖通用 HTTP、安全、会话与调度、存储、审计、应用协议、身份源、消息与
同步；`brainid-bd-token` 对接 `vendor/bd-token` 中的自研 BD-Token 内核。PostgreSQL 使用
`migrations/` 中由 Liquibase 管理的表结构保存账号、配置与集成数据（每个服务启动时自动应用
待执行迁移）。Redis 承载 BD-Token 会话、缓存、协议状态、限流计数与分布式锁；RabbitMQ 负责
配置刷新、会话撤销、退出通知以及邮件 / 短信投递；Elasticsearch 索引审计事件。部署镜像由
supervisord 托管四个 Rust 二进制、三个前端构建产物与 nginx。

`web/` 中的前端是 React 19 与 Ant Design 的 Bun workspace：认证中心登录 SPA（`@brainid/auth`）、
用户中心（`@brainid/uc`）、管理后台（`@brainid/mgt`），以及共享 UI、动效、国际化、认证与已提交的
API 客户端包。

`platform/` 中的官方 SDK 让业务系统无需自行实现协议与退出细节即可接入 BrainID。它们共享同一
行为契约与测试夹具，并分别为各自生态提供框架适配。

## 平台 SDK

业务应用不应自行拼装 OIDC / SAML / CAS / JWT / 表单流程或退出通知校验。`platform/` 下的三套
SDK 实现 [`platform/SDK_CONTRACT.md`](platform/SDK_CONTRACT.md) 定义的同一份契约：

| SDK | 目录 | 环境要求 | 框架集成 |
| --- | --- | --- | --- |
| Python | [`platform/oapi-sdk-python/`](platform/oapi-sdk-python/) | Python ≥ 3.10；核心零第三方依赖 | WSGI、ASGI 与标准库 `http.server`；RabbitMQ 消费可选依赖 `pika` |
| Java | [`platform/oapi-sdk-java/`](platform/oapi-sdk-java/) | Java 17+；纯 JDK 核心 | JDK `HttpServer`、Jakarta Servlet 6 与 Spring Boot 3.5 自动配置；RabbitMQ 消费使用 `amqp-client` |
| Rust | [`platform/oapi-sdk-rust/`](platform/oapi-sdk-rust/) | Rust 2021；独立 Cargo package | 可选 `axum` 路由、提取器与中间件；可选 `rabbitmq` feature 使用 `lapin` |

每套 SDK 都实现：

- **五种协议统一登录** —— OIDC 授权码 + PKCE（S256）、SAML 2.0（Redirect AuthnRequest、POST
  Response XML DSig 验签与 EncryptedAssertion 解密）、CAS `p3/serviceValidate`、JWT `id_token`
  RS256 验签与表单登录。所有协议统一建立本地会话并维护 `sid -> 本地会话` 映射。
- **统一登出接收端点** —— 兼容 BrainID 的 `application/jwt` 裸 JWT 与标准 `logout_token` 表单，
  使用 `/connect/jwks` 验签、校验完整 claims 并幂等返回 200。本地退出会清理本地会话，并携带
  完整 RP-initiated logout 参数 302 跳转到 `/connect/logout`。
- **上线验证** —— L1 挑战应答（`HMAC-SHA256(client_secret, jti)`）证明端点真实接入；L2
  `session_check` 真实反映本地会话状态，退出或吊销后必须返回 401。
- **Bearer 防护** —— 无状态 JWT 校验内置 `sid`/`sub`/`jti` 吊销黑名单，并可选择强制
  introspection。
- **可选 RabbitMQ 退出通知消费** —— 消费 `brainid.events` 中 routing key 为
  `brainid.logout.notification` 的消息，并按 `clientId`/`appId` 过滤。
- **Open API 客户端** —— 应用 access token 的获取、缓存、401 自动刷新、自省、吊销与轮换，
  以及通用鉴权请求。

`platform/contract-fixtures/` 提供三套 SDK 共用的测试专用密钥、令牌与 SAML 响应夹具（不可用于
生产）。运行完整 SDK 验证：

```bash
bash platform/verify.sh

# 单独运行
cd platform/oapi-sdk-python && python3 -m unittest discover -s tests
cd platform/oapi-sdk-java   && ./gradlew test
cd platform/oapi-sdk-rust   && cargo test --all-features
```

各语言配置字段与接入示例见对应 SDK 的 `README.md`。

## 仓库结构

| 路径 | 用途 |
| --- | --- |
| `apps/` | Rust 应用：`brainid-auth`、`brainid-uc`、`brainid-mgt`、`brainid-open-api` |
| `crates/` | 共享 Rust crate（core、communal、support、protocol、authentication、application、identity source、audit、messaging、synchronizer、BD-Token 集成） |
| `vendor/bd-token` | 自研 BD-Token 认证授权内核 |
| `platform/` | 官方 Python、Java、Rust SDK，共享 SDK 契约与一致性测试夹具 |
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
全新的数据库上仍会使用它。数据库口令通过 `LIQUIBASE_COMMAND_PASSWORD` 环境变量
（`docker run -e LIQUIBASE_COMMAND_PASSWORD`）传递给 Liquibase，不再出现在命令行参数中。

首次启动时，`brainid-mgt` 会自动初始化基线数据：根组织、三个默认应用分组、默认 GeoIP
设置、`security.aes_secret` 与 `parsonbyte` 管理员。初始密码随机生成并写入容器内的
`/data/.brainid/secrets/initialAdminPassword`；如需使用固定初始密码，请在启动前设置
`BRAINID_INITIAL_PASSWORD_TYPE=value` 与 `BRAINID_INITIAL_PASSWORD_VALUE`。

### 2. 启动 Docker 服务

通用 Compose 文件不再提供回退密钥，缺少必填值时不会启动。复制示例环境文件、收紧文件权限并填写所有空白的密钥值；
至少需要设置 `BRAINID_DATASOURCE_PASSWORD`、`BRAINID_RABBITMQ_PASSWORD`、
`BRAINID_AUTH_CLIENTS_UC_SECRET`、`BRAINID_AUTH_CLIENTS_MGT_SECRET`、
`BRAINID_AUTH_UC_CLIENT_SECRET` 与 `BRAINID_AUTH_MGT_CLIENT_SECRET`。客户端自身密钥必须与
认证中心上登记的值一致。`.env.example` 固定镜像标签 `BRAINID_VERSION=1.0.1.1-R2027`（混合版本号的
OCI 投影）；如需按不可变摘要部署，请设置
`BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<digest>`，不要使用可变的 `:latest` 标签。

```bash
docker login ccr.ccs.tencentyun.com
cp deploy/.env.example deploy/.env
chmod 600 deploy/.env
docker compose -f deploy/docker-compose.yml up -d
```

在 Compose 之外（systemd、`docker run`、Kubernetes）可以使用机密文件：任何 `NAME` 设置都支持
`NAME_FILE=/path/to/file`，当同名环境变量未设置或为空时读取文件并去除首尾空白，显式非空环境变量
始终优先（`*_FILE`）。机密文件应以只读方式挂载并设置为 `0400` 权限（示例见 `deploy/.env.example`
中的注释）。Compose 仍要求必填密钥变量在插值时提供，且 `deploy/.env` 必须 `chmod 600`。

容器以只读根文件系统运行，丢弃除 supervisord 降权所需最小能力以外的全部 Linux capability，启用
`no-new-privileges` 并设置 `ulimits.core=0`（禁止核心转储）。可写状态仅限 tmpfs 挂载点（`/tmp`、
`/app/run`、`/etc/nginx/conf.d`、`/var/lib/nginx`、`/var/log/nginx`）以及 `/data`、`/app/logs`
数据卷。容器内 supervisord 仅以 root 身份启动并分发进程：nginx worker 以 `www-data` 运行，四个
Rust 服务以非特权 `brainid` 用户（UID/GID 10001）运行；`/app/bin`、`/app/frontends`、
`/app/config`、`/usr/local/bin` 与 nginx 模板归 root 所有且对服务只读。从以前整容器以 UID 10001
运行的镜像升级时，请确保数据卷与日志卷仍归服务用户所有：

```bash
docker run --rm -v <stack>_mgt-home:/data -v <stack>_app-logs:/app/logs alpine:3 \
  chown -R 10001:10001 /data /app/logs
```

内置 nginx TLS 模式的证书位于 `deploy/certs/fullchain.pem` 与 `deploy/certs/privkey.pem`；nginx
master 以 root 读取证书后再将 worker 降至 `www-data`，因此私钥不再需要 UID 10001 可读，建议执行
`chown root:root deploy/certs/privkey.pem && chmod 600 deploy/certs/privkey.pem`。

`deploy/docker-compose.yml` 只运行 BrainID 容器，中间件由 Docker 宿主机提供。默认把
PostgreSQL、Redis、RabbitMQ 与 Elasticsearch 指向 `host.docker.internal`。Compose 会读取与
文件同级的 `deploy/.env`；从其他目录调用时请传入 `--env-file deploy/.env`。其他设置也可在
该文件中覆盖。默认 HTTP 访问地址如下：

| 服务 | 地址 |
| --- | --- |
| AUTH · 认证中心 | `http://sso.localhost:8080` |
| UC · 用户中心 | `http://uc.localhost:8080` |
| MGT · 管理后台 | `http://mgt.localhost:8080` |
| Open-API · 开放平台 | `http://openapi.localhost:8080` |
| 容器健康检查 | 各域名的 `GET /healthz` |

浏览器会把 `*.localhost` 解析到本机；如不支持请自行添加 hosts 记录。通用 compose 文件
默认在 `8080` 端口提供纯 HTTP 服务。启用 TLS 时，把 `fullchain.pem` 与 `privkey.pem` 放入
`deploy/certs/`，设置 `BRAINID_HTTP_ONLY=false`，并将公开 base URL 改为 `https://` 地址。
1Panel compose 文件是位于外部 TLS 反向代理之后的私有部署：复制 `deploy/.env.example` 为
`deploy/.env`、执行 `chmod 600 deploy/.env`、填写所有空白的密钥值、设置
`BRAINID_SERVER_TRUSTEDPROXYCIDRS`、保留或固定 `BRAINID_VERSION` / `BRAINID_IMAGE`，然后运行
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`。1Panel 栈的
会话 Cookie 默认使用 `SameSite=lax`（`BRAINID_SESSION_COOKIE_SAME_SITE`），不再强制
`SameSite=None`；四个域名共享父域，第三方跨站 POST 退出或嵌入式 OIDC authorize 流程需要显式
设置 `BRAINID_SESSION_COOKIE_SAME_SITE=none`。已有 `mgt-home`、`app-logs` 数据卷同样适用上面的
chown 命令。任何曾出现在旧公开版本中的凭证都应轮换。升级步骤与破坏性变更说明（包括强制退出通知
接入与旧 RabbitMQ 队列清理）记录在 [CHANGELOG.zh.md](CHANGELOG.zh.md)。

### 从源码运行

环境要求：Rust 1.101.0（固定于 `rust-toolchain.toml`，edition 2024；最低支持 Rust 1.95）、
Node.js 24、Bun 1.5.0，以及可访问的 PostgreSQL 与
Redis。邮件 / 短信投递、退出通知、会话撤销与审计查询需要 RabbitMQ 与 Elasticsearch。本地
开发可用 [deploy/docker-compose.local.yml](deploy/docker-compose.local.yml) 启动一套仅绑定
`127.0.0.1` 的中间件（PostgreSQL、Redis、RabbitMQ 与 Elasticsearch）：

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
管理后台：其启动初始化器会创建根组织、默认应用分组、默认设置与 `parsonbyte` 管理员，并将随机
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
指定其他路径），同名环境变量优先于文件里的 `[env]` 项。任何设置 `NAME` 也可以用机密文件
`NAME_FILE=/path/to/file` 提供：当显式环境变量未设置或为空时读取文件并去除首尾空白，显式非空
环境变量始终优先（`*_FILE`）。Compose 文件会传递下表设置；`deploy/.env.example` 列出完整配置。
SDK 配置见各 `platform/oapi-sdk-*/README.md`。

| 变量 | 默认值 | 用途 |
| --- | --- | --- |
| `BRAINID_DATASOURCE_URL` | `jdbc:postgresql://host.docker.internal:5432/brainid` | PostgreSQL URL，接受 `jdbc:postgresql://` 或 `postgres://` |
| `BRAINID_DATASOURCE_USERNAME` / `BRAINID_DATASOURCE_PASSWORD` | `brainid` / 必填 | PostgreSQL 凭证 |
| `BRAINID_REDIS_HOST` / `BRAINID_REDIS_PORT` / `BRAINID_REDIS_PASSWORD` | `host.docker.internal` / `6379` / 空 | Redis 连接；启动时校验 scheme、主机与端口 |
| `BRAINID_REDIS_DATABASE` | `9` | Redis 数据库编号 |
| `BRAINID_REDIS_TLS` | `false` | 以 `rediss://` 连接 Redis（rustls，使用系统信任库并校验证书与主机名） |
| `BRAINID_RABBITMQ_HOST` / `BRAINID_RABBITMQ_PORT` | `host.docker.internal` / `5672`（TLS: `5671`） | RabbitMQ 代理；启动时校验 scheme、主机与端口 |
| `BRAINID_RABBITMQ_USERNAME` / `BRAINID_RABBITMQ_PASSWORD` | `brainid` / 必填 | RabbitMQ 凭证 |
| `BRAINID_RABBITMQ_TLS` | `false` | 以 `amqps://` 连接 RabbitMQ（rustls，使用系统信任库并校验证书与主机名） |
| `BRAINID_ELASTICSEARCH_URIS` | `http://host.docker.internal:9200` | Elasticsearch 地址 |
| `BRAINID_UC_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | `*.localhost` | 公开域名 |
| `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | 必填 | 认证中心登记的客户端密钥 |
| `BRAINID_AUTH_UC_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | 必填 | 客户端使用的同一密钥 |
| `BRAINID_SERVER_*PUBLICBASEURL` | 由域名推导 | OIDC issuer、回调和链接使用的公开 base URL |
| `BRAINID_SERVER_AUTHINTERNALBASEURL` | 默认使用认证中心公开 URL（容器内为 `http://127.0.0.1:1990`） | 服务端 OIDC token 与 JWKS 调用使用的内部认证中心 base URL；宿主机端口映射到其他端口，或内外网域名分离时需要设置 |
| `BRAINID_HTTP_ONLY` | `true` | 提供纯 HTTP；设为 `false` 并配置 `deploy/certs/` 以启用内置 TLS |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | 推导 HTTPS URL 与重定向时使用的主机端口 |
| `BRAINID_SESSION_COOKIE_DOMAIN` | 空 | 四个应用共享的父域 |
| `BRAINID_SESSION_COOKIE_SECURE` / `BRAINID_SESSION_COOKIE_SAME_SITE` | `true` / `none` | 会话 Cookie 属性 |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | 空 | 额外可信反向代理网段，用于从右向左解析 `X-Forwarded-For` |
| `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` | `true` | OAuth2 password grant 失败计入账号锁定（已移除绕过开关，锁定始终生效）；IP 限流同时生效 |
| `BRAINID_OPENAPI_ACCESSTOKENRATELIMIT` / `BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD` | `60` / `5` | 每分钟访问令牌请求上限与触发指数退避的连续失败次数 |
| `BRAINID_AUTH_REMEMBER_ME_KEY` | 空（禁用旧版“记住我”） | 可选的稳定“记住我” HMAC 密钥；留空时拒绝旧版“记住我”Cookie，基于会话 ID 的新版“记住我”Cookie 仍可用 |
| `BRAINID_SECURITY_AESMASTERKEY`（或 `_FILE`） | 空（回退旧版 `security.aes_secret` 数据库行） | 用于静态加密机密的外部 base64 256 位主密钥；优先于旧数据库行，启动时校验，不得存入数据库 |
| `BRAINID_SECURITY_OUTBOUNDALLOWLOOPBACK` / `BRAINID_SECURITY_OUTBOUNDALLOWPRIVATE` | `false` / `false` | 是否允许 Webhook 与注销通知访问回环或私网目标；默认关闭以防止 SSRF，仅在受信任内网集成时开启 |
| `BRAINID_SECURITY_RATELIMITSAML` | `60` | SAML SSO/SLO 与统一协议登录共享的每 IP 每分钟限流 |
| `BRAINID_SECURITY_OTPHMACKKEY` | 派生（主密钥 / 数据源密码 / 进程内随机） | 可选的 OTP 静态存储 HMAC 密钥材料 |
| `BRAINID_REQUEST_TIMEOUT_SECONDS` / `BRAINID_REQUEST_CONCURRENCY_LIMIT` | `60` / auth `512`，其余 `256` | 单请求超时与并发请求上限 |
| `BRAINID_STORAGE_UPLOAD_CONCURRENCY` | `4` | 存储上传最大并发数（上限 32） |
| `BRAINID_INITIAL_PASSWORD_TYPE` | 空 | 仅初始管理员：设为 `value` 时使用 `BRAINID_INITIAL_PASSWORD_VALUE`；否则启动时随机生成密码并写入密码文件 |
| `BRAINID_INITIAL_PASSWORD_VALUE` | 空 | 仅初始管理员：类型为 `value` 时使用的固定初始密码 |
| `RUST_LOG` | `info` | 应用日志的 `tracing` 过滤器 |

仅部署用的 Compose 变量：`BRAINID_VERSION` 选择发布标签，`BRAINID_IMAGE` 覆盖完整镜像引用
（建议使用 `@sha256:<digest>` 固定摘要）。Redis 与 RabbitMQ TLS 默认保持证书与主机名校验并使用
操作系统 CA 信任库；使用私有 CA 时请将其加入容器/宿主机信任库（镜像内置 `ca-certificates`）。
如需保持明文默认行为，不设置或将 `BRAINID_REDIS_TLS`、`BRAINID_RABBITMQ_TLS` 设为 `false`。

运行期调优可使用 `BRAINID_SECURITY_RATELIMITLOGIN`（20）、`BRAINID_SECURITY_RATELIMITOTPSEND`
（5）、`BRAINID_SECURITY_RATELIMITOTPVERIFY`（30）、`BRAINID_SECURITY_RATELIMITSAML`（60）、
`BRAINID_SCHEDULER_ENABLED` 以及 `BRAINID_MESSAGE_*` 投递重试设置。静态加密机密（第三方凭证、
TOTP 种子、签名私钥与应用客户端密钥）使用带版本号的 AES-256-GCM 信封；请配置
`BRAINID_SECURITY_AESMASTERKEY`（或让 `BRAINID_SECURITY_AESMASTERKEY_FILE` 指向只读 0400 密钥文件），
使主密钥不落在数据库中。迁移期仍可读取旧版未加前缀的密文与 `security.aes_secret` 数据库回退值，
配置外部主密钥后启动时会把旧数据重新加密。Webhook 与注销通知的出口默认拒绝回环、私网、
链路本地与元数据地址；仅对受信任的内网集成显式开启。

## 构建与验证

```bash
bash scripts/verify-all.sh
```

该脚本依次执行 `cargo fmt --all --check`、`cargo clippy --workspace --all-targets -- -D warnings`、
`cargo test --workspace`、部署与配置回归测试
（`python3 -m unittest discover -s scripts/tests`），然后运行认证中心 HTTP 契约冒烟测试
（`apps/brainid-auth/tests/http_contract.rs`），需要本地 PostgreSQL 与 Redis。单独构建 workspace：

```bash
cargo build --workspace --locked
```

独立验证三套平台 SDK：

```bash
bash platform/verify.sh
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

默认访问认证中心 `http://localhost:1990`、用户中心 `http://localhost:1989` 与管理后台
`http://localhost:1898`；可用 `BRAINID_E2E_AUTH_URL`、`BRAINID_E2E_UC_URL`、`BRAINID_E2E_MGT_URL`
覆盖。设置 `BRAINID_E2E_BROWSER_CHANNEL` 可使用已安装的浏览器，设置
`BRAINID_E2E_ADMIN_PASSWORD` / `BRAINID_E2E_TARGET_PASSWORD` 用于强制修改密码流程。

`VERSIONS` 是应用版本的唯一来源，使用 `.agents/rules/versioning.md` 定义的混合格式
`MAJOR.MINOR.BUILD.PATCH+RYYYY`（例如 `1.0.1.1+R2027`）。SemVer 清单（根 Cargo workspace、前端清单与
SDK 包）使用 SemVer 投影 `MAJOR.MINOR.BUILD+RYYYY.PATCH`，Docker/OCI 镜像 tag 与 OpenAPI 文档名使用
`MAJOR.MINOR.BUILD.PATCH-RYYYY`（例如 `1.0.1.1-R2027`），Git tag 使用 `v<version>`。修改 `VERSIONS`
后，同步 `Cargo.toml` 与各 SDK 清单，并在 `web/` 下执行 `bun run version:sync`；CI 通过
`bun run version:check` 拒绝版本漂移。

容器镜像由本地手动构建并推送，CI 从不登录或推送到容器镜像仓库；发布工作流会等待同一提交上的
`CI` 运行通过后再创建 GitHub release/tag 并发送飞书通知。基础镜像、Rust 工具链（`1.101.0`，固定于
`rust-toolchain.toml` 与 `Dockerfile`）和扫描器镜像均按 digest/tag 固定；apt 包保持不钉版本，其
解析结果记录在 SBOM 中。发布版本合入 `main` 且 CI 通过后：

```bash
docker login ccr.ccs.tencentyun.com
VERSION="$(cat VERSIONS)"
IMAGE_TAG="$(printf '%s' "$VERSION" | tr '+' '-')"
REVISION="$(git rev-parse HEAD)"
SOURCE_DATE_EPOCH="$(git log -1 --format=%ct)"
SOURCE_DATE_EPOCH="$SOURCE_DATE_EPOCH" docker buildx build --platform linux/amd64,linux/arm64 --push \
  --tag "ccr.ccs.tencentyun.com/tolim/brainid:${IMAGE_TAG}" \
  --tag ccr.ccs.tencentyun.com/tolim/brainid:latest \
  --build-arg "BRAINID_VERSION=${VERSION}" \
  --build-arg "BRAINID_REVISION=${REVISION}" \
  --build-arg "SOURCE_DATE_EPOCH=${SOURCE_DATE_EPOCH}" \
  --provenance=false --sbom=false .
```

`--provenance=false --sbom=false` 保证 OCI index 只包含 `.agents/rules/release.md` 要求的
`linux/amd64` 与 `linux/arm64` 子清单；来源证明与 SBOM 通过下文的本地工具与发布资产单独提供。
使用 `--output type=image,push=true,rewrite-timestamp=true` 时，`SOURCE_DATE_EPOCH` 可用于重写时间戳。

使用本地发布工具生成发布清单与 CycloneDX SBOM，用 cosign（密钥或 keyless）签名 OCI index 摘要与
发布清单，并校验两者：

```bash
# 基于密钥签名（私钥不要放进仓库，例如存放在密码管理器）。
bash scripts/release-sign.sh all --cosign-key /secure/path/cosign.key --cosign-pubkey /secure/path/cosign.pub
# keyless 模式使用本机 OIDC 身份；设置 COSIGN_CERTIFICATE_IDENTITY 与
# COSIGN_CERTIFICATE_OIDC_ISSUER 以便脚本校验 bundle。
bash scripts/release-sign.sh all --keyless
```

产物位于 `out/release/<oci-version>/`（例如 `out/release/1.0.1.1-R2027/`；`release-manifest.json`
包含提交、tag、OCI index 与各架构摘要、二进制 SHA-256 与 SBOM 摘要；`brainid-sbom.cdx.json`；
清单签名或 bundle）。请将这些文件附加到 GitHub release 并按摘要部署，校验命令：

```bash
docker buildx imagetools inspect "ccr.ccs.tencentyun.com/tolim/brainid:${IMAGE_TAG}"
cosign verify --key /secure/path/cosign.pub "ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>"
cosign verify-blob --key /secure/path/cosign.pub \
  --signature "out/release/${IMAGE_TAG}/release-manifest.sig" \
  "out/release/${IMAGE_TAG}/release-manifest.json"
```

在 `deploy/.env` 中设置
`BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>` 可按不可变摘要部署
（或通过 `BRAINID_VERSION` 使用版本标签）；CI 的 `e2e` 任务也会用 Trivy 扫描构建出的镜像并上传
CycloneDX SBOM 产物。扫描与依赖策略见 [`.github/security/README.md`](.github/security/README.md)：
Semgrep（相对基线提交新增的 `WARNING`/`ERROR` 以及 `.github/security/semgrep-rules`）、带提交级
基线并在历史泄漏提交上做阳性对照的全历史 gitleaks、Trivy 文件系统与镜像扫描、`cargo audit`、
`cargo deny`（`deny.toml`）、`bun audit`、dependency review、vendor/bd-token 测试与 clippy，以及
CycloneDX SBOM 产物。gitleaks 基线列出 74 条与提交绑定的历史命中；不要按路径放行部署文件或真实
密钥值，并及时轮换仍留在 git 历史中的历史凭证。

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
