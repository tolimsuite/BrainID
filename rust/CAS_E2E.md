# UC CAS hosting end-to-end verification (Java vs Rust)

`rust/scripts/e2e-cas-flow.mjs` drives the real UC session through the hosted CAS 2.0
endpoints on both the Java original and the Rust port. It uses Node built-ins only, never
reads recorded cases, never prints secrets, tickets, PGTs or session ids, and compares
normalized outcomes. It complements the unit tests for `brainid-protocol-cas` and
`apps/brainid-uc/src/cas_hosting.rs` with a live proof against PostgreSQL, Redis DB 9,
Java `brainid-auth` + `brainid-uc` and the Rust `brainid-auth` + `brainid-uc` binaries.

## Fixture

`rust/scripts/e2e-cas-seed.mjs` (definition in `rust/scripts/e2e-cas-fixture.mjs`) upserts a
temporary CAS app and removes it again with `--cleanup`:

- `brainid_app`: id `fd0f10a0-0000-4000-8000-0000000000c1`, code `rt_cas_e2e_app`,
  name `RT CAS E2E App`, protocol `CAS`, template `CAS`, type `standard`,
  `authorization_type='all_access'`, `is_configured=true`, `is_enabled=true`. Every enabled
  UC user (including `parsonbyte`) therefore sees the app after the OIDC login and passes the
  CAS context filter's application-access check.
- `brainid_app_cas_config`: id `rt_cas_e2e_config`, service URLs
  `http://127.0.0.1:18099/cas/service` and `http://127.0.0.1:18099/cas/target`,
  `ticket_time_to_live=60000000000` (60s) and `pgt_time_to_live=28800000000000` (8h), stored
  in the Hibernate `Duration` nanosecond unit like the Java app writes them.
- `brainid_app_cert`: none. Java's `RedisCasTicketService` issues opaque `ST-`/`PT-`/`PGT-`
  tokens (48 random alphanumerics) backed by a Redis JSON `CasTicket`; it signs nothing. A
  signed assertion would belong to the JWT/SAML hosts, not to CAS.

Overrides: `BRAINID_E2E_CAS_CALLBACK_PORT` (default 18099; also affects the seeded service
URLs, so seed with the same value), `BRAINID_E2E_PG_CONTAINER`,
`BRAINID_E2E_PG_USER`/`BRAINID_E2E_PG_DB` (defaults `brainid-local-middleware-postgres-1`,
`brainid`, `brainid`), `BRAINID_E2E_REDIS_CONTAINER`, `BRAINID_E2E_REDIS_DB` (default 9).
The script starts a small local HTTP callback server on the fixture port for CAS proxy
validation and stops it before exit. `--cleanup` deletes the app, its CAS config, and both
`brainid:protocol:cas:*` and legacy `protocol:cas:*` Redis keys. The database rows must be
removed before `verify-replays.sh`, which replays recorded mgt app-list responses.

```sh
node rust/scripts/e2e-cas-seed.mjs
node rust/scripts/e2e-cas-seed.mjs --cleanup
```

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9), RabbitMQ and Elasticsearch stack; the Java
auth/UC bootJars; freshly built Rust binaries (`cargo build -p brainid-auth -p brainid-uc`), and
the fixture seeded before the servers start. Use the same server settings as
`rust/UC_OIDC_E2E.md` (`SERVER_SERVLET_SESSION_COOKIE_SECURE=false`,
`SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax`, matching `BRAINID_AUTH_CLIENTS_UC_SECRET` /
`BRAINID_AUTH_UC_CLIENT_SECRET`, and UC public URLs 1989 for the Java pair and 1988 for the
Rust pair):

```sh
# Java pair on 1990 (auth) and 1989 (uc), then Rust pair on 1991 (auth) and 1988 (uc)
node rust/scripts/e2e-cas-flow.mjs http://localhost:1990 http://localhost:1989 \
  http://localhost:1991 http://localhost:1988

# single pair (no cross-implementation steps), exits 1 on any failed check
node rust/scripts/e2e-cas-flow.mjs http://localhost:1991 http://localhost:1988

node rust/scripts/e2e-cas-seed.mjs --cleanup
```

Optional env: `BRAINID_E2E_ADMIN_USERNAME` / `BRAINID_E2E_ADMIN_PASSWORD` (defaults
`parsonbyte` / `Brainid@2026`), `BRAINID_E2E_CAS_DEBUG=1` (step names/statuses only), and the
Redis counter guard variables `BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD` (default
`localhost/6379/9`). As in `e2e-uc-oidc-client.mjs`, the guard snapshots and restores
`brainid:auth:login_failure:*` and `brainid:rate_limit:login:*` around the run; disable it with
`--no-redis-guard` or `BRAINID_E2E_REDIS_GUARD=off`.

## What is compared

For each server pair the script performs 30 assertions and records 30 normalized steps (27
without the cross-implementation block). The four-URL form compares every step by value:

1. **Anonymous CAS login** - HTML `GET .../cas/{app}/login?service=...` is 302 to
   `<uc>/login`; the JSON request is 401 with Java's protocol-entry-point message
   `Full authentication is required to access this resource`.
2. **Login** - the real UC OIDC client chain (`/oauth2/authorization/uc` -> auth authorize ->
   `public_secret` -> AES-GCM password login -> `/login/continue` -> authorize -> UC callback ->
   `session/current_user`) yields `parsonbyte` with both cookie-envelope slots (`auth`, `uc`).
3. **Ticket issue** - authenticated `GET .../cas/{app}/login?service=<registered>` is 302 to
   the service with `ticket=ST-<48 alphanumerics>`; the session cookie is unchanged.
4. **Live TTL layout** - the script reads
   `PTTL brainid:protocol:cas:ticket:<sha256(ticket)>` before validating: both sides store the
   ticket under Java's `brainid:` cache prefix with a 60-second TTL; the proxy granting ticket
   uses `brainid:protocol:cas:pgt:<sha256(pgt)>` with an 8-hour TTL.
5. **2.0 validation and single use** - `serviceValidate` returns XML
   `<cas:authenticationSuccess><cas:user>parsonbyte</cas:user>...` with `application/xml`; a
   replay returns the localized `INVALID_TICKET` authenticationFailure. p3 validation returns
   the attributes `userId`, `username`, `displayName` with the same values. Unknown ticket ->
   `INVALID_TICKET`, unregistered service -> `INVALID_SERVICE`, missing ticket ->
   `INVALID_REQUEST`.
6. **Cross-implementation tickets** - in the four-URL mode a Java-issued ticket is sent to the
   Rust UC `/serviceValidate` and a Rust-issued ticket to the Java UC; both validate the user
   and return success, and the issuing side then reports `INVALID_TICKET` because the peer
   consumed the shared Redis entry. This proves the two implementations share the exact
   key layout, not just independent parallel behaviour.
7. **Legacy `/validate`** - Java's filter returns `no\n\n` for a valid unused ticket because its
   `if (v1)` short-circuit runs before `writeV1Success`; Rust mirrors that quirk. Both still
   consume the ticket: a following `serviceValidate` answers `INVALID_TICKET`.
8. **CAS proxy flow** - `serviceValidate` with `pgtUrl` calls the callback with
   `pgtId=PGT-<48 alnum>` and `pgtIou=PGTIOU-<48 alnum>`, returns the `proxyGrantingTicket` IOU,
   `/proxy?pgt=...&targetService=<registered>` issues `PT-<48 alnum>`, and `/proxyValidate`
   returns success with the proxy chain `[serviceUrl]`; PT replay is `INVALID_TICKET`.
9. **Logout** - `/logout?service=<registered>` is 302 to the service; Java replaces the shared
   cookie envelope with the `auth` slot only (the UC session slot is removed) and Rust now does
   the same. UC `current_status` is anonymous, `current_user` is 401, a following CAS login is
   302 to `<uc>/login`, and anonymous `/logout` without `service` is 302 to `<uc>/login`.

Normalization replaces the server origins with `<auth>`, `<uc>` and `<app>`, turns dynamic
tickets/PGTs/IOUs into placeholders while checking their Java formats, masks `requestId`, parses
the CAS XML into kind/user/attributes/proxies and compares the normalized JSON. Cookie
observations are reduced to name + set/cleared and cookie-envelope slot names; no cookie, ticket
or session value is printed.

## Captured result (2026-12-22, round 13)

`node rust/scripts/e2e-cas-flow.mjs http://localhost:1990 http://localhost:1989 http://localhost:1991 http://localhost:1988`:

- `match: true`, `diffs: []`, **30 compared steps**, Java **30/30** checks and Rust **30/30**
  checks; `observations` on both sides: `authenticatedUser: "parsonbyte"`, `protocol: "CAS"`.
  The live TTL steps report `bucketSeconds: 60` and `bucketSeconds: 28800` on both sides.
- Single-pair runs: Java 27/27 checks and Rust 27/27 checks (`passed: true`).

## Round-13 verification

- `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets -- -D warnings` pass.
- `cargo test --workspace`: **1451 passed, 0 failed** on the final round-13 tree (includes the four
  new UC tests; UC 134, core 126).
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5).
- `e2e-cas-flow.mjs` four-URL run: `match: true`, 30 compared steps, 30/30 checks per side.

Running this script, like the other login E2Es, increments `parsonbyte`'s `auth_total` and sets
`last_auth_ip` through the real auth login. The recorded mgt responses expect `auth_total=180`
and `last_auth_ip='0:0:0:0:0:0:0:1'`, so `rust/record/mgt-repo/db-reset-flow.sh` now also restores
those two columns with the other parsonbyte fields; the seed `--cleanup` removes the CAS app,
config and Redis keys. If a replay pass is interrupted after a failed mgt case, run
`MGT_DB_RESET_CLEAN_ONLY=1 sh rust/record/mgt-repo/db-reset-flow.sh` before rerunning.

## Rust-vs-Java mismatches found and fixed

1. **CAS config durations were read as seconds instead of Hibernate nanoseconds**
   (`apps/brainid-uc/src/cas_hosting.rs`): `ticket_time_to_live` 60000000000 became 60 billion
   seconds, so `expires_at = now + 60e9 s` panicked on the first Rust ticket validation
   (`DateTime + TimeDelta overflowed`). `pgt_time_to_live` was likewise wrong. Both now use
   `chrono::Duration::nanoseconds`; unit test
   `reads_cas_config_durations_as_hibernate_nanoseconds`.
2. **Anonymous browser CAS login returned 401 JSON instead of the protocol login redirect**
   (`cas_hosting.rs`): Java's `UnauthorizedAuthenticationEntryPoint` sends HTML requests to
   `<uc>/login`, while Rust's `authenticate` error bypassed the protocol boundary. The handler
   now maps a 401 from `authenticate` through `protocol_unauthorized_response(&headers)`; unit
   test `unauthenticated_cas_login_uses_the_protocol_unauthorized_boundary`.
3. **Protocol JSON 401 message differed** (`apps/brainid-uc/src/protocol_support.rs`,
   `crates/brainid-core/src/web.rs`): Java's entry point writes
   `Full authentication is required to access this resource`; Rust wrote `Unauthorized`.
   `web::unauthorized_response_with_message` was added (keeping `web::unauthorized_response()`
   unchanged for the recorded business-401 profile) and the shared protocol boundary now uses
   Java's message; `builds_expected_redirect_or_json_unauthorized_response` asserts the body.
4. **CAS logout left the stale UC slot in the shared cookie envelope** (`cas_hosting.rs`): Java's
   `SecurityContextLogoutHandler` invalidates the session and removes the `uc` slot (leaving
   `auth`); Rust deleted the Redis hash but emitted no cookie change. The logout response now
   carries `web::SessionCookie(String::new())` when a session existed so the middleware drops
   the slot; unit test `logout_removes_the_uc_session_slot_only_when_a_session_existed`.
5. **CAS ticket Redis keys lacked Java's cache key prefix** (`cas_hosting.rs`): Java's
   `PrefixedStringRedisSerializer(cacheProperties.getRedis().getKeyPrefix())` writes
   `brainid:protocol:cas:ticket:<sha256>` / `brainid:protocol:cas:pgt:<sha256>`; Rust wrote
   unprefixed keys, so tickets were not shareable between the implementations. `RedisCasTicketStore`
   now prepends `brainid:` in every command; unit test
   `cas_ticket_store_keys_use_the_java_cache_prefix`. The cross-implementation steps and live TTL
   reads are the end-to-end proof (Java-issued ticket validated by Rust and vice versa).

## Known gaps / notes

- CAS has no signed service ticket: Java issues opaque random tokens stored in Redis (see
  Fixture). A signed-token end-to-end check fits the JWT/SAML hosts, not this CAS script.
- The Java HTML unauthorized entry point also stores the original request in an anonymous
  Spring Session (`BRAINID_SECURITY_SAVED_REDIRECT`). Rust's protocol boundary still redirects
  HTML requests without persisting that saved request; the script therefore does not compare the
  anonymous cookie jar of step 1 (already listed as a gap in `apps/brainid-uc/PROTOCOL_HOSTING.md`).
- CAS login/logout `submitError(400, message)` bodies (invalid/unregistered service on `/login` or
  `/logout`) are Spring Boot BasicError pages in Java and the shared `ApiError` JSON envelope in
  Rust, the same protocol-error-body gap noted for SAML in `PROTOCOL_HOSTING.md`. This script
  compares the validation XML failures (which Java writes directly and both sides match) and the
  successful redirects, not those 400 bodies.
- Passing `validate` (`v1`) always answers `no`, even for a valid ticket, because Java's filter
  short-circuits before `writeV1Success`; Rust matches the Java behaviour, which is why the
  script asserts `no` plus ticket consumption instead of `yes`.
- While writing this proof the same classes of gap were spotted in the other hosted protocols but
  are outside this CAS round's changes: `load_jwt_config` maps the nanosecond column straight to
  a seconds string, `load_saml_config` uses `Duration::seconds` on the nanosecond column, and the
  JWT/SAML hosting Redis keys use `protocol:jwt:` / `protocol:saml:` without Java's `brainid:`
  prefix. They need the same treatment when their own live E2E is built.
- The local fixture uses `127.0.0.1:18099` for both the service and the proxy callback, as Java's
  `isAllowedProxyCallback` requires the callback and service to share scheme/host/port. No HTTPS
  or cross-host service URLs are exercised.
- No rust-anything recordings were added for CAS (random tickets/sessions keep the HTTP bodies
  non-deterministic); the recorded 314 cases are unchanged.
