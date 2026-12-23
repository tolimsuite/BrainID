# brainid-open-api — Rust port notes

Port of `brainid-open-api` (Java controllers, services, POJOs, access-token store and filter)
into this axum application. Java sources remain the behavioural specification.

## Implemented

- **Envelope and error catalogue** — `response.rs` (`OpenApiResponse<T>`: `code`, `msg`,
  optional `result`, optional `requestId`), `status.rs` (`OpenApiStatus` with all 18 Java codes and
  i18n keys, `OpenApiException`, `OpenApiStatus::ALL`/`from_code`).
- **POJOs / serde models** — `pojo/`: access-token request/response, `AccessToken`
  (`client_id`, `value`, `expires_in`), app-account query/list/create models, organization
  create/update/child/detail/member models, user create/update/list/detail/query models,
  `PasswordInitializeConfig` notice channels, Java `@JsonFormat` date-time serialisation
  (`yyyy-MM-dd HH:mm:ss`) for `lastAuthTime`/`lastUpdatePasswordTime`, and Java-compatible
  `OpenApiPage<T>` (empty Spring page serialises as `{}` under Jackson `NON_NULL`).
  Request validation mirrors the Jakarta annotations/messages (`validate()` on each param).
- **Access token issuance and store** — `access_token.rs`: `AccessTokenStore` trait and
  `RedisAccessTokenStore` using the Java key prefixes (`brainid:openapi:access_token:`,
  `brainid:openapi:index:`), 7200 s TTL, index lookup, TTL reporting and delete;
  `authorization.rs`: `AuthorizationService::get_access_token` with blank checks, constant-time
  secret comparison, disabled-client handling, existing-token reuse by remaining TTL, and
  96-byte URL-safe base64 token generation. Redis payload is JSON with the `@JsonProperty`
  snake_case property names.
- **Access-token authentication filter** — `http.rs` middleware for every
  `/apis/brainid.tolim.cn/v1/**` route except `/auth/access_token`: reads
  `x-brainid-access-token`, validates the Redis token and enabled application, attaches
  `AuthenticatedApp`; missing/unknown/disabled tokens return the recorded 401
  `{code:"10005",msg:"access_token 无效"}`. The fallback still authenticates `/apis/...` paths
  first so the recorded unauthorised responses are unchanged.
- **Open API access context** — `access_context.rs`: scope enforcement (`user:read`,
  `user:write`, `organization:read`, `organization:write`, `app_account:read`,
  `app_account:write`), allowed-organization subtree expansion by `path_` (`/{id}/`),
  organization-membership user checks, and the delegation used by both services and tests.
- **Converters** — `converters.rs`: AppAccount/Organization/User converters (including
  phone normalisation, random avatar, default expiry 2116-12-31, localized organization type
  description in child results, `parseOrder` fallback 9999, `isLeaf` JSON name, create/update
  entity mapping, password encoding hook).
- **Services** — `service/`:
  - `AppAccountService`: list scope/app-id forcing and filtering, duplicate account/default
    checks, create, delete-by-app ownership.
  - `OrganizationService`: create (path/displayPath, parent leaf update), update (merge,
    display path rewrite, recursive descendant rewrite), enable/disable, delete (children/users
    checks, parent leaf), get, paged children, external-id lookup; all scope and allowed-org
    checks.
  - `UserService`: forced allowed-org / exclude-administrator listing, create (validation,
    phone/email/username uniqueness, Argon2id password encoding, password policy, user detail
    and org membership), get (admin exclusion, allowed check, `+area phone` formatting), update
    (uniqueness excluding self, merge, expired-locked re-enable, detail upsert), delete (user,
    detail, organization/group memberships), status change, `user_id` lookup priority, and
    `userParamCheck` semantics.
- **Password** — `password.rs`: `Argon2PasswordEncoder` with
  `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` parameters and `{argon2}` prefix;
  `CorePasswordPolicy` applying the shared `DefaultPasswordPolicyManager` validators against a
  setting snapshot (read-only user/history lookups).
- **PostgreSQL persistence** — `repository/`: SQLx implementations of the service store traits:
  app lookup by client id (JSON scope/organization columns), app account list/insert/find/
  soft-delete, organization CRUD/tree/leaf/status/member-subtree count, user full-row read/
  list with filters and `STRING_AGG` org paths/insert/update/detail/status/membership/
  soft-deletes. All queries are parameterised; citext columns are cast to text for case-
  insensitive comparisons. Writes set the audit columns like Spring Data auditing.
- **HTTP layer** — `http.rs` registers all 21 Java routes (access token, 3 app-account,
  8 organization and 9 user endpoints) plus the existing health/readiness routes. Errors from
  services go through one boundary (`service_error_response`) returning the Open API envelope
  with HTTP 200; OpenApiException maps to its catalogue code/message, validation failures to
  `10001` with localized violation messages, and other failures to `10002` (`内部错误`).

## Verification in this port

- `cargo test -p brainid-open-api`: **98 passed** — mirrors the Java unit tests for
  `AuthorizationEndpoint`, `AccessTokenAuthenticationProvider` behaviour via the access context,
  `OpenApiAccessContext`, `OpenApiOrganizationAccess`, converters, `UserCreateParam`,
  `AppAccountServiceImpl`, `OrganizationServiceImpl` and `UserServiceImpl`, plus status/catalogue,
  response, page and password tests.
- `cargo clippy -p brainid-open-api --all-targets -- -D warnings`: clean; `cargo fmt` clean.
- `rust-anything app replay rust/record/openapi-repo --build target/debug/brainid-open-api`:
  **5/5 recorded cases passed** (health, readiness, two unauthorised routes, invalid access-token
  client) with the recorded headers/cookies intact.
- Additional manual HTTP smoke against the local PostgreSQL/Redis exercised every new route
  (create/list/update/enable/disable/delete user, organization create/list/get/update/delete/
  external-id, app-account create/list/delete, valid and invalid access-token client, no-token
  401 and validation failure); all responses matched the Java envelope/field expectations and
  the test rows/tokens were removed afterwards.

## Known gaps / unverified parity

- **Transactions**: Java service methods are `@Transactional`; Rust persistence calls are
  separate statements on the pool. Multi-step writes (create user with detail + membership,
  update user + detail, delete user + detail + memberships, create organization + parent leaf)
  are not atomic yet.
- **Notifications**: `UserCreateParam.passwordInitializeConfig` (`enableNotice` /
  `noticeChannels`) is parsed/validated and `requested_notice_channels` exposes the decision,
  but the RabbitMQ welcome mail / SMS publishing from Java is not wired in this app.
- **Audit and locks**: `@Audit` events / `AuditContext` targets and the `@Lock` distributed
  locks are not emitted (audit annotations live outside this app's current scope).
- **Caching**: `OpenApiOrganizationAccess` `@Cacheable` (and app/org repository caches) is not
  replicated; every request reads organizations from PostgreSQL.
- **Redis compatibility**: Java's `RedisTemplate<Object,Object>` default serializers may store
  JDK-serialized keys/values; the Rust store uses the Java string key prefixes with plain
  strings and JSON token values (`client_id`, `value`, `expires_in`). Tokens are ephemeral;
  a token written by one runtime is not intended to be read by the other.
- **App-account domain errors**: Java throws communal `BrainIdException` subclasses
  (`AppAccountExistException`, `AppAccountNotExistException`, `AppDefaultAccountExistException`)
  whose advice precedence in the Java app was not observable in tests; the Rust boundary maps
  them to the Open API `10002` internal-error envelope. This mapping needs a recorded HTTP
  assertion to prove parity.
- **Password policy failure**: a rejected password maps to the generic `10002` envelope instead
  of surfacing the policy message; the Java advice precedence is likewise unverified.
- **Validation details**: Spring body validation (`MethodArgumentNotValidException`) and
  `ConstraintViolationException` have different message formatting/HTTP statuses; the Rust
  boundary returns HTTP 200 `10001` with the localized violation messages joined by `; `.
  The `@Email` annotation has no `validation.open_api.*` key; the port reuses the existing
  localized `validation.mgt.email.invalid` key.
- **Pagination sorts/filters**: only `current` and `pageSize` are parsed from the query string;
  Spring `sorts`/`filters` (`sorts[0]...`) are not parsed/validated. Java repositories in this
  module also ignore them when building `PageRequest`, so only invalid-sorter validation differs.
- **Unknown API path with a valid token**: the shared fallback returns HTTP 404 `{status:404}`
  (with authentication applied first) rather than rendering Spring Boot's default error page.
- **Error advice precedence**: `OpenApiGlobalExceptionHandler` catches both `OpenApiException`
  and generic `Exception`, while communal `GlobalExceptionHandler` also has handlers. The Rust
  mapping (OpenApiException -> envelope code, all other errors -> `10002`) is the intended
  documented choice, not yet proven by an HTTP recording.
- **Scheduled tasks**: the four core user maintenance `@Bean`s are defined only in
  brainid-auth and are started only by the Rust auth app; open-api does not start a runtime
  scheduler (see `rust/SCHEDULED_TASKS.md`). The communal MaxMind update task is not
  scheduled because Rust has no MaxMind provider port.

## Module map

- `src/main.rs` — process entry, pool/Redis state, axum server on `PORT` (default 1988).
- `src/lib.rs` — `AppState` and module exports (`router`).
- `src/http.rs` — handlers, authentication middleware and router.
- `src/access_token.rs`, `src/authorization.rs`, `src/access_context.rs` — token pipeline.
- `src/pojo/*`, `src/converters.rs`, `src/validation.rs`, `src/status.rs`, `src/response.rs`.
- `src/service/*`, `src/password.rs`, `src/repository/*` — business logic and PostgreSQL.
