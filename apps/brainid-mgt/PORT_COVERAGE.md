# brainid-mgt Rust port coverage

This iteration ports the management console's application-layer contracts for users,
organizations, user groups, app management (including access policies, accounts and
templates), identity sources/sync, audit/analysis queries, session management, user
profile flows, and the remaining settings surface. Java sources remain the behaviour spec.

## Serde POJOs (`src/models/`)

- `account.rs`: user results/list/batch/audit results, group results, organization
  root/child/search/tree/get/batch results, user create/update/reset/merge params,
  organization create/update params, group create/update params, position update.
- `app.rs`: app list/get/create results, app create/update/save-config params, app groups,
  app access policies, app accounts, app certificates, templates, IdP bindings.
- `setting.rs`: security basic/defense policy, password policy, weak-password entries,
  administrators, mail/SMS provider & template, storage and geoip configs.
- `authn.rs`: authentication policy results/params/queries, region options, MFA config,
  identity providers, initialize-admin params.
- `identitysource.rs`: identity source config/get/list/sync/event records and queries.
- `analysis.rs`: overview, login method, app visit rank and `AnalysisQuery::time_interval()`.
- `profile.rs`: update-info, change-password, prepare/change phone & email,
  prepare/forget password requests.

Records are camelCase, optionals are omitted on the HTTP wire via `services::wire`
(matching `spring.jackson.default-property-inclusion=NON_NULL`), `@JsonFormat`
date-times serialise as `yyyy-MM-dd HH:mm:ss`, dates as `yyyy-MM-dd`, and enums use the
communal code values that Java exposes with `@JsonValue`.

## Pure service logic (`src/services/` and support modules)

- `account.rs`: user result conversions and area-code phone formatting; user create
  defaults/phone splitting; user update merge and `expired_locked` re-enable rule;
  organization result conversions, tree building, display-path recalculation,
  descendant detection, move (ancestor guard, leaf flags, subtree path updates).
- `app.rs`: app list/get result conversion with fallbacks; update merge and open-api
  scope validation; group association add/remove diff; app group conversions; template
  list/form-schema over `ApplicationServiceLoader`.
- `setting.rs`: security-basic defaults/reads, defense-policy defaults and CSP syntax
  validation, password-policy values (complexity codes, custom weak-password
  normalisation), mail/SMS/storage/geoip provider config builders and readers,
  URL normalisation, HTML escape/unescape, embedded mail content and templates, SMS
  template bundles, administrator result conversions/update rules, MFA normalisation.
- `authn.rs`: authentication-policy validation (user scope, time range, regions, deny +
  MFA), entity rebuild, subject/region condition replacement, result conversion, region
  catalogue, MFA supported/sorted methods, identity-provider type metadata, category
  validation, config conversion, redirect URI construction.
- `wire.rs`: `ApiRestResult` success/error envelopes with Jackson-style null removal.
- `password.rs`: Spring-compatible Argon2id encoder (Spring defaults) and password-policy
  validation through the shared `brainid-core` password policy manager with settings and
  password history.
- `otp.rs`: Redis-backed OTP store (Spring-compatible keys); mail/SMS publishers publish JSON to
  the `brainid.events` RabbitMQ exchange (`brainid.mail.send` / `brainid.sms.send`) when
  `SPRING_RABBITMQ_*` is configured and fall back to log-only when it is not.
- `repository/application.rs`: SQLx implementations of the ten `brainid-application-core`
  repository traits (app, account, group association, access policy, cert and the five
  protocol configs) and `build_application_loader` for OIDC/JWT/CAS/Form/SAML.
- `geo/`: ip2region xdb IPv4 searcher over the bundled `ip2region.xdb`, with the Java
  `District` province/city code tables ported into `district.rs`.

## Wired axum handlers (`src/handlers/`, admin-session guarded)

Every route below is behind `admin_guard`: it parses the shared v1 session cookie slot
`mgt`, reads `brainid:mgt:session:sessions:{id}` from Redis and requires an `admin`
principal; unauthorised requests return the recorded 401 envelope and cookies. Health,
readiness, `session/current_status` and `synchronizer/event_receive/{code}` stay public.

- Settings: security basic get/save; defense policy get/save; password policy get/save
  and weak password library; mail provider config/save/disable/test; SMS provider
  config/save/disable/test; storage config/save/disable; geoip config/save/disable and
  `get_location`; mail template list/detail/custom save/disable; SMS template list.
- Administrators: list/get/create/update/delete/enable/disable/param_check/reset_password.
- Users: list (query filters, paging, org path aggregation), not-in-group list, get,
  batch_get, param_check, create, update, enable/disable/unlock, delete, batch_delete,
  merge, reset_password, otp, idp_bind, unbind_idp, login_audit/list.
- User profile: change_info, change_password, prepare/change phone, prepare/change email,
  forget_password_code, prepare_forget_password, forget_password.
- User groups: list/create/update/get/delete, member list/add/remove.
- Organizations: get_root/get_child/get/batch_get/search/search tree/create/update/
  delete/enable/disable/move with path & leaf maintenance.
- Authentication: authentication-policy list/get/regions/create/update/delete/enable/
  disable; MFA get/save; identity-provider list/get/create/update/enable/disable/delete.
- Apps: list/get/create/delete/update/enable/disable; save/get config; template list/
  form_schema; certificate list; access-policy list/create/delete/enable/disable;
  account list/create/delete/activate_default/deactivate_default; group list/get/create/
  update/delete/remove_association/{id}/app_list.
- Identity sources: list/get/create/update/delete/enable/disable, save/get config,
  config_validator, event record list, sync execute/history_list/record_list, and the
  public 5-method `synchronizer/event_receive/{code}` endpoint (wired to the real post-processors).
- Analysis: overview, authn quantity/hot_provider/zone, app visit_rank.
- Audit: list, types/{user_type}. Session management: list, remove.

SQL uses `sqlx` runtime parameterised queries (`QueryBuilder` binds for optional
filters); no request string is interpolated into SQL. Provider secrets are encrypted
through `brainid_support::util::aes` with the `security.aes_secret` setting when saving
mail/SMS/storage/geoip configuration (app-account passwords use the same helper).

## Flow-recorded mutations (round 5)

`rust/record/mgt-repo/inputs.jsonl` now drives 40 sequential flow cases (91 mgt cases
total with the 51 GETs). They replay against both the Java original and the Rust build;
`rust/record/mgt-repo/db-reset-flow.sh` restores state before every server start by
deleting the flow rows and their SQL audit rows, deleting the matching Elasticsearch
audit documents (after a 2s settle for asynchronous indexing), and clearing the
`brainidorganization::*` / `brainiduser::*` Redis cache entries.

- `mgt-flow-01..05`: user group create → list capture → get → delete → list-after.
- `mgt-flow-06..16`: authentication policy create (id captured from `/result`) → list →
  get → update (new name, priority, effect DENY) → get → disable → get → enable → get →
  delete → list-after.
- `mgt-flow-17..23`: organization create → get_child capture → get → search → delete →
  get_child/search-after.
- `mgt-flow-24..31`: user group + member add (admin test user id literal) → member list →
  remove → empty member list → delete group → list-after.
- `mgt-flow-32..40`: user create → list capture → get → disable → get → enable → get →
  delete → list-after.

Java-parity fixes from these flows:
- organization create/update ignore `desc` (the Java converters never map it to
  `remark_`), so `OrganizationResult.remark` is omitted.
- user list rows omit `lastUpdatePasswordTime` because Java's `UserPO` copy constructor
  does not copy it from the entity (the model field still serializes when set).
- The flow reset clears Redis caches and waits for async ES audit indexing; without this,
  a flow pass leaves stale organization cache / ES audit rows that make the second
  original pass differ.

Not recorded:
- organization `enable`/`disable`: the Java service calls the repository `updateStatus`
  without `@Transactional`, so the original answers HTTP 500 ("No active transaction for
  update or delete query"). Rust keeps the working implementation.
- organization `update` / `move` and administrator create/update/reset_password cannot be
  expressed as flows: their resource id travels in a JSON body or query parameter and
  rust-anything flow bindings only substitute complete path segments.

## Round 6 additions (app management + identity-source flows)

`rust/record/mgt-repo/inputs.jsonl` now drives 88 flow cases (139 mgt cases in total).

- `mgt-flow-41..56`: OIDC app create → list (captures `app_id` from `/result/list/0/id`) →
  get → get config → disable/get → enable/get → delete → list-after → get-after; template
  list with name filter and form-schema for CAS/FORM/JWT/SAML (all Java templates return
  no schema).
- `mgt-flow-57..78`: seeded fixed app (`fd0f10a0-0000-4000-8000-000000000001`,
  `RT Flow Seed App`, template CAS) for config get → save → get-after, certificate list
  (and usingType filter), app access-policy create → list(capture) → disable → enable →
  delete → list-after, and app account create → list(capture) → deactivate default →
  activate default → delete → list-after. `db-reset-flow.sh` recreates the seed app, CAS
  config row and cert row before each server start and cleans all flow app rows,
  identity-source rows, audit SQL/ES docs and `brainidapp*`/`brainidids::*` caches.
- `mgt-flow-79..88`: identity-source create (captures `identity_source_id`) → list →
  get → get config → disable/get → enable/get → delete → list-after.

Flow-binding limitation: rust-anything only substitutes captures into complete path
segments, so `app/save/config`, `app/update`, `access_policy/create` and `account/create`
(ids in JSON body) and query-param id endpoints (`cert/list`, `access_policy/list`,
`account/list`) cannot consume the captured id. Those app endpoints are covered via the
fixed seeded app; `identity_source/save/config` and `identity_source/update` remain
unrecorded. `identity_source/config_validator` is unrecorded because Java's DingTalk
validator calls the live DingTalk API.

Java-parity fixes found by these flows:
- app list/get fill a blank icon from the template icon and a blank list remark from the
  template description (Java `AppConverter`); fixed in `handlers/app.rs`.
- `app/get` omits `openApiScopes`/`openApiOrganizationIds` when the DB column is NULL;
  Rust previously emitted `[]`; app save now persists NULL for empty sets to match Java.
- Java/Hibernate stores `Duration` config columns as nanoseconds (CAS/OIDC/JWT/SAML TTLs);
  mgt's app-config repository now reads/writes nanoseconds.
- CAS/form JSON columns (`service_urls`, `other_field`) are read with `::text` casts.
- OIDC create defaults use Java `HashSet` iteration order for `clientAuthMethods` and
  `authGrantTypes`; empty `postLogoutRedirectUris` is omitted (null in Java).
- Java compression selects the lowercase `Vary` only when the pretty-printed Jackson JSON
  body reaches 1024 bytes; `brainid-core::web` now measures the Jackson pretty layout
  instead of an approximate compact-byte threshold (fixed `mgt-auth-07-app-list`).
- identity-source create ignores `remark` (Java's create converter never copies it).
- `rust/scripts/verify-replays.sh` exports `BRAINID_SERVER_UCPUBLICBASEURL` (1989) and
  `BRAINID_SERVER_MGTPUBLICBASEURL` (1898) for the mgt replay so protocol endpoint URLs
  in the new config recordings resolve like the Java runner.

## Round 7 additions (remaining flow gaps)

`rust/record/mgt-repo/inputs.jsonl` now drives **189 mgt cases** (66 non-flow:
55 authenticated GETs + 5 public + 6 CSRF cases; plus 123 flow steps).

- `mgt-flow-89..90`: fixed seed app (`fd0f10a0-...0001`) `PUT app/update` with the
  id in the JSON body (name, icon, authorization type, remark, group association,
  open-api scopes/orgs), then `GET app/get/{id}` after.
- `mgt-flow-91..99`: fixed seed identity source (`...0003`) `identity_source/update`
  → get → get config (before) → `identity_source/save/config` (DingTalk basic
  config + strategy + job config) → get config after → get configured → delete →
  get-after → list-after.
- `mgt-flow-100..103`: fixed seed user group (`...0004`) update → get → delete →
  list-after. `mgt-flow-104..109`: fixed seed app group (`...0005`) get →
  `app_list` → update → get → delete → get-after.
- `mgt-flow-110..113`: `setting/security/basic/save` → get → save defaults → get.
- `mgt-flow-114..117`: `setting/security/password_policy/save` → get → save
  defaults → get. `mgt-flow-118..121`: `setting/security/defense_policy/save` →
  get → save defaults → get (reuses the default CSP so headers stay stable).
- `mgt-flow-999-seed-app-delete` / `...get-after`: cleanup flows that delete the
  fixed seed app at the end of every pass. `rust-anything` evaluates cases in
  lexicographic name order, so names that must run last use the `999` prefix.
- `mgt-auth-47..55`: authenticated GETs for authentication-policy regions, IdP
  list, organization batch_get, user batch_get, user/administrator param_check,
  user notin_group_list, app-group get and app-group app_list.
- `db-reset-flow.sh` now seeds the fixed identity source/user group/app group,
  deletes all flow rows, clears the new setting rows (`security.basic.*`,
  `password.policy.*`, `security.defense_strategy.*`) and the
  `brainidsetting::*` Redis cache, and removes the new audit event types from
  SQL and Elasticsearch. After all flows the seeds are deleted again; after the
  last replay run the shared Postgres was cleaned to its pre-existing state.
- `postprocess-recording.py` reapplies deterministic wildcards after recording:
  cookie `Expires`, Visit-Id/CSRF cookie values, wall-clock timestamps and
  UUIDs that only partly differed between the two recording passes. Volatile
  `authTotal` / `todayAuthnCount` values use self-contained flow captures, and
  the audit list case now filters with a non-existent username so
  concurrent login audits from the shared DB cannot shift its rows.

Java-parity fix found by the new param_check flows: `wire::ok_response` now
mirrors `ApiRestResult.RestResultBuilder`: a successful HTTP response whose
`result` is `Boolean.FALSE` carries `message: "unknown_exception"` instead of
the success message. Added a unit test in `services/wire.rs`.

Round 11 recorded administrator update/delete/reset/create, IdP CRUD, user update/batch/merge,
profile flows, organization update/move, identity-source sync execute, provider and
mail-template saves (see the Round 11 section at the end). Still uncovered: organization
enable/disable (Java 500), administrator get-after-delete (Java 500 BasicError body),
storage/geoip saves, OTP send endpoints and `config_validator` (external DingTalk/Feishu calls).

## CSRF enforcement

`apps/brainid-mgt/src/csrf_policy.rs` and `brainid-core::csrf` enforce the Java
`MgtSecurityConfiguration` CSRF rules on unsafe `/apis/brainid.tolim.cn/v1/**` methods:
cookie `__Host-Csrf-Cookie-9gw1t3s3`, header `brainid-csrf` plain equality (XOR
`_csrf` query/form fallback when the header is absent), safe methods skipped, and the
`synchronizer/event_receive/{code}` path ignored exactly like
`withCsrfConfigurerDefaults(PathPatternRequestMatcher.pathPattern(EVENT_RECEIVE_PATH + "/{code}"))`.
Failures return Java's `403 application/json` BasicError body
`{timestamp,status:403,error:"Forbidden",path}` (lower-case OpenID `Vary`, no Visit-Id
cookie) or `302 /403` for HTML `Accept` (`MgtAccessDeniedHandler`), and a fresh CSRF
cookie is still issued when the request had none. Recorded cases `mgt-csrf-01..06` cover a
missing token, wrong header, missing header with cookie, anonymous request (CSRF before
admin auth), HTML redirect, and an allowed `POST user_group/create` with a matching token
(`rt_flow_csrf_allowed`, cleaned by `db-reset-flow.sh`).

## Known gaps (not faked)

## Session termination after password changes and administrator actions

`src/session_termination.rs` calls the shared `brainid_core::security::session_termination`
helper to expire the Spring Session entries a username owns in the `brainid:mgt:session`
and `brainid:auth:session` namespaces. It resolves both JSON-encoded and plain principal-index
members (Spring Session 4 writes JSON strings), deletes the session and `sessions:expires:`
hashes (skipping expired Spring hashes like `getAllSessions(..., false)`) and removes both
member encodings. Wired like Java:

- `user/profile/change_password` and `user/profile/forget_password`: expire mgt sessions for the
  username (Java `UserProfileServiceImpl.removeSession`, mgt namespace only).
- `setting/administrator/create`, `delete`, `disable` and `reset_password`: expire mgt sessions
  for the administrator username (Java `AdministratorServiceImpl.removeSession`).
- `user/reset_password`, `user/disable`, `user/delete`, `user/batch_delete` and `user/merge`:
  expire both auth and mgt sessions (Java `UserServiceImpl.terminateSessions`,
  `UserMergeServiceImpl`).

Unlike Java's `executor.execute` fire-and-forget calls, the Rust handlers await the Redis
cleanup and propagate a Redis error. Recorded cases do not call these mutating endpoints, so
the seeded mgt/auth replay sessions are unaffected. `setting/security/basic/save` now matches Java
`SecuritySettingServiceImpl.saveBasicConfig`: after the settings commit it calls the
shared `expire_all_sessions_except` helper to expire every active mgt session except the
caller's session id (carried on `AdminIdentity` by the admin guard). Recorded basic-save
flows keep the caller's session, so the following steps stay authenticated.

- Audit event publication is not wired: new mgt mutations do not write `brainid_audit`
  rows. `audit/list` and analysis queries read the relational `brainid_audit` table as a
  SQL approximation of the Elasticsearch queries (no histogram zero-fill over empty
  buckets, no ES scoring). `user/login_audit/list` is read from the same table.
- Session management scans the mgt session namespace and skips sessions without
  `authentication.details` (matching Java's NPE-driven skip). Ordering of multiple
  sessions follows Redis iteration, not Java's HashMap iteration order. Username lookup and
  session removal decode Spring Session's JSON-encoded principal-index members (`"uuid"`),
  using the shared `decode_principal_index_member`, so quoted session ids resolve and are
  actually removed.
- Identity-source config is stored as plain JSON; legacy Java encrypted/default-typed
  (`@class`) values are stripped on read but ciphertext fields are not decrypted.
  Identity-source sync/event post-processors are wired: sync execute publishes the Redis
  event, the mgt Redis listener runs the locked manual sync through the real SQL-backed
  user/department/event post-processors, event receive applies callback changes, and a
  Spring-cron scheduler runs the job sync (see `crates/brainid-synchronizer/GAPS.md` and
  `rust/IDP_SYNC_E2E.md`). Event receive resolves the registered source bean from the
  shared registry (so provider token caches are shared across requests); the controller-
  level `@Lock` aspect is ported (see the round-18 section below).
- OTP mail/SMS delivery publishes JSON to RabbitMQ when `SPRING_RABBITMQ_*` is configured
  (see `rust/RABBITMQ_TRANSPORT.md`); without that configuration the old log-only publishers
  remain. Round 13 starts the lapin consumer runtime in this app (anonymous config-refresh and
  session-revoked queues, mail/SMS queues and DLQs); session-revoked removes
  `brainid:oidc:client-session:mgt` registry entries and the matching `brainid:mgt:session`
  sessions, and admin-driven auth-session terminations publish session-revoked messages. The
  SMTP mail delivery and Aliyun/Tencent/Qiniu SMS delivery are wired in the consumers (rounds
  14 and 15; see `rust/MAIL_DELIVERY.md` and `rust/SMS_DELIVERY.md`). Mail provider
  config/language lookup and publisher-side SMS template lookup (`template_code`/`content`)
  are not wired; the SMS consumer resolves templates from the stored config. The mail provider
  test endpoint now sends through SMTP (or returns `error.core.mail.not_configured`), and the
  SMS provider test endpoint builds the Java test event and sends through RabbitMQ or directly
  through the configured provider.
- `password.rs` keeps its local Spring-compatible Argon2id encoder, and now verifies legacy
  `{bcrypt}`/`{pbkdf2}` hashes through the shared `brainid_support::security::password` facade
  (bcrypt 0.19; Spring Security's 310000-iteration PBKDF2-HMAC-SHA256 hex salt+hash format).
- Java side effects not ported in wired routes: application-context
  cache refresh (config-refresh messages are consumed and logged, but mgt reads settings per
  request so it registers no cache callback), CSP update after storage save, audit publication,
  and encryption-at-rest default-typing compatibility for legacy values.
- Full Salvation CSP grammar validation is approximated by syntax/duplicate/directive
  checks; unusual directives accepted by Salvation may differ.
- No MaxMind downloader (ip2region only). GeoIP lookups use the bundled xdb + District
  table; an invalid or unroutable IP returns the provider/ip base object like Java.
- Persistence calls live in the HTTP modules rather than a separate repository layer.

## Verification

- `cargo fmt -p brainid-mgt --check`
- `cargo test -p brainid-mgt`
- `cargo clippy -p brainid-mgt --all-targets -- -D warnings`
- `bash rust/scripts/verify-replays.sh` — all recorded HTTP cases pass: **272 mgt
  cases** (66 non-flow + 206 flow steps), auth 12, uc 25, openapi 5 (314 total).
- Workspace checks after round 8: `cargo fmt --all --check`, `cargo clippy
  --workspace --all-targets -- -D warnings`, `cargo test --workspace` (1369
  passed, 0 failed).
- Round 10 verification: `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets -- -D warnings` pass; `cargo test --workspace` **1390 passed, 0 failed**; `bash rust/scripts/verify-replays.sh` **231/231** (mgt 189 retained incl. basic-save flow with session sweep).

## Round 11 additions (remaining flow gaps recorded)

`rust/record/mgt-repo/inputs.jsonl` now drives **272 mgt cases** (66 non-flow: 55
authenticated GETs + 5 public + 6 CSRF; plus 206 flow steps = the previous 123 plus 83
new `mgt-flow-z01..z85` steps after dropping two Java-500 admin-get-after cases). New
flows use the `z` prefix so they sort after every pre-existing flow case under
rust-anything's lexicographic evaluation (an earlier `mgt-flow-122+` numbering
interleaved with, and broke, the old organization flow).

- `mgt-flow-z01..z15` (admin): seeded administrator (`...0006`) get → update
  (email/phone/avatar/remark) → get → `reset_password` (Base64URL new password) → disable →
  get → enable → get → delete (demotes to user) → create from seeded plain user (`...0007`)
  → get → list(filter) → delete.
- `mgt-flow-z16..z36` (authn IdP): create (captures `idp_id`) → list → get → disable → list →
  enable → list → delete → list-after; seeded fixed IdP `...0013` get → update → get → list →
  disable → list → enable → list → delete → get-after. `z26/z27`: seeded user IdP bind
  `...0017` (third-party user `...0018` linked to the seeded IdP) unbind, then `user/idp_bind`
  returns `[]`.
- `mgt-flow-z37..z46` (user): seeded user get → update (email, phone, fullName, nickName,
  avatar, idCard, address, remark, expireDate 2030-12-31, status) → get → `reset_password`
  (Base64URL) → get → `batch_delete?ids=` → get-after → `user/merge` seeded source/target →
  get target/source.
- `mgt-flow-z47..z59` (organization): seeded org get/child get → update (rename updates child
  displayPath; desc ignored) → gets → root child list → move under seeded parent → gets
  (parent/child paths) → move back → gets.
- `mgt-flow-z60..z61`: `identity_source/sync/execute` on seeded enabled source `...0012` with
  `basic_config` (`is_configured=false` so Java's startup registry skips the unencrypted
  fixture) → sync history list.
- `mgt-flow-z62..z69`: mail provider save (customize) → get → SMS provider save (qiniu,
  config includes provider and templates for `bind_phone`/`bind_phone_success`) → get →
  mail template save_custom(welcome_mail) → get custom → disable_custom → get default.
- `mgt-flow-z70..z85` (current admin profile): change_info → get → change_password →
  prepare_change_phone → change_phone (seeded OTP 123456) → prepare_change_email →
  change_email (seeded OTP 654321) → get → prepare_forget_password (seeded OTP 111222) →
  forget_password → second forget_password returns `result:false` with `message:"操作成功"` →
  forget_password_code; then the mail/SMS providers are disabled again.
  `db-reset-flow.sh` seeds those OTP keys in Redis with a future score, restores parsonbyte's
  original profile/password/history row and clears the OTP/profile-token keys and the
  `FORGET_PASSWORD_TOKEN_ID` session attribute.

Seeds added to `db-reset-flow.sh` (removed again by the same script): users
`...0006..0009, ...0014, ...0015`, orgs `...0010, ...0011, ...0016` (order 999998/999999 so
they sort after the old flow-17 org), third-party user `...0018`, user IdP bind `...0017`,
authn IdP `...0013` (dingtalk_oauth config with its Java `@class` wrapper so the Java get
works), identity source `...0012` (`basic_config` JSON, `is_configured=false`), plus
cleanup of 26 new audit event types in SQL + Elasticsearch and a broader `brainidsetting:*`
Redis pattern (Spring cache `setting:email:template` keys were not covered by `brainidsetting::*`).

`db-reset-flow.sh` also gained a cleanup-only mode (`MGT_DB_RESET_CLEAN_ONLY=1`): deletes,
parsonbyte restore and cache cleanup run, inserts/OTP seeds are skipped. `verify-replays.sh`
uses it after the mgt replay so the next run (and the auth login-config recording, which
expects zero identity providers) starts from the pristine pre-round-11 baseline.
`mgt-auth-04-user-list` and `mgt-auth-53-user-notin-group-list` now filter to one seeded user:
Java's user list has no ORDER BY (PostgreSQL row order changed after autoanalyze), so a
multi-row response cannot be replayed deterministically.

Java-parity fixes found by these flows:
- Message provider setting names were `message.provider.email/sms`; Java uses
  `message.setting.email_provider/sms_provider` (save→get was reading a different row).
  Fixed + unit test.
- `sms_provider/config` GET now decrypts the stored secret (Java `ContextService` does) and
  keeps the detail `provider` field; unit test added.
- `ApiRestResult.ok(false)` (static factory) keeps the success message, unlike
  `RestResultBuilder` which yields `unknown_exception`. Added `wire::ok_factory_response` for
  `user/profile/forget_password` + unit test.
- Identity-provider `config_` is a Postgres `json` column: insert/update need `$n::json` and
  reads need `config_::text` (String binds failed with a SQL type error → 500). Fixed in
  `handlers/authn.rs`.
- IdP `redirectUri` must include the API prefix (`/apis/brainid.tolim.cn/v1/login/{type}/{code}`)
  like Java `LOGIN_PATH`; fixed `identity_provider_login_path` + test.
- Custom mail template detail includes `name` (custom converter only; default has none):
  added `name: Option<String>` to `EmailTemplateResult`.

Still uncovered: organization enable/disable (Java `OrganizationRepository.updateStatus` has
no transaction → 500; Rust keeps the working implementation), administrator get-after-delete
(Java returns the 500 BasicError body, not the ApiResult envelope),
`identity_source/config_validator` (live DingTalk/Feishu), storage/geoip saves, OTP send
endpoints.


- Round 11 verification: `cargo fmt --all --check` pass; `cargo clippy --workspace --all-targets -- -D warnings` pass; `cargo test --workspace` **1404 passed, 0 failed**; `bash rust/scripts/verify-replays.sh` **314/314** (auth 12, uc 25, mgt 272, openapi 5).
## Round 18 — misc residual gaps (gap2-misc-residual)

### Controller-level `@Lock` aspect (mgt, uc, open-api)

- `crates/brainid-core/src/lock.rs` ports Java `LockAspect`/`RedisLock`/`RedisLockLease`/
  `BrainIdLockException`: `sha256(declaringType + "#" + methodName + argsJson)` suffix under
  the Java key layout `brainid:lock:keys[namespace:]<suffix>` (Java concatenates the
  namespace without an extra separator when blank), an optional namespace, the annotation's
  lease (1800 s default; `time <= 0` falls back to the 30 s `DEFAULT_LEASE`), renewal at
  TTL/3 with a 1 ms floor, and compare-and-delete/compare-and-PEXPIRE Lua scripts.
  `acquire_request_lock` reads the body, computes the argument JSON from the matched route
  metadata and acquires the lease; `throwException` maps to a 500 error carrying
  `error.support.lock.processing` (Java throws `BrainIdLockException`).
- Generated route metadata (`apps/brainid-{mgt,uc,open-api}/src/lock_specs.rs`) covers all
  94 Java `@Lock` controller methods (mgt 80 incl. `user/otp` with namespace `otp`, open-api
  11, uc 4): body, path variable, query, `String[]` query and model-attribute argument
  order. `lock_middleware.rs` in each app applies the lock after authentication/CSRF and
  before the handler, releases it after the response and logs release failures with
  `log.support.lock.release_failed`.
- The lock key JSON uses canonical `serde_json` serialization of the request body and
  placeholder strings for the two servlet request/response arguments of `session/remove`;
  Java hashes Jackson's POJO field order, so cross-language lock-key hashes are not
  byte-identical. Lock exclusion within the Rust fleet (same method + same arguments) is
  identical, as is the TTL/renewal/release behaviour. `@Lock(spEL=...)` is not implemented;
  no Java annotation uses it.
- Tests: 9 in `brainid_core::lock` (suffix/key layout, argument JSON, fake-Redis lease
  renewal/release, conflict/`throwException=false`, matched-path router integration).

### Other residual fixes

- **Spring cron**: `crates/brainid-synchronizer/src/cron_expression.rs` ports Spring 7.1
  `CronExpression` completely (`L`, `L-n`, `LW`, `nW`, `dL`, `d#n`, lists mixing Quartz and
  plain terms, macros, ranges/steps/names, `?`), verified against Java for edge cases;
  `CronSyncTaskScheduler` uses it (`next_after`). See `crates/brainid-synchronizer/GAPS.md`.
- **Identity source registry**: mgt `AppState.identity_sources` holds the registry created
  by `IdentitySourceSyncRuntime`; the public event receive endpoint now resolves the
  registered source bean (shared provider token caches) and returns
  `identity_source_not_exist` when absent, instead of constructing a source per request.
- **Listener dispatch**: the Redis listener spawns a task per message
  (`IdentitySourceEventListenerRunner::dispatch_detached`), matching Spring Data Redis's
  task executor, so a slow manual sync no longer delays later events.
- **SMS providers**: Tencent responses without a `SendStatusSet` entry now abort delivery
  (no `SmsResponse`/record) like Java's uncaught AIOOBE/NPE; Qiniu non-2xx responses are
  failures even with a `message_id`; Qiniu sends `QiniuJava/7.19.0` and uses 10 s/30 s
  connect/read timeouts; Tencent uses the SDK's 60 s connect timeout. See
  `rust/SMS_DELIVERY.md`.
- **MGT login/logout audit helpers**: `apps/brainid-mgt/src/auth_audit.rs` ports
  `LOGIN_MGT` SUCCESS (authentication content, admin actor, MGT target), `LOGIN_MGT` FAIL
  (`<failure message>: <username>`, admin actor, no targets) and `LOGOUT_MGT` SUCCESS
  (MGT target), with tests.

### Known remaining gaps after round 18

- **MGT interactive OIDC client flow is implemented** in `src/oidc_client/` (authorize,
  callback, RP-initiated logout, back-channel logout, MGT namespace session store, admin
  principal, OIDC client session registry, `LOGIN_MGT`/`LOGOUT_MGT` audit call sites) plus
  `session/current_status` / `session/current_user`; see `MGT_OIDC_CLIENT.md` and
  `rust/MGT_OIDC_E2E.md` (Java-vs-Rust `match: true`, 20/20 checks each side).
- **Scheduled maintenance tasks**: Java defines the four core task beans only in
  brainid-auth's `SsoSecurityConfiguration`; the Rust auth app now starts them on its own
  Spring-cron scheduler with the `@Lock` keys/leases, repositories and SQL (see
  `rust/SCHEDULED_TASKS.md`), so mgt/uc/open-api intentionally do not start them. The
  communal `UpdateMaxmindTaskConfiguration` `@Scheduled` task is not scheduled because Rust
  has no MaxMind provider port (documented gap), and the local `brainid_user.status_`
  `varchar(20)` schema cannot store the 23-char `password_expired_locked` code in either
  runtime. Controller @Lock is fully wired.
- `@Lock` key suffix differs from Java for non-identical Jackson serialization (see above).
- Other app-level residuals listed elsewhere in this document remain (audit/list SQL/ES
  approximations, CSP grammar approximation, no MaxMind downloader, legacy encrypted
  identity-source values, etc.).

### Verification

- `cargo fmt --all --check`, `cargo clippy --workspace --all-targets -- -D warnings` clean.
- `cargo test --workspace`: **1626 passed, 0 failed** (was 1564 before this round).
- `bash rust/scripts/verify-replays.sh`: **314/314** (auth 12, uc 25, mgt 272, openapi 5).
- `node rust/scripts/e2e-idp-sync.mjs`: all checks passed after the registry/concurrency
  changes (109 checks incl. scheduled cron sync, lock skip, event receive).

## MGT OIDC client (gap3-mgt-oidc-client)

- `src/oidc_client/`: `authorize` (`/oauth2/authorization/mgt`), `callback`
  (`/login/oauth2/code/mgt`), `logout` (`POST /apis/.../logout`), `back_channel_logout`
  (`POST /logout/connect/back-channel/mgt`), `jwt.rs` (auth JWKS ID/logout-token validation),
  `store.rs` (MGT session namespace `brainid:mgt:session` + OIDC registry
  `brainid:oidc:client-session:mgt`, Redis and in-memory stores), and a fake-auth test suite.
- `src/handlers/session.rs`: `session/current_status` now derives `authenticated` /
  `require_reset_password` from the MGT session security context; `session/current_user` returns
  the Java admin result with desensitized email/phone. `src/admin_guard.rs`: 401s for an existing
  anonymous/non-admin session no longer rotate the session cookie.
- Startup validates the MGT client secret/base URL (`BRAINID_AUTH_MGT_CLIENT_SECRET`,
  `BRAINID_SERVER_MGTPUBLICBASEURL`); `verify-replays.sh` and `e2e-idp-sync.mjs` pass the local
  default secret. `LOGIN_MGT`/`LOGOUT_MGT` SUCCESS audit rows are published by the callback/logout
  handlers; failed OIDC callbacks log only, matching Java (no `LOGIN_MGT` FAIL row).
- Tests: `cargo test -p brainid-mgt oidc_client` (16), `handlers::session` current-status test,
  `admin_guard` cookie test. Live Java-vs-Rust: `rust/scripts/e2e-mgt-oidc-client.mjs`
  (`match: true`, 17 compared steps, 20/20 checks per side) — see `rust/MGT_OIDC_E2E.md`.
- Full verification: `cargo fmt --all --check`, `cargo clippy --workspace --all-targets --
  -D warnings`, `cargo test --workspace`, `bash rust/scripts/verify-replays.sh`.
