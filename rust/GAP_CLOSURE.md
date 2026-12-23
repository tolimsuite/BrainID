# BrainID Rust — known-gap closure (2026-12-23)

This round implements the major gaps that `rust/EQUIVALENCE.md` §5 listed after the main port.

## 1. Audit event publication and Elasticsearch queries

- `crates/brainid-audit`: new async Elasticsearch client (`elasticsearch.rs`, index mapping/template, query JSON,
  search/count, hit+aggregation parsing, millisecond timestamps) and `runtime.rs` (`AuditRuntime`: SQL `brainid_audit`
  insert + daily `brainid-audit-YYYY.MM.DD` ES document, background publish).
- `@Audit` endpoint wiring: mgt (79 specs, middleware), open-api (10), uc (14). Actor/auth-type, Java parameter map,
  result JSON, success/fail, targets, request/session id, UA and geo are produced; DTO bodies are null-filled from
  merged OpenAPI schemas for Java DTO param parity.
- `mgt /audit/list`, `user/login_audit/list`, `analysis/{overview,authn/quantity,authn/hot_provider,authn/zone,app/visit_rank}`
  now query Elasticsearch through the ported query factory (no SQL approximation).
- Evidence: `rust/scripts/e2e-audit.mjs` (Java vs Rust mgt): `match: true`, 8 checks — PUT MFA config + authentication-policy
  create/delete; compares normalized ES document, SQL row, `/audit/list` response, policy targets. `rust/AUDIT_E2E.md`,
  `crates/brainid-audit/GAPS.md`.

## 2. Identity-source sync post-processors, event receive, scheduler

- `brainid-synchronizer`: `RedisSyncLock` (SET NX PX + lease renewal + Lua compare-and-release), Spring-cron-compatible
  `CronSyncTaskScheduler`, Redis pub/sub listener loop for `brainid-identity-source-event` (REGISTER/DESTROY/SYNC),
  async `UserSessionTerminator` with session-revoked publishing; Java local-time timestamps.
- `brainid-mgt`: SQL implementations of the synchronizer repositories with a transaction manager, real user/department/event
  post-processor factory and runtime, startup hook, `event_receive` uses the real processors; optional
  `BRAINID_IDENTITY_SOURCE_{DINGTALK,FEISHU}_BASE_URL` overrides for fake-provider E2E.
- Evidence: `rust/scripts/e2e-idp-sync.mjs` (docker PostgreSQL/Redis + fake Feishu server): directory user/dept sync
  create/update/delete, nested departments, memberships, soft deletes/history, all Feishu event types, URL verification,
  lock skip/release, cron-triggered sync. `rust/IDP_SYNC_E2E.md`, `crates/brainid-synchronizer/GAPS.md`.

## 3. Auth login chain and OIDC client authentication

- OIDC client authentication: `client_secret_jwt` (HMAC-SHA256/384/512 over stored secret, Java aud/iss/sub/nbf/exp/skew
  rules). Java does not enable TLS client auth; private_key_jwt cannot succeed because Java never populates jwkSetUrl —
  Rust mirrors both. App-scoped `OidcAuthorizationServerContextFilter` 403 application-access check, app-scoped
  zero-parameter authorize fallback, session `applications` parsing.
- Login flow: login-failure counting for idp_bind_user bad credentials and invalid remember-me cookies; global
  remember-me auto-login middleware for protected `/apis/**` routes; MFA verify rotates the session id.
- Geo: `ip2region` + District mapping moved to `brainid-communal::geo`; geoip.config provider selection; client IP
  threaded through password/OTP/IdP login completion; typed audit GeoLocation with provinceCode for region policies.
- Mail/SMS: settings-aware publishers in auth CoreOtpPort: mail requires stored provider config and resolves language;
  SMS resolves template_code/content (`error.core.sms.template_not_configured` when missing).
- Evidence: `cargo test --workspace`, auth replay 12/12, e2e-auth-login / e2e-oidc-flow / e2e-oidc-app all `match: true`;
  docs updated in `apps/brainid-auth/GAPS.md` + `rust/OIDC_APP_E2E.md`.

## 4. UC protocol hosting / OIDC client gaps

- Protocol unauthorized boundary persists `BRAINID_SECURITY_SAVED_REDIRECT` (Java SavedRedirect JSON) in an anonymous or
  existing session (CAS/Form/JWT/SAML); OIDC authorization request stored as Java-shaped OAuth2AuthorizationRequest JSON;
  hashed nonce semantics.
- Spring Boot sendError JSON/whitelabel HTML for OIDC callback and SAML errors; back-channel logout OAuth2 error JSON;
  JWKS 5-min cache with single-flight refresh; Java-shaped WebAuthenticationDetails (userAgent object, geo ip2region);
  client-secret startup validation.
- Audit events wired for Form/JWT/SAML/CAS/OIDC protocol endpoints via the shared AuditRuntime.
- Evidence: `cargo test --workspace` (uc 150), replay 314/314, e2e-uc-oidc-client + e2e-jwt-flow `match: true`, saved-redirect
  live probe; docs in `apps/brainid-uc/PROTOCOL_HOSTING.md` + `OIDC_CLIENT.md`.

## Verification snapshot (after integration)

- `cargo fmt --all --check` ✓
- `cargo clippy --workspace --all-targets -- -D warnings` ✓
- `cargo test --workspace`: **1564 passed, 0 failed**
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5)
- New Docker E2E: e2e-audit.mjs (match true, 8 checks), e2e-idp-sync.mjs (all checks pass)

## Residual limits

See `rust/EQUIVALENCE.md` §5 and the per-crate/app GAPS docs: UA parser heuristic, failed-request audit result body
approximation, Spring Security polymorphic session serialization (auth), MaxMind provider, concurrent-session maximum,
protocol saved-redirect E2E script not committed, private_key_jwt/TLS client auth intentionally mirrored off, cron syntax
limited to JobConfig expressions, distributed locks partial, `rust-anything app lift` obligations gate (not waived).

## Round-1 residual closure (after the first gap-closure round)

- Auth: login-chain audit listeners (LOGIN_UC/LOGOUT_UC_UC), concurrent-session maximum (EX000203), remember-me
  factor authorities, `e2e-auth-residual.mjs`.
- Audit: full browscap-java 1.5.1 UA ruleset port, Java-shaped failed-request audit result, AuditContext content
  suffixes and target/DTO fixes (`e2e-audit.mjs` 15 checks).
- UC/protocol: Java Jackson-shaped JWT authorization records, committed `e2e-saved-redirect.mjs`, Boot error
  dispatch for internal OIDC callback failures, JWKS cache semantics matching Spring, UA exactness.
- Misc: controller-level @Lock aspect (94 Java methods), full Spring CronExpression port, registry-based identity
  source event receive, detached listener dispatch, SMS SDK edge parity, LOGIN_MGT/LOGOUT_MGT audit helpers.
- Verification: 1628 tests, replay 314/314.

## Round-2 residual closure: missing features found while closing gaps

- **MGT interactive OIDC client flow** (was absent): `/oauth2/authorization/mgt`, `/login/oauth2/code/mgt`,
  `POST /logout`, `/logout/connect/back-channel/mgt`, mgt session + OIDC client-session registry + principal index,
  LOGIN_MGT/LOGOUT_MGT audit, `current_status`/`current_user`. Evidence: `rust/scripts/e2e-mgt-oidc-client.mjs`
  (17 steps, Java 20/20, Rust 20/20), `rust/MGT_OIDC_E2E.md`, `apps/brainid-mgt/MGT_OIDC_CLIENT.md`.
- **@Scheduled maintenance tasks**: `brainid-core::security::scheduler` + Spring cron (moved to core), auth-only wiring
  for UserUnlockTask / UserExpireLockTask / PasswordExpireLockTask / PasswordExpireWarnTask with Java lock keys and
  leases; `BRAINID_SCHEDULER_ENABLED` gate; `rust/scripts/e2e-scheduled-tasks.mjs` passes (isolated schema because
  the public `brainid_user.status_` varchar(20) is too short for `password_expired_locked`, same for Java).
  Docs: `rust/SCHEDULED_TASKS.md`.
- Verification snapshot: cargo fmt/clippy ✓; `cargo test --workspace` **1655 passed**; replay **314/314**;
  e2e-mgt-oidc-client + e2e-scheduled-tasks pass; other E2E scripts re-run green.

