# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- The project's display names are `大脑 ID` (Chinese) and `BrainID` (English). Use `大脑 ID`
  for the Chinese Feishu release card title and `BrainID` for the repository, package
  identifiers, and English copy.
- This repository is being rebuilt from scratch on this branch. The previous implementation is
  history, not a reference: do not assume its modules, package names, or code layout.
- Choose the implementation language, frameworks, and module layout as the project takes shape.
  When a structural decision is made, record it in the repository and keep these instructions
  and the rules aligned.
- Keep build, test, and local development commands documented in the repository root so agents
  and contributors can run them without guessing.

## Authentication Service

- `brainid-auth` is the single sign-on service and OpenID Connect provider. It owns the login
  chain (password, email/SMS OTP, DingTalk/Feishu, identity binding), the login SPA
  (`brainid-web/apps/auth`), and the Authorization Server endpoints.

- Interactive sign-in passes through mgt-managed authentication policies after primary
  authentication. Enabled policies are evaluated by ascending priority and the first match decides
  allow/deny; an allow policy can also require an MFA challenge. Policies support user, user group
  and organization scopes with exclusions, a UTC time range, and province-level sign-in regions.
  Unmatched sign-in is allowed. MFA methods are configured in mgt: SMS code, email code and OTP
  codes (SHA-256 TOTP) are integrated; face and fingerprint settings are shown as not integrated.
  Policies apply to new interactive logins, not retroactively to existing sessions or other grants.
- `brainid-uc` and `brainid-mgt` are OIDC clients of the auth service and keep local
  sessions; they never authenticate passwords directly. The UC reads its client secret from
  `BRAINID_AUTH_UC_CLIENT_SECRET` and the console from `BRAINID_AUTH_MGT_CLIENT_SECRET`;
  each must match the auth service's `BRAINID_AUTH_CLIENTS_UC_SECRET` /
  `BRAINID_AUTH_CLIENTS_MGT_SECRET`.
- The auth service public URL comes from `brainid.server.auth-public-base-url`
  (`BRAINID_SERVER_AUTHPUBLICBASEURL` in deployments). OIDC issuer, discovery, and callback URLs
  resolve through `ContextService.getOidcPublicBaseUrl()`.
- Applications keep their own Spring Session namespaces, but all four share one parent-domain
  envelope cookie (`__Secure-Session-Cookie-44wiygwj`, one slot per application). Set
  `BRAINID_SESSION_COOKIE_DOMAIN` to the common parent (for example `.slainc.cn`) in deployment;
  the cookie stays host-only when the setting is empty. SSO is the auth-service session plus OIDC
  redirects; logout propagates through RP-initiated and OIDC back-channel logout. Other cookies
  are `__Host-Csrf-Cookie-9gw1t3s3` (per origin), `__Secure-Remember-Me-3y3nu4gd`, `Locale-x122avmn`,
  `Last-Login-Identity-f2zsb3nr`, and `Visit-Id-o8x5anc1`.
  Cross-service asynchronous messaging uses RabbitMQ through `brainid-rabbitmq` (Spring Boot's
  RabbitMQ starter, `RabbitTemplate`, and `@RabbitListener`). Configuration refresh, session
  revocation notifications, and mail/SMS delivery use RabbitMQ; local audit events remain
  in-process. RabbitMQ connection settings use the standard `SPRING_RABBITMQ_*` variables.
- Business application protocols live in `brainid-protocol`: OIDC is hosted by `brainid-auth`,
  while Form, JWT, CAS and SAML endpoints are hosted by `brainid-uc` and share its local
  session. SAML uses OpenSAML 5 with Sweden Connect `opensaml-addons`; OpenSAML 5 resolves
  from the Shibboleth Maven repository configured in `settings.gradle`.
- Passwords are hashed with Argon2 (Spring Security `Argon2PasswordEncoder` backed by Bouncy
  Castle, the default in the delegating encoder); legacy bcrypt/pbkdf2 hashes still verify.
- The auth service rate-limits login and OTP endpoints per client IP with Redis counters
  (`AuthenticationRateLimitFilter`), on top of per-account lockout and per-recipient OTP
  throttling. The defaults are 20 login attempts, 5 OTP sends, and 30 OTP verifications per
  minute; tune them with `brainid.security.rate-limit-login`, `rate-limit-otp-send`, and
  `rate-limit-otp-verify` (environment variables `BRAINID_SECURITY_RATELIMITLOGIN`,
  `BRAINID_SECURITY_RATELIMITOTPSEND`, `BRAINID_SECURITY_RATELIMITOTPVERIFY`). The client IP
  comes from `X-Forwarded-For` parsed right to left through trusted proxies
  (`brainid.server.trusted-proxy-cidrs`, environment
  `BRAINID_SERVER_TRUSTEDPROXYCIDRS`); loopback is trusted by default and deployments behind
  an external TLS proxy must list the proxy address ranges. Scheduled maintenance tasks guard
  cross-instance execution with the Redis `@Lock` aspect, whose key is derived from the
  method signature and the argument values.

## Build and Verification

- The application version is defined once in the root `VERSIONS` file. `build.gradle` reads it,
  the `Version` class in `brainid-support` is generated from it, and the Dockerfile, the CI
  workflows, and the OpenAPI document name derive from it. Do not hardcode the version elsewhere.
- Full verification: `./gradlew build` — compiles every module, runs every test, and validates
  the committed OpenAPI document.
- Integration verification: `.github/workflows/ci.yml` runs the backend build, regenerates the
  OpenAPI contract and fails on drift, runs the web typecheck and unit tests, the Playwright E2E
  smoke pass, and free OSS security scans (Semgrep, Trivy, gitleaks) against the whole repository.
  Scanner images are pinned in `.github/security/docker-compose.yml` and updated by Dependabot.
  Accepted scanner findings live in `.gitleaks.toml`; add an entry there only with a concrete
  reason.
- Release: changing the version in `VERSIONS` on `main`, pushing a matching `v<version>`
  tag, or running `.github/workflows/release.yml` manually triggers the release workflow, which
  builds and tests the backend, builds the container image, pushes `<version>` and `latest` to
  `ccr.ccs.tencentyun.com/tolim/brainid` using the
  `CCR_USERNAME`/`CCR_PASSWORD` repository secrets, and creates the `v<version>` GitHub release
  with bilingual notes generated from `CHANGELOG.zh.md` and `CHANGELOG.md`. Keep both files in
  sync when releasing and group entries under `新增功能` / `New Features`, `体验优化` /
  `Improvements`, `问题修复` / `Bug Fixes`, and `其他变更` / `Chores`.
  GitHub Actions is the only image publishing path: never push `release-v*` tags, which could
  trigger a redundant registry-side build.

## API Documentation

- The public API prefix is fixed at `/apis/brainid.tolim.cn/v1`; it is independent of `VERSIONS`.
  The OpenAPI document filename still derives from the application version.
- Generate an application fragment: `./gradlew :brainid-uc:generateOpenApiDocs`,
  `./gradlew :brainid-mgt:generateOpenApiDocs`, `./gradlew :brainid-open-api:generateOpenApiDocs`,
  or `./gradlew :brainid-auth:generateOpenApiDocs`.
- Merge the fragments into the committed contract: `./gradlew :api-docs:generateOpenApiDocs`
  (writes `api-docs/openapi/v3_0/apis_api_<version>.json`).
- Validate the committed contract: `./gradlew :api-docs:validateOpenApiDocs` — also part of
  `check` and `assemble`.
- OpenAPI generation runs the full application context with mocked infrastructure; do not add
  database, Redis, or Elasticsearch connections to these tests.

## Internationalization

- Backend exceptions, log messages, and Bean Validation messages are localized. Resolve text
  through `cn.tolim.brainid.support.i18n.Messages` in `brainid-support`; never pass a hardcoded
  sentence to `throw` or a logger.
- Message bundles: `brainid-communal/src/main/resources/i18n/messages.properties` (Chinese
  default) and `messages_en.properties` (English). Both must contain the same keys; the
  `MessagesTest` in `brainid-communal` enforces parity.
- Key namespaces: `error.<module>.…`, `log.<module>.…`, and `validation.<module>.…`, where
  `<module>` is `support`, `communal`, `core`, `mgt`, `uc`, `open_api`, `audit`,
  `synchronizer`, `authentication`, `auth`, `identity_source`, `application`, or `protocol`.
  Patterns use MessageFormat placeholders (`{0}`, `{1}`), not SLF4J `{}`.
- Bean Validation annotations use `{validation.<module>.…}` keys resolved through
  `spring.messages.basename=i18n/messages`, configured in every application's
  `application.properties`.
- The locale comes from the `Locale-x122avmn` cookie, then `Accept-Language`, then Simplified
  Chinese (`BrainIdLocaleResolver` in `brainid-communal`).
- Frontend user-facing text and error messages use the `@brainid/site-i18n` locale resources in
  both `zh-CN` and `en-US`; do not hardcode display strings in components.

## Web Workspace

- `brainid-web` is a Bun workspaces monorepo; apps live under `brainid-web/apps/`, packages
  under `brainid-web/packages/`, and the Playwright E2E suite under `brainid-web/e2e/`. Run Bun
  commands from `brainid-web/` and commit `bun.lock`, not `package-lock.json`.
- Bun manages dependencies and scripts; Node.js 24 remains required to run Umi, Vitest, and
  Playwright. Keep the hoisted `node_modules` layout configured by `bunfig.toml`; Umi's
  `npmClient` option does not accept `bun`, so leave `npmClient: 'npm'` in its config.
- Web verification: run `bun install --frozen-lockfile`, `bun run typecheck`, `bun run test`,
  and `bun run build:api-client` — none are part of `./gradlew build`.
- E2E smoke: `bun run test:e2e` (workspace `@brainid/e2e`). It expects the auth service on
  `http://localhost:1990`, the UC on `http://localhost:1989`, and the console on
  `http://localhost:1898`; sign-in runs through the auth service's login page. Override with
  `BRAINID_E2E_AUTH_URL`, `BRAINID_E2E_MGT_URL`, and `BRAINID_E2E_UC_URL`, and install the
  browser once with `bunx playwright install chromium`. The suite signs the administrator in,
  completes the forced password reset when the account is flagged, and then walks every page. Set
  `BRAINID_E2E_ADMIN_PASSWORD` to the administrator's current password and
  `BRAINID_E2E_TARGET_PASSWORD` to the password used after a forced reset. The suite drives the
  UI only; it does not need a pre-populated database.
- `@brainid/api-client` is generated from the committed OpenAPI contract with
  `openapi-generator-cli` (typescript-axios generator, version pinned in `openapitools.json`)
  via `bun run openapi:generate`. The generated `src/` tree and `entry/api-client.ts` are
  committed; do not edit them by hand — adjust the scripts in `packages/api-client/scripts/` or
  the backend contract instead. The entry exports `apiBasePath`, derived from the contract
  paths during generation; build URLs for endpoints outside the contract (login, logout, OTP)
  from it instead of hardcoding the versioned prefix.
- `brainid-web/apps/mgt` is the administration console (Umi Max SPA, port 4300). It signs
  administrators in through the auth service's OIDC provider (registration `mgt`); the mgt
  chain maps the ID token subject to an ADMIN identity. The user table is shared with the
  UC, so an administrator account can also sign in to the UC.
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
- `@brainid/site-ui` is the shared design system built on Ant Design and Pro Components; theme
  tokens, layout shells, and shared components live there, and app code consumes them instead
  of re-implementing primitives.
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
  `omit`) plus `aesGcmEncrypt`/`aesGcmDecrypt`, which mirror the backend `CryptoFacade` wire
  format (base64 of a 12-byte IV followed by the ciphertext). Use WebCrypto; do not add
  `crypto-js`, `lodash`, or another utility/crypto library.
- `@brainid/site-authentication` holds the authentication flow: the current user
  (`/session/current_user`), password login (fetch the login secret from `/public_secret`,
  AES-GCM-encrypt the password, POST the form to `/login`), logout, the 401 unauthorized
  handler, and the action filter. React bindings live under `@brainid/site-authentication/react`
  (`AuthProvider`, `useAuth`, `useCurrentUser`, `useIsAuthenticated`). The login and logout
  routes are Spring Security endpoints outside the OpenAPI contract; apps must build those
  URLs from the `apiBasePath` exported by `@brainid/api-client`. The defaults in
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
  `antd` 6, `@ant-design/pro-components`, `@ant-design/icons`, `@ant-design/charts`,
  `@ant-design/maps`, `echarts`, `ahooks`, `@ahooksjs/use-url-state`, `antd-style`,
  `antd-img-crop`, `classnames`, `react-fast-marquee` (announcement banner), `dayjs` (the date
  engine Ant Design pickers use; picker values are dayjs objects), and
  `google-libphonenumber` (phone number parsing and validation) for frontend code; plus
  `typescript`, `@openapitools/openapi-generator-cli`, `vitest`, `jsdom`,
  `@testing-library/react`, `@playwright/test` (E2E smoke), and `rimraf` for tooling. Do not
  add another HTTP client, i18n library, UI or charting library, or OpenAPI generator without
  recording the decision here.

## Container Deployment

- The deployment image bundles the auth, UC, management, and Open API bootJars (with the
  built SPAs) and nginx in one container supervised by supervisord. The bootJars are extracted with the Spring Boot
  `tools` jarmode and the four applications share a single dependency library directory, so the
  image carries one copy of the third-party jars instead of four. Releases publish multi-arch
  images (`linux/amd64` and `linux/arm64`) as
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>`; build a
  local image with `docker build -t "brainid:$(cat VERSIONS)" .` when needed.
- The container runs as the unprivileged user `brainid` (UID/GID 10001) and nginx listens on
  `8080`/`8443`; the 1Panel compose file publishes `8080` as host `18080` behind the
  TLS-terminating reverse proxy. Upgrading a deployment
  created before the unprivileged image requires
  `docker run --rm -v <stack>_mgt-home:/data -v <stack>_app-logs:/logs alpine:3 chown -R 10001:10001 /data /logs`
  so the data and log volumes stay writable, and TLS certificates under `deploy/certs/` must be
  readable by UID 10001 (for example `chown 10001:10001 deploy/certs/privkey.pem`).
- Run the application with `docker compose -f deploy/docker-compose.yml up -d` after logging in
  to the registry with
  `docker login ccr.ccs.tencentyun.com`. That generic compose
  file runs only the application container and expects external middleware: PostgreSQL
  (`jdbc:postgresql://host.docker.internal:5432/brainid`), Redis, RabbitMQ, and Elasticsearch defaults
  resolve to `host.docker.internal`, so the shipped defaults work when the middleware runs on
  the Docker host. Every setting — middleware connection settings, domains, OIDC client
  secrets, public base URLs, ports — is an environment variable with a default, overridable
  through `deploy/.env` next to the file. It publishes host `8080`/`8443` and runs in
  plain-HTTP mode on the `*.localhost` domains.
- `deploy/docker-compose-1panel.yml` is the private 1Panel deployment: it carries the complete
  deployment configuration inline (domains, OIDC client secrets, PostgreSQL, Redis, RabbitMQ,
  and Elasticsearch connection settings, the https public base URLs, the `1panel-network`
  attachment, and the host `18080` publication); it pulls the `latest` release image and runs
  only the application container, while the middleware services are external and resolve by
  container name on `1panel-network`.
- TLS certificates for the four domains go in `deploy/certs/` as `fullchain.pem` and
  `privkey.pem`. The image serves TLS from them by default; `BRAINID_HTTP_ONLY=true` serves
  plain HTTP on `8080` and is the generic stack's local default and the 1Panel mode behind the
  external TLS-terminating proxy. The generic stack defaults session cookies to `Secure=true`
  and `SameSite=lax`; when it terminates TLS itself set `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE=none`
  only if a cross-site POST must carry the session cookie, and set
  `BRAINID_SESSION_COOKIE_DOMAIN` to the shared parent domain of the four hosts.
- Each process derives its public base URL (`brainid.server.*-public-base-url`, used by OIDC
  issuers, SSO callbacks, and email links) from its domain and the TLS mode in
  `deploy/scripts/run-java.sh`; override `BRAINID_SERVER_[AUTH|MGT|UC|OPENAPI]PUBLICBASEURL`
  in the environment when the external URL differs. When a proxy terminates TLS, always set the
  four URLs to the https addresses: the derived `http://` URLs break OIDC redirect validation.
- The initial administrator password is generated randomly and written to
  `/data/.brainid/secrets/initialAdminPassword` in the container; the default account is
  `parsonbyte`. Pass `-Dinitial.password.type=value -Dinitial.password.value=<password>` to use a
  fixed value (the E2E job does this).
- Each application exposes `/actuator/health`, `/actuator/health/readiness` (readiness state,
  PostgreSQL, Redis, RabbitMQ, Elasticsearch) and `/actuator/metrics` on its own port; the container health
  check probes readiness, and the nginx templates return 404 for `/actuator/`.

## Rule Loading

Read the rules that apply before changing files:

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
- Use the `review` skill for code reviews and pre-commit quality gates.
- Use the `commit` skill only when the user explicitly asks to commit.
- Merge pull requests with rebase (or squash) so main stays linear; never create merge commits.
  Follow `.agents/rules/pull-request.md` for the full merge policy.
- Commit on a dedicated branch; create one from the current `HEAD` when on the main branch.
