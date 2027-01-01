# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- The project's display names are `大脑 ID` (Chinese) and `BrainID` (English). Use `大脑 ID`
  for the Chinese Feishu release card title and `BrainID` for the repository, package
  identifiers, and English copy.
- Use these canonical service labels in documentation, UI copy, comments and release notes:
  - `AUTH` (`brainid-auth`, `web/apps/auth`, `@brainid/auth`) — 认证中心 / Authentication Center.
  - `UC` (`brainid-uc`, `web/apps/uc`, `@brainid/uc`) — 用户中心 / User Center.
  - `MGT` (`brainid-mgt`, `web/apps/mgt`, `@brainid/mgt`) — 管理后台 / Admin Console.
  - `Open-API` (`brainid-open-api`) — 开放平台 / Open Platform.
  Do not call them 登录中心 / 认证服务 / 管理端 / 管理台 / 管理控制台 or 开放 API 服务.
  Reserve `Open API` for the business API and its scopes, and `OpenAPI` for the
  specification and contract; binary names, crate names, package names and route codes stay
  unchanged.
- The backend is a Rust Cargo workspace at the repository root: four applications under
  `apps/` (`brainid-auth`, `brainid-uc`, `brainid-mgt`, `brainid-open-api`) on axum and Tokio,
  and shared library crates under `crates/`. The original legacy implementation has been removed;
  the Rust workspace is the only backend implementation.
- The web frontends live in the `web/` Bun workspace (`apps/auth`, `apps/uc`, `apps/mgt`,
  shared packages, and the Playwright E2E suite).
- The official platform SDKs live in `platform/`: Python (`oapi-sdk-python`), Java
  (`oapi-sdk-java`) and Rust (`oapi-sdk-rust`). All three implement the shared behavior contract
  in `platform/SDK_CONTRACT.md` for business systems integrating SSO, SLO and the Open API.
- Record structural decisions in the repository and keep these instructions and the rules aligned.
- Keep build, test, and local development commands documented in the repository root so agents
  and contributors can run them without guessing.
- Runtime defaults live in `config/default.toml` under an `[env]` table keyed by environment
  variable name. Each service loads them through `brainid_support::config` at startup; an
  explicit non-empty environment variable always wins, otherwise a non-empty `NAME_FILE` path is
  read (trimmed) as a secret file (`*_FILE` convention), with the `config/default.toml` default
  as the fallback. The
  Rust toolchain is pinned to `1.101.0` in `rust-toolchain.toml`; keep CI and `Dockerfile`
  aligned with it. `BRAINID_CONFIG_FILE` overrides the file path and the container uses
  `/app/config/default.toml`.

## CodeGraph

- A local CodeGraph index lives in `.codegraph/`; only `.codegraph/.gitignore` is tracked and the
  database, sockets, logs, and PID files stay local and ignored. Never commit generated index
  files.
- When the index exists, use `codegraph_codegraph_explore` (or `codegraph explore`) before
  grep/find or reading files when locating or understanding code. Pass the repository path as
  `projectPath` when the server has no default project.
- Run `codegraph init` only when the user explicitly asks; do not create or replace the index on
  your own, and do not run a full `codegraph index` rebuild unless asked.
- Manual `codegraph sync` is the fallback when the index is stale, automatic refresh missed
  changes, or CodeGraph reports missing/outdated symbols. Run it from the repository root; it
  updates only the local ignored index and must not change tracked files.

## Authentication Center (AUTH)

- BD-Token is BrainID's in-house authentication and authorization kernel, implemented in
  `vendor/bd-token` and integrated through `crates/brainid-bd-token`. It owns application
  sessions, OIDC/OAuth2 token records, the cookie slot envelope, SSO/SLO state and permission
  checks under the `brainid:bdtoken:v1:` storage prefix.
- `AUTH` (`apps/brainid-auth`) is the Authentication Center, the single sign-on service and the
  only application-protocol provider (OIDC, SAML 2.0, CAS, JWT and Form). It owns the login chain
  (password, email/SMS OTP, DingTalk/Feishu, identity binding), the login SPA (`web/apps/auth`),
  and the application-protocol endpoints.
- Interactive sign-in passes through mgt-managed authentication policies after primary
  authentication. Enabled policies are evaluated by ascending priority and the first match decides
  allow/deny; an allow policy can also require an MFA challenge. Policies support user, user group
  and organization scopes with exclusions, a UTC time range, and province-level sign-in regions.
  Unmatched sign-in is allowed. MFA methods are configured in mgt: SMS code, email code and OTP
  codes (SHA-256 TOTP) are integrated; face and fingerprint settings are shown as not integrated.
  Policies apply to new interactive logins, not retroactively to existing sessions or other grants.
- Positions live in `brainid_position` / `brainid_position_member` and are managed by MGT under
  `/position/*`; they participate as `POSITION` subjects in application access policies,
  authentication policies, password policies and dynamic user group rules. Extension field
  definitions live in `brainid_custom_field` with `USER` and `ORGANIZATION` scopes and are
  validated by `brainid_core::custom_field`; user values are stored in `brainid_user.expand_` and
  organization values in `brainid_organization.custom_fields`.
- Interactive application login uses a unified authorization confirmation page served by the
  Authentication Center at `/authorize` and backed by `/apis/brainid.tolim.cn/v1/authorize/{info,approve,deny,switch-account}`.
  Every protocol (OIDC, SAML, CAS, JWT and Form) checks the application `require_auth_consent`
  setting and the per-user, per-application consent record in `brainid_app_consent` before issuing
  a ticket, code, assertion or JWT; first-party UC/MGT apps disable the confirmation. Pending
  confirmation requests are stored in Redis under
  `brainid:auth:consent:pending:v1:{token}` with a 600-second TTL.
- Applications support three authorization types: manual (`authorization`), everyone
  (`all_access`) and approval (`approval`). In approval mode, users browse the UC application
  center (`/apps`) and submit or cancel requests under `/app/access_request/*`; administrators
  review requests in MGT under `/app/access_request/{list,approve,reject}`. Approval automatically
  creates or re-enables a `USER` entry in `brainid_app_access_policy`; request state lives in
  `brainid_app_access_request` and changes are audited.
- The user-center account area has six sections in order: My apps, Basic settings, Account binding,
  Security settings, Device management and Login records; the top header keeps a capsule switch
  between My account (`/account`) and the standalone App Center (`/apps`). My apps filters by all, signed-in or
  never-signed-in applications with successful `brainid:event:app:sso` audit counts; successful
  OIDC business-app authorization publishes that audit event. Device management aggregates active
  BD-Token sessions per device (including the current device), and Login records reads
  `brainid_audit` through `/account/login_records` with pagination. MGT online-session monitoring
  merges all authentication and client sessions per user across devices into one row with
  `sessionIds`, `deviceIds`, `appCodes` and `loginTypes`, and `DELETE /session/remove_all`
  terminates all active sessions for a user except the current administrator session.
- `UC` (`apps/brainid-uc`) and `MGT` (`apps/brainid-mgt`) are OIDC clients of the Authentication
  Center and keep local sessions; they never authenticate passwords directly. The User Center reads
  its client secret from `BRAINID_AUTH_UC_CLIENT_SECRET` and the Admin Console from
  `BRAINID_AUTH_MGT_CLIENT_SECRET`; each must match the Authentication Center's
  `BRAINID_AUTH_CLIENTS_UC_SECRET` / `BRAINID_AUTH_CLIENTS_MGT_SECRET`. At startup
  `brainid-auth` seeds the User Center and Admin Console as ordinary
  `brainid_app` records (codes and client ids `uc` and `mgt`, OIDC issuer
  `{auth}/connect/{uc|mgt}`, redirect URI `{base}/login/oauth2/code/{uc|mgt}`, logout
  notification URL `{base}/logout/connect/back-channel/{uc|mgt}`) when they do not exist. They
  have no internal client special case: they use the same app-scoped OIDC endpoints, the same
  unified logout entry and the same mandatory logout notification contract as business apps.
- The Authentication Center public URL comes from `brainid.server.auth-public-base-url`
  (`BRAINID_SERVER_AUTHPUBLICBASEURL` in deployments). OIDC issuer, discovery, and callback URLs
  resolve through `ContextService::oidc_public_base_url()` in `crates/brainid-core/src/context`.
- Server-to-server OIDC token and JWKS requests use
  `brainid.server.auth-internal-base-url` (`BRAINID_SERVER_AUTHINTERNALBASEURL`), falling back to
  the Authentication Center public URL when unset; the container defaults it to
  `http://127.0.0.1:1990` so a remapped host port does not break Admin Console / User Center login.
  Browser-facing authorization, logout, and redirect URLs keep using the public Authentication
  Center URL.
- Application sessions are bd-token token sessions under `brainid:bdtoken:v1:` (auth uses login
  type `sso`; UC and MGT use `sso_client`). The retired legacy `brainid:auth:session`,
  `brainid:mgt:session` and `brainid:session` hashes are no longer used for authentication and new
  writes never use them; revocation/cleanup sweeps may still expire leftover keys. DeviceId is
  recorded on auth `sso` tokens and UC/MGT ticket `sso_client` tokens; the BD-Token bd-token-core
  exposes `logout_by_device` while existing user-facing logout remains all-session.
  OIDC/OAuth2 access and refresh token
  records also live under the same bd-token prefix. All four applications share one parent-domain
  envelope cookie (`__Secure-Session-Cookie-44wiygwj`, one slot per application). Set
  `BRAINID_SESSION_COOKIE_DOMAIN` to the common parent (for example `.slainc.cn`) in deployment;
  the cookie stays host-only when the setting is empty. SSO is the auth-service session plus OIDC
  redirects; logout propagates through the unified `/connect/logout` entry and the mandatory
  signed logout notification contract. Other cookies
  are `__Host-Csrf-Cookie-9gw1t3s3` (per origin), `__Secure-Remember-Me-3y3nu4gd`, `Locale-x122avmn`,
  `Last-Login-Identity-f2zsb3nr`, and `Visit-Id-o8x5anc1`.
  Cross-service asynchronous messaging uses RabbitMQ through the `brainid-rabbitmq` crate (a
  `lapin` AMQP client): configuration refresh, session revocation notifications, and mail/SMS
  delivery use RabbitMQ, and every delivered logout notification is also published to the
  `brainid.events` topic exchange with routing key `brainid.logout.notification`; local audit
  events remain in-process. RabbitMQ connection settings use
  the standard `BRAINID_RABBITMQ_*` variables; without any RabbitMQ setting the applications skip
  RabbitMQ consumers and connection attempts.
- `brainid-auth` is the only application-protocol provider. OAuth2/OIDC (in
  `brainid-protocol-oidc`) and the CAS, SAML, JWT and Form protocol endpoints are hosted by
  `apps/brainid-auth` on the shared bd-token `sso` session. `brainid-uc`, `brainid-mgt`,
  `brainid-open-api` and future external business systems are protocol clients only; they never
  host protocol endpoints. All public protocol endpoints live under one `/connect` namespace:
  per-application protocol bindings are `/connect/{appCode}/...` (OIDC discovery, authorize,
  token, jwks, userinfo, introspect, revoke and device endpoints at `/connect/{appCode}/...`;
  SAML at `/connect/{appCode}/saml/...`; CAS at `/connect/{appCode}/cas/...`; JWT at
  `/connect/{appCode}/jwt/...`; Form at `/connect/{appCode}/form/...`), the unified login entry
  is `/connect/{appCode}/login` (auth dispatches it to the application's canonical protocol
  handler while preserving protocol parameters and CSRF checks), the unified logout entry is
  `/connect/logout`, and the global logout-notification verification keys are served at
  `/connect/jwks`. Legacy root `/oauth2/*`, `/userinfo`, `/sso/*`, `/apis/.../authorize/*`
  routes are not exposed. Every application (including UC and MGT) must configure a
  `logout_notification_url`; app login/configuration is rejected when it is missing. Every
  logout that ends a central session (unified logout, protocol SLO adapters, administrator
  termination, password reset, session expiry) enqueues one RS256 `logout+jwt` per participating
  application in `brainid_logout_notification`; the auth worker POSTs it as
  `application/jwt` to the app URL and publishes the same token on RabbitMQ with the
  `brainid.logout.notification` routing key. The token issuer is the per-app
  `{auth}/connect/{appCode}`, its audience contains the app id and client id, and its `events`
  carries the standard back-channel logout event; apps verify it with `/connect/jwks`. Session-
  to-app participation is recorded in `brainid_session_application`. SAML XML parsing,
  canonicalization and XML DSig validation live in `brainid-protocol-saml` using `roxmltree`
  with bounded element depth and node counts before signature validation (there is no `saml2`
  dependency); logout tokens carry `sid` only for OIDC/SAML/JWT protocols and fall back to `sub`
  for CAS/Form.
- Fine-grained password policies live in `brainid_password_policies` /
  `brainid_password_policy_subjects` and are evaluated by priority for the target user
  (`ALL_USERS` or `CUSTOM` users/user groups/organizations, with excluded users), falling back
  to the global `password.policy.*` settings when no policy matches. Every password change,
  reset, provisioning and expiry flow applies the effective policy. Administrator console
  permissions use RBAC roles (`brainid_admin_roles`, `brainid_admin_role_permissions`,
  `brainid_admin_user_roles`); the seeded built-in `super_admin` role grants wildcard `*` access,
  and `admin_guard` enforces route-level permissions by default deny. Every new admin feature,
  menu entry, page, action, or admin API must add RBAC permission codes in
  `crates/brainid-core/src/security/admin_rbac.rs` (or explicitly reuse an existing code only
  within the same permission domain), localized names in both Fluent bundles, `admin_guard` route
  mapping, MGT route/menu/page/action checks through `useAdministratorPermission` (never cache
  permissions separately), a backfill migration for existing roles when new codes are
  introduced, and tests. Unmapped routes stay denied; a feature without an RBAC permission is
  incomplete. MGT frontend permissions automatically refresh from
  `/setting/administrator/current` on focus, visibility change, and periodically. MGT session
  monitoring and UC self-service list BD-Token sessions across applications/devices and can
  terminate a single session or device. Interface configuration (unified system name/icon plus login subtitle/background preset, global
  theme color preset, footer/copyright with defaults, default theme and footer visibility) is
  stored under `system.config.*` and `system.ui.*` settings, validated by
  `brainid-core::system_config` / `system_ui_config`, and distributed through `/system/config`.
- Passwords are hashed with Argon2 (the Rust `argon2` crate); legacy bcrypt/pbkdf2 hashes still
  verify through the `brainid-support::security::password` facade (`verify_bcrypt`,
  `verify_pbkdf2`).
- The Authentication Center rate-limits login and OTP endpoints per client IP with Redis counters
  (`apps/brainid-auth/src/rate_limit.rs` and the rate-limit middleware), on top of per-account
  lockout and per-recipient OTP throttling. The defaults are 20 login attempts, 5 OTP sends,
  30 OTP verifications and 60 SAML/unified-login requests per minute per client IP; tune them
  with `brainid.security.rate-limit-login`, `rate-limit-otp-send`, `rate-limit-otp-verify` and
  `rate-limit-saml` (environment variables `BRAINID_SECURITY_RATELIMITLOGIN`,
  `BRAINID_SECURITY_RATELIMITOTPSEND`, `BRAINID_SECURITY_RATELIMITOTPVERIFY`,
  `BRAINID_SECURITY_RATELIMITSAML`). Redis counter failures fall back to a bounded in-process
  per-IP counter. Failed OAuth2 password grants always count toward account lockout. The client IP
  comes from `X-Forwarded-For` parsed right
  to left through trusted proxies (`brainid.server.trusted-proxy-cidrs`, environment
  `BRAINID_SERVER_TRUSTEDPROXYCIDRS`); loopback is trusted by default and deployments behind an
  external TLS proxy must list the proxy address ranges. Scheduled maintenance tasks guard
  cross-instance execution with Redis locks in the `brainid-core` scheduler
  (`crates/brainid-core/src/security/scheduler.rs`, started by `apps/brainid-auth/src/scheduled_tasks.rs`).

## Build and Verification

- The application version is defined once in the root `VERSIONS` file. The root `Cargo.toml`
  `[workspace.package].version` mirrors it, and the Dockerfile, the CI workflows, and the OpenAPI
  document name derive from it. Do not hardcode the application version elsewhere. After changing
  it, update the Cargo workspace version and run `bun run version:sync` from `web/`. The official
  platform SDK packages are independently consumable packages with their own manifest versions
  (`platform/oapi-sdk-python/pyproject.toml`, `platform/oapi-sdk-java/build.gradle`,
  `platform/oapi-sdk-rust/Cargo.toml` and its lockfile); keep those versions aligned with
  `VERSIONS` when changing the application version, but `bun run version:sync` does not update
  them.
- Full Rust verification: `bash scripts/verify-all.sh` — runs `cargo fmt --all --check`,
  `cargo clippy --workspace --all-targets -- -D warnings`, `cargo test --workspace`, and the
  deploy/config regression suite (`python3 -m unittest discover -s scripts/tests`), then the
  Rust-native auth HTTP contract smoke test (`apps/brainid-auth/tests/http_contract.rs`) against
  local PostgreSQL and Redis. On a fresh PostgreSQL instance, run `bash scripts/bootstrap-db.sh`
  before starting the applications. `cargo build --workspace` builds
  every crate and application. All four services also apply pending migrations automatically on
  startup through `brainid_core::migrations`; the bootstrap script is only an optional
  pre-provisioning path.
- Web verification: from `web/`, run `bun install --frozen-lockfile`, `bun run typecheck`,
  `bun run test`, and `bun run build:api-client` — none are part of `bash scripts/verify-all.sh`.
  `bun run version:check` rejects version drift. `cargo run --locked -p openapi-client-check`
  verifies the checked-in `@brainid/api-client` covers every OpenAPI operation and base path.
- Platform SDK verification: `bash platform/verify.sh` runs the Python `unittest` suite
  (Python 3.10+, optional `pika` RabbitMQ extra), the Java Gradle tests (Java 17+), and the Rust
  SDK `cargo test --all-features` (independent Cargo package). These suites are not part of
  `bash scripts/verify-all.sh` or CI; run them for every change under `platform/` or to the shared
  contract/fixtures. Individual commands are
  `python3 -m unittest discover -s tests` in `platform/oapi-sdk-python`,
  `./gradlew test` in `platform/oapi-sdk-java`, and `cargo test --all-features` in
  `platform/oapi-sdk-rust`.
- Integration verification: `.github/workflows/ci.yml` has `rust`, `vendor-bd-token`, `web`,
  `supply-chain`, `dependency-review`, `security`, and `e2e` jobs. All third-party actions are
  pinned to full commit SHAs and maintained by Dependabot. `rust` runs `cargo fmt --all --check`
  with the pinned 1.101.0 toolchain, `cargo clippy --workspace --all-targets -- -D warnings`,
  `cargo test --workspace`, `cargo run --locked -p openapi-client-check`, then
  `bash scripts/bootstrap-db.sh` against PostgreSQL, then
  `BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract`.
  `vendor-bd-token` runs `cargo clippy` and `cargo test` with
  `--manifest-path vendor/bd-token/Cargo.toml --locked`; keep vendor as an independent workspace
  (never add it to the root workspace). `web` runs `bun audit --registry
  https://registry.npmjs.org --production --audit-level=high --ignore=GHSA-x8j4-g9rr-8j87`,
  `bun run version:check`, `bun run build:api-client`, `bun run typecheck`, and `bun run test`.
  `supply-chain` runs `cargo audit` (via `rustsec/audit-check`) and
  `cargo deny check advisories licenses sources` using `deny.toml`; accepted advisories and
  severity policy are documented in `.github/security/README.md`.
  `dependency-review` blocks new high/critical vulnerable dependencies on pull requests.
  `e2e` bootstraps the database, builds the Rust image with `BRAINID_REVISION` and
  `SOURCE_DATE_EPOCH`, scans it with Trivy (`HIGH`/`CRITICAL` fixed vulnerabilities block,
  CycloneDX SBOM artifact), starts the hardened compose stack, and runs the Playwright smoke
  suite. `security` runs Semgrep (`p/default` plus `.github/security/semgrep-rules`, `WARNING`
  and `ERROR` findings new versus the base commit; full JSON report artifact), Trivy filesystem
  scans (`HIGH`/`CRITICAL` block, `MEDIUM` reported and tracked by policy, CycloneDX SBOM), and
  gitleaks in full-history `git` mode with the commit-qualified `.gitleaksignore` baseline
  (`.gitleaks.toml` must keep `[extend] useDefault = true` and the `env-secret-literal` rule;
  never path-allowlist deployment files or real secret values). A gitleaks positive control on
  commit `7372248d` with `--gitleaks-ignore-path=/dev/null` must still detect the leaked
  `deploy/docker-compose-1panel.yml` credentials. Scanner images are pinned by tag and multi-arch
  digest in `.github/security/docker-compose.yml` and updated by Dependabot.
- Release: changing the version in `VERSIONS` on `main`, pushing a matching `v<version>`
  tag, or running `.github/workflows/release.yml` manually triggers the release workflow. Its
  `verify-ci` job waits for a successful `CI` run on the release commit, then the
  `release` job (the only job with `contents: write`) creates the `v<version>` GitHub release
  with bilingual notes generated from `CHANGELOG.zh.md` and `CHANGELOG.md` using
  `--verify-tag` for tag triggers or `--target "$GITHUB_SHA"` otherwise, and a separate
  `notify` job (read-only) sends the Feishu release card. Version values are passed through step
  environment variables, never interpolated into shell. The workflow does not log in to a
  registry or build/push container images; CI verification stays in `.github/workflows/ci.yml`.
  Keep both changelog files in sync when releasing and group entries under `新增功能` /
  `New Features`, `体验优化` / `Improvements`, `问题修复` / `Bug Fixes`, and `其他变更` /
  `Chores`. Accumulate unreleased entries under `## [Unreleased]` at the top of both files
  without changing `VERSIONS`; move them into the new version section on release. Never push
  `release-v*` tags, which could trigger a redundant release workflow. Container images are
  built and pushed manually from a local machine only, then signed with
  `scripts/release-sign.sh` (manifest, CycloneDX SBOM, cosign image and manifest signatures and
  verification); follow `.agents/rules/release.md`.

## API Documentation

- The public API prefix is fixed at `/apis/brainid.tolim.cn/v1`; it is independent of `VERSIONS`.
  The OpenAPI document filename still derives from the application version.
- The committed contract lives at `api-docs/openapi/v3_0/apis_api_<version>.json` and is the
  external HTTP contract the Rust applications serve.
- The typed web client is checked in under `web/packages/api-client`; update its `src/` and
  `entry/api-client.ts` alongside the contract. Verify it with
  `cargo run --locked -p openapi-client-check` (or `bun run openapi:check` from `web/`).
- Check static route coverage in the Rust applications with
  `python3 scripts/route-coverage.py` (it reads the committed OpenAPI document).
- The Rust workspace verifies the checked-in client against every OpenAPI operation and the base path.
- The Open Platform (`brainid-open-api`) serves the existing open-api routes plus the Admin
  Console, User Center and Authentication Center business surfaces from the committed contract.
  Management routes require an application access token with an explicit Open API scope; user
  self-service routes require a user OIDC JWT access token verified through Authentication Center
  introspection. Integration endpoints under `/integration/` add signed
  webhook subscriptions, read-only SCIM 2.0 synchronization and directory export. Details live in
  the committed OpenAPI contract; database changes require a new changelog file and registry entry
  in `crates/brainid-core/src/migrations.rs`.

## Platform SDKs

- `platform/` contains the official Python, Java and Rust SDKs for business applications. They
  share one behavior contract in `platform/SDK_CONTRACT.md`; configuration semantics, protocol
  flows, validation rules, HTTP status codes, JSON shapes and error semantics must stay aligned
  across all three languages. Contract changes require updating all three implementations and
  the shared conformance fixtures together.
- Each SDK implements five-protocol login (OIDC authorization code + PKCE S256, SAML 2.0, CAS,
  JWT and Form), back-channel logout receiving and verification through `/connect/jwks`, L1
  challenge-response and L2 `session_check` verification, local logout handoff to
  `/connect/logout`, stateless bearer validation with `sid`/`sub`/`jti` revocation and optional
  introspection, an optional RabbitMQ logout consumer, an Open API client, and framework adapters.
- Keep SDK cores free of third-party and web-framework dependencies: Python uses the standard
  library in the core (RabbitMQ is an optional `pika` extra); Java uses the pure JDK core
  (Jakarta Servlet and Spring Boot are compile-only adapters, RabbitMQ uses `amqp-client`); Rust
  is an independent Cargo package with `axum` and `rabbitmq` (`lapin`) behind optional features.
  Never import server workspace crates into an SDK.
- `platform/contract-fixtures/` contains test-only key material, tokens and SAML responses shared
  by all three SDK suites. Never reuse them in production; `.gitleaks.toml` and `.semgrepignore`
  may exempt only those exact fixture paths with a concrete reason.
- Verify SDK changes with `bash platform/verify.sh` or the per-SDK commands documented in
  `README.md`; these suites are not part of `bash scripts/verify-all.sh` or CI.

## Internationalization

- Backend exceptions, log messages, and validation messages are localized. Resolve text through
  `Messages` in `crates/brainid-support/src/i18n.rs` (`brainid_support::i18n::Messages`); never
  pass a hardcoded sentence to an error or a logger.
- Message bundles are Fluent files loaded through `fluent-bundle`:
  `crates/brainid-communal/assets/i18n/zh-CN/main.flt` (Chinese default) and
  `crates/brainid-communal/assets/i18n/en-US/main.flt` (English). Both must contain the same
  message identifiers; the `bundles_have_the_same_keys` test in `crates/brainid-support`
  enforces parity.
- Key namespaces: `error.<module>.…`, `log.<module>.…`, and `validation.<module>.…`, where
  `<module>` is `support`, `communal`, `core`, `mgt`, `uc`, `open_api`, `audit`,
  `synchronizer`, `authentication`, `auth`, `identity_source`, `application`, or `protocol`.
  Message keys stay dotted in Rust code and map to Fluent identifiers by replacing `.` with
  `-`; positional arguments use `{ $arg0 }`, `{ $arg1 }` placeholders.
- Validation failures use message keys of the form `{validation.<module>.<rule>}`, resolved from
  the same bundles.
- The locale comes from the `Locale-x122avmn` cookie, then `Accept-Language`, then Simplified
  Chinese (`Locale::resolve` in `brainid-support::i18n`, scoped to the request through
  `with_locale`).
- Frontend user-facing text and error messages use the `@brainid/site-i18n` locale resources in
  both `zh-CN` and `en-US`; do not hardcode display strings in components.

## Web Workspace

- `web` is a Bun workspaces monorepo; apps live under `web/apps/`, packages
  under `web/packages/`, and the Playwright E2E suite under `web/e2e/`. Run Bun
  commands from `web/` and commit `bun.lock`, not `package-lock.json`.
- Bun manages dependencies and scripts; Node.js 24 remains required to run Umi, Vitest, and
  Playwright. Keep the hoisted `node_modules` layout configured by `bunfig.toml`; Umi's
  `npmClient` option does not accept `bun`, so leave `npmClient: 'npm'` in its config.
- Web verification: run `bun install --frozen-lockfile`, `bun run typecheck`, `bun run test`,
  and `bun run build:api-client` — none are part of `bash scripts/verify-all.sh`.
- E2E smoke: `bun run test:e2e` (workspace `@brainid/e2e`). It expects the Authentication Center
  on `http://localhost:1990`, the User Center on `http://localhost:1989`, and the Admin Console on
  `http://localhost:1898`; sign-in runs through the Authentication Center's login page. Override
  with `BRAINID_E2E_AUTH_URL`, `BRAINID_E2E_MGT_URL`, and `BRAINID_E2E_UC_URL`, and install the
  browser once with `bunx playwright install chromium` or point `BRAINID_E2E_BROWSER_CHANNEL` at
  an installed browser channel (for example `chrome`). The suite signs the administrator in,
  completes the forced password reset when the account is flagged, and then walks every page. Set
  `BRAINID_E2E_ADMIN_PASSWORD` to the administrator's current password and
  `BRAINID_E2E_TARGET_PASSWORD` to the password used after a forced reset. The suite drives the
  UI only; apart from the bootstrapped baseline administrator it needs no pre-populated data.
- `@brainid/api-client` is the checked-in axios client under `web/packages/api-client`
  (`src/` and `entry/api-client.ts`). Keep it in sync with the committed OpenAPI contract and
  verify it with `bun run openapi:check` from `web/` (which runs the Rust
  `openapi-client-check` tool). The entry exports `apiBasePath`; build URLs for endpoints
  outside the contract (login, logout, OTP) from it instead of hardcoding the versioned prefix.
- `web/apps/mgt` is the Admin Console (MGT, Umi Max SPA, port 4300). It signs
  administrators in through the Authentication Center's OIDC provider (registration `mgt`); the
  mgt chain maps the ID token subject to an ADMIN identity. The user table is shared with the
  User Center, so an administrator account can also sign in to the User Center.
  It renders
  a ProLayout side menu derived from the `name`/`icon` metadata in `config/routes.tsx`, and
  reuses the UC auth-state pattern (`AuthProvider`, route guard, 401 handling). Menu routes
  live in `config/routes.tsx`; the menu covers the dashboard, account (users, user groups,
  identity sources), apps (list, groups, create), audit, authentication providers, MFA,
  authentication policies, security
  (administrators, password policy, settings), session monitoring, and settings (geoip, message,
  storage). Each new module adds its menu branch to this file when it lands.
- Frontend apps use React 19 with Umi Max 4 (client-side SPA), Ant Design 6, and Pro
  Components 3.x (3.1.x is the antd 6 line, published under the `beta` tag; the 2.x line only
  supports antd 4/5). Keep every package on one antd major. Shared packages export TypeScript
  source directly; they do not build to `dist/`.
- Production builds run `BrainIdObfuscatorPlugin` from `web/config/obfuscation.ts` through each
  app's Umi `chainWebpack`. It obfuscates application-owned JavaScript chunks (route/layout chunks
  and shared workspace-package chunks) with `javascript-obfuscator`; the vendor-heavy `umi` entry
  and vendor-only chunks stay minified for runtime performance. Keep obfuscation enabled in
  production builds; set `BRAINID_OBFUSCATION=false` only while debugging a local build.
- `@brainid/site-ui` is the shared design system built on Ant Design and Pro Components; theme
  tokens, layout shells, and shared components live there, and app code consumes them instead
  of re-implementing primitives. Its motion components re-export `@brainid/site-motion` for
  backwards compatibility.
- `@brainid/site-motion` is the shared motion library for React and React DOM 19.3 or newer. It
  owns the motion tokens, reduced-motion handling and reusable animation primitives, combining
  Motion (`motion/react`) for declarative enter/exit, presence, stagger and hover/tap feedback
  with GSAP (`gsap` + `@gsap/react`) for timelines, scroll-driven effects, split text, number
  counters and pointer interactions. The package root exports the Motion-backed primitives and
  tokens; `@brainid/site-motion/gsap` exports the registered GSAP engine and GSAP-backed
  components. Do not import `motion` or `gsap` directly in application code, and never animate
  the same element with both engines. Every app root wraps `SiteMotionProvider`; mgt routes use
  the `PageTransition` in `basic-layout`, while UC and auth use their `page-motion-layout`.
  `@brainid/site-ui` `PageContainer` runs its content through `Cascade` so the route transition
  chains into content reveals; tab and detail panels use keyed `PageTransition` transitions.
- `@brainid/site-i18n` is the in-house i18n package; do not add a third-party i18n library.
  It exposes the core API, React bindings under `@brainid/site-i18n/react`, and the Ant Design
  locale mapping under `@brainid/site-i18n/antd`. It resolves the locale on the server from
  the `Locale-x122avmn` cookie and the Accept-Language header, and stores preferences in
  localStorage plus the same cookie so a server render (if added later) and the client agree.
- Locale resources are flat modules of dot-separated keys default-exported from a TypeScript
  file (Ant Design Pro style), for example `export default { 'component.tagSelect.expand': '展开' }`;
  nested message trees are also accepted. Load them with `createObjectLoader` or the `messages`
  option. In `@brainid/site-ui` each locale lives at `src/locales/<locale>/<locale>.ts`
  (for example `src/locales/zh-CN/zh-CN.ts`).
- `@brainid/site-utils` holds the shared browser utilities (cookie, Blob download, clipboard,
  random strings, UUIDs, table sort/filter param converters, tree helpers, shallow object
  `omit`) plus `aesGcmEncrypt`/`aesGcmDecrypt`, which mirror the backend `brainid-support`
  AES-GCM wire format (base64 of a 12-byte IV followed by the ciphertext). Use WebCrypto; do not add
  `crypto-js`, `lodash`, or another utility/crypto library.
- `@brainid/site-authentication` holds the authentication flow: the current user
  (`/session/current_user`), password login (fetch the login secret from `/public_secret`,
  AES-GCM-encrypt the password, POST the form to `/login`), logout, the 401 unauthorized
  handler, and the action filter. React bindings live under `@brainid/site-authentication/react`
  (`AuthProvider`, `useAuth`, `useCurrentUser`, `useIsAuthenticated`). The login routes are
  backend endpoints outside the OpenAPI contract; apps must build those URLs from the
  `apiBasePath` exported by `@brainid/api-client`. Logout uses the unified auth entry
  `/connect/logout`, which is the default logout URL. The defaults in
  `packages/site-authentication/src/constants.ts` are only a fallback.
- `@ahooksjs/use-url-state` only declares React 18 peers; the root `overrides` widens that peer
  edge to React 19. Do not remove the override or bypass installs with legacy peer resolution.
- The root `overrides` also pin patched versions for transitive advisories reported by
  Dependabot (for example the axios 0.27.x copy inside the Umi plugin chain, immer 8,
  maplibre-gl 3, react-router 6.3, and tooling such as glob, minimatch, path-to-regexp,
  esbuild, and terser). Keep them until the upstream packages raise their own floors.
  `elliptic` has no patched release, and react-router advisories above 6.30.x require v7,
  which the Umi webpack build cannot resolve; both are accepted upstream risks.
- Approved web dependencies: `axios` and `qs` for the HTTP runtime; `react`, `react-dom`,
  `antd` 6, `@ant-design/pro-components`, `@ant-design/icons`, `@ant-design/plots`,
  `@ant-design/maps`, `echarts`, `ahooks`, `@ahooksjs/use-url-state`, `antd-style`,
  `antd-img-crop`, `classnames`, `react-fast-marquee` (announcement banner), `motion` and
  `gsap` with `@gsap/react` (shared motion library `@brainid/site-motion`: Motion for
  declarative React transitions and GSAP for timelines, scroll effects, split text, counters and
  pointer interactions; both engines are owned by that package), `lucide-react` (shared UI icons),
  `zustand` (persisted UI preferences), `dayjs` (the date engine Ant Design pickers use;
  picker values are dayjs objects), and `google-libphonenumber` (phone number parsing and
  validation) for frontend code; plus `typescript`, `vitest`, `jsdom`,
  `@testing-library/react`, `@testing-library/jest-dom`, `@testing-library/user-event`,
  `@playwright/test` (E2E smoke), `javascript-obfuscator` (production frontend code
  obfuscation through `web/config/obfuscation.ts`), and `rimraf` for tooling. Do not add another HTTP client,
  i18n library, router, UI, animation, state, icon or charting library without recording the
  decision here. Umi remains the router and `@brainid/site-i18n` the only i18n layer, so do not
  import react-router-dom or i18next. QwenPaw is the visual reference for semantic warm neutral
  surfaces, one orange accent and restrained motion; the shared theme tokens and providers live
  in `@brainid/site-ui/src/theme`, and the motion tokens and primitives live in
  `@brainid/site-motion`. The API client is validated by the Rust `openapi-client-check`
  tool; do not add an external OpenAPI generator.

## Container Deployment

- The root `Dockerfile` builds the Rust deployment image: Bun builds the three SPAs, Cargo builds
  the four Rust applications in release mode with the pinned 1.101.0 toolchain, and the runtime
  stage (Debian with nginx and supervisord) starts as root only to drop privileges: nginx workers
  run as `www-data`, and the four Rust services run as the unprivileged `brainid` user
  (UID/GID 10001). `/app/bin`, `/app/frontends`, `/app/config`, `/app/run`, `/usr/local/bin` and
  the nginx templates are root-owned and read-only to the services; only `/data` and `/app/logs`
  are writable by `brainid`. Base images and scanner images are pinned by digest, and
  `rust-toolchain.toml`, CI and the Dockerfile share the exact Rust version. The image contains
  the four `brainid-{auth,uc,mgt,open-api}` binaries and the static SPAs served by nginx.
  Container images are published manually from a local machine, never by CI: build a multi-arch
  image (`linux/amd64` and `linux/arm64`) for
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>` and `:latest` as described in
  `.agents/rules/release.md`, then generate the signed release manifest / SBOM with
  `scripts/release-sign.sh` and deploy by digest. The Dockerfile cross-compiles both directions
  from an amd64 or arm64 build host. For a locally built image, use the optional overlay:
  `docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.rust.yml up -d`.
- The container uses a read-only root filesystem, drops all Linux capabilities except the
  minimum supervisord needs to drop privileges (`CHOWN`, `DAC_OVERRIDE`, `KILL`, `SETGID`,
  `SETUID`), sets `no-new-privileges:true` and `ulimits.core=0`, and mounts tmpfs over
  `/tmp`, `/app/run`, `/etc/nginx/conf.d`, `/var/lib/nginx` and `/var/log/nginx`; nginx listens
  on `8080`/`8443`. The 1Panel compose file publishes `8080` as host `18080` behind the
  TLS-terminating reverse proxy. Upgrading a deployment created before the unprivileged image
  requires
  `docker run --rm -v <stack>_mgt-home:/data -v <stack>_app-logs:/app/logs alpine:3 chown -R 10001:10001 /data /app/logs`
  so the data and log volumes stay writable. TLS certificates under `deploy/certs/` are read by
  the root nginx master before workers drop to `www-data`, so the private key must be root-only
  (`chown root:root deploy/certs/privkey.pem && chmod 600 deploy/certs/privkey.pem`) and no
  longer needs UID 10001 access.
- Run the application with `docker compose -f deploy/docker-compose.yml up -d` after logging in
  to the registry with `docker login ccr.ccs.tencentyun.com`. That generic compose file runs only
  the application container and expects external middleware: PostgreSQL
  (`jdbc:postgresql://host.docker.internal:5432/brainid` by default), Redis, RabbitMQ, and
  Elasticsearch defaults resolve to `host.docker.internal`, so the shipped defaults work when
  the middleware runs on the Docker host. Every setting — middleware connection settings,
  domains, OIDC client secrets, public base URLs, ports — is an environment variable; required
  secrets have no fallback, so copy `deploy/.env.example` to `deploy/.env`, `chmod 600
  deploy/.env`, and set `BRAINID_DATASOURCE_PASSWORD`, `BRAINID_RABBITMQ_PASSWORD`,
  `BRAINID_AUTH_CLIENTS_UC_SECRET`, `BRAINID_AUTH_CLIENTS_MGT_SECRET`,
  `BRAINID_AUTH_UC_CLIENT_SECRET`, and `BRAINID_AUTH_MGT_CLIENT_SECRET` (the paired auth and
  client values must match). Compose images default to `BRAINID_VERSION` (the current release
  tag) and can be pinned to an immutable digest with `BRAINID_IMAGE`; never deploy the mutable
  `:latest` tag. Every setting `NAME` also supports a `NAME_FILE` secret file (explicit non-empty
  `NAME` wins, the file is trimmed) for `docker run`/systemd/Kubernetes deployments; mount secret
  files read-only with mode `0400`. It publishes host `8080`/`8443` and runs in plain-HTTP mode
  on the `*.localhost` domains.
- `deploy/docker-compose-1panel.yml` is the private 1Panel deployment: it carries the deployment
  configuration inline (domains, OIDC client secrets, PostgreSQL, Redis, RabbitMQ, and
  Elasticsearch connection settings, the https public base URLs, the `1panel-network`
  attachment, and the host `18080` publication) using placeholders only (no inline secret
  values), and runs only the application container; the middleware services are external and
  resolve by container name on `1panel-network`. It selects the release image via
  `BRAINID_VERSION` / `BRAINID_IMAGE` (no mutable `:latest`), applies the same hardening, and
  defaults `BRAINID_SESSION_COOKIE_SAME_SITE` to `lax`.
- TLS certificates for the four domains go in `deploy/certs/` as `fullchain.pem` and
  `privkey.pem`. The image serves TLS from them by default; `BRAINID_HTTP_ONLY=true` serves
  plain HTTP on `8080` and is the generic stack's local default and the 1Panel mode behind the
  external TLS-terminating proxy. The generic and 1Panel stacks default session cookies to
  `Secure=true` and `SameSite=lax`; when a deployment terminates TLS itself set
  `BRAINID_SESSION_COOKIE_SAME_SITE=none` only if a cross-site POST must carry the session
  cookie, and set `BRAINID_SESSION_COOKIE_DOMAIN` to the shared parent domain of the four hosts.
- Middleware connections default to plaintext (`redis://`, `amqp://`) with validated scheme,
  host and port. Set `BRAINID_REDIS_TLS=true` to connect to Redis over `rediss://` (rustls,
  system trust store, certificate and hostname verification) and `BRAINID_RABBITMQ_TLS=true`
  for `amqps://` with default port `5671`; the Redis crate enables `tokio-rustls-comp` and lapin
  uses its default rustls backend. Custom private CAs must be added to the OS trust store
  (`ca-certificates` is installed in the runtime image).
- Each process derives its public base URL (`brainid.server.*-public-base-url`, used by OIDC
  issuers, SSO callbacks, and email links) from its domain and the TLS mode in
  `deploy/scripts/run-rust.sh`; override `BRAINID_SERVER_[AUTH|MGT|UC|OPENAPI]PUBLICBASEURL`
  in the environment when the external URL differs. When a proxy terminates TLS, always set the
  four URLs to the https addresses: the derived `http://` URLs break OIDC redirect validation.
- All four Rust services apply pending migrations automatically at startup through
  `brainid_core::migrations`, using the same Liquibase XML files and `brainid_changelog_table`
  history, so existing deployments upgrade in place without a manual migration step. The
  optional `bash scripts/bootstrap-db.sh` can pre-apply the same changelogs from a checkout
  (using the `liquibase` CLI when present, otherwise the digest-pinned `liquibase/liquibase`
  Docker image, with the JDBC driver verified against its pinned SHA-256); it reads
  `BRAINID_DATASOURCE_*` and is idempotent. The database password reaches Liquibase through
  `LIQUIBASE_COMMAND_PASSWORD` (`docker run -e LIQUIBASE_COMMAND_PASSWORD`), never through
  command-line arguments. The Rust migrator and the script take the same
  `brainid_changelog_lock_table` lock row as Liquibase, so they wait for each other instead of
  applying DDL concurrently. The script only manages the schema; it does not seed rows.
- `brainid-mgt` runs the Rust system initializers in `apps/brainid-mgt/src/initializer.rs`
  before serving. They create, when missing, the legacy fallback `security.aes_secret` (a random
  32-byte base64 key), the root organization, the `geoip.config` default, the `parsonbyte`
  administrator with root membership, and the three default app groups; existing rows are never
  overwritten. Production deployments should set an external AES-256 master key through
  `BRAINID_SECURITY_AESMASTERKEY` (or `BRAINID_SECURITY_AESMASTERKEY_FILE`); it takes precedence
  over `security.aes_secret`, is validated at startup, and is never stored in the database. New
  ciphertext uses the versioned `v1:` AES-GCM envelope and legacy rows are re-encrypted on
  startup when the master key is present; signing private keys, IdP app secrets and application
  client secrets use AES-GCM envelopes (client secrets additionally store an Argon2id verifier).
  The initial administrator password is random and written to `$HOME/.brainid/secrets/initialAdminPassword`
  (`/data/.brainid/secrets/initialAdminPassword` in the container) with owner-only permissions;
  set `BRAINID_INITIAL_PASSWORD_TYPE=value` and `BRAINID_INITIAL_PASSWORD_VALUE` to use a fixed
  initial password instead. The other applications do not run these initializers. New schema
  changes go into `migrations/db/*.xml` and are included from the master changelog. Outbound
  webhook and logout-notification URLs pass through `brainid_support::security::outbound`
  (HTTPS required except explicitly opted-in loopback, loopback/private/link-local/metadata
  destinations rejected by default, resolved IPs pinned against rebinding).
- Each application exposes `/actuator/health`, `/actuator/health/readiness` and
  `/actuator/health/liveness` on its own port; the container health check probes readiness and
  `/healthz` through nginx (every HTTP and HTTPS domain server serves `/healthz`), and the nginx
  templates return 404 for `/actuator/`. Actuator metrics are not implemented by the Rust
  applications.

## Rule Loading

Read the rules that apply before changing files:

- `.agents/rules/codegraph.md` before exploring or indexing the repository with CodeGraph.
- `.agents/rules/code-style.md` before writing or changing source code.
- `.agents/rules/dependencies.md` before adding, replacing, or removing a dependency or
  third-party library.
- `.agents/rules/defensive-programming.md` before writing or changing production or test code.
- `.agents/rules/security.md` before changing authentication, authorization, session, token, or
  secret-handling code.
- `.agents/rules/authentication-session.md` before changing authentication, session, token,
  permission, or SSO flow code.
- `.agents/rules/encryption.md` before changing encryption, decryption, hashing, signature, or
  key-management code.
- `.agents/rules/web.md` before changing HTTP endpoints or request and response types.
- `.agents/rules/api-routing.md` before changing API routes, protocol endpoints, gateway routes,
  or generated URLs.
- `.agents/rules/database.md` before changing schemas, migrations, storage names, or cache keys.
- `.agents/rules/error-handling.md` before changing exception handling or error responses.
- `.agents/rules/frontend-ui.md` before changing frontend UI code, components, styles, motion,
  charts, or UI dependencies.
- `.agents/rules/testing.md` before adding or changing tests.
- `.agents/rules/comment.md` before adding, changing, or reviewing comments.
- `.agents/rules/logging.md` before adding or changing log statements.
- `.agents/rules/changelog.md` before changing changelog files or published release notes.
- `.agents/rules/commit.md` before staging or committing.
- `.agents/rules/release.md` before changing release workflows, version bumps, or publishing
  container images.
- `.agents/rules/pull-request.md` before drafting or creating a pull request.

Rules are mandatory. When a nested `AGENTS.md` gives more specific instructions, follow it within
that directory.

## Workflow

- Inspect existing code and tests before adding abstractions or dependencies.
- Keep changes scoped; do not reformat or refactor untouched code.
- After completing a change, run the repository's documented full verification command and
  report the task as done only when it passes. Skip it only when the user explicitly waives
  testing for that task. If the verification cannot run, say so and do not report the task as
  complete.
- Use the `tolim-review` skill for code reviews and pre-commit quality gates.
- Use the `tolim-commit` skill only when the user explicitly asks to commit.
- Merge pull requests with rebase (or squash) so main stays linear; never create merge commits.
  Follow `.agents/rules/pull-request.md` for the full merge policy.
- Commit on a dedicated branch; create one from the current `HEAD` when on the main branch.
