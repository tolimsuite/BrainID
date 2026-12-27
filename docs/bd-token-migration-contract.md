# BD-Token 迁移兼容契约

Status: Phase 0 contract freeze, 2026-12-25. Source of truth for every cutover gate.

## Endpoints that must stay compatible

Global OIDC/OAuth2 routes in brainid-auth:
- `/.well-known/openid-configuration`, `/oauth2/jwks`
- `/oauth2/authorize`, `/oauth2/token`, `/oauth2/device_authorization`, `/oauth2/device_verification`
- `/oauth2/introspect`, `/oauth2/revoke`, `/userinfo`, `/oauth2/userinfo`, `/connect/logout`

Per-application routes (replace `{appCode}`):
- `/connect/{appCode}/.well-known/openid-configuration`
- `.../oidc/jwks`, `.../oidc/connect/register`, `.../oidc/connect/logout`
- `.../oauth2/auth`, `.../oauth2/auth/consent`, `.../oauth2/token`, `.../oauth2/revoke`
- `.../oauth2/introspect`, `.../oauth2/userinfo`, `.../oauth2/device_authorization`, `.../oauth2/device_verification`

Auth/SSO endpoints continue to exist with unchanged paths, bodies and redirects: login form/JSON, OTP, IdP callbacks, MFA, logout, session list/current_user/current_status, CSRF protected POSTs.

## Behaviour that must stay compatible

- OAuth2 grants and response types: authorization_code, refresh_token, password, client_credentials, device_code; response_type code/token/id_token; response_mode query/fragment; prompt/state/nonce/max_age where currently supported.
- PKCE S256 and plain; strict redirect_uri validation; client_secret_basic/post, client_secret_jwt, private_key_jwt, none (current registrations); access token reference and self-contained formats.
- claim set and custom claims, id_token signature/keys, JWKS continuity, discovery document fields.
- introspection response, revocation semantics, refresh rotation, error codes/status/ERROR fields and headers.
- RP-initiated logout (id_token_hint, post_logout_redirect_uri allowlist, state), sid, back-channel logout token claims/signature/event, logout-notification outbox payloads.
- Cookie `__Secure-Session-Cookie-44wiygwj` name, v1 base64url slot envelope, slot order, partial-slot replacement, legacy `portal` slot; CSRF/remember-me/locale/visit/last-login cookies; all flags/paths/domains.
- session timeout, last-access renewal, concurrency limit, login session rotation, admin session list fields, kick-one and all-device logout scopes.
- login flows (password, OTP, IdP, MFA, policy evaluation, remember-me) and audit event shapes.

## Source-of-truth tests (do not weaken)
- crates/brainid-protocol/brainid-protocol-oidc tests
- apps/brainid-auth/tests/http_contract.rs
- apps/brainid-auth/src/oidc_http.rs, oidc_app.rs, idp_login.rs, otp_login.rs, mfa.rs, session_limit.rs tests
- apps/brainid-uc/src/tests.rs and CAS/SAML/Form/JWT hosting tests
- apps/brainid-mgt admin_guard/session/oidc_client tests
- web/e2e Playwright smoke suite for button-by-button verification

## Gate commands
- cargo fmt --all --check
- cargo clippy --workspace --all-targets -- -D warnings
- cargo test --workspace
- bash scripts/verify-all.sh
- BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract
- cargo run --locked -p openapi-client-check

## Phase 0 spike evidence (2026-12-25)
- `vendor/bd-token` 是 BrainID 自研 BD-Token 认证授权内核的 workspace（workspace-excluded，使用自身 manifest）。
- `crates/brainid-bd-token` 负责将 BD-Token 内核接入 BrainID；`cargo test -p brainid-bd-token` 覆盖登录、令牌查询与退出冒烟测试。

## Legacy session fallback removed (Phase 6)

- Session reads, rotation, deletion, logout termination and UC/MGT same-client lookup now use only
  bd-token token sessions (`sso` / `sso_client`) and the client-session document attribute.
- The former legacy session hashes (`brainid:auth:session`, `brainid:session`, `brainid:mgt:session`),
  the `brainid.session.expired` adoption tombstone, the `BRAINID_SESSION_LEGACY_ADOPTION` switch and
  `brainid_core::security::session_adoption` are no longer read or written. Sessions that existed
  only in the legacy hashes are invalid after this change.
## remember-me persistent cookie (bd-token takeover)

- When remember-me is checked, the login response writes the bd-token session id into `__Secure-Remember-Me-3y3nu4gd` with `Max-Age = remember_me_validity`; the session itself has the same long timeout and `rememberMe` in its bd-token extra data. No password-hash-signed remember-me token is issued any more.
- If the shared session cookie is missing, the auth middleware accepts this cookie only when the bd-token token is live and its authentication attribute has `authenticated = true` and `rememberMe = true`; it then restores the original session into the shared slot without rotating or creating a token.
- Logout, admin session termination, password reset and other bd-token session revocations invalidate the remember-me cookie because it carries the same session token. Old signed remember-me cookies are still verified as a read-only compatibility fallback and are upgraded to the token-based cookie on the next successful restore; Phase 6 removes that fallback helper.
- Cookie attributes remain `Path=/`, optional `Domain`, `Secure`, `HttpOnly`, `SameSite=Lax` (validity < 0 keeps the legacy session-cookie behaviour without `Max-Age`).

## OAuth2/OIDC bd-token token records (shadow / primary stages)

- `BRAINID_OIDC_BDTOKEN_MODE` defaults to `primary` (set `legacy` to roll back). `shadow` wraps the existing `AuthorizationService` in `BdTokenAuthorizationService`: on save it mirrors active access/refresh token records into bd-token `OAuth2Manager` storage, deletes records for rotated or invalidated tokens, and removes them when the authorization is removed. It also mirrors the complete `OAuth2Authorization` document to `brainid:bdtoken:v1:oauth2:authorization:{id}` and its hashed `oauth2:authorization-{state,code,access,refresh,id-token}:*` aliases, with the same per-token TTLs as the legacy layout. Stale document aliases are deleted on rotation; the document and all aliases are deleted on removal. Token generation, JWT claims, PKCE and client authentication stay in the OIDC protocol adapter.
- `primary` adds bd-token-first reads for every token type. Access tokens are checked with `OAuth2Manager::verify_access_token`; an expired bd-token record rejects the token instead of falling back, while a missing record checks the bd-token document and then the legacy lookup for tokens issued before the shadow stage. Refresh tokens (including retired values kept for replay detection) resolve through the bd-token document alias first, then the non-destructive `load_oauth2_refresh_record` and legacy lookup. State, authorization code, ID token and `find_by_id` reads use the bd-token document first and always fall back to the legacy store for the migration window. Unspecified-token lookups (introspection and revocation) try access then refresh, then any state/code/access/refresh alias before legacy.
- bd-token records use the same `brainid:bdtoken:v1:` prefix through a synchronous blocking Redis `BdStorage` (the `AuthorizationService` trait is sync). The adapter is installed for both the internal provider and app-scoped OIDC providers.
- Set the flag back to `legacy` to roll back; mirrored records can be removed through the wrapper or expire on their own.

- Device authorization state is mirrored in the same mode: `BdTokenDeviceAuthorizationStore` writes `brainid:bdtoken:v1:oauth2:device:{sha256(device_code)}` (TTL from `expires_at`) and `oauth2:device-user-code:{sha256(user_code)} -> device_code`. Primary `find` and `find_device_code_by_user_code` read bd-token first with legacy fallback; `consume` removes the device document plus its bd-token user_code mapping after consuming the legacy state. The main device authorization store is wrapped once and shared by global and app-scoped OIDC.
- The OIDC consent service is wrapped in the same mode: `BdTokenAuthorizationConsentService` mirrors consents to `brainid:bdtoken:v1:oauth2:consent:{sha256(client_id + LF + principal_name)}` with the same 600-second TTL as the legacy key. `shadow` writes both stores, `primary` reads the bd-token consent document first and falls back to legacy. The main auth consent service is the single shared instance used by global and app-scoped OIDC.

## Authorization access checks (bd-token StpInterface)

- `brainid_core::security::authorization::BrainIdStpInterface` implements bd-token `StpInterface` over PostgreSQL. Permissions are `app:access:{app_code}` derived from the same rules as UC `accessible_apps`: enabled, non-deleted app with `authorization_type = 'all_access'` or an enabled policy for the user, an enabled non-deleted group, or an enabled non-deleted organization. `admin` is returned as a role when `brainid_user.user_type = 'admin'` (non-deleted).
- Every `SessionStore` manager built from Redis uses `build_manager_only()` and applies the installed StpInterface with `ExactMatcher` for permissions and roles; installing the pool-backed interface is done once in each application's `build_state` after migrations. `SessionStore::has_permission(login_id, permission)` delegates to `manager.authz_service().has_permission(login_type, login_id, permission)`. `has_app_access(pool, redis, login_type, user_id, app_code)` builds an explicitly authorized manager so callers do not depend on process state.
- UC CAS/SAML/Form/JWT hosted app-access checks and the auth app-scoped OIDC `PgAppAccessChecker` now call `has_app_access`; the previous `ProtocolUser.has_application` membership check and the duplicate auth SQL are no longer authority for those endpoints. Admin guard and OpenAPI keep their existing error-code semantics (a later phase may map them to the same StpInterface).

## Signed SSO SLO receiver (HTTP slice)

- Auth exposes `POST /sso/slo` (outside `/apis`, CSRF-exempt like the other protocol redirect endpoints) for signed server-to-server single-logout notifications. The `application/x-www-form-urlencoded` body uses the shared `RequestSign` fields: `loginId` (BrainID user id), `logoutUrl`, `timestamp`, `nonce`, `sign`. The HMAC-SHA256 canonical string is the sorted `k=v` pairs joined with `&`, excluding `sign`.
- Set `BRAINID_SSO_SLO_SECRET` (default empty = endpoint returns 404) to enable it. `BRAINID_SSO_SLO_WINDOW_SECONDS` defaults to 300. Verification binds the timestamp, consumes the nonce once through the bd-token Dao, and rejects tampering or replay with 400. A valid signature for an unknown user id returns 404. A valid notification resolves the user id to its username and calls the existing `PgSessionRevocation` all-session path: bd-token auth `sso` sessions are revoked, legacy/UC/MGT `sso_client` sessions are cleared, and logout notifications/back-channel dispatch are enqueued as for other all-device logouts. Success is 200.
- This is the receiving edge. First-party UC/MGT ticket login is wired (below).

## Signed SSO SLO sender and client receivers

- After a successful all-session logout, auth calls `SsoServer::logout_with_slo(login_id)` with an app-layer notifier that maps each recorded client callback URL (`{service}/sso/logout?...` produced by the vendor) to the service origin's `/sso/slo` before signing. It uses `SignedSloNotifier` (the `sso-http` feature is enabled on `bd-token-core` through `brainid-bd-token`) and the shared `RequestSign` secret/window. The push is best-effort with a 10-second overall timeout: failures are logged and never roll back local logout. When `BRAINID_SSO_SLO_SECRET` is empty the sender is a no-op and direct all-session revocation still completes.

> Superseded: `/sso/slo` receivers and the `BRAINID_SSO_SLO_SECRET` push path are retired. The public logout entry is `/connect/logout`, and every application (including UC and MGT) receives the mandatory signed logout notification at its `logout_notification_url` and over RabbitMQ (`brainid.logout.notification`).
- The auth push is triggered by `PgSessionRevocation::revoke_and_expire_sessions` after its all-session revocation (so auth `/logout`, OIDC `/connect/logout`, the auth `/sso/slo` receiver, all-session password-reset paths all share it), by protocol hosting CAS/SAML/JWT SLO after `terminate_all_sessions_for_username`, by the UC/MGT ticket-logout fallback when it has no id_token to use `/connect/logout`, and by MGT's user/admin all-session revocation helper (`terminate_auth_and_mgt_sessions`, used for disable/delete/password reset/change and merge). Callers with a retained current session do not send SLO.
- UC and MGT expose their own `POST /sso/slo` receivers; nginx proxies `/sso/` on the UC and MGT domains to 1989/1898 in both HTTP and TLS templates. The shared core receiver uses the same `RequestSign` + bd-token Dao nonce anti-replay, resolves `loginId` (user id) to a username, then invokes `terminate_all_sessions_for_username` (idempotent all-session cleanup) without sending further SLO, preventing notification loops. Missing secret -> 404, invalid/replayed signature -> 400, unknown user -> 404, valid -> 200 (even if sessions are already gone).
- DeviceId slice (vendor port + app wiring): `bd-token-core` now has device-aware SSO primitives — `SsoServer::login_with_token_and_device`, `create_ticket_with_device`, `validate_ticket_with_device`, `logout_by_device`, `logout_with_slo_by_device`, per-device `SsoSession.device_clients`, `SsoClient::login_by_ticket_with_device`, and `BdTokenManager::logout_by_login_id_and_device`. Auth records `deviceId = hash_session_id(auth sso session id)` on its `sso` token at login and issues tickets bound to that device; UC/MGT ticket callbacks validate with `validate_ticket_with_device`, save `sso_client` sessions with `save_session_with_device`, and record the ticket device as the registry `provider_session_id`. All existing user-facing logout entry points remain all-session per the boundary above; a dedicated single-browser logout surface is an optional caller of `logout_by_device`, not a separate logout scope. Mode-1 shared-cookie login remains pending.

## bd-token SSO server ticket endpoints (first slice)

- `GET /sso/login?service=<callback>&state=<opaque>` (outside `/apis`) is the bd-token SSO Server mode-2 entry point. The service must exactly match an enabled app's OIDC redirect URI or the internal mgt/uc OIDC callback derived from the configured public base URLs; other values get 400. `state` is optional, not trimmed, capped at 1024 bytes, URL-encoded, and appended after `ticket` on the callback redirect; it is never interpreted while validating `service`. A logged-in bd-token auth session (`sso`, verified live) issues a one-time `SsoServer` ticket for `login_id = user_id`. Unauthenticated clients get a SavedRedirect to `/sso/login?...` on a new anonymous session and are redirected to the login page (or reset-password when the account needs a password change); after login the normal continue flow returns to issue the ticket with the original state.
- `GET /sso/ticket_check` is the signed HTTP ticket-check endpoint consumed by `HttpTicketChecker` (mode-3 transport). Query fields are `ticket`, `service`, `timestamp`, `nonce`, `sign`; the HMAC-SHA256 canonical string is the sorted `k=v` pairs except `sign`. Set `BRAINID_SSO_TICKET_CHECK_SECRET` (default empty = 404) and optional `BRAINID_SSO_TICKET_CHECK_WINDOW_SECONDS` (default 300). Invalid/replayed signatures or an unknown/expired/mismatched ticket return 400. A successful call consumes the ticket through `SsoServer::validate_ticket` and returns a signed JSON body `{login_id, timestamp, nonce, sign}` compatible with `HttpTicketChecker`.
- First-party UC/MGT login now uses the **mode-2 ticket redirect** by default. `GET /oauth2/authorization/{uc,mgt}` stores a random `StoredSsoTicketLogin { state, redirectUri }` in the pre-login `sso_client` session attribute `brainid.bdtoken.sso.ticket_login` and redirects to `auth /sso/login?service=<redirect_uri>&state=<random>`. The old OIDC authorization-code flow remains reachable with `?mode=oidc` for compatibility/testing (external OIDC clients are unchanged).
- The UC/MGT callback (`/login/oauth2/code/{uc,mgt}`) dispatches on `ticket`. It requires `state` and compares it in constant time with the stored state, reads the local redirect URI/state from the session attribute, and calls `SsoServer::validate_ticket(ticket, service)` against the shared bd-token Redis store (same DAO as auth; no new secret or HTTP ticket-check call is needed for this mode). The server checks a live `sso` token and consumes the ticket once, bound to the service. On success the client builds the same security context, session (`sso_client`), registry entry, audit/auth-succeed info, saved-redirect resume and CSRF rotation as the OIDC callback, then rotates the session id. Replays, wrong service and mismatched state fail with the login-failure response (401).
- A ticket session has no OIDC id_token. UC/MGT logout uses the existing OIDC `/connect/logout` redirect only when the session has an id_token; otherwise it invokes `brainid_core::logout_notification::terminate_all_sessions_for_username` (all auth `sso` sessions and UC/MGT `sso_client` sessions plus logout notifications) so ticket login does not leave the central session alive.
- Ticket callbacks are device-aware: auth `sso_login` calls `create_ticket_with_device` with the same `hash_session_id(session_id)` stored on the auth token, and UC/MGT use `validate_ticket_with_device` + `save_session_with_device`; the ticket device is authoritative for the registry `provider_session_id` (the query `provider_session_hash` is only a fallback for tickets without a device). `establish_login_with_device` / `client_session::save_session_with_device` keep ordinary non-ticket logins unchanged. The mode-1 shared-cookie option and deviceId transport over the HTTP `/sso/ticket_check` (mode-3) path remain pending; first-party UC/MGT use mode-2 shared-Redis ticket validation.

## Corrected protocol-provider boundary

The migration target is a single identity provider. `apps/brainid-auth` owns every application
protocol: OAuth2/OIDC, CAS, SAML, JWT and Form. The protocol crates stay under
`crates/brainid-protocol/` (OIDC stays `brainid-protocol-oidc`; no pure crate rename). The
protocol endpoints must authenticate against the auth bd-token `sso` session, not a business
application's local `sso_client` session.

`brainid-uc`, `brainid-mgt`, `brainid-open-api` and any future external business system are
business systems and protocol clients only. They consume auth-issued identities and must not
host CAS/SAML/JWT/Form/OIDC endpoints. All logout paths converge on `/sso/slo` all-session
logout semantics (revoke every auth `sso` session and every client session, notify the
applications, and back-channel logout where configured); business applications do not keep
their own divergent logout semantics.

Status: the CAS/SAML/JWT/Form hosting layer has moved out of `brainid-uc` into
`crates/brainid-protocol/brainid-protocol-hosting` and is mounted by `apps/brainid-auth` on the
shared auth bd-token `sso` session; auth does not depend on `brainid-uc`. nginx forwards old
UC-domain authorize paths to the auth backend. Every logout entry point (auth `/logout`, OIDC
`/connect/logout`, protocol-hosting SLO, UC/MGT logout and admin revocations) converges on the
all-session bd-token revocation and signed `/sso/slo` propagation described above. The local
Docker deployment of this refactor was verified with the full Playwright E2E suite (74 tests,
including a click-through of every page button and action link).
