# UC JWT and SAML hosting end-to-end verification (Java vs Rust)

`rust/scripts/e2e-jwt-flow.mjs` drives the real UC local session through the hosted JWT and SAML
endpoints on both the Java original and the Rust port. It uses Node built-ins only, never reads
recorded cases, never prints tokens, secrets, session ids or authorization ids, and compares
normalized outcomes. It complements the unit tests for `brainid-protocol-jwt`,
`brainid-protocol-saml`, `apps/brainid-uc/src/jwt_hosting.rs` and
`apps/brainid-uc/src/saml_hosting.rs` with a live proof against PostgreSQL, Redis DB 9,
Java `brainid-auth` + `brainid-uc` and the Rust `brainid-auth` + `brainid-uc` binaries.

## Fixture

`rust/scripts/e2e-jwt-seed.mjs` (definition in `rust/scripts/e2e-jwt-fixture.mjs`) upserts two
temporary apps and removes them again with `--cleanup`:

- `brainid_app`: id `fd0f10a0-0000-4000-8000-0000000000d1`, code `rt_jwt_e2e_app`, name
  `RT JWT E2E App`, protocol/template `JWT`, type `standard`, `authorization_type='all_access'`,
  `is_configured=true`, `is_enabled=true`.
- `brainid_app_jwt_config`: id `rt_jwt_e2e_config`, redirect URL
  `https://app.example.test/jwt/sso`, target link URL `https://app.example.test/jwt/target`,
  post-logout redirect URI `https://app.example.test/jwt/logout`, binding type `post`,
  subject type `user_id`, `id_token_time_to_live=300000000000` (300 s stored as Hibernate
  nanoseconds).
- `brainid_app_cert` (`rt_jwt_e2e_cert`, `using_type='jwt_encrypt'`): an RSA-2048 PKCS8 private
  key and SPKI public key generated at seed time (never committed).
- `brainid_app`: id `fd0f10a0-0000-4000-8000-0000000000d2`, code `rt_saml_e2e_app`, name
  `RT SAML E2E App`, protocol/template `SAML`, type `standard`, all-access, configured, enabled.
- `brainid_app_saml_config`: id `rt_saml_e2e_config`, SP entity id
  `https://sp.example.test/saml/metadata`, ACS URL `https://sp.example.test/saml/acs`, SLO URL
  `https://sp.example.test/saml/slo`, `assertion_time_to_live=300000000000` (Hibernate ns),
  `sign_assertion=true`, `name_id_format`/`name_id_value_type` NULL (Java/Rust defaults
  UNSPECIFIED/USERNAME), `require_signed_requests=false`, `encrypt_assertion=false`, and an
  openssl self-signed RSA-2048 `sp_signing_certificate` used to validate SP-signed LogoutRequests.
- `brainid_app_cert` (`rt_saml_e2e_cert`, `using_type='saml_signing'`): openssl self-signed
  RSA-2048 IdP certificate (`cert_`) and its PKCS8 private key.
- The SP private key for signing SP-initiated LogoutRequests is written to
  `$TMPDIR/brainid-saml-e2e-sp-key.pem` (mode 600; override with `BRAINID_E2E_SAML_SP_KEY`) and
  deleted by `--cleanup`. It is generated per seed and never committed.
- `--cleanup` also deletes `brainid:protocol:jwt:*`, legacy `protocol:jwt:*`,
  `brainid:protocol:saml:*`, legacy `protocol:saml:*`, and the Spring app cache keys for the two
  fixture apps (`brainidapp:basic::<code>`, `brainidapp:cert::*<appId>*`, jwt/saml config cache).
  Clearing `brainidapp:basic::rt_saml_e2e_app` is required if the seed is re-run while the Java
  server is running, because `AppRepository.findByCode` is `@Cacheable`.

Overrides: `BRAINID_E2E_PG_CONTAINER`, `BRAINID_E2E_PG_USER`/`BRAINID_E2E_PG_DB` (defaults
`brainid-local-middleware-postgres-1`, `brainid`, `brainid`), `BRAINID_E2E_REDIS_CONTAINER`,
`BRAINID_E2E_REDIS_DB` (default 9). As in the other login E2Es the script snapshots and restores
`brainid:auth:login_failure:*` and `brainid:rate_limit:login:*` around the run; disable with
`--no-redis-guard` or `BRAINID_E2E_REDIS_GUARD=off`. Each full flow logs in twice (once for
JWT, once for SAML), so the real auth login increments `auth_total` and sets `last_auth_ip`;
`rust/record/mgt-repo/db-reset-flow.sh` restores both columns.

```sh
node rust/scripts/e2e-jwt-seed.mjs
node rust/scripts/e2e-jwt-seed.mjs --cleanup
```

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9), RabbitMQ and Elasticsearch stack; the Java
auth/UC bootJars; freshly built Rust binaries (`cargo build -p brainid-auth -p brainid-uc`), and
the fixture seeded before the servers start (always use the same seed for both server pairs;
they share PostgreSQL/Redis and the fixture certificate). Use the same server settings as
`rust/UC_OIDC_E2E.md` (`SERVER_SERVLET_SESSION_COOKIE_SECURE=false`,
`SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=lax`, matching `BRAINID_AUTH_CLIENTS_UC_SECRET` /
`BRAINID_AUTH_UC_CLIENT_SECRET`, and UC public URLs 1989 for the Java pair and 1988 for the Rust
pair):

```sh
# Java pair on 1990 (auth) and 1989 (uc), then Rust pair on 1991 (auth) and 1988 (uc)
node rust/scripts/e2e-jwt-flow.mjs http://localhost:1990 http://localhost:1989 \
  http://localhost:1991 http://localhost:1988

# single pair (no cross-implementation steps), exits 1 on any failed check
node rust/scripts/e2e-jwt-flow.mjs http://localhost:1991 http://localhost:1988

node rust/scripts/e2e-jwt-seed.mjs --cleanup
```

The database and Redis rows must be removed before `verify-replays.sh` (the recorded mgt
app-list responses do not include the two extra apps). Optional env:
`BRAINID_E2E_ADMIN_USERNAME` / `BRAINID_E2E_ADMIN_PASSWORD` (defaults `parsonbyte` /
`Brainid@2026`), `BRAINID_E2E_JWT_DEBUG=1` (step names/statuses only) and the Redis guard
variables `BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD`.

## What is compared

For each server pair the script performs **32 assertions** and records **27 normalized steps**
(the four-URL form compares every step by value). Key steps:

1. **Anonymous JWT entry points** - HTML `GET .../authorize/jwt/{app}/sso` is 302 to `<uc>/login`;
   the JSON request is 401 with Java's protocol-entry-point message.
2. **Real UC OIDC login** - `/oauth2/authorization/uc` -> auth authorize -> `public_secret` ->
   AES-GCM password login -> `/login/continue` -> authorize -> UC callback -> `current_user`,
   yielding `parsonbyte` and both cookie-envelope slots (`auth`, `uc`).
3. **JWT SSO** - authenticated GET with `target_url` renders Java's `jwt_redirect` page: POST
   action is the configured redirect URL, the hidden `target_url` echoes the request value and
   the hidden `id_token` is a three-part compact JWS.
4. **JWT header/claims/signature** - the decoded header is exactly `{"alg":"RS256"}` (Nimbus does
   not emit `typ`); RS256 verification with the fixture public key succeeds; `iss` is
   `<uc>/apis/.../authorize/jwt/{app}/sso`, `sub` is the current user's `accountId` (user_id
   subject), `aud` is the app code, `exp-iat` is the configured 300 s. Tampered claims, a
   tampered signature and `alg=none` all fail verification.
5. **JWT authorization Redis layout** - `uid_to_authorizations:<sha256(authorizationId)>` holds the
   token with PTTL ~300 s; `cid_to_authorizations:<clientId>` contains the authorization id;
   `id_to_authorization:<id>` and `id_to_correlations:<id>` exist with the same TTL and the
   correlation set has exactly the four Java-shaped members. All keys use Java's `brainid:` cache
   prefix and the legacy unprefixed key is absent. (The uid key is hashed from the authorization
   id exactly like Java's `RedisJwtAuthorizationService.save`; Java's own `findByToken` looks up
   sha256(token), an original quirk not fixed in Java.) The stored `id_to_authorization` value is
   compared as Java's Jackson `JwtAuthentication` JSON: `@class`, numeric `issuedAt`/`expiresAt`,
   and a `principal` `UsernamePasswordAuthenticationToken` with typed authorities, credentials,
   `WebAuthenticationDetails` and the `UserDetails` object (same top-level/nested field sets as
   Java's record).
6. **JWT SLO** - a mismatched `post_logout_redirect_uri` yields 500 JSON `server_error` with
   `error_uri=https://brainid.tolim.cn` and the localized description; the configured URI gives
   302 to the app logout URL, removes the `uc` slot from the shared cookie envelope (leaving
   `auth`) and invalidates the UC session (`current_status` anonymous, `current_user` 401).
   Anonymous SLO with the configured URI still redirects.
7. **SAML metadata** - 200 `application/samlmetadata+xml;charset=UTF-8`; semantic comparison of
   entityID, `WantAuthnRequestsSigned=false`, protocol support enum, signing KeyDescriptor and
   X509 certificate bytes, the three NameID formats and both SSO and SLO bindings/locations.
   (Java OpenSAML serialization and the Rust hand-built XML differ in prefix/whitespace/namespace
   details; the script compares the parsed fields, not bytes.)
8. **SAML AuthnRequest SSO** - anonymous HTML is 302 to `<uc>/login`, JSON is 401; after a fresh
   OIDC login, a deflated Base64 GET AuthnRequest (fresh `_e2e_authn_<uuid>` id, SP issuer,
   Destination=`<uc>/.../sso`, ACS URL) answers 200 HTML with a POST form to the ACS URL, the
   echoed RelayState and a Base64 SAMLResponse.
9. **SAML response** - decoded XML has `Success`, correct `InResponseTo`, Issuer, ACS
   Destination, NameID `parsonbyte` with the unspecified format, bearer confirmation, audience
   `sp_entity_id`, AuthnContext, a 64-hex SHA-256 `SessionIndex`, attributes `userId`/`username`/
   `displayName`, and lifetimes `NotBefore=-30 s`, `NotOnOrAfter=+300 s` relative to
   `IssueInstant` (proves Hibernate ns TTL). The enveloped assertion signature verifies with the
   fixture certificate using an exclusive-C14N implementation (including Java's
   `InclusiveNamespaces PrefixList=xsd`) and the referenced digest also verifies.
10. **SAML replay cache** - replaying the same AuthnRequest is 400; Redis has
    `brainid:protocol:saml:replay:<sha256(appId:requestId)>` with a ~300 s TTL and the legacy
    unprefixed key is absent.
11. **SAML SLO** - a signed LogoutRequest whose NameID is not the current user is 400 and leaves
    the session authenticated. Authenticated GET `/slo/init` answers 302 to the configured SLO URL
    with a signed `SAMLRequest` redirect (verified RSA-SHA256, decoded LogoutRequest issuer/
    destination/NameID/format/ID/freshness), removes the `uc` cookie slot and invalidates the UC
    session. A signed SP LogoutRequest is answered with a 302 signed `LogoutResponse` redirect
    (verified signature, decoded issuer/destination/`InResponseTo`/`Success` and echoed
    RelayState); replaying it is 400. Finally an SP-sent SAMLResponse LogoutResponse is accepted
    and redirects to `<uc>/login`.

Normalization replaces the server origins with `<auth>`, `<uc>` and `<sp>`, converts dynamic
tokens, ids, signatures and timestamps to booleans/placeholders/deltas, masks `requestId`, and
compares normalized JSON. Cookie observations are reduced to name + set/cleared and the
`v1` envelope slot names; no cookie, token, authorization id or session id is printed.

## Captured result (2026-12-23, round 14)

`node rust/scripts/e2e-jwt-flow.mjs http://localhost:1990 http://localhost:1989 http://localhost:1991 http://localhost:1988`:

- `match: true`, `diffs: []`, **27 compared steps**; Java **32/32** checks and Rust **32/32**
  checks (re-run after gap-closure round 2 added the Java-shaped JWT authorization record check;
  the 31-check round-14 run is recorded below); `observations` on both sides:
  `authenticatedUser: "parsonbyte"`, `samlNameId: "parsonbyte"`.
- Recorded values on both sides: JWT header `{alg: RS256}`, `expMinusIat: 300`,
  `jwtAuthorizationRedis` all true with `uidTtlBucketSeconds: 300`,
  `idTtlBucketSeconds: 300`, `cidTtlBucketSeconds: 300`; SAML `notOnOrAfterSeconds: 300`,
  `conditionsNotBeforeSeconds: -30`, signature `signatureValid/digestValid/certificateMatches`
  all true (`covered: assertion`); replay cache `ttlBucketSeconds: 300`; SLO slots `["auth"]`.
- Single-pair Rust run: **31/31** checks passed (`passed: true`).

## Round-14 verification

- `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets -- -D warnings` pass.
- `cargo test --workspace`: **1474 passed, 0 failed** in the shared round-14 tree (includes the
  concurrent round-14 mail-delivery tests; UC is 136, protocol-jwt 13).
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5).
- `e2e-jwt-flow.mjs` four-URL run: `match: true`, 27 compared steps, 31/31 checks per side.

## Rust-vs-Java mismatches found and fixed

1. **JWT config TTL read as seconds instead of Hibernate nanoseconds** (`apps/brainid-uc/src/jwt_hosting.rs`):
   `id_token_time_to_live` is a `Duration` stored as a bigint nanosecond count (300000000000 for
   300 s); Rust mapped it straight to a seconds string, producing an exp ~9,500 years in the
   future. It now converts to `Duration.toSeconds()` like Java; unit test
   `reads_jwt_config_ttl_as_hibernate_nanoseconds`.
2. **SAML assertion TTL read as seconds instead of Hibernate nanoseconds** (`saml_hosting.rs`):
   `assertion_time_to_live` now uses `chrono::Duration::nanoseconds`; unit test
   `reads_saml_config_ttl_as_hibernate_nanoseconds`.
3. **JWT/SAML hosted Redis keys lacked Java's `brainid:` cache prefix** (`jwt_hosting.rs`, `saml_hosting.rs`):
   Java builds its templates with `PrefixedStringRedisSerializer(cacheProperties.getRedis().getKeyPrefix())`
   and `spring.cache.redis.key-prefix=brainid`; Rust wrote unprefixed `protocol:jwt:*` and
   `protocol:saml:replay:*` keys. The keys now start with `brainid:`; tests updated
   (`builds_java_compatible_redis_keys`, `replay_cache_key_matches_java_layout`). The live TTL
   steps and the legacy-key-absent checks prove the layout.
4. **JWT header had an extra `typ: JWT`** (`crates/brainid-protocol/brainid-protocol-jwt/src/token.rs`):
   Java's Nimbus `new JWSHeader(JWSAlgorithm.RS256)` serializes only `{"alg":"RS256"}`. Rust
   now emits the same header; the existing generator test asserts the decoded header.
5. **JWT authorization `uid_to_authorizations` key hashed the token instead of the authorization id**
   (`jwt_hosting.rs`): Java's `RedisJwtAuthorizationService.save` calls
   `getIdTokenToAuthorization(authorizationId)` (sha256 of the authorization id), so Rust now
   hashes the authorization id too. E2E compares `uidKeyPresent`, TTLs and correlation membership.
6. **JWT correlation-set members carried the `brainid:` prefix** (`jwt_hosting.rs`):
   Java's `RedisTemplate` prefixes the Redis key but its String value serializer writes set
   members without the cache prefix. Rust now stores the unprefixed `protocol:jwt:...` members in
   `id_to_correlations:<id>`; unit test extension asserts `member_without_cache_prefix`.
7. **JWT/SAML logout did not clear the UC slot from the shared cookie envelope** (`jwt_hosting.rs`,
   `saml_hosting.rs`, `protocol_support.rs`): Java's `SecurityContextLogoutHandler` invalidates the
   session so Spring Session drops the `uc` envelope slot. Rust deleted the Redis session but
   sent no cookie change. A shared `logout_redirect_response(location, had_session)` sets
   `web::SessionCookie(String::new())`; JWT SLO, SAML SLO init, SAML SLO (authenticated) and CAS
   logout now use it. E2E observes the envelope slots `["auth"]` after logout on both sides.

## Known gaps / notes

- Protocol HTML error bodies: JWT HTML 400 errors still return Java's Spring Boot Whitelabel page
  while Rust writes `[server_error] ...`; SAML `sendError(400, ...)` now uses the Spring Boot 4
  error dispatch JSON/whitelabel shape in Rust like Java (gap-closure round 2). The script
  compares success paths and the JSON JWT error bodies (`jwtSloInvalidRedirect`), and only the
  status for the SAML replay/bad-NameID 400 steps.
- Fresh-jar protocol responses: gap-closure round 2 made `brainid_core::web` skip Visit-Id for
  `/apis/.../authorize/` protocol paths, matching Java's security-filter-chain short-circuit;
  `rust/scripts/e2e-saved-redirect.mjs` compares fresh-jar cookie changes and passes. Older steps
  in this script still omit `cookieChanges` on some fresh-jar protocol steps, which is now only a
  recording granularity choice.
- Not exercised: JWT `binding_type=redirect` (GET) and `id_token_subject_type=app_user`;
  signed AuthnRequests / `require_signed_requests=true`; encrypted assertions;
  `name_id_value_type=email|user_id` (fixture leaves the SAML enum columns NULL so both sides use
  the documented defaults). The seeded JWT binding is `post` and subject is `user_id`.
- SAML SLO request requires a signature in both implementations (`requireSignature=true` in
  `SamlLogoutMessageDecoder`, independently of `require_signed_requests`); the fixture supplies an
  SP signing cert and the script signs its LogoutRequests. `decodeLogoutResponse` in both
  implementations validates Issuer against `sp_entity_id` and Destination against the configured
  `slo_url`; the SP-shaped LogoutResponse the script sends follows that validator.
- The fixture reuses Java's `brainid_app_cert` and hosts a self-signed cert; HTTPS and cross-host
  ACS/SLO URLs are not exercised (all app URLs are example.test placeholders and only locations/
  forms are decoded).
- No rust-anything recordings were added for JWT/SAML (random tokens, ids and signatures keep
  HTTP bodies non-deterministic); the recorded 314 cases are unchanged and still replay.
