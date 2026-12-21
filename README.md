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
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-orange.svg">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-6DB33F.svg">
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

It combines an OpenID Connect provider and login service, an end-user portal, an administration
console, and a machine-facing Open API. Business applications integrate through OIDC, JWT,
CAS, SAML, and form-based protocols, while administrators manage users, organizations, user groups,
applications, identity sources, sessions, and audit records in one console.

## Capabilities

- **Single sign-on.** One auth-service session plus OIDC redirects gives portal, console, and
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

```text
browser
   │
   ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐
│ auth SPA 1990 │  │portal SPA 1989│  │ mgt SPA  1898 │
└───────┬───────┘  └───────┬───────┘  └───────┬───────┘
        ▼                  ▼                  ▼
┌───────────────┐  ┌───────────────┐  ┌───────────────┐  ┌────────────────┐
│ brainid-auth  │  │brainid-portal │  │  brainid-mgt  │  │ brainid-open-api│
│ OIDC Provider │  │  OIDC Client  │  │  OIDC Client  │  │  access tokens  │
└───────┬───────┘  └───────┬───────┘  └───────┬───────┘  └───────┬────────┘
        └──────────────────┴──────────────────┴──────────────────┘
                                   │
                     ┌─────────────┼─────────────┐
                     ▼             ▼             ▼
               PostgreSQL        Redis      Elasticsearch
```

The four applications are separate Spring Boot deployments. They keep one session-id slot each
inside the shared parent-domain `__Secure-Session-Cookie-44wiygwj` (host-only by default; set
`BRAINID_SESSION_COOKIE_DOMAIN` to `.slainc.cn`); SSO is the auth-service session plus OIDC redirects. PostgreSQL stores the account and application data
through Liquibase migrations, Redis holds sessions, caches, and protocol state, and
Elasticsearch indexes audit events. The deployment image runs the four boot jars and nginx under
supervisord.

## Repository layout

| Path | Purpose |
| --- | --- |
| `brainid-auth/` | Login service and OIDC provider, including the login SPA |
| `brainid-portal/` | End-user portal; OIDC client; Form and JWT protocol endpoints |
| `brainid-mgt/` | Administration console; OIDC client |
| `brainid-open-api/` | Open API for business systems |
| `brainid-core/`, `brainid-communal/`, `brainid-support/`, `brainid-audit/` | Shared platform libraries |
| `brainid-authentication/`, `brainid-application/`, `brainid-protocol/`, `brainid-identity-source/`, `brainid-synchronizer/` | Login, application, protocol, and directory modules |
| `brainid-web/` | npm workspaces: `apps/auth`, `apps/portal`, `apps/mgt`, shared packages |
| `deploy/` | Compose files, nginx templates, supervisord, runtime scripts |
| `api-docs/` | OpenAPI aggregation and validation |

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
(`jdbc:postgresql://host.docker.internal:5432/brainid`), Redis (`host.docker.internal:6379`),
RabbitMQ (`host.docker.internal:5672`), and Elasticsearch (`http://host.docker.internal:9200`) on
the Docker host; point `SPRING_DATASOURCE_*`, `SPRING_DATA_REDIS_*`, `SPRING_RABBITMQ_*`, `BRAINID_ELASTICSEARCH_URIS`, and
`SPRING_ELASTICSEARCH_*` at your own instances when they live elsewhere. The application is
published on host `8080` (HTTP) and on the port configured by `BRAINID_HTTPS_PUBLIC_PORT`
(TLS, default `8443`, container port `8443`) and starts in plain-HTTP mode on the
`*.localhost` domains, so
`http://portal.localhost:8080` works once the middleware is reachable (browsers resolve
`*.localhost` to the local machine; add hosts entries if yours does not).
Every setting is an environment variable with a default — put overrides in `deploy/.env` next
to the compose file and pass it with `--env-file deploy/.env` (or run Compose from `deploy/`).
Overrides cover middleware connection settings, domains (`BRAINID_*_DOMAIN`), OIDC client
secrets (`BRAINID_AUTH_*_SECRET`, `BRAINID_AUTH_CLIENTS_*_SECRET`), ports
(`BRAINID_HTTP_PORT`, `BRAINID_HTTPS_PUBLIC_PORT`), and the public base URLs
(`BRAINID_SERVER_*PUBLICBASEURL`).

For TLS, put `fullchain.pem` and `privkey.pem` in `deploy/certs/`, point the four domains at
the host, set `BRAINID_HTTP_ONLY=false`, set `BRAINID_HTTPS_PUBLIC_PORT` to the externally
reachable TLS port (default `8443`), switch the public base URLs to the `https://` addresses
including that port when it is not `443`, and set `BRAINID_SESSION_COOKIE_DOMAIN` to the shared
parent domain of the four hosts (for example `.example.com`). Set
`SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=none` only when a cross-site POST must carry the session
cookie. To build the image locally with another tag instead, run
`docker build -t ccr.ccs.tencentyun.com/tolim/brainid:<version> .`
first and set `BRAINID_VERSION` to that tag. The HTTP listener redirects to HTTPS on
`BRAINID_HTTPS_PUBLIC_PORT`; set it to `443` when an upstream proxy publishes HTTPS on the
default port so redirects omit the port.

`deploy/docker-compose-1panel.yml` is the private 1Panel deployment: it runs only the
application container, attaches to the external `1panel-network` so the middleware resolves by
container name, and publishes host `18080`. It does not carry credentials inline. Copy
`deploy/.env.example` to `deploy/.env`, replace every placeholder, and start it with
`docker compose --env-file deploy/.env -f deploy/docker-compose-1panel.yml up -d`. The env file
must define `SPRING_DATASOURCE_PASSWORD`, `SPRING_DATA_REDIS_PASSWORD`,
`SPRING_RABBITMQ_PASSWORD`, `SPRING_ELASTICSEARCH_PASSWORD`, `BRAINID_AUTH_CLIENTS_PORTAL_SECRET`,
`BRAINID_AUTH_CLIENTS_MGT_SECRET`, `BRAINID_AUTH_PORTAL_CLIENT_SECRET`, and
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

All four processes use RabbitMQ through the `brainid-rabbitmq` module. Configuration refresh
requests are broadcast to every instance, auth-session destruction publishes a session
revocation event so client applications can discard their local sessions, and mail and SMS
deliveries are consumed from durable work queues with a 10-minute message TTL, retry queues and
dead-letter queues; failed deliveries and session revocations are retried up to three times
30 seconds apart. OIDC back-channel logout is still used for OIDC clients. The broker is
required at runtime and is checked by each application's readiness probe.

| Service | Address |
| --- | --- |
| Portal | `http://portal.localhost:8080` |
| Console | `http://mgt.localhost:8080` |
| Auth | `http://sso.localhost:8080` |
| Open API | `http://openapi.localhost:8080` |
| Health check | `GET /healthz` on each domain |

The first start creates the administrator `parsonbyte` with a random password written to
`/data/.brainid/secrets/initialAdminPassword` inside the container, and forces a password change
on first sign-in.

### Run from source

Requirements: JDK 25, Node.js 24, and reachable PostgreSQL, Redis, and Elasticsearch.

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

Run one application per terminal:

```bash
./gradlew :brainid-auth:bootRun
./gradlew :brainid-mgt:bootRun
./gradlew :brainid-portal:bootRun
./gradlew :brainid-open-api:bootRun
```

Start the SPAs from `brainid-web/`:

```bash
npm ci
npm run dev -w @brainid/auth     # http://localhost:4400
npm run dev -w @brainid/portal   # http://localhost:4200
npm run dev -w @brainid/mgt      # http://localhost:4300
```

For source runs the initial administrator password is written to
`~/.brainid/secrets/initialAdminPassword`. Pass
`-Dinitial.password.type=value -Dinitial.password.value=<password>` to the console to choose a
fixed value instead.

## Configuration

The applications use standard Spring Boot configuration. The Compose file maps the following
variables:

<details>
<summary>Environment variables</summary>

| Variable | Default | Purpose |
| --- | --- | --- |
| `POSTGRES_HOST` / `POSTGRES_PORT` / `POSTGRES_DB` | required / `5432` / `brainid` | PostgreSQL connection |
| `POSTGRES_USER` / `POSTGRES_PASSWORD` | `brainid` / required | PostgreSQL credentials |
| `POSTGRES_PARAMS` | empty | Extra JDBC URL parameters, for example `?sslmode=require` |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | required / `6379` / empty | Redis connection |
| `SPRING_RABBITMQ_HOST` / `SPRING_RABBITMQ_PORT` | `host.docker.internal` / `5672` | RabbitMQ broker |
| `SPRING_RABBITMQ_USERNAME` / `SPRING_RABBITMQ_PASSWORD` | `brainid` / `brainid` | RabbitMQ credentials |
| `BRAINID_ELASTICSEARCH_URIS` | required | Elasticsearch endpoints |
| `ELASTICSEARCH_USERNAME` / `ELASTICSEARCH_PASSWORD` | empty | Elasticsearch credentials |
| `BRAINID_PORTAL_DOMAIN` / `BRAINID_MGT_DOMAIN` / `BRAINID_AUTH_DOMAIN` / `BRAINID_OPENAPI_DOMAIN` | required | Public domains |
| `BRAINID_AUTH_CLIENTS_PORTAL_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET` | required | Shared secrets registered in the auth service |
| `BRAINID_AUTH_PORTAL_CLIENT_SECRET` / `BRAINID_AUTH_MGT_CLIENT_SECRET` | required | The same secrets on the clients |
| `BRAINID_HTTP_ONLY` | `true` | Serve HTTP only; use behind an external TLS terminator |
| `BRAINID_HTTPS_PUBLIC_PORT` | `8443` | Host TLS port and the port used in derived HTTPS URLs and redirects |
| `BRAINID_SERVER_TRUSTEDPROXYCIDRS` | empty | Extra trusted reverse-proxy CIDRs (comma separated). The rightmost `X-Forwarded-For` entry outside loopback and these ranges is the client IP; set the proxy ranges when running behind an external TLS proxy such as 1Panel |
| `AUTH_JAVA_OPTS` / `MGT_JAVA_OPTS` / `PORTAL_JAVA_OPTS` / `OPENAPI_JAVA_OPTS` | empty | JVM options per process |
| `TZ` | `Asia/Shanghai` | Container time zone |

</details>

Each process derives its public base URL from its domain and TLS mode; override
`BRAINID_SERVER_[AUTH|MGT|PORTAL|OPENAPI]PUBLICBASEURL` when the external URL differs from the
domain. Behind an external TLS reverse proxy (such as 1Panel), set
`BRAINID_SERVER_TRUSTEDPROXYCIDRS` to the proxy address ranges that connect to the container;
the applications walk `X-Forwarded-For` from the right, skip trusted proxies, and use the
resolved client IP for authentication rate limits, audit geolocation and security logs.
Sensitive values belong in environment variables or a secret manager, never in the
repository.

Open API access tokens are authorized per application: administrators select the allowed scopes
(read/write for users, organizations and app accounts) and the manageable organization subtree
(including its descendants) in Application → Application Configuration. Applications without
configured permissions are denied Open API access, and existing applications must be
reconfigured after upgrading. Failed mail and SMS deliveries enter a 30-second retry queue and
are retried up to three times before remaining in the dead-letter queue with an error log;
session revocation messages use the same retry limit.

## Build and test

```bash
./gradlew build                    # compile, test, validate the committed OpenAPI document
```

Web checks run from `brainid-web/`:

```bash
npm ci
npm run typecheck
npm test
npm run build:api-client
npm run version:check
```

`VERSIONS` is the single source of truth for the application version. After changing it, run
`npm run version:sync` from `brainid-web/` to update every workspace and the generated version
module; CI runs `npm run version:check` to reject drift.

The Playwright smoke suite needs the full stack:

```bash
npx playwright install chromium
npm run test:e2e
```

It expects the auth service on `http://localhost:1990`, the portal on `http://localhost:1989`,
and the console on `http://localhost:1898`. Override with `BRAINID_E2E_AUTH_URL`,
`BRAINID_E2E_PORTAL_URL`, and `BRAINID_E2E_MGT_URL`, and set
`BRAINID_E2E_ADMIN_PASSWORD` and `BRAINID_E2E_TARGET_PASSWORD` for the forced password reset.

Each application exposes `/actuator/health`, `/actuator/health/readiness` (readiness state,
PostgreSQL, Redis, Elasticsearch), and `/actuator/metrics` on its own port. The container health
check probes readiness; nginx returns 404 for `/actuator/` so the endpoints stay internal.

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
