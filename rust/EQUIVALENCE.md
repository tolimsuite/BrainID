# BrainID Rust rewrite — equivalence evidence

This document lists what is *proven* and by what command. It is updated each goal round;
`rust/PORT_STATUS.md` carries the full per-crate status and `rust/PARITY.md` the per-case replay list.

## 1. Structural parity

- Root Cargo workspace has 34 members: 30 library crates under `crates/` plus 4 HTTP apps under `apps/`
  (brainid-auth, brainid-uc, brainid-mgt, brainid-open-api) — the requested target shows
  `crates/brainid-{support,communal,core,audit,rabbitmq,synchronizer}`,
  `crates/brainid-application/*` (7), `crates/brainid-authentication/*` (6),
  `crates/brainid-identity-source/*` (3), `crates/brainid-protocol/*` (6), and the 4 apps.
- The Java backend modules and Gradle build were removed; the Rust workspace is the sole backend implementation.

## 2. Unit and integration tests

- `cargo test --workspace`: **1655 passed, 0 failed** (82 test binaries).
- `cargo fmt --all --check` and `cargo clippy --workspace --all-targets -- -D warnings` are clean.
- `bash rust/scripts/verify-all.sh` runs all of the above plus the recorded HTTP replays.

## 3. Recorded HTTP equivalence (rust-anything app replay)

`bash rust/scripts/verify-replays.sh` builds the four Rust binaries and replays the cases recorded
from the Java spring-boot servers. Current result: **314/314 cases passed**.

| App | Cases | What the cases cover |
| --- | ---: | --- |
| brainid-auth | 12 | 7 public (health, readiness, login config, public secret, OIDC discovery, JWKS, anonymous current_status) + 1 authenticated current_status + 4 CSRF-failure cases. |
| brainid-uc | 25 | 6 public + authorization redirect + 12 authenticated GETs using a seeded UC session + 6 CSRF-failure cases. |
| brainid-mgt | 272 | 5 public; 55 authenticated reads; 206 flow steps incl. user group, authentication policy, organization lifecycle/update/move, user lifecycle/update/reset/batch/merge, administrator update/reset/delete/create, authn IdP CRUD, identity-source sync execute, mail/SMS provider saves, mail-template custom save, profile change_info/password/phone/email/forget_password; 6 CSRF-failure cases. |
| brainid-open-api | 5 | health, readiness, three 401/error profiles: user list, organization, and invalid access_token client. |

Mechanics:

- Config lives next to the cases: `rust/app-cases/rust-anything.json` (auth) and
  `rust/record/{uc,mgt,openapi}-repo/rust/app-cases/rust-anything.json`.
- `rust/app-cases/seed-auth-session.py` recreates the authenticated auth session document in Redis
  (`brainid:auth:session:sessions:290bd8c7-...`, JSON `attributes` document, TTL 24h) before the auth replay
  so `auth-auth-01-current-status-authenticated` stays replayable; verify-replays.sh runs it.
- `rust/record/uc-repo/seed-uc-session.py` seeds the two UC Spring Session hashes + principal index before the UC replay.
- `rust/record/mgt-repo/seed-admin-session.py` recreates the admin session hash in Redis before
  the mgt replay so the recorded cookie stays valid (`seed-admin-session.py` reads
  `admin_security_context.json`).
- `rust/record/mgt-repo/db-reset-flow.sh` runs before each mgt replay pass (stored as `effects.db_reset`):
  removes flow rows/audit rows/SQL+ES documents and restores parsonbyte, then seeds the round-11 fixtures
  (7 users, 3 orgs, authn IdP, identity source, third-party user, bind, OTP keys). `MGT_DB_RESET_CLEAN_ONLY=1`
  runs only the cleanup/restore; `verify-replays.sh` calls it after the mgt replay so a following run
  starts from the pristine baseline.
- Time-sensitive values: set-cookie `Expires` values are wildcarded, and flow `createTime`
  values are `[..]`; JSON is compared by value (`normalize: key-order`) and request ids are wildcards.
- Flow cases use rust-anything's `flow` capture: `mgt-flow-02` captures `/result/list/0/id` as
  `user_group_id`, and `{{user_group_id}}` is substituted into the get/delete paths.

## 4. Route coverage (approximate)

- `python3 rust/scripts/route-coverage.py` does a static-literal scan of the OpenAPI document:
  181 of 194 paths are found literally in app source; the remaining 13 are built with dynamic
  `format!("{account_path}/...")` / constant prefixes (uc account/session/app routes, mgt
  synchronizer event receive) and are wired; storage upload/get were the last literal gap and are now present.
- Rough route count: all 194 OpenAPI paths have a Rust handler (manual check for the dynamic ones).
- What is *not* covered: recorded HTTP cases exist for 314 requests only; the OIDC / app-scoped /
  protocol hosting / storage / OTP / DingTalk-Feishu login routes have unit/route tests but no
  recording (they need seeded apps, certs or external providers).

## 5. Known gaps (honest scope — after residual gap closure)

Closed in gap-closure rounds 17–18 (details in `rust/GAP_CLOSURE.md`):

- **Audit event publication**: Rust mutations write SQL `brainid_audit` rows and Elasticsearch docs for the Java
  `@Audit` endpoints (mgt 79, open-api 10, uc 14); `audit/list`, `user/login_audit/list` and analysis endpoints use
  ES via the ported query factory. Full browscap-java UA ruleset port, Java-shaped failed-request audit result,
  AuditContext content suffixes and target fixes (E2E `e2e-audit.mjs`, 15 checks).
- **Identity-source sync**: post-processors, event receive, Redis lock, full Spring CronExpression port, Redis
  pub/sub listener (detached dispatch), registry-based receive (E2E `e2e-idp-sync.mjs`, fake Feishu provider).
- **Auth / OIDC**: `client_secret_jwt` assertions, app-scoped access check + zero-param authorize, geo ip2region
  lookup, remember-me middleware and factor authorities, login-failure counting, concurrent-session maximum
  (EX000203), LOGIN_UC/LOGOUT_UC_UC + LOGIN_MGT/LOGOUT_MGT audit, MGT interactive OIDC client flow
  (e2e-mgt-oidc-client.mjs, 17 steps, 20/20), `@Scheduled` core maintenance tasks runtime (e2e-scheduled-tasks.mjs).
- **UC/protocol**: saved-redirect persistence + committed `e2e-saved-redirect.mjs` (13 steps), Java Jackson-shaped
  JWT authorization records, Boot error dispatch for OIDC callback failures, JWKS cache semantics matching Spring,
  back-channel OAuth2 error JSON, protocol audit events, WebAuthenticationDetails details.
- **Locks**: controller-level @Lock aspect (94 Java methods, Redis lock/renew/release Lua, key parity proven live).

Remaining limitations (per-crate/app GAPS docs and `rust/GAP_CLOSURE.md`):

- `rust-anything app lift` was not reached: the obligations gate (502 obligations) still blocks it; obligations were
  not waived/attested (a human decision).
- Auth: Spring Security `SecurityContext` polymorphic session serialization is not ported (reads Spring hashes and
  own JSON docs); concurrent-session limit runs at completion rather than the initial auth attempt; logout audit
  geo uses request IP; remember-me does not rotate the session id; login-failure counter has no geo.
- Geo: MaxMind provider/downloader not ported (ip2region only; MaxMind scheduled update not started).
- Audit: `stackTrace` empty; Rust publishes Fail rows for request-boundary Bean Validation that Java never audits;
  `additionalInformation` only mgt; down_line_session targets; app-account create missing userId in Java OpenAPI.
- UC/protocol: SavedRedirect parameter order normalized; JWT HTML 400 bodies differ from Java whitelabel.
- Misc: lock-key JSON canonicalization differs from Java Jackson field order; SMS SDK retries/UA edge cases;
  deployment `brainid_user.status_` is varchar(20) but `password_expired_locked` is 23 chars (affects Java too).

## 6. Reproduce

```sh
cd /Users/byte/Global/Project/BrainID
bash rust/scripts/verify-all.sh
```

Requires the local Docker middleware from round 1 (PostgreSQL 5432, Redis DB 9, ES 9200, RabbitMQ)
and a built Rust workspace. The Java bootJar runner and Java comparison modes were removed with
the Java implementation.

To re-record mgt cases: `python3 rust/record/mgt-repo/seed-admin-session.py` then the `rust-anything app record`
command documented in `rust/PORT_STATUS.md` / `rust/PARITY.md` with `--db-reset db-reset-flow.sh`.

## 7. Auth login end-to-end (scripted, Rust)

`node rust/scripts/e2e-auth-login.mjs <rust-auth-url>` runs the real password login chain
(public_secret → AES-256-GCM encrypted password → POST /login → current_status → logout → wrong password) against the
Rust auth server. The pre-removal Java-vs-Rust comparison ended with `match: true`, 10 compared steps, Java 20/20 and
Rust 20/20 checks; the script now reports the Rust-only outcome and exits non-zero on any failed assertion. See
`rust/AUTH_E2E.md`. This is evidence outside rust-anything's recorded cases because the login encryption is randomized.

## 8. OIDC authorization-code end-to-end (scripted, Rust)

`node rust/scripts/e2e-oidc-flow.mjs <rust-auth-url>` drives the internal `uc`
client through OIDC discovery, PKCE S256 authorize + saved-request password login, code exchange,
USERINFO, introspection, refresh-token rotation, revocation, code replay and bad client secret. The
pre-removal comparison last reported `match: true`, 20 compared normalized steps, Java 22/22 and Rust 22/22 checks.
See `rust/OIDC_E2E.md`.
The run also uncovered and closed Rust parity gaps: `public_secret` wiped the existing session/saved
request, JWT `aud` was an array instead of Java's scalar string, USERINFO omitted `picture:null`, and
some OAuth error bodies/saved-request redirects differed.

## 9. App-scoped OIDC, device flow, password grant and implicit end-to-end (scripted, Rust)

`node rust/scripts/e2e-oidc-app.mjs <rust-auth-url>` (after seeding the temporary
fixture with `node rust/scripts/e2e-oidc-app-seed.mjs`) covers per-app discovery/JWKS/issuer, app-scoped
authorization-code + token + USERINFO + introspection/revocation, the resource-owner password grant and both
implicit fragment redirects. The pre-removal comparison reported `match: true`, 14 compared normalized steps,
Java 21/21 and Rust 21/21 checks; Java's device flow could not complete (its custom Redis authorization service
never indexed device/user codes and its app-scoped `verification_uri` leaked the `{appCode}` template), while
Rust's RFC 8628 flow passes 6/6 device checks and now counts toward the script's `passed` result. The run found and closed Rust gaps: app-scoped client secrets used
Argon2 instead of Java's NoOp plaintext comparison, Hibernate nanosecond TTLs were read as seconds, the
app-scoped ID-token TTL was ignored (always 1800s), app-scoped USERINFO errors lacked Java's `error_uri`, and
password grants returned 500 because the auth user query omitted `update_time`/profile columns. Prerequisites,
fixture details, results and remaining gaps are in `rust/OIDC_APP_E2E.md`.

## 10. UC OIDC client login end-to-end (scripted, Rust)

`node rust/scripts/e2e-uc-oidc-client.mjs <rust-auth-url> <rust-uc-url>` drives the
browser flow from UC `/oauth2/authorization/uc` through auth authorize (PKCE/state/nonce), saved-request
login (public_secret + AES-GCM), code exchange + ID-token verification, the UC local session cookie,
UC `current_user` and the logout chain (`uc logout` → auth `/connect/logout` → `<uc>/`). The pre-removal
comparison last reported `match: true`, 17 compared normalized steps, Java 20/20 and Rust 20/20 checks.
See `rust/UC_OIDC_E2E.md`.
The run closed shared cookie-envelope parity gaps (per-app slot merging, auth logout slot removal, UC
logout anonymous-session hand-off, callback CSRF rotation, anonymous 401 session reuse) and a
Java-session timestamp timezone bug that picked a stale session for the ID-token `sid`.

## 11. UC CAS hosting end-to-end (scripted, Rust)

`node rust/scripts/e2e-cas-flow.mjs <rust-auth-url> <rust-uc-url>` (after seeding
`rt_cas_e2e_app` with `node rust/scripts/e2e-cas-seed.mjs`) drives the real UC OIDC login, CAS
service-ticket issue, `serviceValidate`/`p3/serviceValidate` attributes, single-use rejection,
legacy `/validate`, the proxy flow (pgtUrl callback → PGTIOU → `/proxy` PT → `/proxyValidate`),
Redis TTLs and CAS logout/session invalidation. The historical cross-implementation ticket steps were removed
with the Java implementation. The pre-removal comparison last reported `match: true`, **30 compared
normalized steps**, Java **30/30** and Rust **30/30** checks, single-pair runs 27/27 on both sides; the
remaining Rust-only script performs 27 assertions. See `rust/CAS_E2E.md`. The run closed Rust parity gaps:
CAS config Hibernate nanosecond TTLs were read as
seconds (overflow on validation), anonymous HTML CAS login returned 401 instead of the protocol
`<uc>/login` redirect, the protocol JSON 401 message now matches Java's entry point, CAS logout now
removes the UC slot from the shared session cookie envelope, and CAS ticket Redis keys now carry
Java's `brainid:` cache prefix (shared/cross-implementation validation).

## 12. UC JWT and SAML hosting end-to-end (scripted, Rust)

`node rust/scripts/e2e-jwt-flow.mjs <rust-auth-url> <rust-uc-url>` (after seeding
`rt_jwt_e2e_app` and `rt_saml_e2e_app` with `node rust/scripts/e2e-jwt-seed.mjs`) drives the real UC
OIDC login, JWT SSO (Nimbus-shaped RS256 header/claims, public-key signature and tamper checks,
Redis authorization key layout and TTL), JWT SLO, SAML metadata, AuthnRequest SSO with assertion
signature/digest verification, replay cache, SP-signed LogoutRequest/SLO init and LogoutResponse.
The pre-removal comparison last reported `match: true`, **27 compared normalized steps**, Java **31/31**
and Rust **31/31** checks (Rust single-pair 31/31). See `rust/JWT_SAML_E2E.md`. The run closed Rust
parity gaps: JWT
and SAML config TTLs were read from the Hibernate nanosecond columns as seconds, JWT/SAML Redis
keys lacked Java's `brainid:` cache prefix, the JWT header carried an extra `typ`, the JWT
authorization uid key hashes the authorization id (not the token) and correlation set members stay
unprefixed like Java's value serializer, and JWT/SAML logout now clears the `uc` slot from the
shared session cookie envelope.

## 13. Open API end-to-end (scripted, Rust)

`node rust/scripts/e2e-openapi-flow.mjs <rust-openapi-url>` (the script resets
its own `e2e-openapi-seed.mjs` fixture before the run) drives `POST /auth/access_token`,
the `x-brainid-access-token` header and all 20 Java Open API routes: token issue/reuse/TTL and
10003/10004 profiles, 401 shapes, Bearer-only rejection, user list/get/user_id plus filters and
scopes, organization reads and update/delete, app-account list/create/delete, and the validation/
scope error codes. The pre-removal comparison last reported `match: true`, **116 compared normalized
steps**, Java **113/113** and Rust **113/113** checks plus **4/4** cross-implementation Redis token
interop checks. See `rust/OPENAPI_E2E.md`. The run closed Rust parity gaps: the access-token Redis store now uses
Java's JDK ObjectStream serialization (keys, String index value, AccessToken object incl.
serialVersionUID) so tokens issued by either implementation work on the other; `UserListResult` no
longer carries Java-absent `lastUpdatePasswordTime`; and an unknown `status` query enum is ignored
like Spring's EnumConverterFactory. The Rust-only script's behavior probes now assert that
`PUT /account/user/update`, `POST /account/organization/create` and organization enable/disable
succeed where Java failed (10002), and that validation failures, malformed JSON and non-JSON content
types return 10001 with localized messages.
