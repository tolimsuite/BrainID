# brainid-auth residual gap closure (round 18)

This round closes the remaining auth-app limitations listed in `apps/brainid-auth/GAPS.md` and
`rust/EQUIVALENCE.md` §5. Area: `apps/brainid-auth` only; no Java sources were modified.

## 1. Login-chain audit listeners (`LOGIN_UC`, `LOGOUT_UC_UC`)

Java publishes these events from Spring Security listeners, not from `@Audit` endpoints:

- `SsoAuthenticationSuccessHandler.completeAuthentication` — `LOGIN_UC` `SUCCESS` with the
  authentication (`publish(EventType, Authentication, EventStatus, List<Target>)`).
- `SsoAuthenticationSuccessHandler.onAuthenticationSuccess` policy denial — `LOGIN_UC` `FAIL`
  with the same authentication payload and UC target.
- `SsoAuthenticationFailureEventListener` — `LOGIN_UC` `FAIL` for resolved users with plain
  content `<SecurityUtils.getFailureMessage(event)>: <username>`, actor `{id, type=USER}`
  (no auth_type, no targets).
- `SsoLogoutSuccessEventListener` — `LOGOUT_UC_UC` `SUCCESS` with the authentication payload and
  UC target.

Rust now wires the equivalent writers through the shared `AuditRuntime`
(`crates/brainid-audit/src/runtime.rs`), which inserts the `brainid_audit` SQL row and then
the Elasticsearch audit document:

- `apps/brainid-auth/src/audit.rs` ports the payload builders (`publish_login_success`,
  `publish_login_denied`, `publish_login_failure`, `publish_logout_success`) using the audit
  crate's `AuditEventPublish::publish_authentication` / `publish_with_actor` helpers.
  Success/denial content is `{"auth_type": ..., "desc": "<username>: Sign in to uc"}` and the
  target is `Target(type=UC, id=user id, name=username)`. Failure content is
  `<localized failure message>: <username>` with actor `USER`, no auth_type and no target.
- Wiring points in `apps/brainid-auth/src/main.rs`: `finalize_login` (password/OTP/IdP and
  bind-after-auth success), `complete_login` policy denial, `mfa_verify` success, `logout`,
  and `PgLoginFailureRecorder` (password login failures, idp-bind bad credentials and
  remember-me verification failures; unknown accounts produce no audit, like Java).
- `PgLoginFailureRecorder` loads the resolved user's status to pick the Java failure event
  message (`error.core.authentication.invalid_password` / `account_locked` /
  `account_disabled`); the Rust `PasswordLoginService` collapses those Spring exceptions into
  `EX000101`, so this is how the audit content matches Java's event subclasses.
- Audit records include request id (`trace::current()`), session id, parsed user agent and the
  settings-aware geo lookup from the resolved client IP.

Evidence: `rust/scripts/e2e-auth-residual.mjs <rust-auth-url>` logs in, logs out and submits a
wrong password, then reads the SQL row and ES document by request id and checks the audit
checks. Historical Java-vs-Rust run (2026-12-23, before Java removal; Java auth on 13990 and
Rust auth on 13991): `ok: true`, `loginSqlMatch: true`, `logoutSqlMatch: true`,
`failureSqlMatch: true` (normalized event type/status/content/actor/targets/geo/UA/session
presence all equal). The comparison mode was removed with the Java implementation; the script
now runs the same audit checks against one server.
The script removes its temporary user, SQL rows and Elasticsearch documents in a `finally`
block; no audit `gap2auth_*` documents or users remain after a run.

## 2. Concurrent session maximum (`security.basic.session_maximum`)

Java uses `SessionManagementConfigurer.maximumSessions(resolveSessionMaximum(settingRepository))`
with a `SpringSessionBackedSessionRegistry` (`ClusterSessionRegistryImpl`). When a user already
holds at least the maximum number of unexpired sessions, the least recently used sessions are
marked expired (Spring Session's `SpringSessionBackedSessionInformation.EXPIRED` attribute).
The next API request for such a session is intercepted by `ConcurrentSessionFilter`, the
session is invalidated and the `SsoSessionInformationExpiredStrategy` answers HTTP 401 with
`status=EX000203` (`error.status.ex000203`).

Rust implementation:

- `apps/brainid-auth/src/session_limit.rs` — `ConcurrentSessionStore`, document/Spring-hash
  session parsing (including the expired marker) and the pure
  `enforce_concurrent_session_limit` selection (excludes the current session, expired
  sessions and other users; oldest `count - maximum + 1` sessions are marked expired).
- `apps/brainid-auth/src/infra.rs` — `RedisConcurrentSessions`, scanning the auth session
  namespace and writing the expired attribute through `SessionAttributes` (works for both
  Rust JSON documents and Spring Session hashes).
- `apps/brainid-auth/src/main.rs` — `enforce_session_maximum` resolves the setting from the
  snapshot settings and runs after successful login finalisation, MFA verification completion
  and remember-me authentication; `expired_session_middleware` rejects marked sessions on
  `/apis/**` with 401 `EX000203`, deletes the session and runs the session-destroyed
  notification hook.

Evidence: `BRAINID_E2E_SESSION_MAXIMUM=1 node rust/scripts/e2e-auth-residual.mjs
http://localhost:13991` temporarily sets the setting row (and restores it) and logs in twice:
the expired session gets `expiredStatus: 401`, `expiredBodyStatus: EX000203`, and the newest
session is authenticated (`newestAuthenticated: true`). The historical Java-vs-Rust run also
compared the normalized concurrency outcome (`concurrencyMatch: true`); Java needed a restart
to rebuild its filter chain after the setting changed (the setting is read at filter-chain
construction in Java; Rust reads it per login). The temporary row was deleted after the run
(`0` active `security.basic.session_maximum` rows).

Limitations: Rust sessions are discovered by scanning the session namespace, not through the
Spring Session principal-name index (that index remains intentionally unwritten for JSON
session documents). LRU ordering for Rust JSON documents uses `lastAccessTime` /
`authenticationTime` stored at login (never refreshed per request), while Spring hash sessions
use `lastAccessedTime`. Java runs session control during the initial authentication attempt
(before a required MFA challenge) and rotates the session id on remember-me authentication;
Rust runs it at login finalisation / MFA verify / remember-me completion without rotating the
remember-me session id.

## 3. Remember-me factor authorities

Java's `AuthRememberMeConfiguration` adds `FactorGrantedAuthority.withFactor("remember_me")`
(authority `FACTOR_remember_me`) to the authorities mapped by `TokenBasedRememberMeServices`.
Password/OTP/IdP authentications carry `FACTOR_PASSWORD`, `FACTOR_MAIL`, `FACTOR_SMS`,
`FACTOR_DINGTALK_OAUTH` or `FACTOR_FEISHU_OAUTH`.

Rust now stores `userType` and `authorities` in the `brainid.auth.authentication` session JSON
(`set_session_authentication` in `main.rs`), using `factor_authorities_for_provider` in
`login_flow.rs` (remember-me is exactly `FACTOR_remember_me`; password maps to
`FACTOR_PASSWORD`). `RedisOidcSessions::authentication` reads them into
`SessionAuthentication.authorities`, and `oidc_http.rs::load_principal` builds the OIDC
`FactorAuthority` list from them with the session authentication time, falling back to
`FACTOR_PASSWORD` only for legacy sessions without authorities. The Spring hash mapper
`spring_security_context_authentication` also reads Java's `authorities` (including typed
`FactorGrantedAuthority` entries), `providerType`, `rememberMe` and `userType`.

## 4. MFA verify and geo policy — Java parity, not re-evaluated

Java's `SsoAuthenticationSuccessHandlerTest.completesTheOriginalAuthenticationAfterMfaWithoutReevaluatingThePolicy`
explicitly verifies that `completeMfaAuthentication` never calls the policy evaluator; the
controller passes the original authentication snapshot. The previous GAPS note was therefore a
false gap: Rust also does not re-evaluate policies on `/login/mfa/verify`. The behaviour is now
pinned by `mfa::tests::mfa_completion_keeps_the_original_authentication_without_reevaluating_policy`
and this GAPS/equivalence wording was corrected.

## 5. Spring Security SecurityContext polymorphic session serialization — still open

`SsoSessionJacksonModule` (Jackson mixins for `UserDetails`/`WebAuthenticationDetails` plus
Spring Security's default typing) is still not ported for writing Java-compatible Spring
Session hash documents. Rust keeps writing its own JSON session documents and reads Spring
hash sessions mapped into that shape (now including authorities/userType/providerType).
Writing Spring Session hashes in Java's polymorphic format would also unlock principal-name
index registration for `ClusterSessionRegistryImpl`; it is left as a documented residual.

## 6. MaxMind geo provider — still open

`geoip.config` with provider `maxmind` is parsed but currently falls back to ip2region.
Java's `MaxmindGeoLocationParserImpl` needs the GeoLite2-City database (
`~/.brainid/ip/GeoLite2-City.mmdb`, downloaded at startup with a license `sessionKey` and
verified by SHA-256) and a MaxMind GeoIP2 reader. Neither a `.mmdb` fixture nor a license key
exists in this repository/environment, and adding a new MMDB reader dependency without a
database to test against would be unverified. Not implemented this round; the remaining gap
is documented in GAPS.md.

## Verification (this round)

- `cargo test -p brainid-auth` — 198 lib tests + 5 main tests, 0 failed
- `cargo clippy -p brainid-auth --all-targets -- -D warnings` — clean
- `cargo fmt -p brainid-auth -- --check` — clean
- `SERVER_SERVLET_SESSION_COOKIE_SECURE=false SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax`
  `rust-anything app replay . --build target/debug/brainid-auth` — auth 12/12 recorded cases
  passed
- `cargo test --workspace` — 1626 passed, 0 failed (snapshot after this round's auth edits,
  while other agents' tests were also present in the tree)
- `node rust/scripts/e2e-auth-residual.mjs http://localhost:13991` —
  audit checks pass (SQL + ES for login/logout/failure; historical Java-vs-Rust normalized match)
- `BRAINID_E2E_SESSION_MAXIMUM=1 node rust/scripts/e2e-auth-residual.mjs ...` — concurrency
  checks pass (`401 EX000203` for the expired session, newest session authenticated;
  historical Java-vs-Rust `concurrencyMatch: true`)

Workspace-level `cargo fmt --all --check`, `cargo clippy --workspace --all-targets -- -D
warnings`, `cargo test --workspace` and the 314 recorded replay cases are run by the lead
before final delivery; auth replay remains 12/12.
