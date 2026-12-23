# BrainID Rust port — implementation status (2026-12-22)

## Verification evidence in the current tree

| Check | Result |
| --- | --- |
| Rust directory tree equals the requested tree (34 dirs = 30 crates + 4 apps) | 34/34 present, 34 Cargo workspace members |
| `cargo fmt --all --check` | pass |
| `cargo clippy --workspace --all-targets -- -D warnings` | pass |
| `cargo test --workspace` | **1655 passed, 0 failed** |
| `./gradlew build` (Java original unchanged) | pass, 149 tasks |
| `rust/scripts/verify-replays.sh` (rust-anything app replay) | **314/314 cases passed** — auth 12, uc 25, mgt 272, openapi 5 |
| Rust source volume | 571 `.rs` files, ~158.3k lines |

## Crate ports (behaviour and unit-test evidence)

| Crate(s) | Tests | Main ported content / known gaps |
| --- | ---: | --- |
| brainid-support | 117 | i18n/result/exception/trace, toggled enums, crypto (AES-GCM/CBC, RSA, cert, hashes), 7 password validators, utils, Page/PageModel, snowflake, ClientIpResolver, PublicBaseUrlBuilder. Gaps: Spring servlet/AOP/Excel/QR/HTTP clients. |
| brainid-communal | 181 | 43 enums, 10 constants, 57 entities + POs/queries/config models, validation helpers, cron expression. Gaps: JPA relationships, toUserDetails. |
| brainid-core | 176 | ContextService/server URLs, settings constants, password policy manager, MFA config, OTP context, session registry/validity, lock/warn tasks, CSP/CORS helpers, frontend resolver, cookie helpers. Gaps: Spring bean configs, message event publishing. |
| brainid-audit + brainid-rabbitmq | 61 + 41 | Audit entities/documents/event types (115+116), index/query factory, sanitizer, service converters; RabbitMQ topology/messages/retry/listener semantics. Gaps: Spring AOP, ES client queries, Lapin wiring. |
| brainid-identity-source-* | 22 + 31 + 39 | IdentitySource sync framework, event types; DingTalk/Feishu config, event crypto, clients, DTO mapping. Gaps: bean wiring, at-rest field encryption, live provider calls unverified. |
| brainid-application-* | 19+24+20+18+23+19 | Application service traits, config models and converters for OIDC/JWT/CAS/Form/SAML, certificates and JWK extraction. Gaps: Spring beans/transactions/audit aspect. |
| brainid-protocol-core/cas/form | 17+32+25 | Endpoint matcher, RegisteredClient, CAS ticket services (in-memory/Redis semantics), PGT flow, form authorization/credentials/errors/HTML. Gaps: Spring configurers, Redis adapters, FreeMarker byte parity. |
| brainid-protocol-oidc | 107 | Authorization code/refresh/implicit/password providers, PKCE, authorization + consent services, token/introspection/revocation/logout models, discovery settings. Gaps: Spring configurer wiring, client auth verification, userinfo/registration endpoints (see GAPS.md). |
| brainid-protocol-jwt + -saml | 13 + 18 | JWT token claims/signing/verification, Jwt authorization service; SAML XML signing, redirect binding, request validation, metadata, response generation, replay cache. Gaps: filters/orchestration, Redis replay cache, OpenSAML cross-check. |
| brainid-synchronizer | 61 | Registry lifecycle, sync task lock, event receive endpoint logic, user/dept/event post-processors, transactional helpers. Gaps: Redis lock/cron/SQL adapters, route wiring. |

## Applications and equivalence

Implemented and replay-proven: the public auth surface (login config, public secret with Redis session v1 cookie, OIDC discovery, JWKS from the Redis JWK, session current status, actuator health/readiness), uc/mgt session status + 401 Unauthorized profile (including the anonymous session cookie) and auth/uc/mgt header/cookie profiles, openapi 401 `{code,msg}` envelope + access_token invalid-client response, and the shared axum middleware for request-id, locale, cookies and security headers.

Still not done: the 199 OpenAPI business operations (handlers/services/repositories for users, organizations, apps, policies, identity sources, settings, analysis, audit queries etc.), the interactive login chain/OIDC authorization & token endpoints, DB persistence wiring (sqlx queries), RabbitMQ listeners and Elasticsearch indexing. See `rust/PARITY.md`.

All crate-level work is compiled into the workspace and its tests count in the 846 total above; it is not yet wired into the four HTTP apps. No equivalence claim is made for anything not listed under the replay-evidence section.
## Application-layer ports (after the crate wave)

| App | Tests | What is wired |
| --- | ---: | --- |
| brainid-auth | 206 | All recorded public routes + password login (AES-GCM login secret), MFA challenge/send/TOTP setup/verify, password reset, login/continue, authentication policy evaluation, rate-limit middleware, internal JWK/session index/back-channel logout services, OIDC client registrations. |
| brainid-uc | 156 | Account change flows (info/password/phone/email), bound IdP list/unbind, app list/count/group list, app account CRUD/default, session current_user/list/remove, CAS endpoint wildcard (login/logout/validate/proxy) with Redis tickets, OIDC redirect resume helpers, PBKDF2 + Argon2 verification. |
| brainid-mgt | 126 | 90 admin routes: settings, administrators, users (list/get/update/enable/disable/unlock/delete/batch), user groups, organizations, authn policies, MFA config, identity providers, apps list/get/update/status/cert list, app groups; admin session guard from Redis. |
| brainid-open-api | 108 | All 21 Java routes: access_token (Redis store, TTL, 96-byte token), access-token middleware, app account/organization/user services with SQLx repositories, org subtree access checks, Argon2id encoder, OpenApiStatus catalogue. |

## Known remaining gaps (honest scope statement — round 11)

- Implemented: all 194 OpenAPI paths plus login/OIDC/protocol routes; app-scoped OIDC, device flow, password/implicit grants; CSRF enforcement; legacy bcrypt/pbkdf2; session termination; scripted Java-vs-Rust E2E for auth login, OIDC authorization-code flow, app-scoped OIDC and UC OIDC client.
- Still not wired: audit event publication (SQL/ES) from Rust mutations (audit list reads the relational table as an approximation of Java's Elasticsearch queries); mail/SMS delivery via RabbitMQ (publishers are Unavailable fakes); identity-source sync post-processors / scheduled tasks; RabbitMQ session-revoked fan-out; client_secret_jwt / private_key_jwt / TLS client authentication; distributed locks and some audit/lock side effects.
- Persistence is SQLx on the Java schema; some transactions are not atomic in app services.
- Evidence: **314/314 recorded HTTP cases**, **1404** Rust tests, 4 scripted Java-vs-Rust E2E suites (auth login, OIDC code flow, app-scoped OIDC, UC OIDC client); `bash rust/scripts/verify-all.sh` runs fmt/clippy/tests/replays. `rust-anything app lift` was not reached (obligations uncovered); no equivalence claim is made for unrecorded behaviour beyond what is documented.

## Round 1 additions (2026-12-22, goal round 1/256)

- `brainid-auth`: OIDC endpoints wired — `/oauth2/authorize` (GET/POST consent, PKCE, login redirect), `/oauth2/token` (authorization_code + refresh_token), `/oauth2/introspect`, `/oauth2/revoke`, `/oauth2/userinfo` + `/userinfo`, `/connect/logout`; InternalJwkSource-backed RS256 token generator; Redis authorization/consent/session-index stores; Spring Session Redis hash reads. Tests 88 → 103.
- `brainid-uc`: Form/JWT/SAML protocol hosting wired (`/form/...`, `/jwt/...`, `/saml/...` routes; metadata, SSO, SLO, replay cache). Tests 87 → 104.
- Recorded equivalence grew from 23 to 41 app-replay cases: 17 authenticated mgt GET flows using a real Java admin session Cookie, plus an authenticated auth `session/current_status` case (auth 8/8).
- Java-parity fixes discovered by replay: empty `Page` → `{}` for the converters that behave that way; `Vary` switches to the lowercase accept-encoding value when the response passes the compression threshold; SMS provider `templates` is omitted when disabled.
- Final round-1 verification: cargo fmt --all --check ✓; cargo clippy --workspace --all-targets -- -D warnings ✓; cargo test --workspace 1216 passed ✓; app replay 41/41 (auth 8, uc 6, mgt 22, openapi 5).
## Round 2 additions (2026-12-22, goal round 2/256)

- `brainid-mgt`: remaining major surfaces wired — app management (create/delete/config, templates, access policies, app accounts, certs, group associations), identity source CRUD/config/sync/event-receive, user profile/password/OTP/merge/reset/idp-bind/login-audit, analysis, audit, session management, administrator reset password, geoip lookup, provider test endpoints. Tests 65 → 80.
- `brainid-auth`: email/SMS OTP login endpoints, DingTalk/Feishu OAuth redirect+callback and idp_bind_user, remember-me cookie, login-failure lockout counter and geo-aware policy evaluation. Tests 103 → 135.
- `brainid-uc`: OIDC client flow — `/oauth2/authorization/uc`, `/login/oauth2/code/uc` (PKCE, state/nonce, ID-token verification, session rotation), `/logout`, `/logout/connect/back-channel/uc`; recorded the Java authorization redirect case (uc replay 7/7). Tests 104 → 117.
- Recorded equivalence 41 → **62** app-replay cases; mgt replay now 42/42 after 20 new authenticated GET cases and a deterministic Redis admin-session seed (`rust/record/mgt-repo/seed-admin-session.py`) so the recorded cookie replays without a live expiry.
- Static-prefix route coverage (rough script): 179/194 OpenAPI paths appear in app source (was 123/194).
- Round-2 verification: fmt ✓; clippy `--workspace --all-targets -- -D warnings` ✓; `cargo test --workspace` **1276 passed** ✓; app replay **62/62** ✓ (auth 8, uc 7, mgt 42, openapi 5).
## Round 3 additions (2026-12-22, goal round 3/256)

- `brainid-communal`: storage module ported — Storage/StorageConfig/StorageFactory/StorageProvider, validation, NoneStorage and cloud provider adapters; wired `POST /storage/upload` and `GET /storage/get` in uc, mgt and auth. Tests 117 → 150. Cloud SDK network calls are honest adapters (not ported).
- `brainid-auth`: app-scoped OIDC (`/apis/.../authorize/{appCode}/oidc/*`, `/oauth2/*` per-app discovery/jwks/logout/auth/token/introspect/revoke/userinfo/device_*), DB RegisteredClient from app OIDC config, password grant, implicit response types, RFC 8628 device flow. Tests 155.
- Recorded equivalence 62 → **71** (mgt 42 → 51 via 9 more authenticated GET cases: user get, administrator get, organization get/get_child/search/search tree, weak password lib, mail template detail).
- Replay-found Java parity fixes: weak password list in Java HashSet iteration order (simulated Java String.hashCode/spread/table resizing exactly) instead of sorting; removed the non-Java `name` field from mail template detail responses.
- Round-3 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1337 passed** ✓; app replay **71/71** ✓.
## Round 4 additions (2026-12-22, goal round 4/256)

- First flow-based recordings: `mgt-flow-01..05` capture the created user group id from a list response (`/result/list/0/id` → `{{user_group_id}}`) and drive create → list → get → delete → list-after. mgt replay 51 → **56**, total 71 → **76**.
- `rust/record/mgt-repo/db-reset-flow.sh` runs between recording/replay passes: deletes the flow user group from PostgreSQL and deletes the flow audit documents from Elasticsearch (the mgt audit list reads ES, not the SQL table). Saved as `effects.db_reset` in the mgt recording config.
- Java-parity fixes found by the flow: CSRF cookie is only emitted when the request has no `__Host-Csrf-Cookie-9gw1t3s3` cookie; the user group insert writes `LocalDateTime.now()`-equivalent Shanghai local time (`CURRENT_TIMESTAMP AT TIME ZONE 'Asia/Shanghai'`) so createTime matches Java.
- Round-4 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1337 passed** ✓; app replay **76/76** ✓.
## Round 5 additions (2026-12-22, goal round 5/256)

- Flow recording extended to 35 more mgt mutation steps: authentication policy lifecycle (create→list→get→update→disable→enable→delete→list-after), organization lifecycle (create→get_child→get→search→delete→after), user-group member add/remove/member_list, and user lifecycle (create→list→get→disable→enable→delete→list-after). mgt replay 56 → **91**, total 76 → **111**.
- `db-reset-flow.sh` extended to clean flow rows (user, user_group, member, organization, policy), 17 SQL audit event types, matching ES audit docs, and Redis org/user cache keys.
- Flow-found Java parity fixes: organization create/update ignore `desc`; user list omits `lastUpdatePasswordTime`; user enable/disable changes `status_` only; user create uses local time for `last_update_password_time`.
- Round-5 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1339 passed** ✓; app replay **111/111** ✓.
## Round 6 additions (2026-12-22, goal round 6/256)

- mgt recordings 91 → **139**: OIDC app lifecycle flow (create→list→get→config→disable→enable→delete), templates, seeded fixed CAS app (config get/save, cert list), access-policy CRUD, app-account flow, identity-source lifecycle. 48 new flow steps.
- UC recordings 7 → **19**: seeded Spring Session UC session (namespace `brainid:session`, `seed-uc-session.py` + `uc_security_context.json`) and 12 authenticated GETs (current_user, session list, app list/count/group_list, account bound_idp, app/account/<id>, filtered lists ...).
- Parity fixes: Jackson-typed flag/order issues (app list icon/description fallback, omit null openApi fields, Hibernate Duration columns in ns), OIDC HashSet ordering, Jackson pretty-print Vary size in brainid-core, JSON-encoded Spring Session principal-index members, UC session-list stripping @class markers, UC app group ordering.
- Round-6 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1348 passed** ✓; app replay **171/171** ✓.
## Round 7 additions (2026-12-22, goal round 7/256)

- **Auth login E2E harness**: `rust/scripts/e2e-auth-login.mjs` + `rust/AUTH_E2E.md` — real chain against both Java and Rust: public_secret → AES-256-GCM encrypted password → POST login → current_status → logout → wrong-password 400. Compare `match: true`, 10 steps, Java 20/20 and Rust 20/20 checks. Found and fixed: filter JSON `result:null` + charset content type, session-id/CSRF rotation on login, new `POST /apis/.../logout` route.
- mgt recordings 139 → **183**: app/update, identity_source update + config save/get flow, user_group update, app-group flows, settings save/get flows, 9 more authenticated GETs, cleanup flows. mgt parity fix: Boolean.FALSE success result gets message `unknown_exception` (RemainResultBuilder).
- Round-7 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1351 passed** ✓; app replay **215/215** ✓.
## Round 8 additions (2026-12-22, goal round 8/256)

- **CSRF enforcement parity**: shared `brainid_core::csrf::enforce` mounted on auth/uc/mgt routers for unsafe `/apis/...` requests. Cookie `__Host-Csrf-Cookie-9gw1t3s3` + header `brainid-csrf` (constant-time equality), Spring XOR `_csrf` fallback query/form, Spring-like 403 JSON/HTML/redirect bodies, Java ignoring matchers (mgt event_receive, uc protocol endpoints, auth app-scoped OIDC endpoints).
- Negative recordings added: auth-csrf-01..04, uc-csrf-01..06, mgt-csrf-01..06 (missing token / wrong token / anonymous / HTML redirect / allowed). Replay 215 → **231** (auth 12, uc 25, mgt 189, openapi 5). Test count 1351 → **1369** (+18).
- Also fixed: UC app-group appCount excludes soft-deleted apps and removed a Rust-only ORDER BY.
- Round-8 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1369 passed** ✓; app replay **231/231** ✓; auth e2e login match true ✓.
## Round 9 additions (2026-12-22, goal round 9/256)

- **Session termination parity after password changes**: new `brainid_core::security::session_termination` store helper + wired auth (password reset revoke/dispatch), uc (auth namespace then uc sessions), mgt (profile change/forget password, administrator reset/disable/delete, user reset/disable/delete/batch/merge). Spring Session JSON-index decoding, expire + index cleanup, back-channel logout dispatch. +10 tests (core/auth).
- **OIDC authorization-code E2E** (`rust/scripts/e2e-oidc-flow.mjs`, `rust/OIDC_E2E.md`): PKCE S256 authorize → saved-request login → code → token (JWT claims) → userinfo → introspect → refresh rotation → revoke → replay/bad secret. `match: true`, 20 compared steps, Java 22/22 + Rust 22/22 checks.
- OIDC E2E fixes: public_secret reuses the session cookie and merges (keeps SPRING_SECURITY_SAVED_REQUEST); JWT aud scalar; userinfo picture:null and bare invalid_token; bare invalid_grant; saved-request `continue` marker.
- Round-9 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1383 passed** ✓; app replay **231/231** ✓ (uc-auth-06 order refreshed from Java after PG plan drift).
## Round 10 additions (2026-12-22, goal round 10/256)

- **Legacy password hashes**: shared `brainid_support::security::password::{verify_bcrypt, verify_pbkdf2}` (bcrypt 0.19; Spring Pbkdf2PasswordEncoder v5.8 params) — wired into auth/mgt/uc encoders with known-vector tests.
- **mgt small gaps**: session principal-index members JSON-decoded for session list/remove; `setting/security/basic/save` now expires all other mgt sessions (core `expire_all_sessions_except`), retaining the caller.
- **App-scoped OIDC / device / password / implicit E2E**: `rust/scripts/e2e-oidc-app.mjs` (+ seed/fixture scripts, `rust/OIDC_APP_E2E.md`) — match true 14 compared steps, Java 21/21 + Rust 21/21 checks. Fixed: app-scoped client secret plaintext comparison (NoOp), ns TTL columns, id_token TTL wiring, app-scoped USERINFO error_uri, password grant user columns. Java app-scoped device flow cannot complete (custom Redis index never indexes device codes); Rust RFC 8628 flow passes 6/6 in Rust-only run.
- Round-10 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1394 passed** ✓; app replay **231/231** ✓.

## Round 11 additions (2026-12-22, goal round 11/256)

- **mgt remaining flow gaps recorded**: 83 new `mgt-flow-z01..z85` flows (mgt 189 → **272** cases; total 231 → **314**): administrator update/get/reset/disable/enable/delete/create, authn IdP create/list/get/disable/enable/delete + seeded update, user update/reset_password/batch_delete/merge, user IdP unbind, organization update/move, identity-source sync execute, mail/SMS provider save/get/disable, mail-template save_custom/disable_custom, profile change_info/change_password/phone/email/forget_password/forget_password_code. Seeded fixtures live in `rust/record/mgt-repo/db-reset-flow.sh` with a `MGT_DB_RESET_CLEAN_ONLY=1` cleanup-only mode used by `verify-replays.sh` after the mgt replay.
- **Java parity fixes found**: message provider setting names (`message.setting.email_provider/sms_provider`), SMS provider GET secret decryption, `ApiRestResult.ok(false)` message (`wire::ok_factory_response`), IdP config JSON casts/reads (`$n::json`, `config_::text`), IdP redirectUri API-prefix login path, custom mail template `name`. Unit tests added.
- Unrecorded: organization enable/disable (Java repository update lacks a transaction → HTTP 500), administrator get-after-delete (Java returns Spring BasicError 500 body), identity-source config_validator (live DingTalk/Feishu).
- Round-11 verification: fmt ✓; clippy workspace ✓; `cargo test --workspace` **1404 passed, 0 failed** ✓; app replay **314/314** ✓ (auth 12, uc 25, mgt 272, openapi 5); e2e-auth-login/e2e-oidc-flow/e2e-oidc-app (round 11 other agent) match true.
## Round 12 additions (2026-12-22, goal round 12/256)

- **RabbitMQ transport**: `brainid-rabbitmq` now uses lapin 2.5.5 with `RabbitMqConfig` from SPRING_RABBITMQ_* env and `AmqpRabbitTemplate` (dedicated OS thread + current-thread tokio runtime, lazy connect/reconnect, durable `brainid.events` topic exchange, publisher confirms). Live local broker smoke: publish→basic_get via an exclusive queue (exchange/content_type/payload verified).
- **Mail/SMS publisher wiring**: `brainid_core::message::rabbitmq` builds Java-shaped MailMsgEvent/SmsMsgEvent and routes to `brainid.events` / `brainid.mail.send|brainid.sms.send`; auth CoreOtpPort and mgt send_otp use RabbitMqPublisherFactory when SPRING_RABBITMQ_* is configured, otherwise the previous unavailable/log-only publishers.
- Tests 1404 → **1420** (+16). Round-12 verification: fmt ✓; clippy ✓; `cargo test --workspace` 1420 passed ✓; app replay 314/314 ✓; `./gradlew build` (Java original) 149 tasks ✓.
- Remaining: RabbitMQ consumers / SMTP / SMS-provider delivery loop, session-revoked publishing, messaging listeners not yet wired.
## Round 13 additions (2026-12-23, goal round 13/256)

- **RabbitMQ consumers + session-revoked fan-out**: lapin consumer loop + Java topology (topic exchange, DLX, mail/sms queues, session DLQ/retry, config refresh/session revoked queues), manual ack/nack, retry via DLX, reconnect; consumers wired in auth/uc/mgt when SPRING_RABBITMQ_* is set; auth logout/password-reset and uc/mgt session termination now publish SessionRevokedMessage; config-refresh listener reloads shared settings; live broker smokes passed. Tests 1420 → **1451** (rabbitmq 29→41, core 114→126).
- **UC CAS hosting scripted E2E** (`rust/scripts/e2e-cas-flow.mjs` + seed/fixture, `rust/CAS_E2E.md`): match true, 30 compared steps, Java 30/30 + Rust 30/30 checks; cross-implementation ticket validation, proxy PGT/PT flow, logout, ticket replay. Fixes: CAS Hibernate ns TTL, anonymous CAS HTML 302 to /login, protocol JSON 401 message, CAS logout cookie-slot merge, CAS Redis `brainid:` prefix.
- Round-13 verification: fmt ✓; clippy ✓; cargo test 1451 passed ✓; app replay 314/314 ✓.
## Round 14 additions (2026-12-23, goal round 14/256)

- **JWT/SAML hosting scripted E2E**: `rust/scripts/e2e-jwt-flow.mjs` + seed/fixture + `rust/JWT_SAML_E2E.md` — match true, 27 compared steps, Java 31/31 + Rust 31/31 checks. Fixes: JWT/SAML Hibernate ns TTLs, `brainid:` Redis prefix, JWT header extra `typ`, authorization/correlation Redis layout, logout uc cookie slot.
- **Mail delivery**: lettre 0.11.26 SMTP (rustls), MailProviderConfig in communal, DatabaseMailStore template rendering, mail send records, MailMsgEvent consumer delivery dispatch, mail provider test endpoint real send; in-process SMTP sink tests. Tests 1451 → **1474** (core 140, communal 154, uc 136, mgt 98).
- Round-14 verification: fmt ✓; clippy ✓; cargo test 1474 passed ✓; app replay 314/314 ✓.
## Round 15 additions (2026-12-23, goal round 15/256)

- **SMS provider delivery**: phased port of the three Java providers (Aliyun RPC HMAC-SHA1, Tencent TC3-HMAC-SHA256, Qiniu JSON v2) via reqwest; SmsParameter ordering, SmsProviderConfig types, SmsSendProviderFactory, DatabaseSmsStore template resolution, brainid_sms_send_record, SmsMsgEvent consumer delivery + DLQ retry, mgt sms_provider/test endpoint. In-process HTTP mock tests for all three shapes. Tests 1474 → **1513**.
- **Open API scripted E2E**: `rust/scripts/e2e-openapi-flow.mjs` + seed/fixture + `rust/OPENAPI_E2E.md` — match true, 116 compared steps, Java/Rust 113/113 checks, cross-impl token interop 4/4. Covers all 20 Open API mappings. Fixes: JDK-serialized Redis access-token bytes, UserListResult field, unknown status enum ignored. Four Java-side defects reproduced and documented (not copied into Rust).
- Round-15 verification: fmt ✓; clippy ✓; cargo test 1513 passed ✓; app replay 314/314 ✓.

## Round 16 (user-requested cleanup, 2026-12-23)

- Rust now owns its resource files: i18n bundles, mail templates/content, SMS templates, ip2region database and the weak-password dictionary were copied verbatim to `crates/brainid-communal/resources/` and `crates/brainid-support/resources/`. All `include_str!`/`include_bytes!` paths point at the Rust copies; no `src/main/resources` path remains in `crates/` or `apps/` (D8).
- Added `rust/app-cases/seed-auth-session.py` (called by verify-replays.sh) so the authenticated auth replay case survives its Redis session TTL expiring.
- Verification: cargo fmt/clippy ✓, cargo test --workspace **1513 passed**, app replay **314/314** ✓.
## Gap closure (2026-12-23)

- Implemented all major documented gaps: audit event publication (SQL + ES docs, ES-backed audit/login-audit/analysis queries; mgt 79, open-api 10, uc 14 `@Audit` endpoints), identity-source sync post-processors + Redis lock + cron scheduler + pub/sub listener, OIDC `client_secret_jwt` client auth + app-scoped access check + zero-param authorize, geo ip2region login lookup, remember-me middleware, login-failure counters, mail language/SMS template publishers, UC saved-redirect/SendError/JWKS cache/WebAuthenticationDetails/protocol audits.
- New Docker Java-vs-Rust E2E: `rust/scripts/e2e-audit.mjs` (match true, 8 checks) and `rust/scripts/e2e-idp-sync.mjs` (fake Feishu provider; all checks pass); see `rust/AUDIT_E2E.md`, `rust/IDP_SYNC_E2E.md`.
- Verification: fmt ✓; clippy ✓; `cargo test --workspace` **1564 passed** ✓; app replay **314/314** ✓.
- No new recorded rust-anything cases beyond 314; residual limits are listed in `rust/EQUIVALENCE.md` §5 and `rust/GAP_CLOSURE.md`.
## Residual gap closure — round 2 (2026-12-23)

- **auth**: LOGIN_UC/LOGOUT_UC_UC audit listeners (SQL+ES), concurrent-session maximum (EX000203 / Spring EXPIRED marker), remember-me factor authorities in session authentication, `e2e-auth-residual.mjs` (SQL+ES audit rows, session-max), MFA no-reeval pinned as Java parity.
- **audit**: full browscap-java 1.5.1 ruleset port (`user_agent.rs` + bundled data), Java-shaped failed-request audit result (BrainIdException/ConstraintViolation), AuditContext content suffixes, target/DTO fixes; `e2e-audit.mjs` 15 checks.
- **UC/protocol**: Java Jackson-shaped JWT authorization records (full session/auth JSON), committed `e2e-saved-redirect.mjs` (13 steps, 13/13), Boot error dispatch for internal OIDC callback failures, Nimbus cache semantics match Spring, full UA; `e2e-jwt-flow` 32/32.
- **misc**: controller-level @Lock aspect (94 Java methods, Redis lock/renew/release Lua), full Spring CronExpression port, registry-based identity-source event receive, detached Redis listener, SMS SDK edge parity, MGT login/logout audit helpers.
- Verification: fmt ✓; clippy ✓; `cargo test --workspace` **1628 passed** ✓; app replay **314/314** ✓.
## Gap closure round 3 (2026-12-23)

- **MGT interactive OIDC client flow** (was missing): `/oauth2/authorization/mgt`, `/login/oauth2/code/mgt`, POST `/logout`, back-channel `/logout/connect/back-channel/mgt`; PKCE/state/nonce, ID-token/logout-token validation, mgt session + OIDC registry + principal index, LOGIN_MGT/LOGOUT_MGT audit, current_status/current_user handlers. e2e-mgt-oidc-client.mjs: match true, 17 steps, 20/20 checks. Tests 1655.
- **@Scheduled maintenance tasks**: scheduler runtime in brainid-core (Spring CronExpression port moved there), auth-only wiring for UserUnlockTask/UserExpireLockTask/PasswordExpireLockTask/PasswordExpireWarnTask with Java lock keys/leases; BRAINID_SCHEDULER_ENABLED gate (verify-replays sets false). e2e-scheduled-tasks.mjs passes.
- Round-3 verification: fmt ✓; clippy ✓; cargo test 1655 passed ✓; app replay 314/314 ✓.
