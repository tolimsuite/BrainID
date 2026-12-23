# UC OIDC client login end-to-end verification (Java vs Rust)

`rust/scripts/e2e-uc-oidc-client.mjs` drives a browser-like session through the whole UC OIDC client
login and logout chain on both the Java original and the Rust port. It uses Node built-ins only,
never reads recorded cases, never prints secrets, tokens, authorization codes or session ids, and
compares normalized outcomes. It complements `e2e-oidc-flow.mjs`, which stops at the auth service
and exercises the token endpoints directly; this script runs the real `brainid-uc` callback, local
session, `current_user` and logout hand-off as well.

## What it verifies

For each auth/UC server pair the script runs 20 checks and records 17 normalized steps. The two-URL
form compares both sides step by step:

1. **UC login entry** - `GET /oauth2/authorization/uc` (browser `Accept: text/html`) returns 302 to
   `{auth}/oauth2/authorize` with `response_type=code`, `client_id=uc`, the four scopes,
   `redirect_uri={uc}/login/oauth2/code/uc`, a `state`, a `nonce`, an S256 `code_challenge` and
   `code_challenge_method=S256`; the UC session cookie slot (`v1` envelope) and CSRF cookie are set.
2. **Auth authorize saved request** - the redirect lands on auth `/oauth2/authorize`, which answers
   302 to `/login`, saves the request in the auth session and adds the `auth` slot beside the `uc`
   slot in the shared `v1` session cookie envelope.
3. **Login secret** - `GET /apis/brainid.tolim.cn/v1/public_secret?type=login` returns a 32-byte
   login secret without replacing the saved-request session.
4. **Encrypted password login** - AES-256-GCM encryption of the password with the session secret and
   `POST /apis/brainid.tolim.cn/v1/login` (the `e2e-auth-login.mjs` form contract) returns 200,
   rotates the auth session slot and clears+reissues the CSRF cookie while keeping the UC slot.
5. **Saved-request resume** - `GET /apis/brainid.tolim.cn/v1/login/continue` redirects to the saved
   authorization request (same `state`, Spring `continue` marker); the authenticated request returns
   302 to `{uc}/login/oauth2/code/uc` with an authorization `code` and the original `state`.
6. **UC callback** - `GET /login/oauth2/code/uc?code=...&state=...` exchanges the code at the auth
   token endpoint with PKCE, verifies the ID token against the auth JWKS, rotates the UC session
   slot (new id, pre-login id deleted), rotates the CSRF cookie and sets the local `SecurityContext`;
   it answers 302 to `/` and the shared cookie still carries both slots.
7. **Authenticated local session** - UC and auth `session/current_status` are authenticated; UC
   `session/current_user` returns `parsonbyte`; the pre-login UC session id is rejected with 401.
8. **UC logout (SPA JSON contract)** - `POST /apis/brainid.tolim.cn/v1/logout` with the CSRF header
   returns 200 `result.logoutUrl` pointing at `{auth}/connect/logout` with `id_token_hint`,
   `client_id=uc` and `post_logout_redirect_uri={uc}/`. The UC session is invalidated; like Java the
   endpoint leaves a fresh anonymous UC session slot beside the auth slot and clears the CSRF cookie.
9. **Auth RP-initiated logout** - following `logoutUrl` (browser GET) validates the ID-token hint
   (including its `sid` against the current auth session), removes the auth session, answers 302 to
   `{uc}/` and removes only the auth slot from the shared cookie envelope.
10. **Post-logout state** - UC `current_status` and auth `current_status` are anonymous, UC
    `current_user` is 401, and replaying the pre-logout cookie is rejected by both services.

Normalization maps both origins to `<auth>`/`<uc>`, replaces `state`/`nonce`/`code_challenge`/`code`/
`id_token_hint` with placeholders, ignores `requestId` and the login secret, and compares cookies by
name plus `set`/`cleared` only. Each step also records `sessionSlots` (the slot names decoded from
the shared `v1` envelope, never the values) and `sessionCookieChanged`; this is what catches the
cross-service cookie-envelope bugs below. Response bodies are parsed JSON with `requestId` and
`result.secret` normalized.

## Configuration

The script takes no client secret: the browser only follows redirects and posts the SPA login
contract. Required server settings:

- auth: `BRAINID_SERVER_AUTHPUBLICBASEURL`, `BRAINID_SERVER_UCPUBLICBASEURL` (must equal the UC's
  own public URL so the `uc` client's registered redirect URI matches) and
  `BRAINID_SERVER_MGTPUBLICBASEURL`; `BRAINID_AUTH_CLIENTS_UC_SECRET` must equal the UC's
  `BRAINID_AUTH_UC_CLIENT_SECRET`.
- UC: `BRAINID_SERVER_AUTHPUBLICBASEURL`, `BRAINID_SERVER_UCPUBLICBASEURL` and
  `BRAINID_AUTH_UC_CLIENT_SECRET`.
- both: `SERVER_SERVLET_SESSION_COOKIE_SECURE=false` and
  `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax` for local HTTP.

Optional script environment: `BRAINID_E2E_ADMIN_USERNAME` (default `parsonbyte`),
`BRAINID_E2E_ADMIN_PASSWORD` (default local stack value), `BRAINID_E2E_UC_OIDC_DEBUG=1` (prints step
names and normalized status only), and the Redis counter guard variables
`BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD` (default `localhost/6379/9`). The guard snapshots and
restores `brainid:auth:login_failure:*` and `brainid:rate_limit:login:*` around the run; disable it
with `--no-redis-guard` or `BRAINID_E2E_REDIS_GUARD=off`. The auth and UC URLs of one pair must
share a hostname because the shared envelope cookie is a browser cookie (both use `localhost` on
different ports in the local setup).

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9), RabbitMQ and Elasticsearch stack; the Java auth
and UC bootJars; freshly built Rust binaries (`cargo build -p brainid-auth -p brainid-uc`). Java and
Rust must not use the same ports simultaneously. The Rust pair needs its own UC public URL because
each auth instance registers the `uc` redirect URI from its `BRAINID_SERVER_UCPUBLICBASEURL`
(1989 for the Java pair, 1988 for the Rust pair below).

```sh
# 1. Java auth on 1990 and Java uc on 1989 (two shells)
SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET=changemechangeme BRAINID_AUTH_UC_CLIENT_SECRET=changemechangeme \
  bash rust/scripts/run-java-app.sh auth 1990

SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET=changemechangeme BRAINID_AUTH_UC_CLIENT_SECRET=changemechangeme \
  bash rust/scripts/run-java-app.sh uc 1989

# 2. Rust auth on 1991 and Rust uc on 1988 (two shells)
export PATH="$HOME/.cargo/bin:$PATH"
cargo build -p brainid-auth -p brainid-uc
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1988 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_AUTH_CLIENTS_UC_SECRET=changemechangeme BRAINID_AUTH_CLIENTS_MGT_SECRET=changemechangeme \
  target/debug/brainid-auth

PORT=1988 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1988 \
BRAINID_AUTH_UC_CLIENT_SECRET=changemechangeme target/debug/brainid-uc

# 3. Single pair: prints the normalized outcome (exit 1 on any failed check)
node rust/scripts/e2e-uc-oidc-client.mjs http://localhost:1991 http://localhost:1988

# 4. Java vs Rust comparison (exit 0 only when every check passes and all steps match)
node rust/scripts/e2e-uc-oidc-client.mjs \
  http://localhost:1990 http://localhost:1989 http://localhost:1991 http://localhost:1988
```

## Captured result (2026-12-22)

`node rust/scripts/e2e-uc-oidc-client.mjs http://localhost:1990 http://localhost:1989 http://localhost:1991 http://localhost:1988`:

- `match: true`, `diffs: []`, **17 compared steps**, Java **20/20** checks and Rust **20/20** checks.
- `observations` on both sides: `authenticatedUser: "parsonbyte"` and
  `logoutChain: "uc-logout -> auth-connect-logout -> uc/"`.
- Shared normalized outcomes: UC authorize 302 to auth authorize with PKCE/state/nonce and the
  registered redirect URI (session slots `["uc"]`); auth authorize 302 to `/login` with slots
  `["auth","uc"]`; public_secret keeps the session; login rotates session + CSRF; `/login/continue`
  resumes the authorize request; authorize redirects to the UC callback with code + state; UC
  callback 302 to `/` with CSRF clear+set and the rotated UC slot; UC/auth `current_status` are
  authenticated and UC `current_user` returns `parsonbyte`; the pre-login UC session is 401; UC
  logout returns the auth end-session URL (slots still `["auth","uc"]` with the UC slot rotated to
  the new anonymous session); auth logout 302s to `<uc>/` leaving slots `["uc"]`; post-logout
  `current_status` is anonymous on both services, UC `current_user` is 401, and the pre-logout
  cookie is rejected by both.
- Regression checks after these fixes: `e2e-auth-login.mjs http://localhost:1990 http://localhost:1991`
  `match: true` (20/20 checks each); `e2e-oidc-flow.mjs` single-server runs 22/22 on Java (`redirect_uri`
  1989) and 22/22 on Rust (`redirect_uri` 1988).

## Rust fixes made while closing this gap

- **Shared session cookie envelope merged per application slot** (`crates/brainid-core/src/web.rs`):
  `session_cookie_header` now decodes the request's `v1.<slot=session&...>` value, replaces or appends
  only the current application's slot (and removes it when given an empty session id, mirroring
  Java's `BrainIdSessionCookieSerializer`), and emits `Max-Age=0` only when no slots remain. The
  context middleware passes the request's Cookie header. Previously each write replaced the whole
  cookie, so auth authorize dropped the UC pre-login slot and the UC callback failed with 401
  `authorization_request_not_found`. Four unit tests cover replace, append, slot removal and
  clearing; the middleware now keeps other applications' slots.
- **Auth RP-initiated logout removes only its own slot** (`apps/brainid-auth/src/oidc_http.rs`):
  after removing the auth session the logout response marks `web::SessionCookie(String::new())` so
  the shared envelope drops the `auth` slot and keeps the UC slot (Java's cookie serializer
  behaviour); the route test asserts the marker.
- **UC logout matches Java's anonymous-session hand-off** (`apps/brainid-uc/src/oidc_client/mod.rs`):
  it invalidates the UC session but creates a new anonymous UC session in Redis and a new UC slot
  in the shared cookie (instead of deleting the whole shared cookie), and clears the CSRF cookie
  like Spring's `CsrfLogoutHandler`. That keeps the `auth` slot available for the following
  `/connect/logout` leg; the logout test now asserts the rotated anonymous session.
- **UC OIDC login rotates the CSRF cookie** (`apps/brainid-uc/src/oidc_client/mod.rs`): the callback
  now clears and reissues the CSRF cookie like Spring Security's `CsrfAuthenticationStrategy`, matching
  Java's `Set-Cookie` effects after login.
- **401 on an existing anonymous UC session no longer replaces its cookie** (`apps/brainid-uc/src/session.rs`):
  `authenticate` returns a 401 without the `SessionCookie` extension when a session exists but is
  not authenticated, so the anonymous session left by logout is reused; a session-less request still
  receives an anonymous session cookie like the recorded 401 cases. Extracted helper + unit test.
- **Java session timestamps are parsed as local time** (`apps/brainid-auth/src/oidc_redis.rs`): the
  `SPRING_SECURITY_CONTEXT` branch parsed Java's `authenticationTime` (`yyyy-MM-dd HH:mm:ss`) as UTC,
  which in Asia/Shanghai put older Java sessions ~8 hours in the future; `latest_session` then
  picked a stale Java session for the ID token's `sid` claim and `/connect/logout` failed with
  `invalid_token` `sid`. Parsed with `Local.from_local_datetime` and covered by a unit test.

## Known remaining gaps / scope

- The script models a same-host browser cookie jar (localhost ports); the parent-domain envelope
  cookie (`BRAINID_SESSION_COOKIE_DOMAIN`) across subdomains is not exercised.
- Logout is driven the way the SPA uses it: JSON `POST /apis/.../logout` → follow
  `result.logoutUrl` with a browser GET. The HTML-Accept logout branch (direct 302 to the auth
  end-session URL) is not part of this script.
- Failure paths (invalid state, bad token endpoint response, inactive user, wrong PKCE verifier)
  remain covered by unit tests, not by this script; it asserts the positive login/logout chain on
  both implementations.
- The Java `authenticationTime` timestamp is a JVM-local naive date time; parsing it with the
  machine-local zone matches the existing port convention and the local Java stack, but servers
  whose JVM timezone differs from the Rust process timezone are outside this evidence.
- Recorded rust-anything replay coverage is unchanged by this work (round 11 full run: 314/314 —
  auth 12, uc 25, mgt 272, openapi 5); this script is the scripted end-to-end evidence for the UC
  client flow (random state/nonce/PKCE prevent recording).

## Round-11 verification

- `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets -- -D warnings` pass;
  `cargo test --workspace` **1404 passed, 0 failed**.
- `bash rust/scripts/verify-replays.sh` **314/314** (auth 12, uc 25, mgt 272, openapi 5).
- `e2e-uc-oidc-client.mjs` four-URL run: `match: true`, 17 compared steps, 20/20 checks per side.
