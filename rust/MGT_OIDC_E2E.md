# MGT OIDC client login end-to-end verification (Java vs Rust)

`rust/scripts/e2e-mgt-oidc-client.mjs` drives a browser-like session through the complete MGT
OIDC client login and logout chain on both the Java original and the Rust port. It uses Node
built-ins only, never reads recorded cases, never prints secrets/tokens/authorization codes/session
ids, and compares normalized outcomes. The auth login steps reuse the same contract as
`e2e-auth-login.mjs` (login secret fetch, AES-256-GCM password encryption, `/login`, cookie and
CSRF rotation, `/login/continue` saved-request resume).

## What it verifies

For each auth/MGT server pair the script runs 20 checks and records 17 normalized steps. The
four-URL form compares both sides step by step:

1. **MGT login entry** — `GET /oauth2/authorization/mgt` (browser `Accept: text/html`) returns
   302 to `{auth}/oauth2/authorize` with `response_type=code`, `client_id=mgt`, the four scopes
   (`openid profile email phone`), `redirect_uri={mgt}/login/oauth2/code/mgt`, a `state`, a
   `nonce`, an S256 `code_challenge` and `code_challenge_method=S256`; the MGT session slot
   (`v1` envelope) contains only `mgt`.
2. **Auth authorize saved request** — the redirect lands on auth `/oauth2/authorize`, which
   answers 302 to `/login`, saves the request in the auth session and adds the `auth` slot
   beside the `mgt` slot in the shared `v1` session cookie envelope.
3. **Login secret** — `GET /apis/brainid.tolim.cn/v1/public_secret?type=login` returns a 32-byte
   login secret without replacing the saved-request session.
4. **Encrypted password login** — `POST /apis/brainid.tolim.cn/v1/login` returns 200, rotates the
   auth session slot and clears+reissues the CSRF cookie while keeping the MGT slot.
5. **Saved-request resume** — `GET /apis/brainid.tolim.cn/v1/login/continue` redirects to the
   saved authorization request (same `state`, Spring `continue` marker); the authenticated
   request returns 302 to `{mgt}/login/oauth2/code/mgt` with an authorization `code` and the
   original `state`.
6. **MGT callback** — `GET /login/oauth2/code/mgt?code=...&state=...` exchanges the code at the
   auth token endpoint with PKCE, verifies the ID token against the auth JWKS, rotates the MGT
   session slot (new id, pre-login id deleted), clears+reissues the CSRF cookie and sets the local
   `SecurityContext` with the admin principal; it answers 302 to `/` and the shared cookie still
   carries both `auth` and `mgt` slots.
7. **Authenticated local session** — MGT and auth `session/current_status` are authenticated; MGT
   `session/current_user` returns `parsonbyte`; the pre-login MGT session cookie is rejected with
   401 by `current_user`.
8. **MGT logout (SPA JSON contract)** — `POST /apis/brainid.tolim.cn/v1/logout` with the CSRF
   header returns 200 `result.logoutUrl` pointing at `{auth}/connect/logout` with
   `id_token_hint`, `client_id=mgt` and `post_logout_redirect_uri={mgt}/`. The MGT session is
   invalidated; like Java the endpoint leaves a fresh anonymous MGT session slot beside the auth
   slot and clears the CSRF cookie.
9. **Auth RP-initiated logout** — following `logoutUrl` (browser GET) validates the ID-token hint
   (including its `sid` against the current auth session), removes the auth session, answers 302
   to `{mgt}/` and removes only the auth slot from the shared cookie envelope.
10. **Post-logout state** — MGT/auth `current_status` are anonymous, MGT `current_user` is 401
    without rotating the anonymous MGT cookie, and replaying the pre-logout cookie is rejected by
    both services.

Normalization maps both origins to `<auth>`/`<mgt>`, replaces
`state`/`nonce`/`code_challenge`/`code`/`id_token_hint` with placeholders, ignores
`requestId` and the login secret, and compares cookies by name plus `set`/`cleared` only. Each
step also records `sessionSlots` (slot names decoded from the shared `v1` envelope, never the
values) and `sessionCookieChanged`.

## Configuration

The script takes no client secret: the browser only follows redirects and posts the SPA login
contract. Required server settings:

- auth: `BRAINID_SERVER_AUTHPUBLICBASEURL`, `BRAINID_SERVER_MGTPUBLICBASEURL` (must equal the
  MGT instance's own public URL so the `mgt` client's registered redirect URI matches) and
  `BRAINID_SERVER_UCPUBLICBASEURL`; `BRAINID_AUTH_CLIENTS_MGT_SECRET` must equal the MGT
  instance's `BRAINID_AUTH_MGT_CLIENT_SECRET` (local default `changemechangeme`).
- MGT: `BRAINID_SERVER_AUTHPUBLICBASEURL`, `BRAINID_SERVER_MGTPUBLICBASEURL` and
  `BRAINID_AUTH_MGT_CLIENT_SECRET`.
- both: `SERVER_SERVLET_SESSION_COOKIE_SECURE=false` and
  `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax` for local HTTP.

Optional script environment: `BRAINID_E2E_ADMIN_USERNAME` (default `parsonbyte`),
`BRAINID_E2E_ADMIN_PASSWORD` (default local stack value), `BRAINID_E2E_MGT_OIDC_DEBUG=1`
(prints step names and normalized status only), and the Redis counter guard variables
`BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD` (default `localhost/6379/9`). The guard snapshots and
restores `brainid:auth:login_failure:*` and `brainid:rate_limit:login:*` around the run; disable
it with `--no-redis-guard` or `BRAINID_E2E_REDIS_GUARD=off`. The auth and MGT URLs of one pair
must share a hostname because the shared envelope cookie is a browser cookie.

The local admin `parsonbyte` must have its known local password. After the run, restore the
recorded baseline admin fields (`auth_total`/`last_auth_ip`/`last_auth_time` were updated by the
login) with `MGT_DB_RESET_CLEAN_ONLY=1 sh rust/record/mgt-repo/db-reset-flow.sh` before running
`verify-replays.sh`.

## How to run

Prerequisites: local PostgreSQL, Redis (DB 9), RabbitMQ and Elasticsearch; the Java auth and MGT
bootJars; freshly built Rust binaries (`cargo build -p brainid-auth -p brainid-mgt`). Java and
Rust must not use the same ports simultaneously. The Rust pair needs its own MGT public URL because
each auth instance registers the `mgt` redirect URI from its own
`BRAINID_SERVER_MGTPUBLICBASEURL` (1898 for the Java pair, 1897 for the Rust pair below).

```sh
# 1. Java auth on 1990 and Java mgt on 1898 (two shells)
SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_AUTH_CLIENTS_MGT_SECRET=changemechangeme BRAINID_AUTH_MGT_CLIENT_SECRET=changemechangeme \
  bash rust/scripts/run-java-app.sh auth 1990

SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1898 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1989 \
BRAINID_AUTH_CLIENTS_MGT_SECRET=changemechangeme BRAINID_AUTH_MGT_CLIENT_SECRET=changemechangeme \
  bash rust/scripts/run-java-app.sh mgt 1898

# 2. Rust auth on 1991 and Rust mgt on 1897 (two shells)
export PATH="$HOME/.cargo/bin:$PATH"
cargo build -p brainid-auth -p brainid-mgt
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1897 \
BRAINID_SERVER_UCPUBLICBASEURL=http://localhost:1988 \
BRAINID_AUTH_CLIENTS_MGT_SECRET=changemechangeme BRAINID_AUTH_CLIENTS_UC_SECRET=changemechangeme \
BRAINID_AUTH_MGT_CLIENT_SECRET=changemechangeme \
  target/debug/brainid-auth

PORT=1897 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 \
BRAINID_SERVER_MGTPUBLICBASEURL=http://localhost:1897 \
BRAINID_AUTH_MGT_CLIENT_SECRET=changemechangeme \
  target/debug/brainid-mgt

# 3. Single pair: prints the normalized outcome (exit 1 on any failed check)
node rust/scripts/e2e-mgt-oidc-client.mjs http://localhost:1991 http://localhost:1897

# 4. Java vs Rust comparison (exit 0 only when every check passes and all steps match)
node rust/scripts/e2e-mgt-oidc-client.mjs \
  http://localhost:1990 http://localhost:1898 http://localhost:1991 http://localhost:1897
```

## Captured result (2026-12-23)

`node rust/scripts/e2e-mgt-oidc-client.mjs http://localhost:1990 http://localhost:1898 http://localhost:1991 http://localhost:1897`:

- `match: true`, `diffs: []`, **17 compared steps**, Java **20/20** checks and Rust **20/20**
  checks.
- `observations` on both sides: `authenticatedUser: "parsonbyte"` and
  `logoutChain: "mgt-logout -> auth-connect-logout -> mgt/"`.
- Shared normalized outcomes: MGT authorize 302 to auth authorize with PKCE/state/nonce and the
  registered redirect URI (session slots `["mgt"]`); auth authorize 302 to `/login` with slots
  `["auth","mgt"]`; public_secret keeps the session; login rotates session + CSRF;
  `/login/continue` resumes the authorize request; authorize redirects to the MGT callback with
  code + state; MGT callback 302 to `/` with CSRF clear+set and the rotated MGT slot; MGT/auth
  `current_status` authenticated, MGT `current_user` returns `parsonbyte`; pre-login MGT
  session 401; MGT logout returns the auth end-session URL (slots still `["auth","mgt"]` with
  the MGT slot rotated to a new anonymous session); auth logout 302s to `<mgt>/` leaving slots
  `["mgt"]`; post-logout `current_status` anonymous on both services, MGT `current_user` 401
  without cookie rotation, pre-logout cookie rejected by both.

One real difference was found and fixed during the run: after MGT logout, the anonymous MGT
session left in the cookie was rotated again by the Rust `require_admin` 401 on
`session/current_user`, while Java keeps it. `admin_guard` now distinguishes a missing session
from an existing anonymous/non-admin session and omits the `SessionCookie` extension in the
latter case; recorded no-session 401 cases still issue an anonymous cookie.

## Audit evidence

The login/logout handlers publish through `auth_audit`: after the e2e both Java and Rust rows
appeared in `brainid_audit` as `brainid:event:login:mgt` / `brainid:event:logout:mgt`
`success` with the admin actor (`actor_type=admin`, `actor_auth_type=oidc`), the MGT target
(`parsonbyte`), `auth_type=oidc` content, and geo/user-agent details. A failed OIDC callback
(invalid/missing authorization request) returned 401 on both sides and produced **no**
`LOGIN_MGT` `fail` row on either side (0 before/after), matching Java's
`MgtOidcLoginFailureHandler` which only logs `log.mgt.oidc.login_failed`.

## Known remaining gaps / scope

- Back-channel logout is covered by unit tests (valid/invalid tokens, sid/subject matching,
  registry/session deletion) like UC; the script does not mint a logout token itself. The normal
  auth `/connect/logout` leg does dispatch a real back-channel request to the MGT endpoint (the
  session is already gone after the MGT logout step).
- Failure paths (invalid state, token endpoint error, bad nonce, inactive/non-admin admin,
  JWKS/token transport failure) remain covered by Rust unit tests; the script asserts the positive
  login/logout chain on both implementations.
- The Java admin `authenticationTime` is a JVM-local naive date time; the Rust port uses
  `Local::now().naive_local()`, matching the local Java stack.
- The parent-domain envelope cookie (`BRAINID_SESSION_COOKIE_DOMAIN`) across subdomains is not
  exercised; the script models a same-host browser cookie jar on localhost ports.
- Recorded rust-anything coverage is unchanged by this work (the mgt recordings cover the API
  surface; this script is the scripted e2e evidence for the random state/nonce/PKCE client flow).
