# OIDC authorization-code end-to-end verification (Java vs Rust)

`rust/scripts/e2e-oidc-flow.mjs` drives the internal OIDC client `uc` through the real
authorization-code flow with PKCE, saved-request login, token exchange, refresh rotation,
USERINFO, introspection and revocation. It uses a fresh cookie jar per server, has no
dependencies, never reads recorded cases, and never prints secrets, cookie values or tokens.

## What it verifies

For each base URL the script runs 22 assertions and records 20 normalized steps:

1. **Discovery** - `GET /.well-known/openid-configuration` matches the Java document after
   replacing the issuer/endpoint origin with `<base>`.
2. **Unauthenticated authorization request** - browser `Accept: text/html` request to
   `/oauth2/authorize` with `response_type=code`, client `uc`, scope
   `openid profile email phone`, state, nonce and S256 PKCE -> 302 to `/login`, session cookie
   set, and the authorization request saved in the session.
3. **Login secret + password login** - `GET /apis/brainid.tolim.cn/v1/public_secret?type=login`
   must keep the existing session cookie and merge its secret without wiping the saved request;
   the password is AES-256-GCM encrypted with the 32-byte secret and posted to
   `/apis/brainid.tolim.cn/v1/login`; the session and CSRF cookies rotate.
4. **Saved request resume** - `GET /apis/brainid.tolim.cn/v1/login/continue` redirects back to the
   saved `/oauth2/authorize` request (including Spring's `continue` marker); following it returns
   302 to the configured redirect URI with a code and the original state. The `uc` client has
   `requireAuthorizationConsent=false`, so no consent page appears.
5. **PKCE enforcement** - an authorization request without `code_challenge` returns
   `error=invalid_request` with the state; the token exchange requires the matching
   `code_verifier`.
6. **Token exchange** - `POST /oauth2/token` with `client_secret_basic` and `authorization_code`
   returns `access_token`, `id_token`, `refresh_token`, `token_type: Bearer` and scope. JWTs are
   decoded (not signature-verified here) and compared: RS256, scalar `aud=uc`, `azp`, `iss`,
   subject, scopes, 10-minute access-token and 30-minute ID-token lifetimes, `nbf`, `jti`, nonce,
   `sid`, `auth_time`, `user_type` and scoped user claims.
7. **USERINFO** - `GET /userinfo` with the bearer access token returns the scoped claims including
   `picture:null` (no avatar) and `sub` matching the ID token.
8. **Introspection** - `POST /oauth2/introspect` with Basic client auth is active for the access
   token (subject, audience, scope, `jti`, timestamps) and for the refresh token (8-hour
   lifetime); the access token's `aud` is an array here, matching Spring.
9. **Refresh rotation** - `grant_type=refresh_token` issues new access/refresh/ID tokens, the new
   refresh token differs, the old refresh and access tokens become inactive, reusing the old
   refresh token returns bare `invalid_grant`, and the refreshed ID token keeps `sub`/`sid`/
   `auth_time` without the authorization-code nonce.
10. **Revocation / negative cases** - `POST /oauth2/revoke` returns 200 with an empty body;
    introspection reports `active:false`; USERINFO returns 401 `{"error":"invalid_token"}`; the
    authorization code is single-use (`invalid_grant`); a wrong client secret returns 401
    `invalid_client`.

Normalization replaces the server origin with `<base>`, sorts scope sets and query parameters,
replaces dynamic times with lifetimes, and substitutes random codes/tokens/state/nonces before
comparing Java and Rust outcomes. The missing-PKCE check compares only `error` and `state`
(Java and Rust localize `error_description` and use different `error_uri` constants there).
Cookie effects are compared by name plus set/cleared only (never values).

The script snapshots, zeroes and restores the local Redis login-failure / rate-limit counters
(`brainid:auth:login_failure:*`, `brainid:rate_limit:login:*`) around the run by default
(`BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD`, defaults `localhost/6379/9`);
`--no-redis-guard` or `BRAINID_E2E_REDIS_GUARD=off` disables it. OIDC authorizations, codes and
token records are created in Redis with their normal TTLs; the script logs in as the configured
admin account like the existing login E2E and does not reset the database.

## Configuration

Required environment:

- `BRAINID_E2E_OIDC_CLIENT_SECRET` - the internal `uc` client secret configured on both servers
  (fallback: `BRAINID_AUTH_UC_CLIENT_SECRET`, then `BRAINID_AUTH_CLIENTS_UC_SECRET`).
  Both auth servers' `BRAINID_AUTH_CLIENTS_UC_SECRET` and the verifying client secret must match.

Optional:

- `BRAINID_E2E_OIDC_REDIRECT_URI` - default
  `http://localhost:1989/login/oauth2/code/uc`. This must match
  `BRAINID_SERVER_UCPUBLICBASEURL` + `/login/oauth2/code/uc` on the auth servers.
- `BRAINID_E2E_ADMIN_USERNAME` (default `parsonbyte`) and `BRAINID_E2E_ADMIN_PASSWORD`
  (default: the local stack password, as in the auth login E2E).
- `BRAINID_E2E_OIDC_DEBUG=1` prints step names/statuses (no secrets or tokens).

## How to run

Prerequisites: PostgreSQL, Redis (DB 9), RabbitMQ, Elasticsearch from the local stack; the Java
auth bootJar; a built Rust auth binary. Start both auth servers with the same UC public base URL
and client secret (export the secret in your shell; never commit it):

```sh
# 1. Java original on 1990
SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET="$BRAINID_AUTH_CLIENTS_UC_SECRET" \
BRAINID_AUTH_CLIENTS_MGT_SECRET="$BRAINID_AUTH_CLIENTS_MGT_SECRET" \
  bash rust/scripts/run-java-app.sh auth 1990

# 2. Rust binary on 1991 (in another shell)
export PATH="$CARGO_HOME/bin:$HOME/.cargo/bin:$PATH"
cargo build -p brainid-auth
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET="$BRAINID_AUTH_CLIENTS_UC_SECRET" \
BRAINID_AUTH_CLIENTS_MGT_SECRET="$BRAINID_AUTH_CLIENTS_MGT_SECRET" \
  target/debug/brainid-auth

# 3. Single server (prints the normalized outcome; exit 1 on a failed check)
BRAINID_E2E_OIDC_CLIENT_SECRET="$BRAINID_AUTH_UC_CLIENT_SECRET" \
  node rust/scripts/e2e-oidc-flow.mjs http://localhost:1991

# 4. Java vs Rust comparison (exit 0 only when all checks pass and all steps match)
BRAINID_E2E_OIDC_CLIENT_SECRET="$BRAINID_AUTH_UC_CLIENT_SECRET" \
  node rust/scripts/e2e-oidc-flow.mjs http://localhost:1990 http://localhost:1991
```

Both servers need `BRAINID_SERVER_MGTPUBLICBASEURL` as well as the UC URL: the Rust app
registers internal OIDC clients only when both internal client base URLs are configured.

## Captured result (2026-12-22)

`BRAINID_E2E_OIDC_CLIENT_SECRET=... node rust/scripts/e2e-oidc-flow.mjs http://localhost:1990 http://localhost:1991`:

- `match: true`, `diffs: []`, **20 compared steps**, Java **22/22** checks and Rust **22/22** checks.
- Shared observations: `consentRequired:false`; access-token lifetime `600s`; ID-token lifetime
  `1800s`; access-token and ID-token `aud` are scalar strings (`"uc"`); USERINFO `updated_at`
  uses `yyyy-MM-dd HH:mm:ss`.
- Shared normalized outcomes include: 302 `/login` with a new session; `public_secret` preserving
  that session; 302 back to the authorize request from `/login/continue`; 302 to the callback
  with code + state; token response with access/id/refresh tokens; USERINFO with the Java claim
  shape including `picture:null`; active access/refresh introspection; rotated refresh tokens;
  200 empty revoke followed by inactive introspection and 401 bare `invalid_token`; 400 bare
  `invalid_grant` for code replay and refresh reuse; 401 `invalid_client` for a wrong secret.

## Rust fixes made while closing this gap

- `apps/brainid-auth/src/main.rs`: `public_secret` reused the session cookie if present (instead
  of always minting a new session id) and merged the login/encrypt secret attributes into the
  existing session document instead of replacing the key with `SET` - previously it wiped the
  saved authorization request, so login redirected to `/` instead of `/oauth2/authorize`.
  Regression tests in `main.rs` and `infra.rs` cover cookie reuse and attribute merge.
- `apps/brainid-auth/src/token_generator.rs`: access-token and ID-token `aud` is now a scalar
  string like Java's Nimbus tokens (was an array); OIDC HTTP/app route tests updated.
- `apps/brainid-auth/src/oidc_http.rs`: USERINFO with `profile` scope now includes `picture:null`
  when the user has no avatar; `invalid_token` errors carry no extra `error_uri`; route tests
  assert both.
- `crates/brainid-protocol/brainid-protocol-oidc/src/providers.rs`: invalid authorization-code and
  refresh-token errors are bare `invalid_grant` like Spring (no description/URI); auth route
  tests assert the bare body.
- `apps/brainid-auth/src/auth_flow.rs`: saved-request redirects append Spring's `continue`
  matching parameter like `DefaultSavedRequest.getRedirectUrl()`; tests updated.
- Browser-form requests must not send `X-Requested-With: XMLHttpRequest`: Java's OIDC entry point
  treats that as a non-browser request and does not save the authorization request. The script
  deliberately sends only `Accept: text/html` for authorization navigations.

## Known remaining gaps

- The internal `uc` client does not require consent (`requireAuthorizationConsent(false)`) and
  registers only `openid profile email phone` and `client_secret_basic`; the consent-page POST
  flow, `client_secret_post`, `offline_access`, and a UC HTTP client callback run are not covered
  by this script. (Refresh tokens are still issued for the authorization-code grant because
  `refresh_token` is a registered grant type.)
- JWT signatures are decoded, not verified, in this script (the UC OIDC client unit tests and the
  RSA/JWK unit tests cover signature verification).
- Known non-compared framework-level differences discovered while probing: Rust OAuth JSON
  responses omit Java's `charset=UTF-8` on `Content-Type` for token/introspection/revocation;
  malformed bearer tokens hit Java's resource-server `WWW-Authenticate` path (empty body) instead
  of the Rust JSON error; missing client authentication on token/introspection returns Java's
  generic 401 filter envelope vs Rust `invalid_client`; `authorize` failures without a valid
  redirect return Java's whitelabel HTML 400 vs Rust JSON errors; `prompt=none` while
  unauthenticated is intercepted by Java's login redirect before the authorization endpoint;
  some validation `error_description` strings are localized and `error_uri` constants differ
  (e.g. missing PKCE); `grant_type=client_credentials` yields `unauthorized_client` in Java vs
  `unsupported_grant_type` in Rust. The normalized comparison above intentionally covers the
  successful flow and the listed negative cases.
