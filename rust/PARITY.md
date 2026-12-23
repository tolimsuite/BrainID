# BrainID Rust port parity status

This file tracks what is actually proven against the Java original, not what is designed. As of 2026-12-22.
The scripted E2E comparison entries below are historical (captured before the Java implementation
was removed); the E2E scripts now run the same checks against the Rust servers only:

## Proven by rust-anything app replay (314/314 cases)

### auth — 12/12 (`rust/app-cases/http/auth-*.toml`)

| Case | Method + path |
| --- | --- |
| auth-public-01-login-config | GET `/apis/brainid.tolim.cn/v1/login/config` |
| auth-public-02-public-secret | GET `/apis/brainid.tolim.cn/v1/public_secret?type=login` |
| auth-public-03-openid-configuration | GET `/.well-known/openid-configuration` |
| auth-public-04-jwks | GET `/oauth2/jwks` |
| auth-public-05-health | GET `/actuator/health` |
| auth-public-06-readiness | GET `/actuator/health/readiness` |
| auth-public-07-current-status | GET `/apis/brainid.tolim.cn/v1/session/current_status` |
| auth-auth-01-current-status-authenticated | GET `/apis/brainid.tolim.cn/v1/session/current_status` with a real Java auth session cookie → `authenticated:true` |

### uc — 25/25 (`rust/record/uc-repo/rust/app-cases/http`)

- health, readiness, session/current_status (200 `authenticated:false`), and 401 Unauthorized for session/current_user, app/list, app/count.

### mgt — 272/272 (`rust/record/mgt-repo/rust/app-cases/http`)

Authenticated cases use the Cookie header of a real Java admin session (Redis `brainid:mgt:session:sessions:<id>`, Spring Security context JSON; the cookie is `__Secure-Session-Cookie-44wiygwj=v1.<base64url(mgt=<id>)>`). They cover: security basic config, MFA config, organization root, user list, administrator list, authentication policy list, app list, app group list, user group list, security defense policy config, password policy config, mail provider config, SMS provider config, storage config, geoip config, mail template list, SMS template list. The unauthenticated 401 cases remain.

- health, readiness, session/current_status, and 401 Unauthorized for user/list and setting/security/basic/config (5 cases).


### openapi — 5/5 (`rust/record/openapi-repo/rust/app-cases/http`)

- health, readiness, 401 `{code:"10005",msg:"access_token 无效"}` for protected routes, and `POST /apis/brainid.tolim.cn/v1/auth/access_token` with `{}` returning `{code:"10003",msg:"client_id 或 client_secret 无效"}`.

Replay compares status, response headers (including cookies) and bodies, with JSON key-order normalization. Dynamic values (request-id, CSRF cookie, Visit-Id, session id) are wildcarded by the recording. `rust/scripts/verify-replays.sh` replays all four apps.

Notes:
- The `Expires` part of the Visit-Id cookie is computed from the current time (`now + 180 days`); after recording it was broadened to `Expires=[..] GMT` because the recorder only wildcarded the seconds it saw differ within one minute.
- The doc-example `GET /healthz` (an nginx-level health endpoint in the repo README) was removed from the auth recording; the auth application does not serve it (it answered 500).
- The uc/mgt/openapi recordings live in separate repo roots (`rust/record/*-repo`) because rust-anything stores one HTTP case set per repo root; the artifacts are plain TOMLs and can be moved.

## Implemented without a recorded case yet

- `brainid-auth`: login config reads PostgreSQL `brainid_identity_provider`; public_secret stores a Redis session and emits the shared v1 session cookie; OIDC discovery derives from `BRAINID_SERVER_AUTHPUBLICBASEURL`; JWKS reads the Redis JWK at `brainid:brainid:oidc:internal:jwk`.
- Shared `brainid-core::web` middleware: request-id, locale scope, per-app security headers (standard profile with CSP/permissions policy; openapi profile), CSRF cookie, Visit-Id cookie, session cookie envelope, 401 Unauthorized profile.
- `brainid-uc` and `brainid-mgt` fallbacks return the recorded 401 Unauthorized envelope for any unknown `/apis/...` path; `brainid-open-api` returns its recorded `{code,msg}` 401 envelope.
- All four apps expose `/actuator/health`, `/actuator/health/readiness`, `/actuator/health/liveness`.

## Not yet ported / not yet proven

Everything else in the 199-operation OpenAPI contract and the 30 shared crates: business endpoints, OIDC authorization/token endpoints, the login chain, persistence repositories, RabbitMQ/Elasticsearch integration. See `.agents/plans/2026-12-22-brainid-rust-rewrite.md` for the milestone plan and the timeline tree for active work.
## Recording notes added in round 1

- `mgt` now has 17 authenticated cases (22 total). The admin session came from the running Java stack; the cookie is sent as a request header and both recording passes reuse the same live Redis session.
- Java pretty-prints JSON (indent-output=true), so its compression filter's 1024-byte threshold maps to about 800 bytes of our compact JSON. Responses at/above that size use the lowercase `Vary: origin,access-control-request-method,access-control-request-headers,accept-encoding` variant; smaller ones use the CORS `Vary` list. The middleware selects on the response body size hint.
- Java `userPoConvertToUserListResult` / `UserGroupConverter` / `AdministratorConverter` / `UserConverter` return an empty `Page` (both fields null → `{}`) when the page content is empty. The Rust mgt handlers now use `wire::page_response` for those four list endpoints; other converters that always set list/pagination are unchanged.
- `SmsProviderConfigResult.templates` is `Option<Vec<_>>` (omitted when the provider is disabled) to match Java's null-omitting NON_NULL Jackson serialization.
## Round 1 new routes without recordings yet

- OIDC authorization server endpoints (`/oauth2/authorize`, `/oauth2/token`, `/oauth2/introspect`, `/oauth2/revoke`, `/oauth2/userinfo`, `/connect/logout`) are wired in `brainid-auth` with route-level tests; there is no recording flow case for them yet.
- UC Form/JWT/SAML protocol hosting is wired with unit tests; no HTTP recordings exist for these routes (they need seeded app configs/certs/session).
## Round 2 additions

- mgt replay grew to 42 cases: 20 more authenticated GET cases for the newly wired app/config/identity-source/user/analysis/session surfaces. `verify-replays.sh` seeds the admin session hash via `rust/record/mgt-repo/seed-admin-session.py` before the mgt replay so the recorded Cookie stays valid.
- auth replay 8/8 unchanged; uc replay 7/7 (new uc-public-07-authorization-redirect recorded from the Java original).
- New round-2 routes without recordings yet: OTP/DingTalk/Feishu login endpoints, remember-me/lockout, UC OIDC callback/logout, mgt app create/delete/config mutations, identity-source sync and profile mutations.
## Round 3 additions

- mgt replay 51/51 (9 more authenticated GET cases: user get, administrator get, organization get/get_child/search/search tree, weak password library, mail template detail).
- Weak password list order matches Java HashSet iteration order exactly; mail template detail drops the non-Java `name` field.
- Storage upload/get routes and app-scoped OIDC/device/password/implicit grants are implemented with unit tests but have no recordings yet.
## Round 4 additions

- Flow recordings: mgt-flow-01-usergroup-create → 02 list (captures `/result/list/0/id` as user_group_id) → 03 get/{{user_group_id}} → 04 delete → 05 list-after. `db-reset-flow.sh` resets the flow rows, flow audit SQL rows and ES audit docs between passes.
- Fixed CSRF cookie reuse and Shanghai local timezone for the new user-group createTime.
## Round 5 additions

- mgt replay 91/91: authentication-policy lifecycle flow, organization lifecycle flow, user-group member flow, user lifecycle flow (35 new flow steps) and four Java parity fixes (org desc, lastUpdatePasswordTime, status-only user enable/disable, local time for last_update_password_time).
## Round 6 additions

- mgt: +48 flow steps (OIDC app lifecycle, app config/cert for a seeded CAS app, access policy, app account, identity-source lifecycle) → 139 cases.
- uc: seeded Spring Session hash (`brainid:session` namespace) and added 12 authenticated GET cases → 19 cases. Fixes: JSON-encoded principal-index members, @class stripping in session-list, app-group ASC order.
- brainid-core Vary now sizes Jackson pretty-printed JSON (exact threshold) rather than the compact-byte approximation.
## Round 7 additions

- mgt 139 → 183: app/update, identity_source update + config save/get, user_group update, app-group flows, settings save/get flows, 9 more authenticated GETs.
- Auth login E2E script (`rust/scripts/e2e-auth-login.mjs`, `rust/AUTH_E2E.md`): historical Java-vs-Rust comparison 10 compared steps, Java 20/20 and Rust 20/20 checks, `match: true`; the script now runs the same checks Rust-only.
## Round 8 additions

- CSRF enforcement parity implemented (cookie + brainid-csrf header, Spring XOR fallback, 403 bodies, ignore matchers) with 16 new negative cases: auth-csrf-01..04, uc-csrf-01..06, mgt-csrf-01..06.
- UC app-group appCount excludes soft-deleted apps.
## Round 9 additions

- No new recorded cases (231/231 maintained); uc-auth-06 app-group ordering body refreshed from the Java original after PG plan drift.
- Scripted OIDC authorization-code E2E: historical comparison 20 compared steps, Java/Rust 22/22 checks, match true; the script now runs Rust-only.
- Session termination after password changes wired (core/auth/uc/mgt), +10 tests.
## Round 10 additions

- No new recorded rust-anything cases (231/231 maintained).
- Scripted app-scoped OIDC/device/password/implicit E2E (historical comparison 14 compared steps, Java/Rust 21/21; now Rust-only with the device checks counted); legacy bcrypt/pbkdf2 verification; session-index JSON decode; basic/save all-session sweep.

## Round 11 additions

- mgt replay 189 → **272** (83 new `mgt-flow-z01..z85` flows; two Java-500 admin-get-after steps dropped): administrative/password user flows, authn IdP CRUD, profile flows (change_info/password/phone/email/forget_password), organization update/move, identity-source sync execute, mail/SMS provider and mail-template saves. Total replay **314/314**.
- Parity fixes: message setting names, SMS secret decrypt on GET, `ApiRestResult.ok(false)` message helper, IdP JSON config casts, IdP redirectUri API prefix, custom mail template name. `verify-replays.sh` now runs db-reset cleanup-only after the mgt replay to restore the pristine baseline.
## Round 12 additions

- No new recorded cases (314/314 maintained). RabbitMQ transport + mail/SMS publisher wiring added in core/rabbitmq/auth/mgt (16 new tests, total 1420).
## Round 13 additions

- No new recorded cases (314/314 maintained). RabbitMQ consumers/session-revoked fan-out wired; UC CAS hosting scripted E2E historical match true (30 steps; the Rust-only script now makes 27 assertions).
## Round 14 additions

- No new recorded cases (314/314 maintained). JWT/SAML hosting scripted E2E historical match true (27 steps); mail SMTP delivery implemented (lettre, in-process SMTP sink tests).
## Round 15 additions

- No new recorded cases (314/314 maintained). SMS providers delivery wired; Open API scripted E2E historical match true (116 steps, 113/113 checks), now Rust-only with behavior probes.
## Gap closure (2026-12-23)

- No new recorded cases (314/314 maintained). Audit ES queries + publication, identity-source sync, OIDC client_secret_jwt, UC protocol gaps etc. implemented with Docker E2E: e2e-audit.mjs (now Rust-only), e2e-idp-sync.mjs; cargo test 1564 passed.
## Residual gap closure — round 2 (2026-12-23)

- No new recorded cases (314/314 maintained). Auth/login audit, concurrent session max, audit UA/result parity, UC JWT record shape/saved-redirect E2E, @Lock, cron, etc. closed. cargo test 1628 passed.
## Gap closure round 3 (2026-12-23)

- No new recorded cases (314/314 maintained). MGT OIDC client flow + e2e (17 steps) and @Scheduled tasks runtime added; cargo test 1655 passed.
