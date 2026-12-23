# Open API end-to-end (scripted, Rust)

`rust/scripts/e2e-openapi-flow.mjs` drives the Rust `brainid-open-api` binary through the HTTP
sequence and checks normalized outcomes.
It uses Node built-ins only, never reads recorded cases, and never prints access tokens or
client secrets: token values become `<access_token>`, random ids become `<uuid>`, created-row
timestamps become `<timestamp>` and the remaining TTL becomes `<remaining>`.

## Fixture

`rust/scripts/e2e-openapi-seed.mjs` resets and upserts a disposable fixture described by
`rust/scripts/e2e-openapi-fixture.mjs`:

- applications `rt_openapi_e2e_app` (client `rt_openapi_e2e_client`, all six scopes,
  allowed organization `rt_openapi_e2e_org`), `rt_openapi_e2e_ro_app` (only `user:read`),
  `rt_openapi_e2e_disabled_app` (`is_enabled=false`) and `rt_openapi_e2e_noorg_app`
  (all scopes, empty `open_api_organization_ids`);
- organizations `rt_openapi_e2e_org` (parent, under `root`, leaf=false) and its children
  `rt_openapi_e2e_org_child` (has a member) and `rt_openapi_e2e_org_deletable` (empty leaf);
- users `rt_openapi_e2e_user1` (in the parent, phone `13800000001`, detail row, external id),
  `rt_openapi_e2e_user2` (in the child) and `rt_openapi_e2e_outside` (member of `root`, outside
  the allowed subtree), plus their `brainid_organization_member` rows.

The seed script uses `docker exec` for `psql` (PostgreSQL) and `redis-cli` (Redis). Defaults:
`brainid-local-middleware-postgres-1` / `brainid-local-middleware-redis-1`; override
`BRAINID_E2E_PG_CONTAINER`, `BRAINID_E2E_PG_USER` (`brainid`), `BRAINID_E2E_PG_DB` (`brainid`),
`BRAINID_E2E_REDIS_CONTAINER`, `BRAINID_E2E_REDIS_DB` (`9`).

`node rust/scripts/e2e-openapi-seed.mjs` hard-deletes the fixture rows (including rows created
through the API, matched by the `rt_openapi_e2e_` prefix), re-inserts them and deletes the fixture's
Redis keys. Redis token keys are JDK-serialized (binary), so the cleanup runs a Lua
`EVAL` over `KEYS *` and removes keys or `brainid:openapi:access_token:` values containing
the fixture marker; a `SCAN pattern` would miss the binary keys. This also removes the
`brainidapp:basic::<clientId>` cache entry for the fixture app, so each run starts with the
same app lookup state. `--cleanup` removes the fixture without re-inserting it.

The flow script calls the seed script before the run, so it always sees a fresh fixture and an
empty token store. Call `--cleanup` when finished.

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9) and RabbitMQ/Elasticsearch middleware stack used
by the other E2E scripts and a built Rust binary (`cargo build -p brainid-open-api`).

```sh
# Rust binary on 3987
PORT=3987 target/debug/brainid-open-api

# Run the checks (exit 0 only when the flow and behavior probes pass); seed/reset is automatic
node rust/scripts/e2e-openapi-flow.mjs http://localhost:3987

# afterwards
node rust/scripts/e2e-openapi-seed.mjs --cleanup
```

Port 3987 is only a convention; the script takes any base URL. `BRAINID_E2E_OPENAPI_DEBUG=1`
prints step names and HTTP statuses to stderr. The script prints one JSON summary; `passed` is
true when all flow assertions pass, and the process exits 0 only when `behaviorProbes.passed`
is true as well.

## What is checked

The flow has **116 normalized steps** and **113 assertions**. It exercises all 20 routes of the
Open API controllers: `POST /auth/access_token`, the 3 app-account
routes, the 8 organization routes and the 8 user routes (the committed contract also lists the
UC's `/account/change_*` routes; those are not owned by the Open API module).

- **Access tokens** (`POST /apis/brainid.tolim.cn/v1/auth/access_token`): JSON body
  `{"client_id":"...","client_secret":"..."}`. A valid client gets HTTP 200
  `{"access_token":"…","expires_in":7200,"code":"0","msg":"成功"}` with a 128-character URL-safe
  token (96 random bytes, base64url without padding); a second request returns the stored token
  and its remaining TTL. Wrong/blank credentials and unknown clients answer `code=10003`,
  a disabled app `code=10004`. Every token endpoint call returns HTTP 200 with the JSON envelope;
  failures carry only `code`/`msg` (plus `requestId`).
- **Authentication header**: protected routes read `x-brainid-access-token` (the OpenAPI
  `accessToken` API-key scheme), not `Authorization: Bearer`. Missing, invalid or
  Bearer-only credentials answer HTTP 401 with `{"code":"10005","msg":"access_token 无效"}`.
- **User reads**: page/list with `current`/`pageSize`, filters (`username`, `email`, `phone`,
  `status`, `dataOrigin`, `organizationId`, `inclSubOrganization`), page 2,
  get by id, `user_id` by externalId/username/phone/email, unknown/outside/admin/missing cases
  (`10008`, `20001`, success without result).
- **Organization reads**: get parent/child, children list (order, `isLeaf`, localized type, pagination),
  id by external id, missing/outside cases (`20002`, `10007`).
- **App-account reads and lifecycle**: empty page serialises as `result: {}`, list joins user
  and app fields (account, appId/name/protocol/template/type, userId/username, createTime), filters
  by userId/account/username/appName, another appId is `10004`; create (defaulted), duplicate
  account and second default both `10002`, delete then list-empty, delete again `10002`,
  creating for a missing user is allowed (no user-existence check), and the orphan row appears
  in the list.
- **User lifecycle**: create (defaults avatar, verified flags, expireDate 2116-12-31, formatted
  phone, no `lastUpdatePasswordTime` in list rows), list/get after create, `user_id`, disable/enable
  and status checks, delete + delete again, validations (`20006`, `20007`–`20010`, `20002`,
  `10007`, weak password `10002`), and error paths for admin/outside/missing user
  (`20001`, `10008`).
- **Organization lifecycle**: update a seeded child (name, displayPath, order,
  type, remark, enabled), children list after update, update a seeded leaf, delete an empty leaf,
  then get/external-id/delete again (`20002`), delete with children (`20004`), delete with
  members (`20005`), missing-parent/missing-id errors.
- **Scopes and organization allow-list**: the read-only app (`user:read`) can list users and
  gets `10006 insufficient_scope` on user create, organization get/create, app-account list and
  user disable. The no-organization app gets `10007 organization_not_allowed` for list/get/
  children/create but can still see its own empty app-account page.

Normalization: `requestId` is removed; `access_token` and UUIDs/timestamps in created rows are
placeholders; `result.list` is sorted by id (response order is not asserted);
the reused `expires_in` is normalized to presence/range because it is the live Redis TTL
(seen as 7199/7200). Seeded timestamps remain literal in the step data and are asserted by the
checks (`2026-01-01T00:00:00`, `2026-01-02T00:00:00`).

## Redis access-token storage

The token store uses the `JdkSerializationRedisSerializer` encoding: keys and values are Java
ObjectStream bytes, not UTF-8 strings/JSON. `access_token.rs` uses the same encoding:

- keys: `AC ED 00 05 74 <len> "brainid:openapi:[index:|access_token:]<value>"`;
- index value: a serialized String with the token value;
- token value: a serialized `cn.tolim.brainid.openapi.authorization.AccessToken` object with
  fields `clientId`, `expiresIn` (boxed `java.lang.Integer`) and `value`, including the Java
  computed serialVersionUID and the ObjectStream handle reference for the repeated `Ljava/lang/String;`
  descriptor. The codec handles modified UTF-8 (Java's `writeUTF` format) for keys/values.
- TTLs remain 7200s (`EX 7200` on both keys, `TTL` for the remaining lifetime).

Unit tests in `apps/brainid-open-api/src/access_token.rs` compare the encoder byte-for-byte with
golden bytes captured from a historical Java-issued Redis entry, decode those golden bytes,
round-trip non-ASCII modified UTF-8, and reject malformed/truncated streams.

Historical note: the removed Java-vs-Rust script had an `interop` block (4 checks) that let each
implementation issue a token and validated it with the other through the shared Redis store.
That cross-implementation mode was removed with Java; the Rust-only script no longer has an
`interop` block. Before the historical codec fix Rust wrote plain UTF-8 keys/JSON values, so a
client token became invalid when traffic moved between implementations.

## Behavior probes (former Java-defect paths)

After the flow the script resets the fixture and runs `runDefectProbes` on the routes that
historically failed in Java. In Rust the probes must succeed; the summary contains
`behaviorProbes: { passed, steps }` and the process exits 0 only when both the flow and the
probes pass:

1. `PUT /account/user/update` returns `code=0` and the seeded user shows the updated name.
2. `POST /account/organization/create` returns `code=0`; the created organization resolves by
   external id.
3. `PUT /account/organization/disable|enable/{id}` return `code=0` and the children list
   reflects `enabled=false`/`true`.
4. Empty create bodies for user/organization/app account, an invalid email, `current=0`
   pagination and malformed JSON answer `10001` (validation); the token endpoint accepts a JSON
   body sent with `content-type: text/plain` (`code=0`).

Historical context: the Java original answered `10002` on the user-update, organization-create
and organization enable/disable routes (an audit `Target` null-name setter, a null `path_`
insert, and an update outside a transaction) and mapped request-validation failures to `10002`
through its generic exception handler instead of `10001`. Rust completes the mutations and
answers `10001` with localized validation messages, so it is deliberately **not** changed to
reproduce those defects.

Two historical non-defect Java quirks were fixed in Rust (covered by flow steps):

- `UserListResult.lastUpdatePasswordTime` is always absent in Java's list endpoint because
  `UserPO(UserEntity, String)` does not copy that entity field. Rust's list converter set it from
  the entity; it now emits `None` and a unit test pins this (`converters.rs`).
- Spring's `EnumConverterFactory` invokes `UserStatus.getStatus(code)`, which returns `null` for an
  unknown code, so `status=banana` is ignored and the full list is returned. Rust's query
  deserializer previously rejected the enum with `10001`; `UserListQueryParams.status` now
  deserializes leniently (`pojo/user.rs`, unit-tested) and `user-list-filter-unknown-status`
  matches Java.

## Historical Java-vs-Rust comparison (2026-12-23, before Java removal)

The Java-vs-Rust comparison mode (`match`, `diffs`, `interop`) was removed together with the
Java implementation. The Rust-only script runs the same flow assertions plus the behavior
probes against one base URL and prints `passed`, `checks` and `behaviorProbes`; the capture
below is kept as historical parity evidence.

`node rust/scripts/e2e-openapi-flow.mjs http://localhost:3988 http://localhost:3987` -> exit 0:

- `match: true`, `diffs: []`, **116 compared normalized steps**, Java **113/113**
  checks, Rust **113/113** checks;
- `interop.passed: true`, 4/4 cross-implementation token checks;
- `javaDefects.reproduced: true`, `javaDefects.rustHealthy: true`;
- observations: token length 128, token reused on the second call, created user found in list,
  for both servers.

The existing five recorded `brainid-open-api` rust-anything cases (health, readiness and the
three 401/10003 profiles) still replay unchanged. No recorded success case was added this round:
the access token is random and the fixture needs SQL/Redis seeding, which the scripted E2E covers
without making `verify-replays.sh` depend on the extra fixture.
