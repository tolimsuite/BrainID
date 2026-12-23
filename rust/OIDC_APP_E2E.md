# App-scoped OIDC, device flow, password grant and implicit E2E (Java vs Rust)

`rust/scripts/e2e-oidc-app.mjs` extends the Java-vs-Rust OIDC coverage of
`e2e-oidc-flow.mjs` (internal `uc` authorization-code flow) to the app-scoped OIDC
endpoints, the resource-owner password grant and the implicit response types. It uses Node
built-ins only, never reads recorded cases, compares normalized outcomes, and never prints
secrets, cookie values, tokens, authorization codes or device codes.

## Fixture app (temporary database rows)

`rust/scripts/e2e-oidc-app-seed.mjs` creates a disposable application row with code
`rt_oidc_e2e_app`, client `rt_oidc_e2e_client`, a freshly generated RSA-2048 PKCS8/SPKI
key pair in `brainid_app_cert` (`using_type='oidc_jwk'`) and an OIDC config row. Constants
live in `rust/scripts/e2e-oidc-app-fixture.mjs`: grant types
`authorization_code refresh_token password implicit urn:ietf:params:oauth:grant-type:device_code`,
scopes `openid profile email phone`, redirect URI `https://app.example.test/callback`,
response types `code token id_token token id_token`, self-contained access tokens,
access TTL 1200s, ID token TTL 900s (deliberately not the 30-minute default), refresh TTL
3600s, code/device TTL 300s.

```sh
node rust/scripts/e2e-oidc-app-seed.mjs             # upsert the fixture rows (fresh key pair)
node rust/scripts/e2e-oidc-app-seed.mjs --cleanup   # remove rows and the fixture consent keys
```

Overrides: `BRAINID_E2E_PG_CONTAINER` (default `brainid-local-middleware-postgres-1`),
`BRAINID_E2E_PG_USER`/`BRAINID_E2E_PG_DB` (default `brainid`),
`BRAINID_E2E_REDIS_CONTAINER` (default `brainid-local-middleware-redis-1`),
`BRAINID_E2E_REDIS_DB` (default `9`). The seed script uses `docker exec` for psql and
redis-cli, because the same local middleware containers are used by the other E2E scripts.

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9) and RabbitMQ/Elasticsearch stack; the Java
auth bootJar and a built Rust auth binary; the fixture seeded *before* the servers start.
Start both auth servers with the same public base URLs and internal client secrets as in
`rust/OIDC_E2E.md` (the Rust binary must be rebuilt after code changes):

```sh
# Java original on 1990
SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET="${BRAINID_AUTH_CLIENTS_UC_SECRET:-changemechangeme}" \
BRAINID_AUTH_CLIENTS_MGT_SECRET="${BRAINID_AUTH_CLIENTS_MGT_SECRET:-changemechangeme}" \
  bash rust/scripts/run-java-app.sh auth 1990

# Rust binary on 1991 (another shell)
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET="${BRAINID_AUTH_CLIENTS_UC_SECRET:-changemechangeme}" \
BRAINID_AUTH_CLIENTS_MGT_SECRET="${BRAINID_AUTH_CLIENTS_MGT_SECRET:-changemechangeme}" \
  target/debug/brainid-auth

# Java vs Rust comparison (exit 0 only when the comparable steps and checks match)
node rust/scripts/e2e-oidc-app.mjs http://localhost:1990 http://localhost:1991

# Rust-only run: also completes and checks the RFC 8628 device flow
node rust/scripts/e2e-oidc-app.mjs http://localhost:1991

# afterwards
node rust/scripts/e2e-oidc-app-seed.mjs --cleanup
```

The script requires a reachable Redis (default `localhost:6379` DB 9; override with
`BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD`), because it:

- snapshots/restores the login rate-limit counters (`brainid:auth:login_failure:*`,
  `brainid:rate_limit:login:*`) around the run;
- clears the fixture client's consent key
  (`brainid:token:consent:fd0f10a0-0000-4000-8000-0000000000a1:*`) before each server
  run so both runs render the device consent page;
- grants the fixture application on the login session's Spring Session hash (see below).

Other env: `BRAINID_E2E_ADMIN_USERNAME` / `BRAINID_E2E_ADMIN_PASSWORD` (defaults
`parsonbyte` / `Brainid@2026`), `BRAINID_E2E_OIDC_DEBUG=1` (step names/statuses only).

## Java's app-application access check and the session fixture

Java's app-scoped authorization endpoint runs `OidcAuthorizationServerContextFilter`,
which rejects an authenticated session whose `UserDetails.applications` does not include
the requested app code with 403 (`AppAccessDeniedException`). The auth service's normal
password-login `UserDetails` has an empty applications list (only the UC's
`UserServiceImpl.getUserDetails` assembles app access from app access policies), so after
the script's ordinary password login:

- Java returns 403 for the app-scoped authorize endpoint with the unpatched session;
- Rust now enforces the same check (session `applications` list, own JSON attribute or Spring
  `SPRING_SECURITY_CONTEXT`) and also returns 403 for the unpatched session.

To exercise the positive app-scoped authorization-code and implicit flows in Java without
changing Java, the script reads the session id from the auth session cookie envelope and,
for a Spring Session hash, rewrites `sessionAttr:SPRING_SECURITY_CONTEXT` so
`authentication.principal.applications` contains the fixture `Application`
(`id`/`code`/`name`). Rust's login session is its own JSON document whose
`brainid.auth.authentication` attribute carries an `applications` array; the script adds
the fixture app code there as well. `observations.sessionPatch` records `patched` on both
servers.

## What the Java-vs-Rust comparison covers

For each server the script runs the same cookie jars and checks 21 assertions over **14
normalized steps** (the device flow is reported separately, see below):

1. **App-scoped discovery** (`GET /apis/brainid.tolim.cn/v1/authorize/{appCode}/oidc/.well-known/openid-configuration`) —
   200 with issuer `<base>/apis/.../authorize/rt_oidc_e2e_app/oidc` and every per-app
   endpoint URL (auth/token/jwks/userinfo/introspect/revoke/logout).
2. **App-scoped JWKS** — the single RSA public key has `kid=rt_oidc_e2e_kid`, no private
   components, and matches the key used to sign app-scoped tokens.
3. **Encrypted password login** through `public_secret` + `/login`.
4. **Authorization code** — authenticated app-scoped authorize -> 302 to the registered
   callback with code + state; token exchange with client_secret_basic -> access/ID/refresh
   tokens; access token lifetime 1200s, ID token lifetime 900s from the fixture config,
   scalar aud/azp, nonce, sid, auth_time; **RSA-SHA256 signatures verified with the JWKS**.
5. **App-scoped USERINFO** — scoped claims with `picture:null` (profile scope).
6. **App-scoped INTROSPECT/REVOKE** — active introspection with matching jti/exp/iat, 200
   empty revoke, inactive introspection afterwards, and 401
   `{"error":"invalid_token","error_uri":"https://brainid.tolim.cn/docs/application/oidc/faq"}`
   from USERINFO.
7. **Password grant** — `grant_type=password` at the app-scoped token endpoint returns
   access/ID/refresh tokens (1200s/900s), no code nonce, verified signatures, and a wrong
   password answers 400 `invalid_grant` (only the error code is compared).
8. **Implicit** — authenticated `response_type=token` and `response_type=id_token`
   redirect to the callback fragment with state, token_type, expires_in and the token;
   lifetimes 1200s/900s, nonce, sid, auth_time and JWKS signatures are checked.

Normalization replaces the server origin with `<base>`, sorts scope sets/query
parameters, turns dynamic times into lifetimes, substitutes random codes/tokens into
placeholders, and rounds the top-level `expires_in` to minutes (Java computes it from
`Instant.now()` to the issued-at second boundary, so a 1200s lifetime can be reported as
1199). Dynamic claim values (`iat`, `jti`, `sid`, `auth_time`, `updated_at`, nonce,
tokens) are replaced; all static claims and header fields are compared.

## RFC 8628 device flow (reported separately as a Java gap)

The script also runs the device sequence: app-scoped `device_authorization` (scope
`profile email`, client_secret_basic), token poll before consent, GET
`device_verification?user_code=...` consent page, POST consent with the page's
`client_id`/`state`/`user_code` and `scope=profile&scope=email`, then token polling.
The outcome is reported under `deviceFlow` in the JSON summary, separately from the
comparable `match`:

- **Java cannot complete the flow.** Its app-scoped `device_authorization` returns 200
  with codes, but `verification_uri` and `verification_uri_complete` contain the raw
  `{appCode}` template (the custom configurer calls `setVerificationUri` with the raw
  endpoint constant), and the custom `RedisOAuth2AuthorizationService` never indexes
  `OAuth2DeviceCode`/`OAuth2UserCode` or handles the `device_code`/`user_code` token
  types in `findByToken`. Consequently its first token poll returns 400
  `invalid_grant` instead of `authorization_pending`, and
  `device_verification` with the real app path also returns 400. In the current run:
  Java device checks 0/3 pass, Rust 6/6 pass; device diffs are
  `appDeviceAuthorization`, `appDevicePending`, `appDeviceConsentPage`,
  `appDeviceConsentPost`, `appDeviceToken`.
- **Rust's RFC 8628 flow completes** (single-server run: 21/21 main + 6/6 device checks,
  `passed: true`): authorization 200 (verification URI with the concrete app code,
  expires_in 300), pending poll 400 `authorization_pending`, consent page with hidden
  client_id/state/user_code and profile/email checkboxes, POST -> 302 `/?success`, token
  poll 200 with access + refresh token, scope `profile email`, no ID token, 1200s
  lifetime, JWKS signature verified.

The device block is therefore intentionally **not** part of `match`: `match: true`
means the 14 comparable steps and 21 checks on each server matched; `deviceFlow.match`
stays `false` until Java's own device flow works.

## Known non-compared differences found while probing

- Unauthenticated app-scoped authorize with a valid code request: Java's custom
  `OAuth2AuthorizationEndpointFilter` reaches the provider with an anonymous principal
  before the login entry point and redirects to the callback with
  `error=invalid_request&error_description=OAuth 2.0 Parameter: principal`; Rust redirects
  to the login page and saves the request. Unauthenticated implicit authorize: Java
  redirects to `${UCPUBLICBASE}/login` (via `UnauthorizedAuthenticationEntryPoint` +
  `ContextService.getUcLoginUrl()`); Rust redirects to the auth-service `/login`. These
  login-entry paths are not compared; the script's positive authorize/implicit steps go
  through an authenticated, app-granted session as described above.
- App-scoped device verification/token error responses in Java use `sendError` HTML or
  its generic error handling; Rust returns OAuth2 JSON errors. (Not reachable past the
  first poll in Java as noted.)
- Java's app-scoped USERINFO errors include `error_uri` (fixed in Rust for app-scoped
  state); the internal `/userinfo` error remains bare `invalid_token` in both.
- App-scoped client secrets are plaintext in `brainid_app.client_secret` because Java
  sets `NoOpPasswordEncoder` for the app-scoped client-auth configurer, while internal
  `uc`/`mgt` clients store Argon2 hashes. Rust now uses raw constant-time equality for
  app-scoped clients and Argon2 for internal clients.

## Rust fixes made while closing this gap

- `apps/brainid-auth/src/oidc_http.rs`: added `OidcState.app_scoped`; app-scoped client
  secret verification compares the presented secret with the stored plaintext (constant
  time) instead of `Argon2PasswordEncoder` (`client_secret_basic` and `_post`), keeping
  internal clients on Argon2. Regression test
  `app_scoped_client_auth_uses_noop_secret_equality_matching_java`; app-scoped route
  tests now use a plaintext secret like Java's DB.
- `apps/brainid-auth/src/oidc_app.rs`: Hibernate stores `brainid_app_oidc_config.*_time_to_live`
  as nanoseconds; convert with `Duration::nanoseconds` instead of reinterpreting the
  bigint as seconds (`hibernate_duration`, test
  `app_oidc_config_time_to_live_columns_are_hibernate_nanoseconds`).
- `apps/brainid-auth/src/oidc_app.rs` / `token_generator.rs`: the fixture's
  `id_token_time_to_live=900` was ignored (Rust always signed 30-minute ID tokens).
  `OidcState.id_token_time_to_live` is now wired from the app config via
  `JwtTokenGenerator::with_id_token_time_to_live`, which updates both the customizer and
  the generator's `expires_at`; route tests assert 900s for auth-code, password-grant
  and implicit ID tokens. Internal tokens keep 1800s.
- `apps/brainid-auth/src/oidc_http.rs`: app-scoped USERINFO `invalid_token` now adds
  `error_uri=https://brainid.tolim.cn/docs/application/oidc/faq` like Java's
  `OidcUserInfoEndpointConfigurer`, while internal USERINFO stays bare (`app_scoped`).
  Tests assert both.
- `apps/brainid-auth/src/infra.rs`: password grant failed 500
  (`server_error`, logged `updateTime cannot be null` under `RUST_LOG=info`) because the
  auth app's `USER_COLUMNS`/`row_to_user` loaded only a minimal user row (no
  `update_time`, `email_verified`, `nick_name`, `avatar_`, `user_type`, ...), unlike
  Java's full `UserDetails`. The query/mapper now selects and maps the full
  `brainid_user` columns; tests cover the column list and that
  `PasswordGrantAuthenticator` preserves the profile fields on the principal.

## Captured result (2026-12-22)

`node rust/scripts/e2e-oidc-app.mjs http://localhost:1990 http://localhost:1991`
-> exit 0:

- `match: true`, `diffs: []`, **14 compared steps**, Java **21/21** checks, Rust
  **21/21** checks.
- `deviceFlow.match: false` (Java broken, Rust 6/6), 5 device diffs, see above.
- Shared observations: sessionPatch `patched` (Java) /
  `auth-session-without-application-list` (Rust), code access/id lifetimes 1200/900,
  password access/id 1200/900, implicit access/id 1200/900, code token `kid` matches
  JWKS. `node rust/scripts/e2e-oidc-app.mjs http://localhost:1991` -> exit 0,
  `passed: true`, 21/21 main + 6/6 device checks.
