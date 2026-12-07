<p align="center">
  <img src="assets/BrainID.svg" alt="BrainID" width="128">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>Unified identity, single sign-on and centralized authorization.</strong>
</p>

<p align="center">
  A Java 25 platform for sign-in, OAuth 2.0 / OIDC, SAML 2.0, CAS and SCIM,<br>
  with applications, users, roles and resource permissions managed in one place.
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

## What BrainID is

BrainID is a self-hosted identity and access management platform. Applications redirect users to BrainID for sign-in instead of implementing login pages, storing passwords or maintaining their own user directory.

It combines an interactive sign-in service, a user center, a management console and machine-facing APIs. Authorization is centralized RBAC: applications register their resources and permission codes, and administrators grant access through roles, role members and group-to-application access lists.

## Architecture

<p align="center">
  <img src="assets/architecture.svg" alt="BrainID architecture" width="100%">
</p>

- The browser loads the OAuth, management and user-center SPAs from `brainid-web`; the SPAs call the API gateway on `:9000`.
- Integrated applications use standard OIDC, SAML 2.0, CAS or SCIM, or embed the `brainid-platform` SDK.
- `brainid-gateway` routes requests to `brainid-oauth`, `brainid-mgpt` and `brainid-openapi`.
- `brainid-oauth` hosts interactive sign-in, protocol endpoints and user-center APIs. `brainid-mgpt` hosts the management APIs and scheduled jobs. `brainid-openapi` exposes application-credential protected REST and SCIM APIs.
- Services share `brainid-communal` and keep relational state in PostgreSQL and session, ticket, OTP and rate-limit state in Redis.

## Core capabilities

**Sign-in**

Account and email sign-in, phone OTP, QR code sign-in, social providers, passkeys, magic links, email OTP, face verification, TOTP/HOTP second factors, recovery codes, remember-me sessions and device approval.

**Protocols**

OAuth 2.0, OpenID Connect, SAML 2.0, CAS, JWT, token-based authentication and SCIM 2.0.

**User center**

Overview dashboard, profile and avatar management, verified email/mobile changes, password changes, MFA and recovery codes, passkeys, linked social accounts, personal access tokens, application passwords, trusted devices, identity verification and privacy export/deletion requests. The user center also supports signing out every trusted device and session at once.

**Administration**

Applications and protocol details, users and organizations, groups, roles, permissions and resources, access lists, sessions, login history, audit events, synchronization and scheduled jobs.

**Security**

Redirect allow-list validation, HttpOnly refresh-token cookies, CSRF protection, sanitized login branding, CSP and related security headers in the bundled nginx configuration, and session-bound access tokens.

## Repository layout

| Path | Purpose |
| --- | --- |
| `brainid-oauth` | Interactive sign-in, OAuth 2.0 / OIDC authorization server, revocation, SAML 2.0 / CAS / JWT / token-based endpoints and user-center APIs |
| `brainid-mgpt` | Management console: applications, identities, organizations, groups, roles, permissions, resources, access, configuration, dashboard, files, history, sessions, synchronization and scheduled jobs |
| `brainid-openapi` | Application-credential protected REST and SCIM endpoints |
| `brainid-gateway` | Spring Cloud Gateway on port `9000` |
| `brainid-communal` | Shared data model, crypto, datasource, web, lock, idempotency, storage, authentication, protocols and synchronizers |
| `brainid-platform` | OIDC / SAML SDK for applications (`brainid-platform-sdk-oauth`, `-spring`) |
| `brainid-web` | React SPAs: `oauth`, `mgpt` and `uc` |
| `api-docs` | Committed OpenAPI document, generation and validation tasks |

## Requirements

- JDK 25 and the Gradle 9.9.3 wrapper
- PostgreSQL; Liquibase creates and upgrades the schema when services start
- Redis reachable from every instance; `SERVER_PERSISTENCE=2` (default) stores sessions, congress tickets, OTP codes and rate-limit counters in Redis
- Docker (optional, for the full stack and database integration tests)

## Quick start

### Docker Compose

```bash
cd deploy
cp .env.example .env
docker compose up -d --build
```

The bundled stack exposes the OAuth, management and user-center SPAs on `:4200`, `:4201` and `:4202`, and the gateway on `:9000`. See [`deploy/README.md`](deploy/README.md) for environment variables, secrets and operational details.

### Local services

Configure the required secrets first; see
[`brainid-mgpt/src/main/resources/config/README-SECRETS.md`](brainid-mgpt/src/main/resources/config/README-SECRETS.md).
Then start the backend services:

```bash
./gradlew :brainid-oauth:bootRun      # 9527
./gradlew :brainid-mgpt:bootRun       # 9526
./gradlew :brainid-openapi:bootRun    # 9525
./gradlew :brainid-gateway:bootRun    # 9000
```

The gateway health check is `http://localhost:9000/actuator/health`.

## Frontend

The frontend is a Node.js 24 npm workspace under `brainid-web`:

```bash
cd brainid-web
npm ci
npm run dev:oauth     # http://localhost:4200
npm run dev:mgpt      # http://localhost:4201
npm run dev:uc        # http://localhost:4202
npm run mock:api      # optional mock API on http://localhost:9000
```

Production builds require `VITE_OAUTH_LOGIN_URL` for `mgpt` and `uc`, `VITE_UC_URL` for `oauth` and `mgpt`, and `VITE_ALLOWED_REDIRECT_ORIGINS` for `oauth`. Development falls back to `localhost:4200`, `4201` and `4202`.

## Sessions and sign-out

- The OAuth sign-in app redirects to `redirect_uri` when one is supplied; otherwise it hands off to the user center with a one-time congress ticket for audience `UC`.
- The management console has its own sign-in page and does not route through the OAuth sign-in page.
- A user may keep multiple active sessions. A normal sign-out ends only the current session.
- “Sign out all devices” in the user center revokes every trusted device and terminates every active session for the account. Session-bound access tokens and refresh tokens stop working immediately.

## Authorization

Applications are registered in the management console with an OIDC `client_id` and `client_secret` (PKCE for public clients). Administrators maintain permission codes under resources, bind users through roles and role members, and maintain group-to-application access lists. Management APIs expose resource-list endpoints such as `functionList` for menu and button rendering.

## Integration

Applications integrate through standard OIDC / SAML / CAS / SCIM. Applications that want an embedded login filter can use:

```groovy
implementation 'cn.tolim.brainid:brainid-platform-sdk-spring:0.1.0-SNAPSHOT'
```

See [`brainid-platform/README.md`](brainid-platform/README.md).

## Build and test

```bash
./gradlew test
./gradlew clean build
./gradlew :api-docs:generateOpenApiDocs
./gradlew :api-docs:validateOpenApiDocs
```

Frontend and browser tests:

```bash
cd brainid-web
npm test
npm run test:e2e
```

Database integration tests carry the `database` tag and run by default; they skip automatically when Docker or the database configured through `BRAINID_TEST_DATABASE_URL` is unavailable. Opt out with `-Pdb=false`.

## Security

Do not disclose security vulnerabilities in public issues. Report them through the private security advisory at
<https://github.com/tolimsuite/BrainID> or contact TOLIM Technologies Pte. Ltd. with reproduction steps and affected versions.

Never commit credentials, private keys, production keystores or production data. Keystores in this repository are for tests only; deployment secrets must come from environment variables or a secret manager.

## License

Copyright (C) 2026 TOLIM Technologies Pte. Ltd. BrainID is free software distributed under the
[GNU General Public License v3](LICENSE).