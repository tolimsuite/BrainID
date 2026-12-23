# BrainID Backend Rust Rewrite Implementation Plan

> **For agentic workers:** implement this plan milestone by milestone; use the DSH `subagent` tool for isolated crates. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the four Spring Boot BrainID applications and their 30 shared modules with a Rust workspace whose directory tree mirrors the supplied tree one-to-one and whose behavior is proven against the Java original with rust-anything recordings.

**Architecture:** A Cargo workspace at the repository root contains `crates/` (30 libraries mirroring the Gradle modules) and `apps/` (the four HTTP applications). The Rust server is axum on tokio, persists through sqlx/PostgreSQL using the existing Liquibase schema, keeps Redis sessions/caches and RabbitMQ integration, and uses the existing shared i18n message bundles and the committed OpenAPI contract as its external contract.

**Tech Stack:** Rust 1.100 (edition 2024), axum 0.8, tokio, serde, sqlx (PostgreSQL), redis, lapin, argon2, aes-gcm, jsonwebtoken, tracing, thiserror. Versions live once in the root `Cargo.toml` `[workspace.dependencies]`.

**Spec:** The Java code under the original top-level `brainid-*` modules is the behavioral spec; the committed contract at `api-docs/openapi/v3_0/apis_api_<version>.json` is the HTTP spec; `AGENTS.md` and `.agents/rules/*.md` are repository constraints. Rust port rules are recorded in `rust/RULES.md`.

## Global Constraints

- The Rust tree is exactly: `crates/brainid-application/{...}`, `crates/brainid-authentication/{...}`, `crates/brainid-identity-source/{...}`, `crates/brainid-protocol/{...}`, `crates/brainid-{audit,communal,core,rabbitmq,support,synchronizer}`, `apps/{brainid-auth,brainid-mgt,brainid-uc,brainid-open-api}`.
- The Java sources remain in the repository as the recording original; the Rust tree never calls into them.
- Public API prefix is fixed at `/apis/brainid.tolim.cn/v1`; protocol endpoints, login/logout and actuator routes stay outside it, as in the original.
- JSON is camelCase; the success envelope is the existing `ApiRestResult` shape (`status`, `message`, `result`, `success`, `requestId`), not a new envelope.
- Message text comes from the shared bundles `brainid-communal/src/main/resources/i18n/messages*.properties`; both locales must stay in parity.
- Port versions change only with `VERSIONS`. Workspace version mirrors that file and a test guards the pair.
- rust-anything artifacts live in `rust/` (`RULES.md`, `audit.jsonl`, `app-cases/`); the app recording uses the four HTTP apps.
- Verification: `cargo fmt --all --check`, `cargo clippy --workspace --all-targets -- -D warnings`, `cargo test --workspace`, `./gradlew build`, and `rust-anything app replay . --build '<rust binary>'`.

## Module mapping

| Original Gradle module | Rust crate |
| --- | --- |
| `brainid-application/brainid-application-{all,core,cas,form,jwt,oidc,saml}` | `crates/brainid-application/brainid-application-{...}` |
| `brainid-authentication/brainid-authentication-{all,core,dingtalk,feishu,mail,sms}` | `crates/brainid-authentication/brainid-authentication-{...}` |
| `brainid-identity-source/brainid-identity-source-{all,core,dingtalk,feishu}` | `crates/brainid-identity-source/brainid-identity-source-{...}` |
| `brainid-protocol/brainid-protocol-{all,core,cas,form,jwt,oidc,saml}` | `crates/brainid-protocol/brainid-protocol-{...}` |
| `brainid-audit, brainid-communal, brainid-core, brainid-rabbitmq, brainid-support, brainid-synchronizer` | `crates/<same name>` |
| `brainid-auth, brainid-mgt, brainid-uc, brainid-open-api` | `apps/<same name>` |

## Milestones

### M1 — Workspace scaffold (owner: lead)

- [x] Root `Cargo.toml` workspace: 30 libs + 4 app binaries, shared dependency versions.
- [x] Every crate/app directory matches the supplied tree; crate dependency edges mirror the Gradle graph.
- [x] `cargo check --workspace` and `cargo test --workspace` pass on the scaffold.
- [ ] Record the architecture decision in `rust/DECISIONS.md` and add `rust/RULES.md` via rust-anything.

### M2 — Foundation crates (`brainid-support`, `brainid-communal`, `brainid-communal`)

- [ ] `brainid-support`: error type and `ApiRestResult`, `ExceptionStatus`, i18n message lookup over the shared bundles (zh + en), password policy validators, AES/RSA/HMAC helpers, date/phone/string/IP helpers, node tree, page model, snowflake.
- [ ] `brainid-communal`: shared enums, constants, message/provider enums, entity/DTO data models with camelCase serde, validation error mapping.
- [ ] Port the Java unit tests whose subject is in scope (table-driven parity tests).

### M3 — Domain crates

- [ ] `brainid-core` context/settings/session/security services and password/MFA state.
- [ ] `brainid-application-*`: OIDC/JWT/CAS/Form/SAML application models and token/certificate logic.
- [ ] `brainid-protocol-*`: protocol endpoints and validators (OIDC authorization server, JWT, CAS, Form, SAML).
- [ ] `brainid-authentication-*` and `brainid-identity-source-*`: login chain providers, OTP, mail/SMS, DingTalk/Feishu adapters and sync.
- [ ] `brainid-audit`, `brainid-rabbitmq`, `brainid-synchronizer`: audit read model, outbox/messaging, sync workers.

### M4 — Applications

- [ ] `apps/brainid-auth` (port 1990): login chain, OIDC provider endpoints, MFA, password reset, session status.
- [ ] `apps/brainid-uc` (port 1989): user center, session, app portal, Form/JWT/CAS/SAML protocol endpoints.
- [ ] `apps/brainid-mgt` (port 1898): the 199-operation management contract minus the own app routes.
- [ ] `apps/brainid-open-api` (port 1988): Open API routes with HMAC/signature credential checking.
- [ ] Health/actuator endpoints, Redis sessions, PostgreSQL access, RabbitMQ listeners, ES audit indexer.

### M5 — Equivalence evidence

- [ ] Start the original Java stack against the project's PostgreSQL/Redis/RabbitMQ/Elasticsearch images, seed with migrations.
- [ ] `rust-anything app record . --http` records assertion flows for every public operation group (healthy 200, validation 4xx, unauthenticated 401/403, idempotency, pagination).
- [ ] `rust-anything app replay . --build <rust app>` reports 100% matched cases; write `rust/app-cases/replay-report.md`.
- [ ] Record per-unit rust-anything gates for portable pure functions (crypto/password policy/JWT/TOTP etc.) with `record` -> `diff` -> `gate`.
- [ ] `rust-anything obligations . --check` and the app lift checklist documented; remaining gaps listed with evidence.

## Verification commands

```
cargo fmt --all --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
./gradlew build
rust-anything app replay . --build "target/debug/brainid-app-server"
```

## Progress log — 2026-12-22

- M1 scaffold done; M2/M3: all 30 library crates ported with 1184 workspace tests; cargo fmt/clippy clean.
- M4: all four apps compile/runnable; auth/uc/mgt/openapi app-layer ports landed (auth 88, uc 87, mgt 65, openapi 98 tests). Remaining business routes are tracked in rust/PORT_STATUS.md.
- M5: rust-anything app record/replay 23/23 cases (auth 7, uc 6, mgt 5, openapi 5). See rust/PARITY.md, rust/PORT_STATUS.md.
