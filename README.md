<p align="center">
  <img src="web/apps/auth/public/ui-assets/BrainID.svg" alt="BrainID" width="88" height="88">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>One identity across every system.</strong>
</p>

<p align="center">
  Self-hosted enterprise SSO, identity management, and user account center.<br>
  Four Rust services, three React frontends, three official SDKs, one identity platform.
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
  <a href="README.md"><strong>English</strong></a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#platform-sdks">Platform SDKs</a> ·
  <a href="#build-and-verify">Build and verify</a> ·
  <a href="AGENTS.md">Contributing</a> ·
  <a href="#security">Security</a> ·
  <a href="#license">License</a>
</p>

## Overview

BrainID is a self-hosted identity and access management platform for teams that need one account
system across their internal tools and business applications. Rust is the only backend
implementation: a Cargo workspace with four axum services on Tokio, shared protocol and domain
crates, the in-house BD-Token authentication kernel, and the Liquibase-managed PostgreSQL schema.

- **Single sign-on and unified logout.** The Authentication Center (AUTH, `brainid-auth`) is the
  only protocol provider and owns the login chain. The User Center (UC), Admin Console (MGT) and
  every business application are ordinary application records that complete SSO through
  app-scoped protocol endpoints under `/connect/{appCode}/...` (OIDC, SAML 2.0, CAS, JWT and
  Form). The unified login entry is
  `/connect/{appCode}/login` and the single logout entry is `/connect/logout`: ending a central
  session revokes every session and grant of the account across all devices and applications, then
  sends a signed RS256 `logout+jwt` to every participating application over HTTP POST and
  RabbitMQ `brainid.logout.notification`. Every application must register a logout notification
  URL.
- **Login and MFA.** Password, email OTP, SMS OTP, DingTalk, Feishu and identity binding share one
  flow and its risk controls. Administrators can require TOTP, SMS code or email code as a second
  factor.
- **Authentication policies.** Policies target users, user groups and organizations (with
  exclusions), and can combine a UTC time range, province-level sign-in regions, allow or deny
  decisions and a mandatory MFA challenge. Enabled policies run in priority order and the first
  match decides; unmatched sign-in is allowed.
- **Accounts, organizations, positions and dynamic groups.** Manage users, the organization tree,
  positions and their members, user groups (including rule-based dynamic groups over attributes,
  account status, time, departments, linked identities, positions and nested groups, with
  asynchronous recalculation, exceptions and change history), extension fields for organizations
  and users, applications, application groups, credentials, scopes and permissions. Positions and
  extension fields integrate with authorization, authentication and password policies.
- **Identity source sync.** Departments and users are pulled from DingTalk and Feishu and
  reconciled by origin, source and external identity.
- **Open Platform and integration.** The Open Platform (Open-API, `brainid-open-api`) provides the
  business Open API and integration capabilities. The committed OpenAPI contract under
  `api-docs/openapi/v3_0/` covers management, self-service and integration operations: users,
  organizations, user groups, applications and protocol configuration, authentication
  policies/MFA/identity providers, identity sources, sessions and tokens, audit and statistics,
  settings and storage, administrators, signed webhook subscriptions, read-only SCIM 2.0
  synchronization and directory export. Management routes require explicit Open API scopes; user
  self-service routes require a user OIDC JWT access token verified through Authentication Center
  introspection.
- **Official platform SDKs.** Python, Java and Rust SDKs under `platform/` bring business systems
  onto the same identity platform. Each SDK implements unified login for all five protocols,
  back-channel logout receiving and verification, L1 challenge-response and L2 session-check
  go-live validation, local logout handoff, stateless bearer protection with revocation checks, an
  optional RabbitMQ logout consumer, an Open API client and framework adapters.
- **Security and audit.** The BD-Token kernel stores application sessions, OAuth2/OIDC tokens,
  cookie slot envelopes and SSO/SLO state under `brainid:bdtoken:v1:`. Password policy, login
  lockout, per-IP and per-account rate limits, session monitoring, GeoIP, sensitive-operation
  audit and login analytics are built in.

## Architecture

<p align="center">
  <img src="assets/brainid-architecture.en.svg" alt="BrainID system architecture" width="100%">
</p>

The repository root is a Rust workspace. Four applications run on [axum](https://github.com/tokio-rs/axum)
and Tokio:

- `apps/brainid-auth` — Authentication Center (AUTH), the only protocol provider (OIDC, SAML 2.0,
  CAS, JWT and Form) and the sign-in SPA backend;
- `apps/brainid-uc` — User Center (UC), an ordinary OIDC client for self-service account
  management;
- `apps/brainid-mgt` — Admin Console (MGT) API and OIDC client;
- `apps/brainid-open-api` — Open Platform (Open-API), providing the business Open API, token
  management, signed webhooks, SCIM and export endpoints, and the background workers for
  identity-source sync, dynamic user-group refresh and webhook delivery.

Shared crates under `crates/` cover core HTTP, security, sessions and scheduling, storage, audit,
application protocols, identity sources, messaging and synchronization; `brainid-bd-token`
integrates the in-house BD-Token kernel under `vendor/bd-token`. PostgreSQL stores accounts,
configuration and integration data using the Liquibase-managed schema in `migrations/` (each
service applies pending migrations automatically at startup). Redis holds BD-Token sessions,
caches, protocol state, rate-limit counters and distributed locks. RabbitMQ carries configuration
refresh, session revocation, logout notifications and mail/SMS delivery. Elasticsearch indexes
audit events. The deployment image runs the four Rust binaries, three frontend builds and nginx
under supervisord.

The web frontends in `web/` are a Bun workspace of React 19 and Ant Design applications: the
Authentication Center login SPA (`@brainid/auth`), the User Center (`@brainid/uc`), and the Admin
Console (`@brainid/mgt`), plus shared UI, motion, i18n, authentication and generated API-client
packages.

The official SDKs in `platform/` let business systems integrate without implementing protocol and
logout details themselves. They share one behavior contract and test fixtures, and each provides
framework adapters for its ecosystem.

## Platform SDKs

Business applications should not hand-roll OIDC/SAML/CAS/JWT/Form flows or logout verification.
`platform/` contains three SDKs that implement the same contract defined in
[`platform/SDK_CONTRACT.md`](platform/SDK_CONTRACT.md):

| SDK | Directory | Requirements | Framework integration |
| --- | --- | --- | --- |
| Python | [`platform/oapi-sdk-python/`](platform/oapi-sdk-python/) | Python ≥ 3.10; zero third-party core dependencies | WSGI, ASGI and standard-library `http.server`; optional RabbitMQ consumer uses `pika` |
| Java | [`platform/oapi-sdk-java/`](platform/oapi-sdk-java/) | Java 17+; pure JDK core | JDK `HttpServer`, Jakarta Servlet 6 and Spring Boot 3.5 auto-configuration; RabbitMQ consumer uses `amqp-client` |
| Rust | [`platform/oapi-sdk-rust/`](platform/oapi-sdk-rust/) | Rust 2021; independent Cargo package | Optional `axum` router, extractors and middleware; optional `rabbitmq` feature uses `lapin` |

Every SDK implements:

- **Five-protocol unified login** — OIDC authorization code + PKCE (S256), SAML 2.0 (Redirect
  AuthnRequest, POST Response XML DSig verification and EncryptedAssertion decryption), CAS
  `p3/serviceValidate`, JWT `id_token` RS256 verification and Form login. All protocols establish
  a local session and maintain a `sid -> local session` mapping.
- **Unified logout receiving endpoint** — accepts the BrainID `application/jwt` bare JWT and the
  standard `logout_token` form, verifies signatures with `/connect/jwks`, validates all claims and
  returns idempotent 200. Local logout clears the local session and redirects (302) to
  `/connect/logout` with the complete RP-initiated logout parameters.
- **Go-live verification** — L1 challenge-response (`HMAC-SHA256(client_secret, jti)`) proves the
  endpoint is real; L2 `session_check` reflects the actual local session state and must return 401
  after logout or revocation.
- **Bearer protection** — stateless JWT validation with `sid`/`sub`/`jti` revocation blacklists
  and optional mandatory introspection.
- **Optional RabbitMQ logout consumer** — consumes `brainid.events` with routing key
  `brainid.logout.notification`, filtered by `clientId`/`appId`.
- **Open API client** — application access-token fetch, cache, 401 auto-refresh, introspection,
  revocation and rotation, plus general authenticated requests.

`platform/contract-fixtures/` holds shared test-only key material, tokens and SAML responses used
by all three SDK suites (never use them in production). Run the complete SDK verification with:

```bash
bash platform/verify.sh

# Individual suites
cd platform/oapi-sdk-python && python3 -m unittest discover -s tests
cd platform/oapi-sdk-java   && ./gradlew test
cd platform/oapi-sdk-rust   && cargo test --all-features
```

Configuration fields and language-specific integration examples live in each SDK's `README.md`.

## Repository layout

| Path | Purpose |
| --- | --- |
| `apps/` | Rust applications: `brainid-auth`, `brainid-uc`, `brainid-mgt`, `brainid-open-api` |
| `crates/` | Shared Rust crates (core, communal, support, protocol, authentication, application, identity source, audit, messaging, synchronizer, BD-Token integration) |
| `vendor/bd-token` | In-house BD-Token authentication and authorization kernel |
| `platform/` | Official Python, Java and Rust SDKs, shared SDK contract and conformance fixtures |
| `web/` | Bun workspace with the React SPAs, shared packages and the Playwright E2E suite |
| `config/` | Default runtime configuration loaded at startup |
| `migrations/` | Liquibase changelogs for the PostgreSQL schema |
| `scripts/` | Database migration, verification, E2E and maintenance scripts |
| `deploy/` | Compose files, nginx templates, supervisord, runtime scripts and `.env.example` |
| `api-docs/` | Committed OpenAPI contract under `openapi/v3_0/` |

## Quick start

Requirements: Docker with Compose v2, and reachable PostgreSQL 17, Redis 7, RabbitMQ 3.13 and
Elasticsearch 9.5. The image is published for `linux/amd64` and `linux/arm64`.

### 1. Database schema

Every BrainID service automatically applies pending PostgreSQL migrations at startup through the
built-in Rust migrator; no manual Liquibase step is required. It reads the same Liquibase
changelogs from `migrations/` and uses the existing `brainid_changelog_table` history, so existing
deployments upgrade in place and fresh databases get the complete schema.

The optional `scripts/bootstrap-db.sh` script can pre-apply the same changelogs from a checkout
(using the `liquibase` CLI, or the digest-pinned `liquibase/liquibase` Docker image when the CLI
is absent); it verifies the PostgreSQL JDBC driver against its pinned SHA-256 before use. The
script and the startup migrator take the same row in `brainid_changelog_lock_table`, so they
cannot apply migrations concurrently. It is safe to run again and is still used by CI on fresh
databases. The database password is passed to Liquibase through the
`LIQUIBASE_COMMAND_PASSWORD` environment variable (`docker run -e LIQUIBASE_COMMAND_PASSWORD`)
rather than on the command line.

On first start, `brainid-mgt` initializes the baseline data: the root organization, the three
default app groups, the default GeoIP setting, `security.aes_secret`, and the `parsonbyte`
administrator. The initial password is random and written to
`/data/.brainid/secrets/initialAdminPassword` in the container; set
`BRAINID_INITIAL_PASSWORD_TYPE=value` and `BRAINID_INITIAL_PASSWORD_VALUE` before startup to use
a fixed initial password instead.

### 2. Start the Docker stack

The generic Compose file has no fallback secrets and will not start until the required values are
set. Copy the example environment file, restrict its permissions, and fill in the empty secret
values; at minimum set `BRAINID_DATASOURCE_PASSWORD`, `BRAINID_RABBITMQ_PASSWORD`,
`BRAINID_AUTH_CLIENTS_UC_SECRET`, `BRAINID_AUTH_CLIENTS_MGT_SECRET`,
`BRAINID_AUTH_UC_CLIENT_SECRET`, and `BRAINID_AUTH_MGT_CLIENT_SECRET`. Each client's own secret
must match the copy registered on the Authentication Center. `.env.example` pins the image tag
`BRAINID_VERSION=1.0.1.1-R2027` (the OCI projection of the hybrid version); set
`BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<digest>`
to pin the immutable release digest instead of a tag. Never deploy the mutable `:latest` tag.

```bash
docker login ccr.ccs.tencentyun.com
cp deploy/.env.example deploy/.env
chmod 600 deploy/.env
docker compose -f deploy/docker-compose.yml up -d
```

For secret-file based deployments outside Compose (systemd, `docker run`, Kubernetes), every
`NAME` setting also accepts `NAME_FILE=/path/to/file`; the file is read, trimmed and used when
the plain environment variable is unset or empty, and an explicit non-empty environment variable
always wins. Mount such files read-only with mode `0400` (see the commented examples in
`deploy/.env.example`). Compose keeps the required secret variables required at interpolation
time; `deploy/.env` itself must be `chmod 600`.

The container runs with a read-only root filesystem, all Linux capabilities dropped except the
minimum supervisord needs to drop privileges, `no-new-privileges`, and `ulimits.core=0` (no core
dumps). Writable state is limited to tmpfs mounts (`/tmp`, `/app/run`, `/etc/nginx/conf.d`,
`/var/lib/nginx`, `/var/log/nginx`) and the `/data` and `/app/logs` volumes. Inside the container
supervisord runs as root only to launch processes: nginx workers run as `www-data` and the four
Rust services run as the unprivileged `brainid` user (UID/GID 10001); `/app/bin`,
`/app/frontends`, `/app/config`, `/usr/local/bin` and the nginx templates are root-owned and
read-only to the services. When upgrading from an image that ran the whole container as UID
10001, make sure the data and log volumes stay owned by the service user:

```bash
docker run --rm -v <stack>_mgt-home:/data -v <stack>_app-logs:/app/logs alpine:3 \
  chown -R 10001:10001 /data /app/logs
```

TLS certificates for the built-in nginx TLS mode live in `deploy/certs/fullchain.pem` and
`deploy/certs/privkey.pem`; the nginx master reads them as root before dropping workers to
`www-data`, so the private key no longer needs to be readable by UID 10001 (use
`chown root:root deploy/certs/privkey.pem && chmod 600 deploy/certs/privkey.pem`).

`deploy/docker-compose.yml` runs only the BrainID container and expects middleware to be reachable
from the Docker host. Its defaults point PostgreSQL, Redis, RabbitMQ, and Elasticsearch at
`host.docker.internal`. Compose reads `deploy/.env` next to the file; pass
`--env-file deploy/.env` when invoking it from another directory. Any other setting can be
overridden in that file. The default HTTP endpoints are:

| Service | URL |
| --- | --- |
| AUTH · Authentication Center | `http://sso.localhost:8080` |
| UC · User Center | `http://uc.localhost:8080` |
| MGT · Admin Console | `http://mgt.localhost:8080` |
| Open-API · Open Platform | `http://openapi.localhost:8080` |
| Container health check | `GET /healthz` on each domain |

Browsers resolve `*.localhost` to the local machine; add hosts entries if yours does not. The
generic compose file serves plain HTTP on port `8080` by default. For TLS, put `fullchain.pem` and
`privkey.pem` in `deploy/certs/`, set `BRAINID_HTTP_ONLY=false`, and set the public base URLs to the
`https://` addresses. The 1Panel compose file is a private deployment behind an external TLS
reverse proxy: copy `deploy/.env.example` to `deploy/.env`, `chmod 600 deploy/.env`, fill in every
empty secret, set `BRAINID_SERVER_TRUSTEDPROXYCIDRS`, keep or pin `BRAINID_VERSION` /
`BRAINID_IMAGE`, and start it with
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`. The 1Panel
stack defaults session cookies to `SameSite=lax` (`BRAINID_SESSION_COOKIE_SAME_SITE`), no longer
forces `SameSite=None`; the four hosts share the parent domain, and a third-party cross-site
POST logout or embedded OIDC authorize flow should explicitly opt in with
`BRAINID_SESSION_COOKIE_SAME_SITE=none`. The same upgrade chown command applies to existing
`mgt-home` and `app-logs` volumes. Rotate any credential that ever appeared in an earlier public
revision. Upgrade steps and breaking-change notes (including mandatory logout notification
onboarding and legacy RabbitMQ queue cleanup) are recorded in [CHANGELOG.md](CHANGELOG.md).

### Run from source

Requirements: Rust 1.101.0 (pinned in `rust-toolchain.toml`, edition 2024; the minimum supported
Rust version is 1.95), Node.js 24, Bun 1.5.0, and reachable PostgreSQL and Redis.
RabbitMQ and Elasticsearch are needed for mail/SMS delivery, logout notifications, session
revocation, and audit queries. Start a loopback-only development middleware stack (PostgreSQL,
Redis, RabbitMQ and Elasticsearch) with
[deploy/docker-compose.local.yml](deploy/docker-compose.local.yml):

```bash
docker compose -f deploy/docker-compose.local.yml up -d
```

It binds the middleware to `127.0.0.1` and uses the credentials expected by the exports below.
Stop it with `docker compose -f deploy/docker-compose.local.yml down` (add `-v` to also remove
its data volumes). Production deployments use an external PostgreSQL, Redis, RabbitMQ, and
Elasticsearch instead.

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

Apply the schema migrations once with `bash scripts/bootstrap-db.sh`, then run each application in
its own terminal. Start the management service first: its startup initializers create the root
organization, default app groups, settings, and the `parsonbyte` administrator, and write the
generated password to `~/.brainid/secrets/initialAdminPassword`. Set
`BRAINID_INITIAL_PASSWORD_TYPE=value` and `BRAINID_INITIAL_PASSWORD_VALUE` before starting
`brainid-mgt` to choose a fixed initial password instead.

```bash
PORT=1898 cargo run -p brainid-mgt
PORT=1990 cargo run -p brainid-auth
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

For the web frontends, install dependencies from `web/` and start the development servers:

```bash
cd web
bun install --frozen-lockfile
bun run --filter @brainid/auth dev     # http://localhost:4400
bun run --filter @brainid/uc dev       # http://localhost:4200
bun run --filter @brainid/mgt dev      # http://localhost:4300
```

## Configuration

All BrainID-specific settings use environment variables with the `BRAINID_` prefix; the standard
runtime variables `RUST_LOG` and `TZ` apply as well. At startup each service loads defaults from
`config/default.toml` (override the path with `BRAINID_CONFIG_FILE`); every environment variable
overrides the matching `[env]` entry in that file. Every setting `NAME` can also be supplied as a
secret file with `NAME_FILE=/path/to/file`: the file is trimmed and used when the explicit
environment variable is unset or empty, and an explicit non-empty environment variable always
wins (`*_FILE`). The Compose files pass the following settings through; `deploy/.env.example`
lists the complete set. SDK configuration is documented in the individual
`platform/oapi-sdk-*/README.md` files.

| Variable | Default | Purpose |
| --- | --- | --- |
| `BRAINID_DATASOURCE_URL` | `jdbc:postgresql://host.docker.internal:5432/brainid` | PostgreSQL URL; accepts `jdbc:postgresql://` or `postgres://` |
| `BRAINID_DATASOURCE_USERNAME` / `BRAINID_DATASOURCE_PASSWORD` | `brainid` / required | PostgreSQL credentials |
| `BRAINID_REDIS_HOST` / `BRAINID_REDIS_PORT` / `BRAINID_REDIS_PASSWORD` | `host.docker.internal` / `6379` / empty | Redis connection; scheme, host and port are validated at startup |
| `BRAINID_REDIS_DATABASE` | `9` | Redis database index |
| `BRAINID_REDIS_TLS` | `false` | Connect to Redis with `rediss://` (TLS via rustls, system trust store, certificate and hostname verification) |
| `BRAINID_RABBITMQ_HOST` / `BRAINID_RABBITMQ_PORT` | `host.docker.internal` / `5672` (TLS: `5671`) | RabbitMQ broker; scheme, host and port are validated at startup |
| `BRAINID_RABBITMQ_USERNAME` / `BRAINID_RABBITMQ_PASSWORD` | `brainid` / required | RabbitMQ credentials |
| `BRAINID_RABBITMQ_TLS` | `false` | Connect to RabbitMQ with `amqps://` (TLS via rustls, system trust store, certificate and hostname verification) |
| `BRAINID_ELASTICSEARCH_URIS` | `http://host.docker.internal:9200` | Elasticsearch endpoints |
| `BRAINID_UC_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | `*.localhost` | Public domains |
| `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | required | Client secrets registered in the Authentication Center |
| `BRAINID_AUTH_UC_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | required | The same secrets on the clients |
| `BRAINID_SERVER_*PUBLICBASEURL` | derived from domains | Public base URLs for OIDC issuers, callbacks, and links |
| `BRAINID_SERVER_AUTHINTERNALBASEURL` | Authentication Center public URL (container: `http://127.0.0.1:1990`) | Internal Authentication Center base URL for server-to-server OIDC token and JWKS calls; set this when the host publishes the container port on a different port or uses a split internal/public hostname |
| `BRAINID_HTTP_ONLY` | `true` | Serve plain HTTP; use `false` with `deploy/certs/` for built-in TLS |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | Host TLS port used in derived HTTPS URLs and redirects |
| `BRAINID_SESSION_COOKIE_DOMAIN` | empty | Shared parent domain for the four applications |
| `BRAINID_SESSION_COOKIE_SECURE` / `BRAINID_SESSION_COOKIE_SAME_SITE` | `true` / `none` | Session cookie attributes |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | empty | Extra trusted reverse-proxy ranges for right-to-left `X-Forwarded-For` resolution |
| `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` | `true` | Failed OAuth2 password grants count toward account lockout (the bypass switch is retired; lockout is always enforced); IP rate limiting also applies |
| `BRAINID_OPENAPI_ACCESSTOKENRATELIMIT` / `BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD` | `60` / `5` | Per-minute access-token request limit and consecutive failures before exponential backoff |
| `BRAINID_AUTH_REMEMBER_ME_KEY` | empty (legacy remember-me disabled) | Optional stable HMAC key for remember-me cookies; when blank, legacy remember-me cookies are rejected while session-id remember-me cookies still work |
| `BRAINID_SECURITY_AESMASTERKEY` (or `_FILE`) | empty (legacy `security.aes_secret` database row) | External base64 256-bit master key for encrypted secrets at rest; takes precedence over the legacy row, is validated at startup, and must not be stored in the database |
| `BRAINID_SECURITY_OUTBOUNDALLOWLOOPBACK` / `BRAINID_SECURITY_OUTBOUNDALLOWPRIVATE` | `false` / `false` | Allow loopback or private-network destinations for webhooks and logout notifications; keep disabled unless a trusted on-prem target requires it |
| `BRAINID_SECURITY_RATELIMITSAML` | `60` | Per-IP per-minute limit shared by SAML SSO/SLO and unified protocol login routes |
| `BRAINID_SECURITY_OTPHMACKKEY` | derived (master key / datasource password / ephemeral) | Optional dedicated HMAC key material for OTP codes stored at rest |
| `BRAINID_REQUEST_TIMEOUT_SECONDS` / `BRAINID_REQUEST_CONCURRENCY_LIMIT` | `60` / auth `512`, others `256` | Per-request timeout and in-flight request cap |
| `BRAINID_STORAGE_UPLOAD_CONCURRENCY` | `4` | Maximum concurrent storage uploads (capped at 32) |
| `BRAINID_INITIAL_PASSWORD_TYPE` | empty | Initial administrator only: set to `value` to use `BRAINID_INITIAL_PASSWORD_VALUE`; otherwise a random password is written to the password file at startup |
| `BRAINID_INITIAL_PASSWORD_VALUE` | empty | Initial administrator only: fixed password used when the type is `value` |
| `RUST_LOG` | `info` | `tracing` filter for application logs |

Deployment-only Compose variables: `BRAINID_VERSION` selects the release tag and `BRAINID_IMAGE`
overrides the full image reference (use `@sha256:<digest>` for an immutable pin). Redis and
RabbitMQ TLS keep certificate and hostname verification enabled and trust the operating system CA
store; for a private CA, add it to the container/host trust store (`ca-certificates` is installed
in the image). To keep the plaintext defaults, leave both `BRAINID_REDIS_TLS` and
`BRAINID_RABBITMQ_TLS` unset or `false`.

Operational tuning is available through `BRAINID_SECURITY_RATELIMITLOGIN` (20),
`BRAINID_SECURITY_RATELIMITOTPSEND` (5), `BRAINID_SECURITY_RATELIMITOTPVERIFY` (30),
`BRAINID_SECURITY_RATELIMITSAML` (60), `BRAINID_SCHEDULER_ENABLED`, and the
`BRAINID_MESSAGE_*` delivery retry settings. Encrypted secrets at rest (third-party credentials,
TOTP seeds, signing keys and app client secrets) use a versioned AES-256-GCM envelope; set
`BRAINID_SECURITY_AESMASTERKEY` (or point `BRAINID_SECURITY_AESMASTERKEY_FILE` at a read-only
0400 secret file) so the master key lives outside the database. Legacy unfixed ciphertext and
the `security.aes_secret` database fallback remain readable during migration and are re-encrypted
at startup when the external key is configured. Outbound webhooks and logout notifications reject
loopback, private, link-local and metadata destinations by default; opt in explicitly for
trusted on-prem integrations.

## Build and verify

```bash
bash scripts/verify-all.sh
```

This runs `cargo fmt --all --check`, `cargo clippy --workspace --all-targets -- -D warnings`,
`cargo test --workspace`, the deploy/config regression suite
(`python3 -m unittest discover -s scripts/tests`), and then the Authentication Center HTTP contract
smoke test (`apps/brainid-auth/tests/http_contract.rs`) against local PostgreSQL and Redis. To build the
workspace separately:

```bash
cargo build --workspace --locked
```

Verify all three platform SDKs independently:

```bash
bash platform/verify.sh
```

Web checks run from `web/` (Umi, Vitest, and Playwright run on Node.js 24; Bun is the package
manager and task runner):

```bash
cd web
bun install --frozen-lockfile
bun run version:check
bun run build:api-client
bun run typecheck
bun run test
```

`@brainid/api-client` is checked in and maintained alongside the committed OpenAPI contract.
Run `bun run openapi:check` to validate it with the Rust `openapi-client-check` tool;
CI rejects a client missing any contract operation or using a stale `apiBasePath`.

The Playwright smoke suite needs a running stack:

```bash
cd web
bunx playwright install chromium
bun run test:e2e
```

It expects the Authentication Center on `http://localhost:1990`, the User Center on
`http://localhost:1989`, and the Admin Console on `http://localhost:1898`. Override these with
`BRAINID_E2E_AUTH_URL`, `BRAINID_E2E_UC_URL`, and
`BRAINID_E2E_MGT_URL`; set `BRAINID_E2E_BROWSER_CHANNEL` to use an installed browser, and set
`BRAINID_E2E_ADMIN_PASSWORD` / `BRAINID_E2E_TARGET_PASSWORD` for the forced password reset.

`VERSIONS` is the single source of truth for the application version and uses the hybrid format
`MAJOR.MINOR.BUILD.PATCH+RYYYY` (for example `1.0.1.1+R2027`) defined in
`.agents/rules/versioning.md`. SemVer manifests (the root Cargo workspace, web manifests and SDK
packages) use the SemVer projection `MAJOR.MINOR.BUILD+RYYYY.PATCH`, Docker/OCI image tags and the
OpenAPI document name use `MAJOR.MINOR.BUILD.PATCH-RYYYY` (for example `1.0.1.1-R2027`), and Git
tags use `v<version>`. After changing `VERSIONS`, update `Cargo.toml` and the SDK manifests and
run `bun run version:sync` from `web/`; CI runs `bun run version:check` to reject drift.

Container images are built and pushed manually from a local machine; CI never logs in to or
publishes to a container registry. The release commit must have green CI (the release workflow
waits for the `CI` run on the same commit before creating the release). Base images, the Rust
toolchain (`1.101.0`, pinned in `rust-toolchain.toml` and the `Dockerfile`) and scanner images are
pinned by digest/tag; apt packages stay unpinned by design and their resolved versions are
recorded in the SBOM. After the version is on `main` and CI is green:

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

`--provenance=false --sbom=false` keeps the OCI index limited to the `linux/amd64` and `linux/arm64`
children required by `.agents/rules/release.md`; provenance and SBOM evidence are produced
separately below and as release assets. `SOURCE_DATE_EPOCH` is available for timestamp rewriting
when the build uses `--output type=image,push=true,rewrite-timestamp=true`.

Generate the release manifest and CycloneDX SBOM, sign the OCI index digest and the manifest with
cosign (key-based or keyless), and verify both with the local release tool:

```bash
# Key-based signing (keep the private key outside the repository, for example in a password manager).
bash scripts/release-sign.sh all --cosign-key /secure/path/cosign.key --cosign-pubkey /secure/path/cosign.pub
# Keyless signing uses the local OIDC identity; set COSIGN_CERTIFICATE_IDENTITY and
# COSIGN_CERTIFICATE_OIDC_ISSUER so the script can verify the bundle.
bash scripts/release-sign.sh all --keyless
```

Artifacts land in `out/release/<oci-version>/` (for example `out/release/1.0.1.1-R2027/`;
`release-manifest.json` with the commit, tag, OCI index and per-platform digests, binary SHA-256
values and SBOM digest; `brainid-sbom.cdx.json`; the manifest signature or bundle). Attach them to
the GitHub release and deploy by digest. Verify with:

```bash
docker buildx imagetools inspect "ccr.ccs.tencentyun.com/tolim/brainid:${IMAGE_TAG}"
cosign verify --key /secure/path/cosign.pub "ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>"
cosign verify-blob --key /secure/path/cosign.pub \
  --signature "out/release/${IMAGE_TAG}/release-manifest.sig" \
  "out/release/${IMAGE_TAG}/release-manifest.json"
```

Pin deployed images by setting `BRAINID_IMAGE=ccr.ccs.tencentyun.com/tolim/brainid@sha256:<index-digest>`
in `deploy/.env` (or a version tag via `BRAINID_VERSION`); the CI `e2e` job also scans the built
image with Trivy and publishes a CycloneDX SBOM artifact.

Security scanning and dependency policy are documented in
[`.github/security/README.md`](.github/security/README.md): Semgrep (`WARNING`/`ERROR` findings
new versus the base commit plus `.github/security/semgrep-rules`), a full-history gitleaks scan
with a commit-qualified baseline and a positive control on the historical leak commit, Trivy
filesystem and image scans, `cargo audit`, `cargo deny` (`deny.toml`), `bun audit`, dependency
review, vendor/bd-token tests and clippy, and CycloneDX SBOM artifacts. The gitleaks baseline
lists the 74 commit-qualified historical findings; never path-allowlist deployment files or real
secret values, and rotate the historical credentials that remain in git history.

Each application exposes `/actuator/health`, `/actuator/health/readiness`, and
`/actuator/health/liveness` on its own port. The container health check probes readiness and
nginx returns 404 for `/actuator/` so these endpoints stay internal. Actuator metrics are not
implemented.

## Contributing

Read [AGENTS.md](AGENTS.md) and the rules under [`.agents/rules`](.agents/rules) before changing
code. Pull requests merge with rebase or squash so `main` stays linear, and commits follow
Conventional Commits.

## Security

Do not report security vulnerabilities in public issues. Contact the repository owners privately
with reproduction steps and the affected version. Never commit credentials, tokens, private keys,
or production data.

## License

Copyright (C) 2026 ParsonByte.

BrainID is free software: you can redistribute it and/or modify it under the terms of the GNU
General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version.

BrainID is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See [LICENSE](LICENSE)
for the full text of the GNU General Public License; the English text governs.
