# brainid-uc OIDC client login/logout

The UC is an OIDC confidential client of `brainid-auth` (registration / client id `uc`). The legacy
`UcOidcClientConfiguration`, `UcOidcLoginSuccessHandler`, `UcOidcLoginFailureHandler`,
`UcSecurityConfiguration`, `OidcLogoutSuccessHandler` and `RedisOidcSessionRegistry` are the
behavioral reference.

## Configuration

- Auth public base URL: `brainid.server.auth-public-base-url` / `BRAINID_SERVER_AUTHPUBLICBASEURL`
  (falls back to `http://localhost:1990`, matching the auth app).
- UC public base URL: `brainid.server.uc-public-base-url` / `BRAINID_SERVER_UCPUBLICBASEURL`
  (falls back to `http://localhost:1989`). The redirect URI is `{uc}/login/oauth2/code/uc`.
- Client secret: `BRAINID_AUTH_UC_CLIENT_SECRET` (property `brainid.auth.client-secret` also read).
  Startup (in `main`, via `validate_client_secret`) rejects a blank secret with
  `error.auth.client.secret_missing`.
- Client id `uc`; scopes `openid profile email phone`; endpoints `/oauth2/authorize`,
  `/oauth2/token`, `/oauth2/jwks`, `/connect/logout`.
- UC session namespace `brainid:session` (slot `uc` in the shared v1 session cookie, set by
  `web::init(WebOptions::for_app("uc"))` in `main`).

## Routes wired

| Method | Path | Handler |
| --- | --- | --- |
| GET | `/oauth2/authorization/uc` | `oidc_client::authorize` |
| GET | `/login/oauth2/code/uc` | `oidc_client::callback` |
| POST | `/apis/brainid.tolim.cn/v1/logout` | `oidc_client::logout` |
| POST | `/logout/connect/back-channel/uc` | `oidc_client::back_channel_logout` |

## Behavior

- Authorization request: 32-byte URL-safe state (legacy padded), 32-byte unpadded nonce, PKCE
  S256 verifier/challenge. The request is stored in the session under legacy Security's
  `HttpSessionOAuth2AuthorizationRequestRepository.AUTHORIZATION_REQUEST` attribute using the
  legacy `OAuth2AuthorizationRequest` JSON shape (`type marker`, `attributes.registrationId`/raw
  `nonce`/`code_verifier`, `additionalParameters` with the SHA-256 nonce hash, PKCE challenge
  and method, `scopes` type wrapper, `authorizationRequestUri`); the callback also accepts the
  legacy flat Rust schema. The redirect Location matches legacy's parameter order/encoding and
  sends `nonce` as the base64url SHA-256 hash of the raw nonce, as legacy Security's OIDC
  customizer does.
- Callback: constant-time state check, OAuth error propagation to the failure boundary, code
  exchange with `client_secret_basic` (RFC 6749 form-encoded credentials) and PKCE verifier,
  RS256 ID-token signature verification against `{auth}/oauth2/jwks` (cached for five minutes per
  JWKS URI; a cache hit is reused even when the signing key is unknown, matching legacy
  Security 7.2.1's `NimbusJwtDecoder`, which configures Nimbus `.refreshAheadCache(false)` and
  `.rateLimited(false)` and refreshes only when the 5-minute TTL expires), `iss`/`aud`/`azp`/
  `exp`/`iat`/`nbf`/`nonce` validation (nonce claim equals the SHA-256 hash of the stored raw
  nonce), then subject lookup in `brainid_user`.
- Failure responses follow legacy's `sendError` dispatch: login failures answer 401 with the
  legacy Boot error JSON (`timestamp`, `status`, `error`, `path`; UTC timestamp, no message field)
  or the whitelabel HTML page for HTML requests. legacy Boot 4 ignores the legacy
  `server.error.*` include properties (observed live against legacy UC), so UC error dispatch
  bodies carry no message or exception fields. Internal OIDC callback failures use the same legacy
  error dispatch: token endpoint transport/response failures and JWKS fetch failures become 401
  login failures like legacy's OAuth2 authentication provider, while user-directory/store
  (DB/Redis) failures return the 500 error dispatch instead of the app `ApiError` envelope.
  Back-channel logout validation failures answer 400 with the OAuth2 error JSON (`error`,
  `error_description`, `error_uri`). The `LOGIN_UC` and `LOGOUT_UC_UC` audit events are published
  through the shared audit runtime.
- Login success rotates the session id, clears+reissues the CSRF cookie (like legacy Security's
  `CsrfAuthenticationStrategy`), drops the pre-login session and OIDC registry entry,
  writes a legacy-Session-compatible hash in `brainid:session:sessions:{id}` with
  `creationTime`/`lastAccessedTime`/`maxInactiveInterval`/`sessionAttr:BRAINID_SECURITY_CONTEXT`
  (`UsernamePasswordAuthenticationToken`, `UserDetails`, OIDC `WebAuthenticationDetails`) and
  `sessionAttr:brainid_oidc_id_token`, adds the principal-name session index, resumes
  `BRAINID_SECURITY_SAVED_REDIRECT` (GET redirect or POST auto-submit form carrying a fresh
  `_csrf` token matching the rotated CSRF cookie, default `/`), records
  the OIDC session in `brainid:oidc:client-session:uc:entry:{session}` plus `sid:`/`subject:`
  indexes (7 day TTL), and updates `brainid_user.auth_total`/`last_auth_ip`/`last_auth_time`.
  Session-cookie writes merge the `uc` slot into the shared `v1` envelope and keep other
  applications' slots (implemented in `brainid_core::web::session_cookie_header`).
- Inactive or unknown users: pre-login session is dropped and the browser is sent to auth
  `/connect/logout?id_token_hint=...&client_id=uc&post_logout_redirect_uri={uc}/403`.
- RP-initiated logout: reads the stored id token, removes the UC session, principal index and
  OIDC registry entry, builds `{auth}/connect/logout` with `id_token_hint`, `client_id=uc` and
  `post_logout_redirect_uri={uc}/`; HTML requests get a 302 and others the `ApiRestResult` with
  `result.logoutUrl` (omitted when no id token). Like legacy (legacy Security logout + legacy Session
  cookie serializer), the response clears the CSRF cookie, creates a fresh anonymous UC session
  in `brainid:session` and rotates only the `uc` slot in the shared cookie envelope, keeping the
  `auth` slot for the following `/connect/logout` request. An unauthenticated 401 with an existing
  anonymous UC session does not replace its session cookie.
- Back-channel logout: accepts `logout_token` as a form field (or query), verifies the RS256
  signed `logout+jwt` against auth JWKS (`iss`, `aud`, `iat`, `exp`, `jti`, `events` with
  `http://schemas.openid.net/event/backchannel-logout`, no `nonce`, `sid`/`sub`), finds matching
  registry entries by `sid` then `subject`, checks issuer/audience/sid/subject and deletes the
  corresponding UC sessions and registry entries. Invalid tokens return 400. An unknown key or
  bad signature triggers at most one JWKS refresh per 30-second cooldown in a separate
  back-channel cache guarded by `try_lock`; it never blocks on or overwrites the login JWKS
  cache, and concurrent requests skip the fetch instead of queuing. A remote JWKS failure is
  returned as an internal error without revoking any session.
- OAuth filter-chain responses (`/oauth2/**`, `/login/oauth2/**`, `/logout/connect/back-channel/**`)
  use the legacy OAuth chain header profile: no CSP/referrer/permissions policy or Vary, and
  `X-XSS-Protection: 0`.

## Tests

`cargo test -p brainid-uc` covers the full route flow with an in-memory OIDC store, a fake user
directory and an in-process axum fake auth server (`/oauth2/token` + `/oauth2/jwks`) that signs ID
tokens with a test RSA key: authorization redirect/PKCE state, successful callback/session/
registry/user update, saved URL resume, invalid state, token endpoint error, bad nonce, missing/
inactive user logout redirect, RP-initiated logout JSON/HTML, back-channel logout by sid and
subject plus invalid token, ID-token and logout-token claim/signature validation.

## Gaps

- POST `/apis/brainid.tolim.cn/v1/logout` stays behind the shared CSRF middleware: missing or
  wrong `brainid-csrf` tokens are rejected with legacy's 403 shape (the UC OIDC client logout
  tests now send a matching token; the back-channel logout path is outside `/apis/**`, like the
  legacy OIDC client chain where the back-channel filter runs before CSRF).
- The client secret is validated at startup (`main` panics with
  `error.auth.client.secret_missing` when `BRAINID_AUTH_UC_CLIENT_SECRET` is blank).
  Failure bodies are framework-shaped; live probes and unit tests cover the error dispatch
  for token transport, JWKS failure (401) and database failure (500), JSON and whitelabel HTML.
- Back-channel logout validation failures return the OAuth2 error JSON
  (`error: invalid_request`, `error_description`, `error_uri` = the back-channel validation URL);
  a missing `logout_token` returns only `{"error":"invalid_request"}` like legacy's
  `OAuth2AuthenticationException`. The `error_description` wording comes from the ported JWT
  validator, not Nimbus's exact message.
- The authorization request is written in the legacy Security legacy shape and both shapes parse.
  The raw nonce in `attributes.nonce` is 32 bytes (legacy Security's secure generator is longer);
  the SHA-256 nonce-hash semantics match. State/nonce/challenge details are only asserted by Rust
  tests — the recorded `uc-public-07-authorization-redirect` case only compares the Location
  shape.
- JWKS caching mirrors legacy Security 7.2.1 `NimbusJwtDecoder.JwkSetUriJwtDecoderBuilder.jwkSource()`:
  a five-minute TTL per JWKS URI for login callbacks, a refetch after the TTL expires, no forced
  refresh for an unknown key/signature inside the TTL, and no Nimbus rate limiting/refresh-ahead
  because legacy explicitly calls `.refreshAheadCache(false)` and `.rateLimited(false)`. The
  back-channel logout path is the deliberate exception: its cooldown-limited refresh uses its
  own cache so attacker-supplied unknown keys cannot pollute or block login verification. Unit
  tests cover TTL refetch, no-refetch-on-unknown-key, cooldown limiting and cache isolation.
- GeoLocation uses the bundled ip2region database; `WebAuthenticationDetails` now includes a
  legacy-shaped `userAgent` object and provider. The user-agent object reuses the shared
  `brainid_audit::user_agent::parse` port of browscap-legacy 1.5.1 (bundled browscap-6001008
  ruleset), so browser/browserType/browserMajorVersion/deviceType/platform/platformVersion
  match legacy's `UserAgentUtils` for real browsers; `renderingEngineMaker` stays null as observed
  in legacy. `LOGIN_UC` and `LOGOUT_UC_UC` audit events are published through the shared audit
  runtime (DB + ES).
- Saved redirects are populated by the protocol unauthorized boundary and consumed by the
  OIDC callback (legacy `SavedRedirect` JSON round-trips; unit tests cover GET/POST resume).
  `scripts/e2e-saved-redirect.mjs` drives legacy and Rust through anonymous GET and POST
  protocol requests, the saved-redirect JSON in Redis, OIDC login, GET redirect resume and the
  POST auto-submit form resume; last result `match: true`, 13 compared steps and 13/13 checks on
  both sides.
- Password verification (`src/password.rs`) now matches legacy Security's delegating encoder for
  legacy `{bcrypt}` and `{pbkdf2}` hashes through the shared `brainid_support::security::password`
  facade; Argon2id remains the encoder for new passwords.
- Scheduled maintenance: the four core user task beans exist only in brainid-auth and run
  there; UC starts no scheduler. The communal MaxMind update task is a documented gap (no
  MaxMind provider in Rust).
