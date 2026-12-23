# Auth login end-to-end verification (Java vs Rust)

`rust/scripts/e2e-auth-login.mjs` drives the real auth HTTP login chain with a fresh cookie jar
and prints a normalized outcome. It never uses recorded cases and never prints secrets, cookie
values or passwords.

## What it verifies

For each base URL the script runs these scenarios (10 HTTP steps in the normalized outcome):

1. **Login success + session**
   - `GET /apis/brainid.tolim.cn/v1/public_secret?type=login` → 200, 32-byte base64 secret,
     session cookie set;
   - encrypt the password with AES-256-GCM (key = base64decode(secret), payload =
     base64(iv[12] || ciphertext || tag[16])) and
     `POST /apis/brainid.tolim.cn/v1/login` as `application/x-www-form-urlencoded` with
     `username`, `password`, `remember-me=false` and the `brainid-csrf` header (the SPA contract;
     Java reads the remember-me parameter as `remember-me`, not `rememberMe`);
   - expect 200 with the filter-style envelope `status:"200", success:true, result:null`, a rotated
     session id cookie, cleared+reissued CSRF cookie, Last-Login-Identity cookie;
   - `GET /apis/brainid.tolim.cn/v1/session/current_status` with the new session cookie →
     `result.authenticated:true` (any `result.status`, e.g. `require_reset_password`, is reported);
   - the pre-login session id must no longer authenticate (session-fixation rotation).
2. **Logout / session invalidation**
   - `POST /apis/brainid.tolim.cn/v1/logout` → 200 envelope with `result:null`; clears the
     Remember-Me and CSRF cookies and issues a fresh anonymous session cookie;
   - `current_status` with the post-logout jar, and with the pre-logout session id, both report
     `authenticated:false`.
3. **Wrong password**
   - fresh jar, fresh secret, wrong encrypted password → 400 with
     `{status:"EX000101", success:false, result:null, message:"用户名或密码错误"}`;
     `current_status` stays `authenticated:false`.

The normalized outcome keeps the HTTP status, the parsed JSON (with `requestId` → `<requestId>`,
`result.secret` → `<secret>`) and normalized cookie effects (cookie name + set/cleared, no values
or attributes). With two base URLs the script compares the two outcomes step by step and exits
non-zero on any difference or failed assertion.

## Preconditions (local stack)

- PostgreSQL, Redis (database 9), RabbitMQ and Elasticsearch from the round-1 local stack are up.
- The Java bootJar exists (`brainid-auth/build/libs/brainid-auth-<version>.jar`) and the Rust
  binary is built: `cargo build -p brainid-auth`.
- Admin credentials come from `BRAINID_E2E_ADMIN_USERNAME` (default `parsonbyte`) and
  `BRAINID_E2E_ADMIN_PASSWORD` (default: the local stack password).
- Check the admin state in PostgreSQL before interpreting the outcome (read-only):

  ```sql
  SELECT username_, status_, need_change_password, lock_expired_time
    FROM brainid_user WHERE username_ = 'parsonbyte';
  SELECT count(*) AS active_policies FROM brainid_authentication_policies
   WHERE is_enabled AND COALESCE(is_deleted, false) = false;
  SELECT count(*) AS mfa_credentials FROM brainid_user_mfa_credentials;
  ```

  Captured state for this run: `status_=enabled`, `need_change_password=f`,
  `lock_expired_time=NULL`, 0 active authentication policies, 0 MFA credentials. With
  `need_change_password=true` login still succeeds and `current_status` adds
  `result.status:"require_reset_password"`; the script records it and still expects
  `authenticated:true`. If an active policy requires MFA for the admin, login answers 200
  `{status:"require_mfa", message:"require_mfa", result:null, success:false}`; the script sets
  `observations.loginOutcome="require_mfa"`, still compares the envelope, and skips the
  authenticated/logout assertions (listed under `skipped`).

Repeated runs would add login-failure counts (default lock after 3 failures) and rate-limit hits.
The script snapshots, zeroes and then restores the local Redis keys
`brainid:auth:login_failure:*` and `brainid:rate_limit:login:*` around the run
(`BRAINID_E2E_REDIS_HOST/PORT/DB` default `localhost/6379/9`; `--no-redis-guard` or
`BRAINID_E2E_REDIS_GUARD=off` disables it). If Redis is unreachable it warns and continues.

## How to run

```sh
# 1. Java original on 1990
SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1990 \
  bash rust/scripts/run-java-app.sh auth 1990

# 2. Rust binary on 1991 (in another shell)
export PATH="$HOME/.cargo/bin:$PATH"
cargo build -p brainid-auth
PORT=1991 SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax \
BRAINID_SERVER_AUTHPUBLICBASEURL=http://localhost:1991 target/debug/brainid-auth

# 3. Single server (prints the normalized outcome; exit 1 on a failed check)
node rust/scripts/e2e-auth-login.mjs http://localhost:1990
node rust/scripts/e2e-auth-login.mjs http://localhost:1991

# 4. Java vs Rust comparison (exit 0 only when every check passes and all steps match)
node rust/scripts/e2e-auth-login.mjs http://localhost:1990 http://localhost:1991
```

## Captured result (2026-12-22)

`node rust/scripts/e2e-auth-login.mjs http://localhost:1990 http://localhost:1991`:

- `match: true`, `diffs: []` — 10 compared steps, Java 20/20 checks and Rust 20/20 checks passed.
- `observations`: `loginOutcome: "authenticated"` on both sides; `skipped: []`.
- Shared outcomes:
  - `public_secret`: 200, `result.secret` present, sets CSRF + Visit-Id + session cookies.
  - `login`: 200 `{status:"200", message:"操作成功", success:true, result:null}`; sets a new
    session cookie, clears+reissues the CSRF cookie, sets Last-Login-Identity.
  - `current_status`: 200 `{authenticated:true}`; with the pre-login session id:
    `{authenticated:false}`.
  - `logout`: 200 `{status:"200", success:true, result:null}`; clears Remember-Me + CSRF,
    issues a new anonymous session cookie; `current_status` after logout and with the pre-logout
    session id: `{authenticated:false}`.
  - wrong password: 400 `{status:"EX000101", message:"用户名或密码错误", success:false, result:null}`;
    `current_status` afterwards: `{authenticated:false}`.

## Rust fixes made while closing this gap

- Filter-written login chain JSON replies (login success/failure, MFA-required, policy denied,
  require-bind, OTP/bind helpers, logout) now serialize `result:null` and
  `application/json;charset=UTF-8` like Java's `HttpResponseUtils.flushResponseJson`.
- Successful interactive login now rotates the Redis session id (old id invalidated, new session
  cookie) and clears+reissues the CSRF cookie, like Spring Security's session-fixation and
  CSRF authentication strategies.
- Added `POST /apis/brainid.tolim.cn/v1/logout`: invalidates the Redis session, clears the
  Remember-Me and CSRF cookies, and issues a fresh anonymous session cookie for an authenticated
  logout (clears the session cookie for an anonymous session; HTML requests redirect to `/login`).
- Added unit tests for the new filter JSON and cookie rotation helpers (`cargo test -p brainid-auth`:
  157 passed).

Residual header-level differences that the normalized comparison does not assert: the shared
middleware sets `Cache-Control: no-cache, no-store, max-age=0, must-revalidate` where Java's
`flushResponseJson` writes `Cache-Control: no-cache`; the Remember-Me clear cookie carries
`Max-Age=0; HttpOnly; SameSite=Lax` in Rust vs `Expires` only in Java; Last-Login-Identity has
`Max-Age` but no `Expires` in Rust. CSRF tokens are rotated/cleared but CSRF enforcement itself is
still not wired (documented in `apps/brainid-auth/GAPS.md`); the script sends the same
`brainid-csrf` header as the SPA so Java accepts the login and logout POSTs.
