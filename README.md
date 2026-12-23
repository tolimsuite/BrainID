<p align="center">
  <img src="brainid-web/apps/auth/public/ui-assets/BrainID.svg" alt="BrainID" width="88" height="88">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>One identity across every system.</strong>
</p>

<p align="center">
  Sign-in, accounts, applications, identity sources, sessions, and audit share one platform.<br>
  BrainID is a self-hosted enterprise identity provider and account center.
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Rust 2024" src="https://img.shields.io/badge/Rust-2024-DEA584.svg">
  <img alt="axum 0.8" src="https://img.shields.io/badge/axum-0.8-000000.svg">
  <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-17-4169E1.svg">
  <img alt="React 19" src="https://img.shields.io/badge/React-19-61DAFB.svg">
</p>

<p align="center">
  <a href="README.md"><strong>English</strong></a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#build-and-test">Build and test</a> ·
  <a href="AGENTS.md">Contributing</a> ·
  <a href="#security">Security</a> ·
  <a href="#license">License</a>
</p>

## What is BrainID

BrainID is an enterprise identity and access management platform.

It combines an OpenID Connect provider and login service, a user center (UC), an administration
console, and a machine-facing Open API. Business applications integrate through OIDC, JWT,
CAS, SAML, and form-based protocols, while administrators manage users, organizations, user groups,
applications, identity sources, sessions, and audit records in one console.

The backend is written in Rust and is the only implementation: the original Java backend has been
removed. The Cargo workspace contains four applications (`apps/`) and their shared libraries
(`crates/`), and the web frontends live in the Bun workspace `brainid-web/`.

## Capabilities

- **Single sign-on.** One auth-service session plus OIDC redirects gives the UC, console, and
  business applications a shared login. Logout propagates through RP-initiated and back-channel
  logout.
- **Every login channel.** Password, email/SMS OTP, DingTalk, Feishu, and identity binding are
  part of the same login chain and share the same risk controls.
- **Account and application management.** Users, the organization tree, user groups,
  applications and application groups, credentials, and access policies live in one model.
- **Identity source sync.** Departments and users are pulled from DingTalk and Feishu and
  reconciled by origin, source, and external identity.
- **Security and audit.** Password policy, login lockout, session monitoring, geo-IP, sensitive
  operation audit, and login analytics are built in.

## Architecture

<p align="center">
  <img src="assets/brainid-architecture.en.svg" alt="BrainID system architecture" width="100%">
</p>

The backend is a Rust Cargo workspace: four [axum](https://github.com/tokio-rs/axum) applications
on Tokio (`apps/brainid-auth`, `apps/brainid-uc`, `apps/brainid-mgt`, `apps/brainid-open-api`) and
shared libraries under `crates/` (support, communal, core, protocol, authentication, application,
identity source, audit, messaging, and synchronizer crates). The four applications keep one
session-id slot each inside the shared parent-domain `__Secure-Session-Cookie-44wiygwj`
(host-only by default; set `BRAINID_SESSION_COOKIE_DOMAIN` to `.slainc.cn`); SSO is the
auth-service session plus OIDC redirects. PostgreSQL stores the account and application data using
the schema initialized from `rust/db/schema.sql`, Redis holds sessions, caches, and protocol state, Elasticsearch
indexes audit events, and RabbitMQ carries configuration refresh, session revocation, and
mail/SMS delivery. The deployment image runs the four Rust binaries and nginx under supervisord.

## Repository layout

| Path | Purpose |
| --- | --- |
| `apps/brainid-auth/` | Login service and OIDC provider, including the login SPA |
| `apps/brainid-uc/` | User Center (UC); OIDC client; Form, JWT, CAS and SAML protocol endpoints |
| `apps/brainid-mgt/` | Administration console API; OIDC client |
| `apps/brainid-open-api/` | Open API for business systems |
| `crates/` | Shared Rust libraries: `brainid-support`, `brainid-communal`, `brainid-core`, `brainid-rabbitmq`, `brainid-audit`, `brainid-synchronizer`, and the `brainid-application`, `brainid-authentication`, `brainid-identity-source`, and `brainid-protocol` crate groups |
| `brainid-web/` | Bun workspaces: `apps/auth`, `apps/uc`, `apps/mgt`, shared packages, and the Playwright E2E suite |
| `deploy/` | Compose files, nginx templates, supervisord, runtime scripts |
| `rust/` | Rust workspace notes, deployment guide, and recorded verification evidence |
| `api-docs/` | Committed OpenAPI contract (`openapi/v3_0/apis_api_<version>.json`) |

## Quick start

### Run the full service with Docker Compose

Requirements: Docker and Compose, plus reachable PostgreSQL, Redis, RabbitMQ, and Elasticsearch instances.

The image is published to Tencent Cloud Container Registry for `linux/amd64` and `linux/arm64`; log in once before pulling it.

```bash
docker login ccr.ccs.tencentyun.com
docker compose -f deploy/docker-compose.yml up -d
```

`deploy/docker-compose.yml` is the general-purpose stack: it runs only the application
container and expects the middleware services to be external. The defaults resolve PostgreSQL
(`SPRING_DATASOURCE_URL` defaults to `jdbc:postgresql://host.docker.internal:5432/brainid`; the
Rust apps accept either the JDBC form or a plain `postgres://` URL), Redis
(`host.docker.internal:6379`), RabbitMQ (`host.docker.internal:5672`), and Elasticsearch
(`http://host.docker.internal:9200`) on the Docker host; point `SPRING_DATASOURCE_*`,
`SPRING_DATA_REDIS_*`, `SPRING_RABBITMQ_*`, and `BRAINID_ELASTICSEARCH_URIS` at your own
instances when they live elsewhere. The application is
published on host `8080` (HTTP) and on the port configured by `BRAINID_HTTPS_PUBLIC_PORT`
(TLS, default `8443`, container port `8443`) and starts in plain-HTTP mode on the
`*.localhost` domains, so `http://uc.localhost:8080` works once the middleware is reachable
(browsers resolve `*.localhost` to the local machine; add hosts entries if yours does not).
Every setting is an environment variable with a default — put overrides in `deploy/.env` next
to the compose file and pass it with `--env-file deploy/.env` (or run Compose from `deploy/`).
Overrides cover middleware connection settings, domains (`BRAINID_*_DOMAIN`), OIDC client
secrets (`BRAINID_AUTH_*_SECRET`, `BRAINID_AUTH_CLIENTS_*_SECRET`), ports
(`BRAINID_HTTP_PORT`, `BRAINID_HTTPS_PUBLIC_PORT`), and the public base URLs
(`BRAINID_SERVER_*PUBLICBASEURL`).

A fresh PostgreSQL database needs the BrainID schema and baseline data before the applications
start. The Rust applications do not run database migrations themselves: run
`bash rust/scripts/bootstrap-db.sh` with the `SPRING_DATASOURCE_*` variables set (it uses
`psql`, or a Dockerized `postgres:17-alpine` client when `psql` is absent, and Node.js 24.7+
when it creates the administrator or AES secret) and `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` set to
the password for the baseline `parsonbyte` administrator. The script applies `rust/db/schema.sql`
when the schema is absent, seeds baseline data from `rust/db/seed.sql`, and is idempotent: an
existing administrator is never overwritten. On a fresh database it generates a random
`security.aes_secret` (the optional `BRAINID_BOOTSTRAP_AES_SECRET` overrides it), and existing
secrets are preserved. See [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md) for details.

For TLS, put `fullchain.pem` and `privkey.pem` in `deploy/certs/`, point the four domains at
the host, set `BRAINID_HTTP_ONLY=false`, set `BRAINID_HTTPS_PUBLIC_PORT` to the externally
reachable TLS port (default `8443`), switch the public base URLs to the `https://` addresses
including that port when it is not `443`, and set `BRAINID_SESSION_COOKIE_DOMAIN` to the shared
parent domain of the four hosts (for example `.example.com`). Set
`SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=none` only when a cross-site POST must carry the session
cookie. To build the image locally with another tag instead, run
`docker build -t ccr.ccs.tencentyun.com/tolim/brainid:<version> .`
first and set `BRAINID_VERSION` to that tag. For a local fast-path build, run
`bash rust/scripts/build-rust-deploy.sh` to produce `brainid-rust:local`, then start with the
overlay `docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d`.
The HTTP listener redirects to HTTPS on `BRAINID_HTTPS_PUBLIC_PORT`; set it to `443` when an upstream proxy publishes HTTPS on the
default port so redirects omit the port.

`deploy/docker-compose-1panel.yml` is the private 1Panel deployment: it runs only the
application container, attaches to the external `1panel-network` so the middleware resolves by
container name, and publishes host `18080`. It does not carry credentials inline. Copy
`deploy/.env.example` to `deploy/.env`, replace every placeholder, and start it with
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`. The env file
must define `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATA_REDIS_PASSWORD`,
`SPRING_RABBITMQ_PASSWORD`, `SPRING_ELASTICSEARCH_PASSWORD`, `BRAINID_AUTH_CLIENTS_UC_SECRET`,
`BRAINID_AUTH_CLIENTS_MGT_SECRET`, `BRAINID_AUTH_UC_CLIENT_SECRET`, and
`BRAINID_AUTH_MGT_CLIENT_SECRET`. The original seven credentials appeared in earlier repository
revisions; rotate every one of them before deploying from this revision, and replace the new
RabbitMQ credentials as well. The 1Panel deployment sits behind an external TLS reverse proxy,
so `BRAINID_SERVER_TRUSTEDPROXYCIDRS` is required and must contain the proxy address ranges
that actually connect to the container (for example `172.18.0.0/16`); compose refuses to
start when it is empty. Without it the application resolves the proxy IP for every client
and shares the per-IP login/OTP rate limits. The private
deployment expects the RabbitMQ service on `1panel-network` at `rabbitmq-brainid` by default;
override `SPRING_RABBITMQ_HOST` when it has another container name.

### RabbitMQ messaging

All four processes use RabbitMQ through the `brainid-rabbitmq` crate (a `lapin` AMQP client).
Configuration refresh requests are broadcast to every instance, auth-session destruction
publishes a session revocation event so client applications can discard their local sessions,
and mail and SMS deliveries are consumed from durable work queues with a 10-minute message TTL,
retry queues and dead-letter queues; failed deliveries and session revocations are retried up to
three times 30 seconds apart. OIDC back-channel logout is still used for OIDC clients. The broker
is required for mail/SMS delivery and session revocation; without any `SPRING_RABBITMQ_*` setting
the applications skip consumers and connection attempts (useful for single-process local runs).

| Service | Address |
| --- | --- |
| UC | `http://uc.localhost:8080` |
| Console | `http://mgt.localhost:8080` |
| Auth | `http://sso.localhost:8080` |
| Open API | `http://openapi.localhost:8080` |
| Health check | `GET /healthz` on each domain |

The baseline administrator is `parsonbyte`, seeded by the database bootstrap with the password
from `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` (or the `BRAINID_E2E_ADMIN_PASSWORD` fallback). Existing
databases keep their current administrator; there is no first-boot password generator in the Rust
applications. See [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md).

### Run from source

Requirements: the Rust toolchain selected by `rust-toolchain.toml` (stable with `rustfmt` and
`clippy`), Node.js 24, Bun 1.5.0, and reachable PostgreSQL and Redis. RabbitMQ and Elasticsearch
are needed for mail/SMS delivery, session revocation, and audit queries.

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

Set `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` and prepare the database with `bash rust/scripts/bootstrap-db.sh` (see [rust/DB_BOOTSTRAP.md](rust/DB_BOOTSTRAP.md)), then run one application per terminal:

```bash
PORT=1990 cargo run -p brainid-auth
PORT=1898 cargo run -p brainid-mgt
PORT=1989 cargo run -p brainid-uc
PORT=1988 cargo run -p brainid-open-api
```

Install dependencies and start the SPAs from `brainid-web/` (Bun manages dependencies and scripts;
Umi still runs on Node.js):

```bash
bun install --frozen-lockfile
bun run --filter @brainid/auth dev     # http://localhost:4400
bun run --filter @brainid/uc dev       # http://localhost:4200
bun run --filter @brainid/mgt dev      # http://localhost:4300
```

## Configuration

The Rust applications read environment variables directly. Spring-compatible variable names are
kept for the settings that existed before the rewrite (for example `SPRING_DATASOURCE_URL`,
`SPRING_DATA_REDIS_*`, and `SPRING_RABBITMQ_*`). The Compose file maps the following runtime
variables; bootstrap-only rows are marked.

<details>
<summary>Environment variables</summary>

| Variable | Default | Purpose |
| --- | --- | --- |
| `TZ` | `Asia/Shanghai` | Container time zone |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://host.docker.internal:5432/brainid` | PostgreSQL URL; a `jdbc:postgresql://` URL or a plain `postgres://` URL |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | `brainid` / `brainid` | PostgreSQL credentials |
| `SPRING_DATA_REDIS_HOST` / `SPRING_DATA_REDIS_PORT` / `SPRING_DATA_REDIS_PASSWORD` | `host.docker.internal` / `6379` / empty | Redis connection |
| `SPRING_DATA_REDIS_DATABASE` | `9` | Redis database index |
| `SPRING_RABBITMQ_HOST` / `SPRING_RABBITMQ_PORT` | `host.docker.internal` / `5672` | RabbitMQ broker |
| `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD` | `brainid` / `brainid` | RabbitMQ credentials |
| `BRAINID_ELASTICSEARCH_URIS` | `http://host.docker.internal:9200` | Elasticsearch endpoints |
| `SPRING_ELASTICSEARCH_USERNAME` / `SPRING_ELASTICSEARCH_PASSWORD` | empty | Passed by the Compose file for compatibility; the Rust Elasticsearch client currently reads only `BRAINID_ELASTICSEARCH_URIS` (no basic-auth support) |
| `BRAINID_UC_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | `*.localhost` | Public domains |
| `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | required | Shared secrets registered in the auth service |
| `BRAINID_AUTH_UC_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | required | The same secrets on the clients |
| `BRAINID_HTTP_ONLY` | `true` | Serve HTTP only; use behind an external TLS terminator |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | Host TLS port and the port used in derived HTTPS URLs and redirects |
| `BRAINID_SESSION_COOKIE_DOMAIN` | empty | Parent domain shared by the four applications (`host-only` when empty) |
| `BRAINID_AUTH_REMEMBER_ME_KEY` | empty | Optional stable signing key for remember-me tokens; generated per boot when empty |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | empty | Extra trusted reverse-proxy CIDRs (comma separated). The rightmost `X-Forwarded-For` entry outside loopback and these ranges is the client IP; set the proxy ranges when running behind an external TLS proxy such as 1Panel |
| `SERVER_SERVLET_SESSION_COOKIE_SECURE` | `true` | Add `Secure` to session cookies |
| `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE` | `lax` | `SameSite` mode of session cookies |
| `RUST_LOG` | `info` | `tracing` filter for application logs |
| `BRAINID_BOOTSTRAP_ADMIN_PASSWORD` | required for a new admin | Bootstrap only: password for the seeded `parsonbyte` administrator; `BRAINID_E2E_ADMIN_PASSWORD` is accepted as a fallback |
| `BRAINID_BOOTSTRAP_AES_SECRET` | empty (randomly generated) | Bootstrap only: optional base64-encoded 32-byte key for the initial `security.aes_secret`; a random key is generated when absent |

</details>

Each process derives its public base URL from its domain and TLS mode through
`deploy/scripts/run-rust.sh`; override `BRAINID_SERVER_[AUTH|MGT|UC|OPENAPI]PUBLICBASEURL` when
the external URL differs from the domain. Behind an external TLS reverse proxy (such as 1Panel),
set `BRAINID_SERVER_TRUSTEDPROXYCIDRS` to the proxy address ranges that connect to the container;
the applications walk `X-Forwarded-For` from the right, skip trusted proxies, and use the
resolved client IP for authentication rate limits, audit geolocation and security logs.
Sensitive values belong in environment variables or a secret manager, never in the
repository.

Optional tuning: `BRAINID_SECURITY_RATELIMITLOGIN`, `BRAINID_SECURITY_RATELIMITOTPSEND`, and
`BRAINID_SECURITY_RATELIMITOTPVERIFY` (defaults 20 login attempts, 5 OTP sends, and 30 OTP
verifications per minute); `BRAINID_SCHEDULER_ENABLED` (default enabled) and the E2E-only
`BRAINID_SCHEDULER_CRON_OVERRIDE`; `BRAINID_MESSAGE_MAIL_MAX_ATTEMPTS`,
`BRAINID_MESSAGE_MAIL_RETRY_BACKOFF_MILLIS`, and `BRAINID_MESSAGE_MAIL_SEND_INTERVAL_MILLIS`.

Open API access tokens are authorized per application: administrators select the allowed scopes
(read/write for users, organizations and app accounts) and the manageable organization subtree
(including its descendants) in Application → Application Configuration. Applications without
configured permissions are denied Open API access, and existing applications must be
reconfigured after upgrading. Failed mail and SMS deliveries enter a 30-second retry queue and
are retried up to three times before remaining in the dead-letter queue with an error log;
session revocation messages use the same retry limit.

## Build and test

```bash
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
cargo build --workspace
bash rust/scripts/verify-all.sh   # fmt, clippy, workspace tests, and the recorded HTTP replays
```

`rust/scripts/verify-all.sh` runs the format, lint, and unit-test checks, then replays the
recorded HTTP suites against the four Rust binaries using `rust-anything` and a local
PostgreSQL/Redis/RabbitMQ/Elasticsearch stack (314 cases: auth, UC, management, and Open API).
See [rust/README.md](rust/README.md) for the test fixtures and per-suite evidence.

Web checks run from `brainid-web/` (Umi, Vitest, and Playwright still run on Node.js):

```bash
bun install --frozen-lockfile
bun run typecheck
bun run test
bun run build:api-client
bun run version:check
```

`@brainid/api-client` is generated from the committed OpenAPI contract with `bun run openapi:generate`
(the `openapi-generator-cli` tool needs Java 25); CI fails when the generated client drifts from the
contract.

`VERSIONS` is the single source of truth for the application version. The root
`Cargo.toml` `[workspace.package].version` mirrors it, and the Docker image tag and the OpenAPI
document name derive from it. After changing it, update the Cargo workspace version and run `bun run version:sync`
from `brainid-web/` to update every workspace version and the generated version module; CI runs
`bun run version:check` to reject drift.

The Playwright smoke suite needs the full stack:

```bash
cd brainid-web
bunx playwright install chromium        # or use an installed browser: BRAINID_E2E_BROWSER_CHANNEL=chrome
bun run test:e2e
```

It expects the auth service on `http://localhost:1990`, the UC on `http://localhost:1989`,
and the console on `http://localhost:1898`. Override with `BRAINID_E2E_AUTH_URL`,
`BRAINID_E2E_UC_URL`, and `BRAINID_E2E_MGT_URL`, and set
`BRAINID_E2E_ADMIN_PASSWORD` and `BRAINID_E2E_TARGET_PASSWORD` for the forced password reset.

Each application exposes `/actuator/health`, `/actuator/health/readiness`,
`/actuator/health/liveness`, on its own port. The container health check probes readiness and
nginx returns 404 for `/actuator/` so the endpoints stay internal. The Rust backend does not
implement the former actuator metrics endpoint.

## Contributing

Read [AGENTS.md](AGENTS.md) and the rules under [`.agents/rules`](.agents/rules) before changing
code. Pull requests merge with rebase or squash so `main` stays linear.

## Security

Do not report security vulnerabilities in public issues. Contact the repository owners
privately with reproduction steps and the affected version. Never commit credentials, tokens,
private keys, or production data.

## License

Copyright (C) 2026 ParsonByte.

BrainID is free software: you can redistribute it and/or modify it under the terms of the GNU
General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version.

BrainID is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See [LICENSE](LICENSE)
for the full text of the GNU General Public License; the English text governs.
