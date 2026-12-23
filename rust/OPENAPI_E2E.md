# Open API end-to-end (scripted, Java vs Rust)

`rust/scripts/e2e-openapi-flow.mjs` drives the Java `brainid-open-api` bootJar and the Rust
`brainid-open-api` binary through the same HTTP sequence and compares normalized outcomes.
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
Redis keys. Redis keys written by Java are JDK-serialized (binary), so the cleanup runs a Lua
`EVAL` over `KEYS *` and removes keys or `brainid:openapi:access_token:` values containing
the fixture marker; a `SCAN pattern` would miss the binary keys. This also removes the Java
`brainidapp:basic::<clientId>` Spring Cache entry for the fixture app, so each run starts with the
same app lookup state. `--cleanup` removes the fixture without re-inserting it.

The flow script calls the seed script before each server run, so Java and Rust always see the same
fresh fixture and an empty token store. Call `--cleanup` when finished.

## How to run

Prerequisites: the local PostgreSQL, Redis (DB 9) and RabbitMQ/Elasticsearch middleware stack used
by the other E2E scripts; the Java bootJar (`./gradlew :brainid-open-api:bootJar`) and a built Rust binary
(`cargo build -p brainid-open-api`).

```sh
# Java original on 3988
bash rust/scripts/run-java-app.sh openapi 3988

# Rust binary on 3987 (another shell)
PORT=3987 target/debug/brainid-open-api

# Java-vs-Rust comparison (exit 0 only when match=true); seed/reset is automatic
node rust/scripts/e2e-openapi-flow.mjs http://localhost:3988 http://localhost:3987

# Rust-only self-check (all Rust checks must pass; prints the observed steps)
node rust/scripts/e2e-openapi-flow.mjs http://localhost:3987

# afterwards
node rust/scripts/e2e-openapi-seed.mjs --cleanup
```

Ports 3988/3987 are only a convention; the script takes any base URLs. `BRAINID_E2E_OPENAPI_DEBUG=1`
prints step names and HTTP statuses to stderr. The script prints one JSON summary; `match` is true
only when all compared steps are byte-for-byte equal after normalization, both servers pass all
their assertions and the cross-implementation checks pass.

## What is compared

The comparable flow has **116 normalized steps** and **113 assertions per server**. It exercises
all 20 routes of the Java Open API controllers: `POST /auth/access_token`, the 3 app-account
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
  creating for a missing user is allowed like Java, and the orphan row appears in the list.
- **User lifecycle**: create (defaults avatar, verified flags, expireDate 2116-12-31, formatted
  phone, no `lastUpdatePasswordTime` in list rows), list/get after create, `user_id`, disable/enable
  and status checks, delete + delete again, validations (`20006`, `20007`–`20010`, `20002`,
  `10007`, weak password `10002`), and error paths for admin/outside/missing user
  (`20001`, `10008`).
- **Organization lifecycle (Java-working paths)**: update a seeded child (name, displayPath, order,
  type, remark, enabled), children list after update, update a seeded leaf, delete an empty leaf,
  then get/external-id/delete again (`20002`), delete with children (`20004`), delete with
  members (`20005`), missing-parent/missing-id errors.
- **Scopes and organization allow-list**: the read-only app (`user:read`) can list users and
  gets `10006 insufficient_scope` on user create, organization get/create, app-account list and
  user disable. The no-organization app gets `10007 organization_not_allowed` for list/get/
  children/create but can still see its own empty app-account page.

Normalization: `requestId` is removed; `access_token` and UUIDs/timestamps in created rows are
placeholders; `result.list` is sorted by id because Java's HQL list query has no ORDER BY;
the reused `expires_in` is normalized to presence/range because it is the live Redis TTL
(seen as 7199/7200). Seeded timestamps remain literal in the step data and are asserted by the
checks (`2026-01-01T00:00:00`, `2026-01-02T00:00:00`).

## Redis access-token storage and interop

Java's `RedisAccessTokenStore` takes the auto-configured `RedisTemplate<Object,Object>`, whose default
serializers are `JdkSerializationRedisSerializer`: keys and values are Java ObjectStream
bytes, not UTF-8 strings/JSON. Round 15 changed Rust's `access_token.rs` to use the same
encoding:

- keys: `AC ED 00 05 74 <len> "brainid:openapi:[index:|access_token:]<value>"`;
- index value: a Java-serialized String with the token value;
- token value: a Java-serialized `cn.tolim.brainid.openapi.authorization.AccessToken` object with
  fields `clientId`, `expiresIn` (boxed `java.lang.Integer`) and `value`, including the Java
  computed serialVersionUID and the ObjectStream handle reference for the repeated `Ljava/lang/String;`
  descriptor. The codec handles modified UTF-8 (Java's `writeUTF` format) for keys/values.
- TTLs remain 7200s (`EX 7200` on both keys, `TTL` for the remaining lifetime).

Unit tests in `apps/brainid-open-api/src/access_token.rs` compare the encoder byte-for-byte with
golden bytes captured from a Java-issued Redis entry, decode those golden bytes, round-trip
non-ASCII modified UTF-8, and reject malformed/truncated streams. The Java-vs-Rust script's
`interop` block (4 checks) proves the shared store both ways:

1. reset fixture, let **Java** issue a token, call Rust `GET /account/user/list` with that token (200)
   and ask Rust's token endpoint for the same client (same token, positive TTL);
2. reset fixture, let **Rust** issue a token, call Java's user list with it (200) and ask Java's
   token endpoint (same token, positive TTL).

Before the codec fix Rust wrote plain UTF-8 keys/JSON values, so neither server could see the
other's tokens and a client token became invalid when traffic moved between implementations.

## Java defects found (reported separately, not part of match)

`javaDefects.steps` holds identical probes run against both servers after the comparable
flow; `javaDefects.reproduced` and `javaDefects.rustHealthy` are true in the captured run.
These are Java defects, not Rust gaps; Rust is deliberately **not** changed to reproduce them:

1. **`PUT /account/user/update` always answers `code=10002` (HTTP 200) and rolls back.**
   `UserServiceImpl.updateUser` builds two `AuditContext` `Target` objects; the
   `USER_DETAIL` one omits `name`, and `Target.name` is Lombok `@NonNull`: the setter throws
   `java.lang.NullPointerException: name is marked non-null but is null` inside the transaction.
   Probed on the seeded user: Java get after update still shows the old name; Rust returns `0` and
   updates the row (name, email, phone, avatar, idCard, address, remark, expireDate, status).
2. **`POST /account/organization/create` always answers `code=10002`.** Method `createOrg`
   calls `organizationRepository.save(entity)` _before_ setting `displayPath` and `path`; Hibernate
   flushes the insert immediately (assigned-id generation) and PostgreSQL rejects
   `null value in column "path_" of relation "brainid_organization" violates not-null constraint`
   (`DataIntegrityViolationException`, SQLState 23502). With the seeded fixture Java's
   `/{externalId}/id` after the failed create answers `20002`; Rust creates the org and resolves its id.
3. **`PUT /account/organization/enable/{id}` and `.../disable/{id}` always answer `code=10002`.**
   `OrganizationServiceImpl.updateStatus` has no `@Transactional` and the repository's `@Modifying`
   `updateStatus` query needs one: `InvalidDataAccessApiUsageException: No active transaction for update or delete query`.
   Java's children list keeps `enabled=true`; Rust flips it.
4. **Validation and media-type failures are mapped to `10002 internal_server_error` in Java.**
   `@Validated`/`@Valid` failures arrive as `MethodArgumentNotValidException` (malformed JSON
   as `HttpMessageNotReadableException`, a non-JSON content type as
   `HttpMediaTypeNotSupportedException`), none of which `OpenApiGlobalExceptionHandler` handles
   specifically; they fall into its `@ExceptionHandler(Exception.class)` and become `10002 系统内部错误`.
   Rust answers `10001 参数不合法` (or the localized Bean Validation messages joined with
   `; `) for empty create bodies, an invalid email, `current=0`/`pageSize=0` pagination, malformed
   JSON, and accepts a JSON body regardless of content type. Probes cover user/organization/
   app-account empty creates, bad email, bad page params and malformed JSON.

Two non-defect Java quirks were fixed in Rust this round (covered by comparable steps):

- `UserListResult.lastUpdatePasswordTime` is always absent in Java's list endpoint because
  `UserPO(UserEntity, String)` does not copy that entity field. Rust's list converter set it from
  the entity; it now emits `None` and a unit test pins this (`converters.rs`).
- Spring's `EnumConverterFactory` invokes `UserStatus.getStatus(code)`, which returns `null` for an
  unknown code, so `status=banana` is ignored and the full list is returned. Rust's query
  deserializer previously rejected the enum with `10001`; `UserListQueryParams.status` now
  deserializes leniently (`pojo/user.rs`, unit-tested) and `user-list-filter-unknown-status`
  matches Java.

## Captured result (2026-12-23)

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
