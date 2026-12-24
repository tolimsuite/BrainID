# brainid-uc protocol hosting (Form / JWT / SAML)

This round wires the remaining business-protocol endpoints of `brainid-uc` onto the ported
`brainid-protocol-*` crates and the existing SQLx configuration tables. The legacy sources in
`brainid-protocol/*` and `brainid-uc/src/main/legacy/.../configuration/security/*` are the
behavioral reference; the CAS hosting from the previous round is unchanged.

## Routes added

| Protocol | Methods | Path | Handler |
| --- | --- | --- | --- |
| Form | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/form/{appCode}/sso` | `form_hosting::form_dispatch` |
| Form | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/form/{appCode}/initiator` | `form_hosting::form_dispatch` |
| JWT | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/sso` | `jwt_hosting::jwt_sso_dispatch` |
| JWT | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/initiator` | `jwt_hosting::jwt_sso_dispatch` |
| JWT | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/jwt/{appCode}/slo` | `jwt_hosting::jwt_slo_dispatch` |
| SAML | GET | `/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/metadata` | `saml_hosting::saml_metadata_dispatch` |
| SAML | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/sso` | `saml_hosting::saml_sso_dispatch` |
| SAML | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/slo` | `saml_hosting::saml_slo_dispatch` |
| SAML | GET, POST | `/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/slo/init` | `saml_hosting::saml_slo_init_dispatch` |

All paths are outside the public API prefix envelope, exactly as in the legacy protocol
configurers. Unsupported methods return 405 (covered by the router test), unknown API routes
still fall through to the recorded 401 Unauthorized profile.

## CSRF

`apps/brainid-uc/src/csrf_policy.rs` and `protocol_support.rs` use the shared
`brainid-core::csrf` middleware to protect unsafe `/apis/brainid.tolim.cn/v1/**` requests with
the `__Host-Csrf-Cookie-9gw1t3s3` cookie and `brainid-csrf` header (plus the XOR `_csrf`
query/form fallback). Cookie-based side-effect POSTs require CSRF: JWT SLO, CAS logout and
SAML `slo/init`. SAML SLO POST remains exempt because the handler always requires a signed
LogoutRequest and the LogoutResponse branch is read-only; CAS ticket validation/proxy
endpoints are exempt because the ticket/pgt is the protocol token. GET confirmation pages for
JWT/CAS logout and SAML `slo/init` are read-only and render a same-origin POST form carrying
`_csrf`.

Protocol SSO POSTs are session-aware rather than blanket-exempt:

- Form/JWT `sso`/`initiator`, CAS `login`, and SAML `sso` POST with no authenticated UC
  session pass through to the existing unauthorized boundary, which saves the request and
  redirects HTML to `/login` (or returns 401 JSON); they are not rejected by CSRF.
- With an authenticated UC session these POSTs require a valid CSRF token. Missing or invalid
  tokens on HTML requests render a same-origin confirmation page containing hidden inputs for
  every original query/form parameter (HTML-escaped, without copying a stale `_csrf`) and an
  XOR `_csrf` bound to the existing CSRF cookie; if the cookie is missing, one is issued with
  the existing attributes (`Path=/; Secure; SameSite=Lax`). Submitting the confirmation form
  passes validation into the original handler. Non-HTML requests receive `403
  application/json`.
- A SAML `AuthnRequest` POST carrying an XML signature bypasses the confirmation page because
  the SAML handler strictly validates the signature (and rejects invalid signatures). CAS
  ticket validation/proxy and SAML SLO remain exempt for the same protocol-token/signature
  reason. External SPs that cannot carry browser CSRF must sign their SAML AuthnRequests.
- The saved POST redirect resumed after OIDC login embeds a fresh `_csrf` token matching the
  rotated CSRF cookie, and the response middleware no longer overwrites a handler-issued CSRF
  cookie. CSRF protection therefore does not depend on `SameSite=None`.

The legacy `UcAccessDeniedHandler` failure shape is reproduced: `403 application/json`
BasicError body or `302 /403` for HTML requests, without a Visit-Id cookie.

### Anonymous protocol session limit

New anonymous protocol sessions are limited per trusted-proxy-resolved client key with a shared
Redis fixed window: 20 new sessions per 60 seconds under
`brainid:uc:rate_limit:anonymous_session:v1:<clientKey>`. A single Lua script performs `INCR`
and sets `EXPIRE` atomically whenever the counter is new or has no TTL. Existing anonymous and
authenticated sessions do not consume the limit. If Redis is unavailable the limiter fails open
and logs a localized warning; session persistence still reports its own storage failures.

## Behavior wired

### Shared (`protocol_support.rs`)

- Servlet-like parameter parsing: query string, plus form-urlencoded body on POST (duplicate
  values preserved for `getParameterValues` semantics such as `post_logout_redirect_uri`).
- HTML request detection uses the ported `brainid_protocol_core::unauthorized::is_html_request`
  (Accept media-type selection, as in legacy `ServletContextService.isHtmlRequest`).
- Unauthorized boundary: before responding, the boundary persists the original request in the
  session under `BRAINID_SECURITY_SAVED_REDIRECT` in the legacy `SavedRedirect` JSON shape
  (`type marker`, `action`, `method`, `rawQuery`, and the first non-blank value per parameter as an
  `ArrayList` of `SavedRedirect$Parameter`). An existing anonymous session is reused, otherwise
  a new anonymous session is created and its UC slot written to the shared session cookie
  envelope, mirroring `HttpSessionRedirectCache.saveRedirect(REQUEST)` +
  `request.getSession()`. HTML requests then get `302 /login` (UC login URL), the recorded 401
  JSON profile otherwise.
- Enum columns accept both persisted legacy enum names (e.g. `AES`, `POST`, `APP_USER`) and
  `BaseEnum` codes, matching the tolerant decoding used by the existing Open API repository.

### Form

- `load_form_config` reads `brainid_app` joined with `brainid_app_form_config` by app code
  (same columns and `is_configured` flag as `AppFormConfigRepository.findByAppCode`).
- Context order mirrors `FormAuthorizationServerContextFilter`: missing app -> `app_not_exist`,
  not configured -> `app_not_config`, authenticated user without app access -> 403.
- Authenticated principal + default app account (`default_ = TRUE`, AES-GCM stored credential
  decrypted with `security.aes_secret`) is passed to the ported
  `FormAuthenticationTokenProvider` via `handle_form_authentication_request`.
- Client-side credential encryption (base64 / md5 / AES per app config), default-account
  mapping and the form redirect HTML are the ported protocol-form logic; JSON/HTML error
  conversion uses the ported `form_error_response` with `text/html;charset=UTF-8` /
  `application/json;charset=UTF-8`.
- Unauthenticated requests get the protocol unauthorized boundary; the legacy
  `FormAuthenticationTokenProvider` skip path (`Continue`) maps to the same boundary.

### JWT

- `load_jwt_config` joins `brainid_app_jwt_config` and the `jwt_encrypt` `brainid_app_cert`
  row, derives `postLogoutRedirectUri = defaultIfBlank(post_logout_redirect_uri, target_link_url)`
  and passes seconds as the string TTL, mirroring `AbstractJwtApplicationService`.
- SSO/initiator: ported converter/provider generate the RS256 ID token
  (`iss = ucPublicBaseUrl + /authorize/jwt/{appCode}/sso`, `aud = appCode`, configured
  subject `user_id`/`app_user`), save a `JwtAuthentication` to Redis and render
  `jwt_redirect` HTML via the ported template (target_url override/fallback, binding_type
  HTTP method, nonce).
- JWT authorization records use legacy's Jackson layout: `type marker = brainid.brainid.protocol.jwt.JwtAuthentication`,
  numeric `issuedAt`/`expiresAt` epoch seconds, and `principal` is the session's polymorphic
  `UsernamePasswordAuthenticationToken` JSON (authorities wrapped as
  `legacy.util.Collections$UnmodifiableRandomAccessList`, `credentials: null`, `details` with
  `WebAuthenticationDetails`, principal `UserDetails` with `UnmodifiableSet` authorities). The
  OIDC callback session context now writes the same full legacy `UserDetails` shape (including
  applications/password hash and LocalDate/LocalDateTime arrays), and the JWT handler embeds
  that session authentication object; older flat `JwtPrincipal` JSON is still accepted when
  reading. `e2e-jwt-flow.mjs` compares the record shape between legacy and Rust.
- `slo`: GET is read-only and returns a POST+CSRF confirmation page; POST enforces CSRF,
  ported logout converter/provider enforce exactly one `post_logout_redirect_uri` and
  equality with the configured value, and an authenticated session is deleted from Redis
  before the 302 redirect to the configured URI. Anonymous POST SLO requests still redirect
  after confirmation; only app access is not checked for SLO.
- Redis layout of `RedisJwtAuthorizationService`: `brainid:protocol:jwt:cid_to_authorizations:<clientId>`,
  `brainid:protocol:jwt:id_to_authorization:<id>` (legacy Jackson `JwtAuthentication` JSON),
  `brainid:protocol:jwt:uid_to_authorizations:<sha256(authorizationId)>` (raw token) and
  `brainid:protocol:jwt:id_to_correlations:<id>` (unprefixed members), all with the ID-token TTL.

### SAML

- `load_saml_config` joins `brainid_app_saml_config` and the `saml_signing` `brainid_app_cert`
  row (`cert_` -> signing certificate, `private_key` -> signing key), parses name-ID enums and
  seconds-based assertion TTL, mirroring `AbstractSamlApplicationService`.
- `metadata`: ported `SamlMetadataGenerator`, `application/samlmetadata+xml;charset=UTF-8`.
- `sso`: GET without SAMLRequest is IdP-initiated (RelayState only); otherwise ported
  `SamlAuthnRequestDecoder` (signature policy from config) + `SamlRequestValidator` with the
  Redis replay cache; `SamlResponseGenerator` receives the same
  `sha256(sessionId)` session index as legacy; POST-binding HTML via ported template.
- `sso` parses SAML XML-boolean `ForceAuthn`/`IsPassive` attributes. `ForceAuthn` compares
  the UC session authentication time (`BRAINID_SECURITY_CONTEXT` `authenticationTime`)
  against `IssueInstant` with the request-freshness clock skew; a stale or missing login time
  re-enters the saved-redirect login flow before replay validation, so after re-login the
  updated login time lets the resumed request proceed. Missing or out-of-window
  `IssueInstant` values are left to `SamlRequestValidator` (400 error, no redirect loop).
  `IsPassive` with no session, or with `ForceAuthn` still requiring re-authentication,
  returns a signed SAML `Response` whose top-level StatusCode is
  `urn:oasis:names:tc:SAML:2.0:status:NoPassive`, posted through the existing auto-submit page
  to the configured ACS URL, preserving `InResponseTo` and `RelayState`. Only a
  configuration/signing failure falls back to the existing `saml_error_response`.
- `slo`: ported logout message decoder/generator and signed Redirect binding, name-ID check
  against the current user for authenticated sessions, local session deletion, and 302 to
  UC login on a logout response. SP-initiated signed LogoutRequest GET/POST remains accepted;
  POST is exempt from CSRF only because the decoder requires a valid signature.
- `slo/init`: GET is read-only and renders a POST+CSRF confirmation page; POST generates the
  ported logout request + signed Redirect binding, deletes the session and redirects to the
  SP SLO URL.
- Replay cache: `protocol:saml:replay:<sha256(appId:requestId)>` with `SET NX EX 300`
  (legacy `RedisSamlReplayCache`); falls back to the ported in-process cache if Redis is down.

### Audit

Protocol audit events are published through the shared `brainid_audit::runtime::AuditRuntime`
(relational `brainid_audit` row + daily Elasticsearch index; async, never fails the request):
Form `APP_SSO` success/failure, JWT `APP_SSO` success/failure and `APP_SLO` failure, SAML
`APP_SSO` success/failure and `APP_SLO` success (slo + slo/init), CAS `APP_SSO`/`APP_SLO`
success, plus the OIDC client's `LOGIN_UC`/`LOGOUT_UC_UC` events. Targets use
`APPLICATION {appId, appName}` (or `UC {id, username}` for the OIDC client events); the actor is
the local UC user authentication with user type, provider type (the request token's `form`/`jwt`
provider for failures, the session provider e.g. `oidc` for successes), user agent, geo location
and session id.

## Tests

`cargo test -p brainid-uc` covers: query/body parameter parsing, HTML/JSON content types and
unauthorized boundary, form response mapping + enum codes, JWT Redis keys/subject selection/
failure statuses, SAML replay key/user mapping/name-ID matching/request parameters, protocol
matcher/auth decisions, and a router smoke test asserting all new routes exist with the expected
HTTP methods (405 for unsupported methods). Ported pure protocol behavior remains covered by the
existing `brainid-protocol-form`, `brainid-protocol-jwt` and `brainid-protocol-saml` crate tests.

Verification run for this round:

- `cargo fmt --all --check`
- `cargo clippy -p brainid-uc --all-targets -- -D warnings`
- `cargo test -p brainid-uc`

## Remaining gaps

- **OIDC client callback endpoints**: wired in `src/oidc_client/` — see `OIDC_CLIENT.md` for
  routes, behavior, tests and remaining gaps (`/oauth2/authorization/uc`,
  `/login/oauth2/code/uc`, POST `/apis/brainid.tolim.cn/v1/logout` and
  `/logout/connect/back-channel/uc`).
- **Saved redirects**: the protocol unauthorized boundary populates
  `BRAINID_SECURITY_SAVED_REDIRECT` (legacy-shaped JSON) and the OIDC callback resumes GET or POST
  (auto-submit form) after login and removes the attribute from the rotated session.
  `scripts/e2e-saved-redirect.mjs` is the committed legacy-vs-Rust E2E for both round trips:
  `match: true`, 13 compared steps, 13/13 checks per side. It
  also compares the stored SavedRedirect JSON and verifies protocol redirects do not issue a
  Visit-Id cookie, matching legacy's security-filter-chain short-circuit.
- **Error-body detail**: SAML `sendError` paths return legacy Boot 4's error dispatch JSON
  (`timestamp`, `status`, `error`, `path`, UTC timestamp, no message field) or the whitelabel HTML
  page for HTML requests, matching the live legacy UC; the SAML `/slo/init` unauthenticated branch
  answers 401 the same way. Config-level failures (`app_not_exist`, `app_not_config`, forbidden)
  still use the app `ApiError` envelope, and no legacy HTTP recording exists for these dynamic error
  bodies.
- **Audit events**: Form/JWT/SAML/CAS protocol events and the OIDC client `LOGIN_UC` /
  `LOGOUT_UC_UC` are published through the shared audit runtime (see Audit above). Audit
  `error_description`/`content` wording follows the Rust ports' `EventType::name()`, and the
  user-agent/geo request context uses the audit request helpers.
- **End-to-end coverage**: the protocol-crate and UC unit tests cover these routes; a live run
  needs an initialized PostgreSQL app/config row, certificates and a live session/Redis.
- **JWT authorization records**: now serialized as legacy's Jackson `JwtAuthentication` JSON with
  `type marker` and the session's polymorphic `UsernamePasswordAuthenticationToken`/`UserDetails`
  principal (see JWT above). Record field sets match the legacy-written record, and
  `e2e-jwt-flow.mjs` compares the normalized shape (legacy cannot deserialize its own record when
  details are present because `WebAuthenticationDetails` has no creator; Rust matches that
  layout). `brainid-protocol-jwt::RedisJwtAuthorizationService` remains the sync-trait
  unit-tested port and is not used directly by the async handler.
