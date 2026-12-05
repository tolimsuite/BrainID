<p align="center">
  <img src="assets/BrainID.svg" alt="BrainID" width="128">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>Unified identity, single sign-on and fine-grained authorization.</strong>
</p>

<p align="center">
  A Java 25 platform that centralises login, OAuth 2.0 / OIDC, SAML 2.0, CAS and SCIM,<br>
  manages applications, roles and data policies, and gives every application one auditable<br>
  authorization decision — without application-owned login forms.
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue.svg"></a>
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-orange.svg">
  <img alt="Gradle 9.9.3" src="https://img.shields.io/badge/Gradle-9.9.3-02303A.svg">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-6DB33F.svg">
  <img alt="Version 0.1.0-alpha.1" src="https://img.shields.io/badge/version-0.1.0--alpha.1-success.svg">
</p>

<p align="center">
  <a href="README.md"><strong>English</strong></a> · <a href="README.zh.md">简体中文</a>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#repository-layout">Modules</a> ·
  <a href="#application-integration">Application integration</a> ·
  <a href="CONTRIBUTING.md">Contributing</a> ·
  <a href="LICENSE">License</a>
</p>

## What is BrainID?

BrainID is a self-hosted identity and access management platform. It gives a suite of
applications one unified login, one user directory and one authorization model. Applications
redirect to BrainID instead of rendering a login form; they do not store passwords or own user
tables.

Applications are registered in the BrainID management backend. Each one publishes a manifest that
declares its API, menu, button and dataset permissions. BrainID imports that catalog, and
administrators decide which users, groups and organizations receive which roles and data policies.

BrainID is not a developer portal: the management backend is the only place where applications,
roles, role members and data policies are configured.

## Why BrainID

- **One login for every application.** Interactive login, captcha, OTP, social providers, passkeys
  and remember-me are handled once, inside BrainID.
- **Standards first.** OAuth 2.0, OpenID Connect, SAML 2.0, CAS, JWT, token-based protocols and
  SCIM share the same user directory and session model.
- **Application-owned permission catalog.** Each application declares its API, menu, button and
  dataset permissions in `brainid-manifest.yaml`; BrainID fetches the manifest automatically.
- **Central authorization policy.** Applications declare *what permissions exist*. Roles, role
  members, row filters and column masks are configured by administrators in BrainID.
- **Data-aware decisions.** A permission check can return row filters and column masks, so an
  application can apply the same decision to queries, exports and caches.
- **Tenant isolation.** Institutions, users, applications, roles and policies are scoped by
  `instId`.
- **Operational visibility.** Login history, online sessions, application access, scheduled
  synchronization and manifest sync status are part of the management backend.
- **A real platform SDK.** Applications integrate through the OIDC SSO filter, the PDP client and
  the manifest endpoint without copying BrainID internals.

## Architecture

```text
                    ┌──────────────────────────────┐
   Browser / app ──▶│ brainid-gateway        :9000 │
                    │ Spring Cloud Gateway         │
                    └───────┬───────────────┬──────┘
                            │               │
              ┌─────────────▼──────┐   ┌────▼──────────────────┐
              │ brainid-sso        │   │ brainid-mgpt          │
              │ :9525              │   │ :9526                 │
              │ unified login      │   │ management backend    │
              │ OAuth2 · OIDC      │   │ apps · users · roles  │
              │ SAML · CAS · JWT   │   │ data policies · jobs  │
              └─────────┬──────────┘   └──────────┬────────────┘
                        │                         │
              ┌─────────▼─────────────────────────▼────────────┐
              │ brainid-communal                               │
              │ data · crypto · web · security · auth methods  │
              │ protocols · synchronizers · locks · storage    │
              └──────────────────────┬─────────────────────────┘
                                     │
                          PostgreSQL + Redis
```

`brainid-gateway` only routes prefixed business paths. `brainid-sso` owns interactive login and
protocol endpoints. `brainid-mgpt` owns the management API, manifest synchronization and scheduled
jobs. `brainid-communal` is a set of shared libraries used by both services. The platform SDK is not
deployed with BrainID; applications embed it.

## Repository layout

| Path | Purpose |
| --- | --- |
| `brainid-sso` | Unified login, OAuth 2.0 / OIDC authorization server, revocation, authorization decision API, SAML 2.0 / CAS / JWT / token-based endpoints |
| `brainid-mgpt` | Management backend: applications, identity, organizations, groups, permissions, roles, data policies, access, configuration, dashboard, files, history, sessions, synchronization and scheduled jobs |
| `brainid-gateway` | Spring Cloud Gateway on port `9000`; routes OAuth and management paths to their services |
| `brainid-communal` | Shared data model, crypto, datasource, web, lock, idempotency, storage and security libraries |
| `brainid-communal-authentications` | Authentication core, captcha, OTP, social providers and provider SPI |
| `brainid-communal-identitys` | Identity REST and SCIM endpoints |
| `brainid-communal-protocol` | Authorize, OAuth 2.0, CAS, SAML 2.0, JWT, token-based and extended API protocol adapters |
| `brainid-communal-synchronizers` | LDAP / Active Directory / JDBC synchronization plus DingTalk, Feishu and WeCom connectors |
| `brainid-platform` | Application SDK: `brainid-platform-sdk-core`, `-sso`, `-manifest` and `-spring` |
| `api-docs` | Generated OpenAPI document plus its Gradle generation and validation tasks |
| `gradle/libs.versions.toml` | Single source of dependency versions |
| `assets/BrainID.svg` | Project logo |

## Requirements

- JDK 25
- Gradle Wrapper 9.9.3 (included)
- PostgreSQL with the schema provisioned before startup (no bundled migrations)
- Redis reachable from every service instance; the default `SERVER_PERSISTENCE=2` keeps sessions,
  congress tickets, OTP codes and OTP rate-limit counters in Redis so login state is shared by the
  single-sign-on and management services and across replicas
- Docker (optional, for the Redis container used by database integration tests)

## Quick start

```bash
git clone https://github.com/tolimsuite/BrainID.git
cd BrainID
```

Configure PostgreSQL and Redis. The defaults expect the `brainid` database and user on
`localhost:5432`, and Redis on `localhost:6379`; override them with the `DATABASE_*` and `REDIS_*`
environment variables. Use `REDIS_HOST`, `REDIS_PORT` and `REDIS_PWD` for the Redis connection.

`SERVER_PERSISTENCE` selects the login state backend: `2` (default) uses Redis and is the only mode
shared across the single-sign-on and management services and across replicas; `0` keeps state in
process memory for single-node development and must not be used in production; `1` (JDBC) is
rejected at startup because congress tickets, refresh tokens and OTP state are not durable in that
mode. When Redis is unreachable the services fail fast with an error naming the configured Redis
address instead of falling back to per-process storage.

The SSO and management MFA switches are independent: `SSO_LOGIN_MFA` controls the login service and
`MGPT_LOGIN_MFA` controls the management console. The legacy shared `LOGIN_MFA` variable is still
read as a fallback for both services and is deprecated.

File uploads accept images, SAML metadata XML and trust certificates by default.
`FILE_UPLOAD_MAX_SIZE` sets the maximum upload size in bytes (default `2097152`), and
`FILE_UPLOAD_ALLOWED_TYPES` takes a comma-separated list of content types (default
`image/png,image/jpeg,image/gif,image/webp,application/xml,text/xml,application/x-x509-ca-cert,application/pkix-cert,application/x-pem-file`).
If you override `FILE_UPLOAD_ALLOWED_TYPES`, keep the XML and certificate types when SAML
metadata or certificate uploads are required.
The XML and certificate types exist for SAML metadata and trust certificates: XML uploads must be
well-formed (DTDs and external entities are rejected) and certificate uploads must parse as X.509;
every upload is still bounded by the size limit.

Set the required secrets before starting the services. See
[`brainid-mgpt/src/main/resources/config/README-SECRETS.md`](brainid-mgpt/src/main/resources/config/README-SECRETS.md)
for the JWT, reciprocal encryption, mail and SAML settings. Never commit these values.

Start the services in separate terminals:

```bash
./gradlew :brainid-sso:bootRun
./gradlew :brainid-mgpt:bootRun
./gradlew :brainid-gateway:bootRun
```

Provision the database schema before starting the services; BrainID does not create or migrate it
automatically. Deployments upgrading from a build without tenant-scoped uploads must also apply
[`db/ddl/brainid_file_upload_instid.sql`](db/ddl/brainid_file_upload_instid.sql), which adds and
indexes `brainid_file_upload.instid` and documents the optional backfill. Gateway health is
available at `http://localhost:9000/actuator/health`.

## Frontend

The three single-page applications live in `brainid-web` (npm workspaces, Node.js 24):

```bash
cd brainid-web
npm ci
npm run dev:sso     # http://localhost:4200
npm run dev:mgpt    # http://localhost:4201
npm run dev:portal  # http://localhost:4202
npm run mock:api    # optional mock API for UI work, http://localhost:9000
```

Vite reads configuration from the environment or `brainid-web/apps/*/.env.local`:

| Variable | App | Required | Purpose |
| --- | --- | --- | --- |
| `VITE_SSO_LOGIN_URL` | management console, portal | production build | Absolute SSO login page, e.g. `https://sso.example.com/login`. Development falls back to `http://localhost:4200/login`. |
| `VITE_PORTAL_URL` | SSO portal, management console | production build | Portal origin, e.g. `https://portal.example.com`. The SSO app uses it for sign-ins without a redirect target; the management console uses it for its portal entry. The origin is also trusted for redirects. Development falls back to `http://localhost:4202`. |
| `VITE_MGPT_URL` | portal | production build | Management console URL, e.g. `https://mgpt.example.com`. Development falls back to `http://localhost:4201`. |
| `VITE_ALLOWED_REDIRECT_ORIGINS` | SSO portal | production build | Comma-separated redirect origins, e.g. `https://sso.example.com,https://mgpt.example.com`. It must include the management console origin so `redirect_uri=https://mgpt.example.com/login/callback` is accepted. Same-origin redirects and the portal origin are always allowed. |
| `VITE_API_PROXY_TARGET` | all three | no | Dev-server proxy target for `/apis`; defaults to `http://localhost:9000`. |

A production build (`npm run build --workspace @brainid/sso`, `@brainid/mgpt`, or `@brainid/portal`)
fails with an explicit error when its required variable is missing or malformed. Development is not
blocked.

After sign-in, the SSO portal redirects to the requested application when the login request carries
a `redirect_uri`; otherwise it hands off to the portal homepage with a one-time congress ticket.

The application portal is available to every authenticated user. Administrators also see the
management console in the portal and can open it without signing in again; the console can open the
portal the same way. Both directions use an audience-bound congress tied to the current session, so
the portal audience cannot be exchanged for a management token. Signing out from either application
goes through the SSO logout route, clears remember-me, and returns to the portal.

BrainID keeps a single active session per user. A successful sign-in ends the user's previous
sessions, and signing out from any client (management console, portal, SAML logout or OIDC
RP-initiated logout) ends all sessions for that user. Access and refresh tokens issued to users stay
bound to their session and are rejected once it ends; client-credentials tokens are application
credentials and do not represent a user session.

The SSO portal treats the login capability fields returned by `/sign/login/get` (`mfaEnabled`,
`phoneLoginEnabled`, `qrEnabled`, `socialProviders`) as fail-closed: when a field is missing, that
sign-in method stays hidden. Deploy the backend that serves these fields before, or in the same
release as, this frontend. The minimum backend version is the one built from this branch; against
an older backend only username/password sign-in remains available.

## How authorization works

1. The application redirects the browser to the BrainID authorization endpoint with its OIDC
   `client_id`, PKCE challenge, `state`, `nonce` and requested scopes.
2. BrainID authenticates the user — password and captcha by default, with OTP, social login,
   passkeys or MFA where enabled — and issues an authorization code.
3. The application exchanges the code for tokens and validates the ID token against the BrainID
   JWKS.
4. For each protected request, the application calls the BrainID PDP, or lets the SDK filter call it,
   and receives an allow or deny decision.
5. When the decision carries a data obligation, the application applies the row filter and column
   masks before querying, exporting or caching data.

The PDP endpoint is:

```text
POST /apis/brainid.tolim.cn/v1alpha1/oauth/v20/authorizations/check
```

## Application integration

Every application is registered in the BrainID management backend. There is no separate developer
portal. The OIDC `client_id` is the application identity:

- a confidential web application configures `client_id` and `client_secret`;
- a public SPA or mobile application configures only `client_id` and uses Authorization Code with
  PKCE;
- the manifest `appId` must equal the `client_id`;
- the manifest never contains the client secret.

The application publishes its permission catalog at:

```text
GET /.well-known/brainid-manifest
```

BrainID fetches the manifest from the origin of the application's `loginUrl`:

- after an application is created or updated;
- every five minutes through the management scheduler when
  `brainid.job.cron.enable=true`;
- manually through `POST /apis/brainid.tolim.cn/v1alpha1/apps/{id}/manifest/sync`.

A manifest declares the catalog only:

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

Applications integrate through the four SDK modules. Publish them to your Maven repository first:

```groovy
implementation 'cn.tolim.brainid:brainid-platform-sdk-spring:0.1.0-SNAPSHOT'
```

The Spring Boot starter wires the OIDC client, the SSO servlet filter, the PDP client and the
manifest endpoint:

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

See [`brainid-platform/README.md`](brainid-platform/README.md) for the full SDK contract, publishing
instructions and data-request resolver example.

## Permission model

| Layer | Owner | Example |
| --- | --- | --- |
| API permission | Application manifest | `api:order:read` |
| Menu permission | Application manifest | `menu:order` |
| Button permission | Application manifest | `feature:order:refund` |
| Dataset and fields | Application manifest | `dataset:order`, `owner_id` |
| Role | BrainID management backend | `ORDER_READER` |
| Role member | BrainID management backend | user, group or organization |
| Data policy | BrainID management backend | row filter, column mask, condition |

The manifest answers **what permissions exist**. Roles answer **who receives them**, and data
policies answer **which rows and columns they may see**. Moving roles or data policies into an
application would let every application invent its own authorization model and break central
control.

## Build and test

```bash
./gradlew test                     # all module tests
./gradlew clean build              # compile, test and assemble
./gradlew :api-docs:generateOpenApiDocs  # regenerate the committed OpenAPI document
./gradlew :api-docs:validateOpenApiDocs  # validate the committed OpenAPI document
```

`api-docs/openapi/v3_0/apis_api_v1alpha1.json` is generated from the `brainid-mgpt` and
`brainid-sso` application contexts. Regenerate and commit it after changing controllers, request
types or response types. `./gradlew check` validates the committed document.

Database integration tests are tagged `database` and skipped by default. Enable them with Docker
(Testcontainers) or a test database URL:

```bash
./gradlew test -Pdb=true
BRAINID_TEST_DATABASE_URL=... ./gradlew test -Pdb=true
```

The test suite never calls an external identity provider. Protocol and synchronization tests use
deterministic fixtures or loopback servers.

## Project status

BrainID is at `0.1.0-alpha.1`. APIs, schema and the manifest format may change before `1.0`. Pin a
release tag for production deployments and read the migration notes before upgrading.

## Security

Please do not disclose vulnerabilities in public issues. Use GitHub's private security advisory on
<https://github.com/tolimsuite/BrainID> or contact TOLIM Technologies Pte. Ltd. privately with a
reproduction and the affected versions.

Never commit credentials, private keys, production keystores or production data. The repository
contains test-only keystores; deployment secrets must come from the environment or a secret
manager.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. Use short-lived branches,
Conventional Commits, and keep dependency versions in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## License

Copyright (C) 2026 TOLIM Technologies Pte. Ltd.

BrainID is free software: you can redistribute it and/or modify it under the terms of the
[GNU General Public License, version 3.0](LICENSE), as published by the Free Software Foundation.

BrainID is distributed in the hope that it will be useful, but **WITHOUT ANY WARRANTY**; without
even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
[GNU General Public License](LICENSE) for more details.

Because GPL-3.0 is a copyleft license, distributing a modified version requires making the
corresponding source available under the same license.
