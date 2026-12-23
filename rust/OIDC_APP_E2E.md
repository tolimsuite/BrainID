# App-scoped OIDC, device flow, password grant and implicit E2E (Rust)

`rust/scripts/e2e-oidc-app.mjs` extends the OIDC coverage of `e2e-oidc-flow.mjs`
(internal `uc` authorization-code flow) to the app-scoped OIDC
endpoints, the resource-owner password grant and the implicit response types. It uses Node
built-ins only, never reads recorded cases, prints the normalized outcome, and never prints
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

Prerequisites: the local PostgreSQL, Redis (DB 9) and RabbitMQ/Elasticsearch stack; a built Rust
auth binary; the fixture seeded *before* the server starts. Start the Rust auth server with
the public base URLs and internal client secrets as in
`rust/OIDC_E2E.md` (the Rust binary must be rebuilt after code changes):

```sh
# Rust binary on 1991
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET="${BRAINID_AUTH_CLIENTS_UC_SECRET:-changemechangeme}" \
BRAINID_AUTH_CLIENTS_MGT_SECRET="${BRAINID_AUTH_CLIENTS_MGT_SECRET:-changemechangeme}" \
  target/debug/brainid-auth

# Run the checks (exit 0 only when all main and device checks pass)
node rust/scripts/e2e-oidc-app.mjs http://localhost:1991

# afterwards
node rust/scripts/e2e-oidc-app-seed.mjs --cleanup
```

The script requires a reachable Redis (default `localhost:6379` DB 9; override with
`BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD`), because it:

- snapshots/restores the login rate-limit counters (`brainid:auth:login_failure:*`,
  `brainid:rate_limit:login:*`) around the run;
- clears the fixture client's consent key
  (`brainid:token:consent:fd0f10a0-0000-4000-8000-0000000000a1:*`) before the run so it
  renders the device consent page;
- grants the fixture application on the login session's Spring Session hash (see below).

Other env: `BRAINID_E2E_ADMIN_USERNAME` / `BRAINID_E2E_ADMIN_PASSWORD` (defaults
`parsonbyte` / `Brainid@2026`), `BRAINID_E2E_OIDC_DEBUG=1` (step names/statuses only).

## App-application access check and the session fixture

The app-scoped authorization endpoint rejects an authenticated session whose
`UserDetails.applications` does not include the requested app code with 403
(`AppAccessDeniedException`). The auth service's normal password-login `UserDetails` has an
empty applications list (only the UC's `UserServiceImpl.getUserDetails` assembles app access
from app access policies), so the unpatched session gets 403 on the app-scoped authorize
endpoint.

To exercise the positive app-scoped authorization-code and implicit flows the script reads the
session id from the auth session cookie envelope and, for a Spring Session hash, rewrites
`sessionAttr:SPRING_SECURITY_CONTEXT` so `authentication.principal.applications` contains the
fixture `Application` (`id`/`code`/`name`). Rust's login session is its own JSON document whose
`brainid.auth.authentication` attribute carries an `applications` array; the script adds the
fixture app code there as well. `observations.sessionPatch` records `patched` on both session
shapes.

## What the checks cover

The script uses fresh cookie jars per run and checks 21 assertions over **14 normalized steps**
plus the 6 device-flow assertions described below:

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
   password answers 400 `invalid_grant` (only the error code is asserted).
8. **Implicit** — authenticated `response_type=token` and `response_type=id_token`
   redirect to the callback fragment with state, token_type, expires_in and the token;
   lifetimes 1200s/900s, nonce, sid, auth_time and JWKS signatures are checked.

Normalization replaces the server origin with `<base>`, sorts scope sets/query parameters,
turns dynamic times into lifetimes, substitutes random codes/tokens into placeholders, and
rounds the top-level `expires_in` to minutes (a 1200s lifetime can be reported as 1199
depending on sub-second timing). Dynamic claim values (`iat`, `jti`, `sid`, `auth_time`,
`updated_at`, nonce, tokens) are replaced; all static claims and header fields are checked.

## RFC 8628 device flow

The script also runs the device sequence: app-scoped `device_authorization` (scope
`profile email`, client_secret_basic), token poll before consent, GET
`device_verification?user_code=...` consent page, POST consent with the page's
`client_id`/`state`/`user_code` and `scope=profile&scope=email`, then token polling.
All device checks count toward the script's `passed` result; the outcome is printed under
`devicePassed`, `deviceSteps` and `deviceChecks`. The flow completes: authorization 200
(verification URI with the concrete app code, expires_in 300), pending poll 400
`authorization_pending`, consent page with hidden client_id/state/user_code and profile/email
checkboxes, POST -> 302 `/?success`, token poll 200 with access + refresh token, scope
`profile email`, no ID token, 1200s lifetime, JWKS signature verified.

Historical note: the Java original could not complete this flow (its app-scoped
`device_authorization` returned the raw `{appCode}` template and its custom
`RedisOAuth2AuthorizationService` did not index device codes), so the earlier Java-vs-Rust
comparison reported the device block separately. The Java comparison mode was removed with
the Java implementation; the device checks now run against Rust as part of the pass/fail
result.

## Historical differences found while probing (before Java removal)

These were observed against the Java original; they are not asserted by the Rust-only check.

- Unauthenticated app-scoped authorize with a valid code request: Java's custom
  `OAuth2AuthorizationEndpointFilter` reaches the provider with an anonymous principal
  before the login entry point and redirects to the callback with
  `error=invalid_request&error_description=OAuth 2.0 Parameter: principal`; Rust redirects
  to the login page and saves the request. Unauthenticated implicit authorize: Java
  redirects to `${UCPUBLICBASE}/login` (via `UnauthorizedAuthenticationEntryPoint` +
  `ContextService.getUcLoginUrl()`); Rust redirects to the auth-service `/login`. These
   login-entry paths are not asserted; the script's positive authorize/implicit steps go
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

## Historical Java-vs-Rust comparison (2026-12-22, before Java removal)

The Java-vs-Rust comparison mode was removed together with the Java implementation. The
single-server Rust check above still runs the same scenarios and assertions; the capture below
is kept as historical parity evidence.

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
