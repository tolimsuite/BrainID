# brainid-uc protocol hosting (Form / JWT / SAML)

This round wires the remaining business-protocol endpoints of `brainid-uc` onto the ported
`brainid-protocol-*` crates and the existing SQLx configuration tables. The Java sources in
`brainid-protocol/*` and `brainid-uc/src/main/java/.../configuration/security/*` are the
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
| SAML | GET | `/apis/brainid.tolim.cn/v1/authorize/saml/{appCode}/slo/init` | `saml_hosting::saml_slo_init_dispatch` |

All paths are outside the public API prefix envelope, exactly as in the Java protocol
configurers. Unsupported methods return 405 (covered by the router test), unknown API routes
still fall through to the recorded 401 Unauthorized profile.

## CSRF

`apps/brainid-uc/src/csrf_policy.rs` uses the shared `brainid-core::csrf` middleware to
protect unsafe `/apis/brainid.tolim.cn/v1/**` requests with the `__Host-Csrf-Cookie-9gw1t3s3`
cookie and `brainid-csrf` header (plus the XOR `_csrf` query/form fallback). The Form,
JWT, CAS and SAML endpoints matched by the Java protocol `endpointsMatcher` definitions are
ignored, matching each Java protocol security chain's
`csrf(withCsrfConfigurerDefaults(endpointsMatcher))`; other business routes stay protected
(for example `PUT /account/change_info`, recorded as `uc-csrf-01..06`). The Java
`UcAccessDeniedHandler` failure shape is reproduced: `403 application/json` BasicError
body or `302 /403` for HTML requests, without a Visit-Id cookie.

## Behavior wired

### Shared (`protocol_support.rs`)

- Servlet-like parameter parsing: query string, plus form-urlencoded body on POST (duplicate
  values preserved for `getParameterValues` semantics such as `post_logout_redirect_uri`).
- HTML request detection uses the ported `brainid_protocol_core::unauthorized::is_html_request`
  (Accept media-type selection, as in Java `ServletContextService.isHtmlRequest`).
- Unauthorized boundary: before responding, the boundary persists the original request in the
  session under `BRAINID_SECURITY_SAVED_REDIRECT` in the Java `SavedRedirect` JSON shape
  (`@class`, `action`, `method`, `rawQuery`, and the first non-blank value per parameter as an
  `ArrayList` of `SavedRedirect$Parameter`). An existing anonymous session is reused, otherwise
  a new anonymous session is created and its UC slot written to the shared session cookie
  envelope, mirroring `HttpSessionRedirectCache.saveRedirect(REQUEST)` +
  `request.getSession()`. HTML requests then get `302 /login` (UC login URL), the recorded 401
  JSON profile otherwise.
- Enum columns accept both persisted Java enum names (e.g. `AES`, `POST`, `APP_USER`) and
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
- Unauthenticated requests get the protocol unauthorized boundary; the Java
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
- JWT authorization records use Java's Jackson layout: `@class = cn.tolim.brainid.protocol.jwt.JwtAuthentication`,
  numeric `issuedAt`/`expiresAt` epoch seconds, and `principal` is the session's polymorphic
  `UsernamePasswordAuthenticationToken` JSON (authorities wrapped as
  `java.util.Collections$UnmodifiableRandomAccessList`, `credentials: null`, `details` with
  `WebAuthenticationDetails`, principal `UserDetails` with `UnmodifiableSet` authorities). The
  OIDC callback session context now writes the same full Java `UserDetails` shape (including
  applications/password hash and LocalDate/LocalDateTime arrays), and the JWT handler embeds
  that session authentication object; older flat `JwtPrincipal` JSON is still accepted when
  reading. `e2e-jwt-flow.mjs` compares the record shape between Java and Rust.
- `slo`: ported logout converter/provider enforce exactly one `post_logout_redirect_uri` and
  equality with the configured value; an authenticated session is deleted from Redis before
  the 302 redirect to the configured URI. As in the Java filter chain the SLO filter is
  installed before `LogoutFilter`, so anonymous SLO requests are processed too (only app
  access is not checked for SLO).
- Redis layout of `RedisJwtAuthorizationService`: `brainid:protocol:jwt:cid_to_authorizations:<clientId>`,
  `brainid:protocol:jwt:id_to_authorization:<id>` (Java Jackson `JwtAuthentication` JSON),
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
  `sha256(sessionId)` session index as Java; POST-binding HTML via ported template.
- `slo`: ported logout message decoder/generator and signed Redirect binding, name-ID check
  against the current user for authenticated sessions, local session deletion, and 302 to
  UC login on a logout response.
- `slo/init`: ported logout request generation + signed Redirect binding, session deletion,
  302 to the SP SLO URL.
- Replay cache: `protocol:saml:replay:<sha256(appId:requestId)>` with `SET NX EX 300`
  (Java `RedisSamlReplayCache`); falls back to the ported in-process cache if Redis is down.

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
- `bash rust/scripts/verify-replays.sh` (all four apps' recorded HTTP cases)

## Remaining gaps

- **OIDC client callback endpoints**: wired in `src/oidc_client/` — see `OIDC_CLIENT.md` for
  routes, behavior, tests and remaining gaps (`/oauth2/authorization/uc`,
  `/login/oauth2/code/uc`, POST `/apis/brainid.tolim.cn/v1/logout` and
  `/logout/connect/back-channel/uc`).
- **Saved redirects**: the protocol unauthorized boundary populates
  `BRAINID_SECURITY_SAVED_REDIRECT` (Java-shaped JSON) and the OIDC callback resumes GET or POST
  (auto-submit form) after login and removes the attribute from the rotated session.
  `rust/scripts/e2e-saved-redirect.mjs` is the committed Java-vs-Rust E2E for both round trips:
  `match: true`, 13 compared steps, 13/13 checks per side (see `rust/SAVED_REDIRECT_E2E.md`). It
  also compares the stored SavedRedirect JSON and verifies protocol redirects do not issue a
  Visit-Id cookie, matching Java's security-filter-chain short-circuit.
- **Error-body detail**: SAML `sendError` paths return Spring Boot 4's error dispatch JSON
  (`timestamp`, `status`, `error`, `path`, UTC timestamp, no message field) or the whitelabel HTML
  page for HTML requests, matching the live Java UC; the SAML `/slo/init` unauthenticated branch
  answers 401 the same way. Config-level failures (`app_not_exist`, `app_not_config`, forbidden)
  still use the app `ApiError` envelope, and no Java HTTP recording exists for these dynamic error
  bodies.
- **Audit events**: Form/JWT/SAML/CAS protocol events and the OIDC client `LOGIN_UC` /
  `LOGOUT_UC_UC` are published through the shared audit runtime (see Audit above). Audit
  `error_description`/`content` wording follows the Rust ports' `EventType::name()`, and the
  user-agent/geo request context uses the audit request helpers.
- **Replay evidence**: no new rust-anything HTTP recordings were produced for these routes
  (they need an initialized PostgreSQL app/config row and certificates plus a live session/Redis).
  Equivalence evidence for behavior rests on the ported protocol-crate unit tests and the UC unit
  tests above; the recorded public UC routes still pass unchanged.
- **JWT authorization records**: now serialized as Java's Jackson `JwtAuthentication` JSON with
  `@class` and the session's polymorphic `UsernamePasswordAuthenticationToken`/`UserDetails`
  principal (see JWT above). Record field sets match the Java-written record, and
  `e2e-jwt-flow.mjs` compares the normalized shape (Java cannot deserialize its own record when
  details are present because `WebAuthenticationDetails` has no creator; Rust matches that
  layout). `brainid-protocol-jwt::RedisJwtAuthorizationService` remains the sync-trait
  unit-tested port and is not used directly by the async handler.
