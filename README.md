<p align="center">
  <img src="assets/BrainID.svg" alt="BrainID" width="128">
</p>

<h1 align="center">BrainID</h1>

<p align="center">
  <strong>Unified identity, single sign-on and centralized authorization.</strong>
</p>

<p align="center">
  A Java 25 platform for login, OAuth 2.0 / OIDC, SAML 2.0, CAS and SCIM,<br>
  with applications, roles and resource permissions managed in one place.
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

BrainID is a self-hosted identity and access management platform. Applications redirect users to BrainID for sign-in and no longer implement login pages, store passwords or maintain their own user tables.

Authorization is centralized RBAC: applications are registered in the management console and maintain their resources and permission codes; administrators grant access through roles, role members and group-to-application access lists.

## Architecture

```text
                    ┌──────────────────────────────┐
   browser / app ──▶│ brainid-gateway        :9000 │
                    │ Spring Cloud Gateway         │
                    └───────┬───────────────┬──────┘
                            │               │
        ┌───────────────────┼───────────────┼────────────────────┐
        │                   │               │                    │
┌───────▼────────┐  ┌───────▼────────┐  ┌───▼─────────────┐  ┌───▼──────────────┐
│ brainid    │  │ brainid-mgpt   │  │ brainid-openapi │  │ brainid-web       │
│ :9527          │  │ :9526          │  │ :9525           │  │ oauth/mgpt/uc       │
│ sign-in        │  │ management     │  │ REST + SCIM     │  │ React SPAs        │
│ OAuth2 · OIDC  │  │ apps · users   │  │ Basic app auth  │  │                   │
│ SAML · CAS     │  │ roles · perms  │  │                 │  │                   │
└─────────┬──────┘  └───────┬────────┘  └───────┬─────────┘  └──────────────────┘
          └─────────────────┴───────────────────┘
                            │
              brainid-communal (data · crypto · web · auth · protocols · sync)
                            │
                   PostgreSQL + Redis
```

## Repository layout

| Path | Purpose |
| --- | --- |
| `brainid` | Interactive sign-in, OAuth 2.0 / OIDC authorization server, revocation, SAML 2.0 / CAS / JWT / Token-based endpoints, user-center APIs |
| `brainid-mgpt` | Management console: applications, identities, organizations, groups, roles, permissions, resources, access, configuration, dashboard, files, history, sessions, synchronization and scheduled jobs |
| `brainid-openapi` | Application-credential protected REST and SCIM endpoints |
| `brainid-gateway` | Spring Cloud Gateway on port `9000` |
| `brainid-communal` | Shared data model, crypto, datasource, web, lock, idempotency, storage, authentication, protocols and synchronizers |
| `brainid-platform` | OIDC OAuth filter SDK for applications (`brainid-platform-sdk-oauth`, `-spring`) |
| `brainid-web` | Three React applications: `oauth`, `mgpt`, `uc` |
| `api-docs` | Generated OpenAPI document and validation tasks |

## Requirements

- JDK 25 and the Gradle 9.9.3 wrapper
- PostgreSQL; Liquibase creates and upgrades the schema when the services start
- Redis reachable from every instance; `SERVER_PERSISTENCE=2` (default) stores sessions, congress tickets, OTP codes and OTP rate-limit counters in Redis
- Docker (optional, for database integration tests)

## Quick start

```bash
git clone https://github.com/tolimsuite/BrainID.git
cd BrainID
./gradlew :brainid-oauth:bootRun      # 9527
./gradlew :brainid-mgpt:bootRun     # 9526
./gradlew :brainid-openapi:bootRun  # 9525
./gradlew :brainid-gateway:bootRun  # 9000
```

Configure the required secrets first; see
[`brainid-mgpt/src/main/resources/config/README-SECRETS.md`](brainid-mgpt/src/main/resources/config/README-SECRETS.md).
The gateway health check is `http://localhost:9000/actuator/health`.

## Frontend

```bash
cd brainid-web
npm ci
npm run dev:oauth     # http://localhost:4200
npm run dev:mgpt    # http://localhost:4201
npm run dev:uc      # http://localhost:4202
npm run mock:api    # optional mock API on http://localhost:9000
```

Production builds require `VITE_OAUTH_LOGIN_URL` for `mgpt` and `uc`, `VITE_UC_URL` for `oauth` and `mgpt`, and `VITE_ALLOWED_REDIRECT_ORIGINS` for `oauth`. Development falls back to `localhost:4200` / `4201` / `4202`.

## Sessions

- The OAuth sign-in app redirects to `redirect_uri` when one is supplied; otherwise it hands off to the user center with a one-time congress ticket for audience `UC`.
- The management console has its own sign-in page and does not route through the OAuth sign-in page.
- Session semantics: a user may keep multiple active sessions, signing out ends only the current session, and access/refresh tokens remain bound to that session.

## Authorization

Applications are registered in the management console with an OIDC `client_id` and `client_secret` (PKCE for public clients). Administrators maintain permission codes under resources, bind users through roles and role members, and maintain group-to-application access lists. The management API exposes resource-list endpoints such as `functionList` for menu and button rendering.

## SDK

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

Database integration tests carry the `database` tag and run by default; they skip automatically when Docker or the database configured through `BRAINID_TEST_DATABASE_URL` is unavailable. Opt out with `-Pdb=false`.

## License

Copyright (C) 2026 TOLIM Technologies Pte. Ltd. BrainID is free software distributed under the
[GNU General Public License v3](LICENSE).