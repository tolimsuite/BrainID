# brainid-mgt OIDC client login/logout

The management console is an OIDC confidential client of `brainid-auth` (registration /
client id `mgt`). The Java `MgtOidcClientConfiguration`, `MgtOidcLoginSuccessHandler`,
`MgtOidcLoginFailureHandler`, `MgtSecurityConfiguration` / `withLogoutConfigurerDefaults`,
`OidcLogoutSuccessHandler`, `OidcLogoutContextHandler`, `MgtLogoutSuccessEventListener`,
`OidcBackChannelLogoutHandler` and `RedisOidcSessionRegistry` are the behavioral reference.
The module reuses the UC client port's PKCE/state/nonce, JWKS ID-token validation, session
rotation, registry and saved-redirect helpers, adapted to the MGT admin session namespace.

## Configuration

- Auth public base URL: `brainid.server.auth-public-base-url` / `BRAINID_SERVER_AUTHPUBLICBASEURL`
  (defaults to `http://localhost:1990` when blank, like the auth/UC apps).
- MGT public base URL: `brainid.server.mgt-public-base-url` / `BRAINID_SERVER_MGTPUBLICBASEURL`
  (defaults to `http://localhost:1898` when blank). The redirect URI is
  `{mgt}/login/oauth2/code/mgt`, the post-logout redirect is `{mgt}/` and the forbidden
  redirect is `{mgt}/403`.
- Client secret: `BRAINID_AUTH_MGT_CLIENT_SECRET` (property `brainid.auth.client-secret` also
  read). Startup (in `main`, via `validate_settings`) rejects a blank secret with
  `error.auth.client.secret_missing` and a blank public URL with the Java message key;
  `rust/scripts/verify-replays.sh` exports the same `changemechangeme` default as
  `run-java-app.sh`, and `e2e-idp-sync.mjs` passes the same default when it starts the Rust
  mgt binary.
- Client id `mgt`; scopes `openid profile email phone`; endpoints `/oauth2/authorize`,
  `/oauth2/token`, `/oauth2/jwks`, `/connect/logout`; client authentication is
  `client_secret_basic` with RFC 6749 form-encoded credentials and PKCE S256.
- Session namespace `brainid:mgt:session` (the app's shared v1 cookie slot is `mgt`, set by
  `web::init(WebOptions::for_app("mgt"))`); OIDC client session registry prefix
  `brainid:oidc:client-session:mgt` (entry / sid / subject keys with a 7 day TTL), matching
  `RedisOidcSessionRegistry`.
- Default new-session activity timeout is 18000 seconds (`DEFAULT_SESSION_MAX_INACTIVE_SECONDS`,
  the same default the session-validity setting resolves to); an existing pre-login session
  keeps its own positive `maxInactiveInterval`.

## Routes wired

| Method | Path | Handler |
| --- | --- | --- |
| GET | `/oauth2/authorization/mgt` | `oidc_client::authorize` |
| GET | `/login/oauth2/code/mgt` | `oidc_client::callback` |
| POST | `/apis/brainid.tolim.cn/v1/logout` | `oidc_client::logout` |
| POST | `/logout/connect/back-channel/mgt` | `oidc_client::back_channel_logout` |
| GET | `/apis/brainid.tolim.cn/v1/session/current_status` | `handlers::session::current_status` (public) |
| GET | `/apis/brainid.tolim.cn/v1/session/current_user` | `handlers::session::current_user` (admin guard) |

`/oauth2/**`, `/login/oauth2/**` and `/logout/connect/back-channel/**` use the Java OAuth
chain header profile: no CSP / permissions-policy / referrer-policy / Vary and
`X-XSS-Protection: 0`. The logout route stays behind the shared CSRF middleware like Java
(`/apis/**`); back-channel logout is outside `/apis` and therefore skips CSRF like Java's
OIDC client filter chain.

## Behavior

- **Authorization request**: 32-byte URL-safe state (Spring padded), 32-byte unpadded nonce,
  PKCE S256 verifier/challenge. The request is stored in the MGT pre-login session under
  Spring Security's `HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST`
  attribute using the Java `OAuth2AuthorizationRequest` JSON shape (`@class`,
  `attributes.registrationId`/`raw nonce`/`code_verifier`, `additionalParameters` with the
  SHA-256 nonce hash, PKCE challenge/method, scopes type wrapper,
  `authorizationRequestUri`); the callback also accepts the legacy flat Rust shape. The
  redirect parameter order/encoding matches Spring's `DefaultOAuth2AuthorizationRequestResolver`
  with `OAuth2AuthorizationRequestCustomizers.withPkce()`; `nonce` is the base64url SHA-256
  hash of the raw nonce. A new pre-login session is created when no live MGT session cookie
  exists; an existing session is reused without rotating the cookie.
- **Callback**: constant-time state check; OAuth error propagation; code exchange with
  `client_secret_basic` + PKCE verifier; RS256 ID-token signature verification against
  `{auth}/oauth2/jwks` (5 minute JWKS cache per URI, reusing a cache hit for an unknown key
  like Spring Security 7.2.1's Nimbus decoder); `iss`/`aud`/`azp`/`exp`/`iat`/`nbf`/`nonce`
  validation (nonce claim equals the stored raw nonce hash). The subject is looked up in
  `brainid_user` (soft-deleted rows excluded); the user must have `user_type=admin`, must
  not be disabled and must not be locked (Java `UserDetails.isEnabled/ isAccountNonLocked/`
  `getUserType()==ADMIN` checks; Java always returns true for account/credentials non-expired
  so both remain true).
- **Forbidden admin**: unknown / non-admin / inactive admin: the pre-login session and its
  registry entry are deleted, then the browser is redirected to
  `{auth}/connect/logout?id_token_hint=...&client_id=mgt&post_logout_redirect_uri={mgt}/403`;
  without an ID token the response is a Boot-style 403 error dispatch.
- **Login success**: rotates the MGT session id, clears and reissues the CSRF cookie (Spring
  `CsrfAuthenticationStrategy`), deletes the pre-login session and OIDC registry entry, writes
  a Spring-Session-compatible hash in `brainid:mgt:session:sessions:{id}` with
  `creationTime`/`lastAccessedTime`/`maxInactiveInterval` plus
  `sessionAttr:SPRING_SECURITY_CONTEXT` (`UsernamePasswordAuthenticationToken`,
  Java-shaped `UserDetails` with `userType` admin and `authorities` `admin`,
  `WebAuthenticationDetails` with `auth_type=oidc`, geo location and user agent) and
  `sessionAttr:brainid_oidc_id_token`, adds the principal-name index member, records the OIDC
  client session entry (`sessionId`, empty authorities map, `subject`, `issuer`, `audience`,
  `providerSessionId` = ID-token `sid`) plus `sid:`/`subject:` indexes, updates
  `brainid_user.auth_total`/`last_auth_ip`/`last_auth_time`, and publishes
  `LOGIN_MGT` `SUCCESS` through `auth_audit::publish_login_success` (admin actor/target,
  `auth_type=oidc`). The normal response is `302 Location: /`. If a
  `BRAINID_SECURITY_SAVED_REDIRECT` attribute was seeded into the pre-login session, the port
  resumes it (GET redirect with a validated local path or POST auto-submit form) using the
  shared UC helper and removes the attribute from the new session; Java MGT itself never seeds
  one and always redirects to `/`.
- **Session status / current user**: `session/current_status` reads the MGT session slot and
  reports `authenticated` from the stored security context (anonymous tokens are false) and
  `status=require_reset_password` when the admin's `needChangePassword` is true; no session is
  created for anonymous calls. `session/current_user` sits behind `require_admin` (only an
  admin principal with `userType.type=admin` or admin authority is accepted) and returns the
  Java result shape (`accountId`, `username`, `fullName`, `nickName`, `avatar`, masked
  `email`, masked nullable `phone`) with the Java desensitization helpers. A 401 for a request
  carrying an existing anonymous/non-admin MGT session does not rotate its cookie (matching
  Spring Security); a 401 without a session still issues an anonymous session cookie as in the
  recorded public cases.
- **RP-initiated logout** (`POST /apis/.../logout`, CSRF guarded): reads the stored id token,
  deletes the MGT session and OIDC registry entry, publishes `LOGOUT_MGT` `SUCCESS` through
  `auth_audit::publish_logout_success` when the stored context has an admin identity, and builds
  `{auth}/connect/logout?id_token_hint=...&client_id=mgt&post_logout_redirect_uri={mgt}/`.
  HTML requests get `302` to that URL (or `/` without an id token); others get
  `ApiRestResult` with `result.logoutUrl` (omitted when there is no id token). Like Java,
  the response clears the CSRF cookie, creates a fresh anonymous MGT session in
  `brainid:mgt:session` and rotates only the `mgt` slot in the shared v1 cookie envelope,
  keeping the `auth` slot for the following auth `/connect/logout` request.
- **Back-channel logout** (`POST /logout/connect/back-channel/mgt`): accepts
  `logout_token` form field (or query), verifies the RS256 signed `logout+jwt` against auth
  JWKS (`iss`, `aud=mgt`, `iat`, `exp`, `jti`, `events` with
  `http://schemas.openid.net/event/backchannel-logout`, no `nonce`, `sid`/`sub`), retries
  with a refreshed JWKS on unknown key/signature, finds matching MGT registry entries by
  `sid` then `subject`, checks issuer/audience/sid/subject, removes the registry entries and
  deletes the corresponding MGT sessions (principal index too). Success is `200` with an
  empty body; invalid tokens are `400` OAuth2 error JSON (`error=invalid_request` plus
  `error_description`/`error_uri` when available). Java performs the same invalidation via a
  Spring Security internal self-POST with the raw session cookie; the Rust port deletes the
  session directly (the observable Redis/HTTP result is the same).
- **Audit on failures**: a failed OIDC callback returns the Boot-style 401 error dispatch
  (JSON `timestamp/status/error/path` or the whitelabel HTML page for HTML requests) and logs
  `log.mgt.oidc.login_failed` with the reason. Matching Java, no `LOGIN_MGT` `FAIL` row is
  written for OIDC callback failures: Java's `MgtAuthenticationFailureEventListener` needs a
  non-empty principal from an authentication failure event and OAuth2 login failures carry
  none. The `auth_audit::publish_login_failure` helper remains available for the listener
  semantics and is unit tested separately. Token endpoint transport/response failures and JWKS
  fetch failures become 401 login failures; store/database failures become 500 Boot error
  dispatches.

## Tests

`cargo test -p brainid-mgt oidc_client` covers the route flow with an in-memory OIDC store,
a fake admin directory and an in-process axum fake auth server (`/oauth2/token` +
`/oauth2/jwks`) signing ID/logout tokens with a test RSA key: settings validation, authorize
redirect/PKCE/state/nonce and Spring-shaped stored request, successful callback/session
rotation/admin principal/registry/principal index/auth-info update, saved GET/POST redirect
resume, invalid state, token endpoint error, bad nonce, missing/inactive/non-admin admin
redirect to auth logout, RP-initiated logout JSON contract and anonymous session, back-channel
logout by `sid` and `subject` plus invalid/missing tokens, ID-token and logout-token
claim/signature validation, and logout URL omission. `handlers::session` tests cover
`current_status` parsing (authenticated, `require_reset_password`, anonymous);
`admin_guard` tests cover the no-cookie-rotation 401 case.

`rust/scripts/e2e-mgt-oidc-client.mjs` drives Java vs Rust live: authorize -> auth login
(reusing the `e2e-auth-login` contract/helpers) -> saved-request continue -> grant ->
MGT callback -> MGT `session/current_status` and `session/current_user` -> stale pre-login
session rejection -> MGT logout -> auth `/connect/logout` -> anonymous post-logout state.
See `rust/MGT_OIDC_E2E.md` for the captured run (20/20 checks per side, 17 compared steps,
`match: true`).

## Gaps / notes

- The MGT saved-redirect attribute is supported for compatibility but Java MGT does not
  create one today; default logins redirect to `/` on both sides.
- Geo/IP resolution uses the shared `ClientIpResolver::without_configured_proxies()` (loopback
  trusted, same simplification as the UC port); `BRAINID_SERVER_TRUSTEDPROXYCIDRS` is not
  threaded through the login audit details here yet.
- Back-channel logout does not publish `LOGOUT_MGT` audit rows; Java's internal-logout path
  bypasses the logout success listener as well (verified in Java source
  `OidcLogoutConfigurer.BackChannelLogoutConfigurer`).
- The client secret/URL validation happens in `main`; unit tests construct
  `OidcClientSettings` directly. Auth discovery/discovery documents are not fetched; endpoints
  are built from the configured auth base URL exactly as Java `MgtOidcClientConfiguration`.
