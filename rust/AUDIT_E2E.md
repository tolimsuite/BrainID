# Audit publication and Elasticsearch query parity (gap-audit)

This round wires the documented audit gap from `rust/EQUIVALENCE.md` §5: Rust mutations now
publish `brainid_audit` rows and daily Elasticsearch documents, and the management console's
audit list, user-login audit list and analysis endpoints read Elasticsearch through the ported
`AuditQueryFactory` instead of the relational approximation.

## What changed

- `crates/brainid-audit`
  - `elasticsearch.rs`: an asynchronous Elasticsearch HTTP client. It creates the
    `brainid-audit-template` index template once, writes documents to
    `brainid-audit-YYYY.MM.DD`, converts `AuditQuery` to ES bool filter/sort/aggregation JSON,
    and parses hits/totals/terms/date-histogram buckets. Timestamps are written with millisecond
    precision, matching Spring Data's `Instant` serialization (Java's repository reader rejects
    microsecond-only formats).
  - `runtime.rs`: `AuditRuntime` records an `AuditEvent` to SQL (`brainid_audit`) and then to the
    daily ES index, with the same sanitation and failure semantics as Java's `AuditEventListener`
    (canonical SQL row survives an ES failure; background publication never fails the request).
  - `request.rs` + `geo/`: request context helpers: browscap-compatible fallback user agent,
    trusted-proxy-aware `X-Forwarded-For` client IP resolution, and the same bundled ip2region
    lookup/district mapping used by the management console.
- `apps/brainid-mgt/src/audit.rs`: an axum audit middleware with a static route table for all
  **79** `@Audit`-annotated management endpoints. It captures the Java parameter map (including
  the request DTO's absent properties as `null`, matching Jackson), response envelope as
  `result`, success/fail status, actor/auth type, targets, request/session id, user agent and
  geo location. Targets are resolved from the same DB entities the Java services put into
  `AuditContext` (including pre-handler snapshots for deletes and post-response ids for creates).
- `apps/brainid-open-api/src/audit.rs`: the same middleware/spec table for all **10** `@Audit`
  Open API endpoints. The actor is the access-token client id with Java's `UserType.USER`
  default, matching `AuditEventPublish.buildActor(principal instanceof String)`.
- `apps/brainid-uc/src/audit.rs`: the same middleware/spec table for all **14** `@Audit` UC
  endpoints, reading the local Spring-Session-style principal from Redis (actor id/type/auth
  type, session id) without touching the protocol flows owned by other agents.
- `apps/brainid-mgt/src/handlers/audit.rs`, `handlers/analysis.rs`, `handlers/account.rs`:
  `/audit/list`, `/user/login_audit/list`, `analysis/overview`, `analysis/authn/quantity`,
  `analysis/authn/hot_provider`, `analysis/authn/zone` and `analysis/app/visit_rank` now query
  Elasticsearch via `AuditQueryFactory`, `ElasticsearchAuditClient` and the ported
  `AuditDataConverter` (with a DB-backed `AuditUserRepository`).
- `apps/brainid-mgt/src/admin_guard.rs`: `AdminIdentity` now also carries the principal user
  type and the authentication provider type, so audit actors get Java's `auth_type`.
- `apps/brainid-mgt/src/state.rs`, `apps/brainid-open-api/src/lib.rs`, `apps/brainid-uc/src/lib.rs`:
  `AppState.audit: brainid_audit::runtime::AuditRuntime` built from the existing pool and
  `BRAINID_ELASTICSEARCH_URIS` (fallback `SPRING_ELASTICSEARCH_URIS`, default
  `http://localhost:9200`).
- `rust/scripts/e2e-audit.mjs`: Rust-only end-to-end audit check.

## E2E evidence

Prerequisites: local PostgreSQL/Redis/Elasticsearch and the Rust `target/debug/brainid-mgt`
binary. Start the server and run the checks:

```sh
export PATH="$HOME/.cargo/bin:$PATH"
PORT=3997 target/debug/brainid-mgt
node rust/scripts/e2e-audit.mjs http://localhost:3997
```

The script seeds the shared admin session, performs `PUT /authn/mfa/config`, finds the indexed
audit document by the response `requestId`, checks the normalized
ES source (actor, event type/param/content/result/status, session id, user agent, geo location),
checks the corresponding `brainid_audit` SQL row matches the ES document, and checks
`GET /audit/list?userType=admin&eventType=brainid:event:save_mfa_configuration` contains the new
document. It repeats
with `POST /authn/authentication_policy/create` (which exercises target publication for
`authentication_policy`) and deletes the created policy afterwards. Dynamic fields
(`id`, `request_id`, `@timestamp`, `event.time`, `result.requestId`, random target id and the
created policy id) are normalized; the MFA param and null-filled policy DTO param are
recorded.

Historical Java-vs-Rust capture (2026-12-23, before Java removal; the comparison mode was
removed with the Java implementation):

```
Seeded shared mgt admin session.
Running Java: http://localhost:3998
Running Rust: http://localhost:3997
{
  "match": true,
  "checks": 8,
  "policyScenario": { "checks": 3, "name": "rt_audit_e2e_policy_…", ... },
  ...
}
```

Historical manual analysis probe against the Java and Rust servers (fixed window `2026-12-01 00:00:00` to
`2026-12-24 23:59:59`): `/analysis/overview`, `/analysis/authn/quantity` (48 buckets),
`/analysis/authn/hot_provider` (2 buckets), `/analysis/authn/zone` (0),
`/analysis/app/visit_rank` (4) were equal modulo `requestId`.

## Verification

- `cargo test --workspace`: **1564 passed, 0 failed** (2026-12-23).
- `cargo clippy -p brainid-audit -p brainid-mgt -p brainid-open-api -p brainid-uc --all-targets --no-deps -- -D warnings`: clean.
- `cargo fmt --all --check`: clean.
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5),
  exit 0 (2026-12-23; run after the other gap agents' verification). mgt's recorded audit-list
  cases are empty-result queries and continue to match with the ES-backed implementation.

## Gap-closure round 2 — browscap UA parsing and failure audit

Changes (details in `crates/brainid-audit/GAPS.md`):

- `crates/brainid-audit/src/user_agent.rs` ports browscap-java 1.5.1 (wildcards, rule
  ordering, COMMON-literal filters, `?`) over the bundled browscap-6001008 ruleset,
  projected to the six audit fields and embedded zlib-compressed
  (`resources/browscap/browscap-6001008.tsv.z`, 3.3 MB; regenerated from the jar's CSV by
  `rust/scripts/gen-browscap-data.py`). `parse_user_agent` now returns Java's values
  for Chrome/Safari/Firefox/Edge/Samsung/Opera/ChromeOS/iOS/Android/IE and all-Unknown
  for a missing/empty header.
- Failed-request audit `result` is now the Java Jackson shape of the thrown exception
  (`brain_id_exception` / `open_api_exception`) instead of the HTTP response envelope;
  `constraint_violation_exception` stores `property:message,...`. mgt attaches the
  `BrainIdException` to the response extensions so the middleware sees its code,
  status and additional information. `stackTrace` is `[]` (the E2E removes it).
- Java `AuditContext.setContent` failure suffixes are ported for all setContent sites
  (user group/user/app access policy/app account/app group/app/save config/idp bind/
  identity provider/identity source/administrator, plus Open API user not-exist text).
- Failures no longer publish targets; `/app/save/config` records `UPDATE_APP`
  (`brainid:event:app:update`) like the Java annotation; mail-template target only on
  create with the MailType display name; open-api USER_DETAIL target has a null name
  (`Target.name: Option<String>`).
- Nested DTO null-fill (`passwordInitializeConfig`, `passwordResetConfig`) and the Open
  API `enableNotice=false` default are applied to the audit parameter map.

`rust/scripts/e2e-audit.mjs` also covers a Chrome User-Agent MFA mutation (asserts the parsed
`user_agent` document equals the expected Chrome fields) and five failure scenarios: missing user
group delete (400 `user_group_not_exist`), missing IdP delete, missing app access policy
disable, missing administrator disable, and save-config for a missing template. For each
it checks the normalized ES document (event type/status/content, exception-shaped result
without `stackTrace`, targets, actor, UA, geo, param) and the SQL row.

Historical Java-vs-Rust capture (2026-12-23, Java mgt 13001 vs Rust mgt 13002):

```
Seeded shared mgt admin session.
Running Java: http://localhost:13001
Running Rust: http://localhost:13002
{ "match": true, "checks": 15, "policyScenario": { "checks": 3, ... },
  "browserUserAgentChecks": 2, "failureChecks": 5, ... }
```

- `cargo test --workspace`: **1627 passed, 0 failed** (includes the 10 new audit tests).
- `cargo clippy --workspace --all-targets -- -D warnings`: clean.
- `cargo fmt --all --check`: clean.
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5),
  exit 0 (run after the audit changes).

## Known remaining limits

See `crates/brainid-audit/GAPS.md`.
