# UC saved-redirect round trip end-to-end (Rust)

`rust/scripts/e2e-saved-redirect.mjs` proves the protocol saved-redirect round trip against the
Rust auth + UC servers. It exercises both the GET redirect resume and the POST
auto-submit form resume that `UcOidcLoginSuccessHandler.resumeAfterLogin` implements, and
records every observation as normalized steps.

## Prerequisites

- Local PostgreSQL/Redis middleware (PostgreSQL 5432 db `brainid`; Redis DB 9 by default,
  override `BRAINID_E2E_REDIS_HOST`/`PORT`/`DB`/`PASSWORD`).
- Seed the temporary JWT fixture: `node rust/scripts/e2e-jwt-seed.mjs` (creates
  `rt_jwt_e2e_app` and its JWT cert; remove with `--cleanup`).
- Auth and UC on the same hostname (cookie envelope sharing), e.g. auth 12991 / UC 12992, with
  matching `BRAINID_SERVER_AUTHPUBLICBASEURL` / `BRAINID_SERVER_UCPUBLICBASEURL` and
  `BRAINID_AUTH_UC_CLIENT_SECRET`.

## Run

```sh
node rust/scripts/e2e-jwt-seed.mjs
node rust/scripts/e2e-saved-redirect.mjs http://localhost:12991 http://localhost:12992
node rust/scripts/e2e-jwt-seed.mjs --cleanup
```

The script runs the checks against the auth/UC pair and prints a `passed` report. It saves and
restores auth login-failure and rate-limit counters through the Redis guard, like
`e2e-uc-oidc-client.mjs`; `--no-redis-guard` disables it.

## What is checked

The script makes **13 assertions** and records **13 normalized steps**.

1. **Anonymous GET protocol request** `GET /apis/.../authorize/jwt/rt_jwt_e2e_app/sso?target_url=...&extra=one`
   with an HTML Accept header: 302 to `<uc>/login`, a new anonymous UC session cookie, no
   Visit-Id cookie (the protocol chain short-circuits before `BrainIdVisitIdFilter`).
2. **SavedRedirect JSON** read from the UC session hash
   (`sessionAttr:BRAINID_SECURITY_SAVED_REDIRECT`): `@class`,
   `action` = request path, `method = GET`, exact `rawQuery`, `java.util.ArrayList` parameters
   with `SavedRedirect$Parameter` objects (sorted by key; Rust uses a sorted map).
3. **OIDC login round trip** on the same jar: `/oauth2/authorization/uc` -> auth authorize ->
   `public_secret` -> AES-GCM password login -> `/login/continue` -> authorize grant -> UC
   callback; statuses and the login success flag are recorded.
4. **GET resume**: callback 302 to the saved action with the original raw query (normalized
   location/query params), session rotation with slots `auth` + `uc`, CSRF rotation; the saved
   redirect attribute is gone from the new session; following the resumed URL returns 200 HTML
   containing the JWT `id_token` input and the echoed `target_url`; `current_status` is
   authenticated.
5. **Anonymous POST protocol request** with query `via=query&extra=first` and form body
   `target_url=...&posted=yes&extra=second`: 302 to `<uc>/login`; the saved redirect has
   `method = POST`, the raw query, and first non-blank values from the merged query + form map
   (`extra=first`, `via=query`, `posted=yes`, `target_url=...`).
6. **POST resume**: callback returns 200 `text/html;charset=UTF-8` (no Location) with
   `<title>Continue</title>`, the `#resumeForm` auto-submit form and matching hidden inputs; the
   saved redirect is removed from the rotated session; replaying the form POST with the new
   session returns the JWT SSO redirect HTML 200 and echoes `target_url`.
7. **Cookie slots** after callback are `auth` + `uc`; the new session no longer has the saved
   redirect attribute (it may store an empty `sessionAttr` tombstone or omit the field; both
   read as cleared).

## Historical Java-vs-Rust comparison (2026-12-23, before Java removal)

The Java-vs-Rust comparison mode was removed together with the Java implementation. The
single-server Rust check above still runs the same scenarios and assertions; the capture below
is kept as historical parity evidence.

`node rust/scripts/e2e-saved-redirect.mjs http://localhost:12990 http://localhost:12989 http://localhost:12991 http://localhost:12992`
(Java 12990/12989, Rust 12991/12992):

- `match: true`, `diffs: []`, **13 compared steps**; Java **13/13** checks, Rust **13/13** checks.
- Compared steps: `anonymousProtocolGet`, `savedRedirectAfterGet`, `ucAuthorizeForGet`,
  `authLoginForGet`, `ucCallbackSavedGet`, `savedRedirectStateAfterGetCallback`, `resumedJwtSsoGet`,
  `ucCurrentStatusAfterGetResume`, `anonymousProtocolPost`, `savedRedirectAfterPost`,
  `ucCallbackSavedPost`, `savedRedirectStateAfterPostCallback`, `resumedJwtSsoPost`.
- Single-pair Java run: `passed: true`, 13/13 checks.
- The same run is paired with the existing `e2e-uc-oidc-client.mjs` (17 compared steps,
  `match: true`, 20/20 checks each) and `e2e-jwt-flow.mjs` (27 compared steps, `match: true`,
  32/32 checks each after adding the JWT authorization record shape check).

## Notes / remaining limits

- The saved-redirect JSON parameter order is map-iteration order (the historical Java servlet
  parameter map differs from Rust's sorted `BTreeMap`); values and presence are equivalent and
  the E2E normalizes parameter order. The POST resume hidden-input order follows the same map
  order, so the script normalizes inputs by name.
- The anonymous protocol 302 does not issue a Visit-Id cookie after gap-closure round 2
  (`brainid_core::web` skips `/apis/.../authorize/...` protocol paths; previously Rust added one).
- The script navigates directly to `/oauth2/authorization/uc` after checking the `<uc>/login`
  Location (the UC login page itself is a web SPA route, not required for the redirect round trip).
