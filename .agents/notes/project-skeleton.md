# Project Skeleton Notes

## Positioning

- BrainID Unified Authentication Center: the SSO single sign-on and unified authentication service for the platform.
- The `refactor/unified-authentication-center` branch is a clean-room rebuild. The previous implementation is history only; its structure is not reused.
- Authentication, sessions, permissions, and SSO are built on Sa-Token. All cryptographic operations go through spissatus4j.

## Stack

- Java 25 (required by spissatus4j)
- Spring Boot 4.2.0
- Gradle 9.9.3 (wrapper in place)
- Sa-Token 1.46.0 (since 1.45.0 there is a `sa-token-spring-boot4-starter`)
- spissatus4j 0.1.0 (`cn.tolim.spissatus4j:spissatus4j-*`)
- MyBatis-Plus 3.5.19 (`mybatis-plus-spring-boot4-starter` plus `mybatis-plus-jsqlparser`)
- Testcontainers 2.0.5 (integration tests only; PostgreSQL module and a generic Redis container)
- Spring Authorization Server 7.2.0 (Boot-managed OAuth 2.1 / OIDC endpoints)
- OpenSAML 4.0.1 + Apache Santuario XMLSec 4.0.4 (SAML 2.0 IdP; signing and digests still go through spissatus4j)
- WebAuthn4J 0.32.1 (server-side WebAuthn/Passkey verification)
- UnboundID LDAP SDK 7.0.7 (LDAP client and directory source, not an LDAP server)

## Versions and Coordinates

- Single source of the project version: `gradle.ext.appVersion = '0.1.0-alpha.1'` in `settings.gradle`, injected into every project through `gradle.beforeProject`.
- Group: `cn.tolim.brainid`.
- Dependency versions are managed in `gradle/libs.versions.toml`; module build scripts reference them through the version catalog.

## Module Layout

The top level is organized by architectural role, not by "shared vs not shared".

- `brainid-communal/`: passive technical kernel; no business semantics, no business orchestration. Modules: core (contracts, errors, pagination, id, ip region), context, logger, web, data (MyBatis-Plus foundation), datasource, cache, crypto (the only spissatus4j holder), sensitive, ratelimit, captcha, gray, job, event (outbox/webhook mechanism), security-adapter (downstream JWT verification), test (java-test-fixtures)
- `brainid-core/`: shared business kernel used by multiple applications. Modules: identity (account aggregate, credentials, bindings, external identity ports and mapping, persistence; merged local persistence and ports), authn (password policy, lockout, one-time codes), session, token, security (RBAC persistence and Sa-Token adapters), tenant (tenant model, organization, datasource routing), lifecycle (invitations, password history, account tokens)
- `brainid-authentication/`: login methods. Modules: core (unified password/external-identity/one-time-code authentication, active-tenant verification), web (shared session, password-reset, and verification-code HTTP API used by both deployable applications), mfa (recovery codes, TOTP, WebAuthn), email, sms, feishu, dingtalk
- `brainid-synchronizer/`: directory sync. Modules: core, feishu (official SDK directory source plus identity normalizer), dingtalk (legacy TOP directory source plus identity normalizer and models)
- `brainid-protocol/`: SSO protocols. Modules: core, oauth2, oidc, saml2, cas, scim, ldap
- `brainid-notify/`: notification channels. Modules: core, template, email, sms
- `brainid-application/`: OAuth/CAS client registry and consent
- `brainid-audit/`: append-only operation audit, query, export, retention
- `brainid-gateway/`: microservice, API gateway
- `brainid-sso/`: deployable authentication center application
- `brainid-sso-mgt/`: deployable management platform application
- `brainid-build-logic/`: included convention-plugin build; `brainid.java-conventions` sets the Java 25 toolchain and JUnit platform for every subproject

## Key Conventions

- API routes use the prefix `/apis/brainid.tolim.cn/{version}/`, where `{version}` comes from the version in `settings.gradle`. Never hardcode it.
- Java packages follow the module ring: `brainid-communal-<x>` to `cn.tolim.brainid.communal.<x>`, `brainid-core-<x>` to `cn.tolim.brainid.core.<x>`, `brainid-authentication-<x>` to `cn.tolim.brainid.authentication.<x>`, and likewise for synchronizer, protocol and notify; `brainid-application` to `cn.tolim.brainid.application`, `brainid-audit` to `cn.tolim.brainid.audit`.
- Crypto: only `brainid-communal-crypto` declares the spissatus4j dependencies and exposes facades; other modules must not import spissatus4j types directly. Production key material uses `brainid.crypto.key-provider` (`file` or `keystore` with a required master/store password); `memory` is only an explicit test/dev choice. `CryptoFacade.totp()` imports a generated HMAC-SHA256 key, returns the Base32 secret once, and stores only the managed key id.
- Sa-Token: use `sa-token-spring-boot4-starter` exclusively. SSO sessions remain Sa-Token; OAuth2/OIDC, CAS, and SAML authenticate by reading the existing Sa-Token session through dedicated security bridges, not by creating a second password login. Sessions use `sa-token-redis-template` in production and the in-memory implementation locally and in tests.
- Data: entities extend `BaseEntity`; `brainid.data.node-id` (0-1023) is required at startup; entities with JSONB fields must set `@TableName(autoResultMap = true)` for `JsonbTypeHandler` to apply on reads.
- Cache: build every Redis key with `CacheKey`; every write requires an explicit TTL; values are JSON encoded with Jackson 3.
- Authn: `brainid.authn.*` configures password length, lockout, and verification codes; failed logins are counted in Redis under `brainid:authn:login_failures:v1:{accountId}`; verification codes are stored as SHA-256 digests under a hashed subject key and consumed atomically.
- Local identity: login names are normalized to lowercase; accounts, password credentials, and external identity bindings live in `brainid_accounts`, `brainid_account_credentials`, and `brainid_identity_bindings`; bindings carry the core `ExternalIdentity` key; Liquibase YAML under `db/` is the only schema source.
- Identity mapping: no self-service registration; `ExternalIdentityMapping` only resolves existing bindings (`requireLinked`) and supports explicit administrative linking (`link`); accounts, credentials, and bindings are provisioned by the management platform.
- Authentication: `AuthenticationService` covers password, external identity, and email/SMS one-time-code logins; password failures count against a hashed login key from `brainid.authn.*`, external and code logins only resolve existing bindings, and successful results are handed to the session layer by the service.
- Authentication providers: only the official Feishu, DingTalk, and Tencent Cloud SDKs are used; providers and senders never create accounts or bindings, and codes, tokens, and phone numbers never reach logs. Email/SMS verification-code senders deliver through the notify-email/notify-sms transport beans; the authentication modules no longer own JavaMail or Tencent SMS clients.
- Code channels: email bindings use the stripped, lowercase subject; SMS bindings use the stripped subject; management provisioning must store the same normalized external id that `CodeChannel` produces.
- Sensitive data: mask emails, phones, names, and ID cards with `Masking` before logging or returning them; raw values never reach logs.
- Audit: `brainid_audit_events` is append-only; use the stable `AuditEventCodes`, store correlation ids and JSONB details, and never store credentials, tokens, or unnecessary personal data.
- Tenant: `TenantCode` is the tenant key carried in `RequestContext.tenantId`; accounts remain global, account-tenant membership and org-unit membership are modeled in `brainid_tenant_members` / `brainid_org_unit_members`; tenant datasource routing falls back to the default datasource when the tenant is absent or unknown.
- Notify: templates use `{name}` placeholders under `brainid.notify.templates.<code>`; SMS notification bodies are sent as the single Tencent template parameter; recipients and bodies never reach logs.
- Test fixtures: `brainid-communal-test` exposes `TestPostgres`, `TestRedis`, `InMemoryCache`, and in-memory identity repository/directory fixtures for module tests.
- Security: `RolePermissionSource` supplies roles/permissions to Sa-Token through `StpInterface`; the default source is empty (deny-by-default); `SecurityAccess` translates denials into shared 403 domain errors.
- Security adapter: downstream services verify Sa-Token JWT access tokens with `sa-token-jwt` and a shared HS256 secret. Only tokens carrying the `eff` claim are valid; invalid/expired tokens are rejected.
- Gray: `GrayPolicy` supports OFF/ALL/ALLOWLIST/PERCENTAGE with deterministic key bucketing; it is a decision primitive, not a gateway implementation.
- Tenant verification: `TenantVerificationService` requires an existing active current tenant before issuing or verifying codes; it never creates accounts.
- Directory sync: `DirectorySyncService` walks `DirectorySource` pages and calls a management-controlled `DirectoryProvisioner`; it never runs in a login path. DingTalk full-directory sync uses the legacy TOP department and user list endpoints with a corp access token from the official OAuth2 SDK client.
- MFA: recovery codes remain digest-only; TOTP is RFC 6238 HMAC-SHA256 using a managed imported key (no SHA-1, no raw server-side secret); WebAuthn uses WebAuthn4J for registration/assertion verification, single-use account-bound challenges, and persisted public credential records. No TOTP/WebAuthn private key is stored by the application.
- Protocols: OAuth2/OIDC use Spring Authorization Server with a custom `JwtEncoder` that signs through spissatus4j (private keys never leave the key manager), an RSA public JWK source, `oauth2_authorization`/`oauth2_authorization_consent` JDBC persistence, and the versioned `/apis/brainid.tolim.cn/{version}/...` endpoints. SAML2 signs XMLDSig with spissatus through Santuario canonicalization. CAS tickets are opaque, hashed at rest, single-use, and bound to an allowlisted service URL. SCIM uses personal access tokens with a `scim` scope and maps users to local accounts and groups to org units. LDAP is a client-side bind/authentication and paged directory source, not a listener.
- Rule files live in `.agents/rules/`; the load order is documented in `AGENTS.md`.

## Current State

- `brainid-communal-core` now contains the complete P0 foundation: `contract.ApiVersion` (version, prefix, path builder), the domain error hierarchy, and the pagination model (`PageQuery`, `PageResult`).
- The foundation also provides identifier utilities (`SnowflakeIdGenerator`, `Uuids`), IP literal parsing (`IpAddresses`), bearer token header handling (`BearerTokens`), and the ip2region v4/v6 resolver with bundled databases.
- `brainid-communal-context` provides the scoped request context (`RequestContext`, `RequestContexts`) on Java 25 ScopedValue, trace propagation (`TraceIds`, W3C `Traceparent`), client address extraction (`ClientAddresses`), and executor hand-off through `wrap`/`decorate`.
- `brainid-communal-logger` mirrors the request context into SLF4J MDC (`MdcKeys`, `MdcContexts`, `MdcScope`), propagates MDC across threads (`wrap`/`decorate`), builds structured event text (`LogFields`), and ships shared Logback defaults (`LogbackDefaults`, `logback-defaults.xml`).
- `brainid-communal-web` provides the HTTP boundary: `RequestContextFilter` (trace/client address binding and `X-Request-Id` response header), `ApiPrefixFilter` enforcing the versioned route prefix, `PageQuery` argument resolution, the single `ApiExceptionHandler` with the RFC 9457 `ApiError` envelope, and `WebConfiguration` for assembly.
- `brainid-core-session` wraps the Sa-Token session lifecycle (`LoginSessions`, `SessionInfo`, account-level login checks, raw token access, and token-level revoke and kickout) and translates a missing login into the shared 401 domain error.
- `brainid-communal-crypto` is the only module that declares spissatus4j; it exposes `CryptoFacade` with AEAD sealing, Argon2id password hashing (with rehash detection), HMAC-SHA256 and RSA signing, SHA-256 digests, constant-time comparison, and CSPRNG tokens.
- `brainid-communal-data` provides the persistence foundation: `BaseEntity` (Snowflake id, audit timestamps, optimistic-lock version), the `Pagination` bridge between the core page contracts and MyBatis-Plus pages, `DataConfiguration` (PostgreSQL pagination, optimistic locking, audit fill, Snowflake ids from `brainid.data.node-id`), and `JsonbTypeHandler` for Jackson 3 JSONB columns.
- `brainid-communal-cache` provides the Redis boundary: `CacheKey` enforces the `brainid:` key grammar, `Cache` requires an explicit TTL on every write and offers atomic get-and-delete plus TTL-preserving atomic increments, `RedisCache` uses Spring Data Redis with Jackson 3 codecs, and `CacheConfiguration` wires the bean.
- `brainid-core-authn` provides the credential layer: `PasswordPolicy` and `PasswordAuthenticator` (Argon2id verification with rehash detection), cache-backed `LoginAttemptGuard` lockout, `OneTimeCodes` for MFA delivery (digest-only storage and atomic consumption), and `AuthnConfiguration` with `brainid.authn.*` properties.
- `brainid-core-identity` owns the external-to-local mapping core: `ExternalIdentity` (provider plus external id), `ExternalIdentityProfile`, `LocalAccountRef`, the `LocalAccountDirectory` lookup and bind port, and `ExternalIdentityMapping` (`findLinked`, `requireLinked`, explicit `link`). It never provisions accounts.
- `brainid-core-identity` owns the local account aggregate (`LoginName`, `AccountStatus`, `Account`, `PasswordCredential`, `IdentityBinding`), the `LocalIdentityRepository` port and its MyBatis implementation, the `LocalAccountDirectoryAdapter`, `IdentityLocalConfiguration`, and the first Liquibase master changelog under `db/` for `brainid_accounts`, `brainid_account_credentials`, and `brainid_identity_bindings`.
- `brainid-authentication-core` provides `AuthenticationService` with password authentication (Argon2id, hashed-login lockout, dummy-hash timing equalization, rehash on login), external identity authentication (existing bindings only), and email/SMS one-time-code issuance and verification; it returns `AuthenticationResult` and leaves session login to the service layer. `AuthenticationConfiguration` assembles the mapping, provider registry, code flow, and authentication beans.
- `brainid-authentication-feishu` and `brainid-authentication-dingtalk` implement `ExternalAuthenticationProvider` using the official Feishu oapi-sdk and official DingTalk OpenAPI SDK; they return only `ExternalIdentity` (union id first, open id fallback) and never create accounts.
- `brainid-authentication-email` and `brainid-authentication-sms` implement `VerificationCodeSender` by delegating to the notify-email/notify-sms `NotificationSender` beans; they no longer own JavaMail or Tencent SMS clients, only deliver codes, and never resolve or create accounts.
- `brainid-communal-sensitive` provides `Masking` for email, phone, name, and ID card values with code-point-safe masking for Unicode.
- `brainid-audit` provides `AuditRecorder`, append-only `brainid_audit_events`, stable event codes, request-context correlation fields, JSONB details, and `AuditConfiguration`.
- `brainid-communal-test` provides shared test fixtures: PostgreSQL/Redis Testcontainers, Liquibase migration helper, in-memory cache, and identity repository/directory fakes.
- `brainid-communal-datasource` provides `DataSourceRouter` and `RoutingDataSource`; empty or unknown routes use the default datasource.
- `brainid-core-tenant` provides `TenantCode`, `TenantStatus`, `Tenant`, `TenantRepository` with MyBatis persistence and `brainid_tenants`, `CurrentTenant`, and `TenantConfiguration`.
- `brainid-core-tenant` provides `TenantDataSourceRouter` and `TenantDataSources`, routing by the current tenant code with default fallback.
- `brainid-notify-core`, `notify-template`, `notify-email`, and `notify-sms` provide notification channels/sender routing, placeholder templates, JavaMail delivery, and Tencent Cloud SMS delivery; SMS uses the notification body as the single template parameter.
- `brainid-core-security` provides `RolePermissionSource`, `SaTokenPermissionAdapter`, `SecurityAccess`, and a deny-by-default `SecurityConfiguration`.
- `brainid-communal-security-adapter` provides `JwtTokenVerifier`/`SaTokenJwtVerifier` for downstream resource servers using `sa-token-jwt` HS256 tokens.
- `brainid-communal-gray` provides `GrayPolicy` (`OFF`/`ALL`/`ALLOWLIST`/`PERCENTAGE`) and configuration.
- `brainid-core-tenant` provides `TenantVerificationService`, requiring an active current tenant before delegating to the verification-code flow.
- `brainid-synchronizer-feishu` and `identity-dingtalk` provide `FeishuIdentityNormalizer` and `DingTalkIdentityNormalizer` mapping official SDK user models to `ExternalIdentityProfile`.
- `brainid-synchronizer-core` provides `DirectorySource`, `DirectoryProvisioner`, `DirectorySyncService`, and `SyncResult`; `synchronizer-feishu` implements the official Feishu `ListUser` directory source; `synchronizer-dingtalk` implements a legacy TOP directory source (department recursion, user pagination, opaque cursors) over the official OAuth2 corp access token client.
- `brainid-authentication-mfa` now provides `TotpMfaService` (enrollment, provisioning URI, RFC 6238 SHA-256 verification, key destruction) and `WebAuthnService` (registration/authentication ceremonies, challenge storage, counter regression checks).
- `brainid-protocol-*` implement OAuth2/OIDC (SAS), SAML2 (OpenSAML + spissatus XMLDSig), CAS, SCIM 2.0, and LDAP directory integration; protocol configs live in `brainid_protocol_client_configs`, CAS/SAML state in `brainid_cas_tickets`/`brainid_saml_requests`, OAuth state in the SAS JDBC tables.
- `brainid-protocol-oauth2` serves the consent page at the versioned `oauth2/consent` route: server-rendered HTML with a no-store cache policy and a restrictive CSP, checkbox scopes, a separate deny form, and device-flow `user_code` passthrough; consent is persisted through `ClientConsentService`.
- `brainid-protocol-saml2` imports SP metadata signing certificates as spissatus verification keys for signed AuthnRequests and logout messages, tolerates line-wrapped base64 certificate values, and keeps `saml2.verify-key-id` as the explicit override.
- `brainid-synchronizer-dingtalk` implements full directory sync through the official OAuth2 corp token client and the official legacy TOP department/user list endpoints, with opaque cursors and cross-department dedupe.
- `brainid-core-security` persists roles/permissions/account-role grants through MyBatis-Plus (`MybatisRolePermissionRepository`), replacing the earlier JDBC implementation.
- `brainid-gateway` is a lightweight Spring Boot gateway rather than a Spring Cloud Gateway deployment: it only exposes versioned business routes, verifies Sa-Token JWT bearer tokens per route, forwards to configured upstreams with hop-by-hop header stripping, normalized `X-Forwarded-*` headers, and response streaming, and returns the shared RFC 9457 error envelope. The application is named `Gateway` and listens on `server.port` (7840 by default). Routes are configured under `brainid.gateway.routes` (`id`, `path-prefix` relative to the versioned API prefix, `upstream`, `authentication-required`); the shared JWT secret comes from `brainid.security.adapter.jwt.secret-key`, and `brainid.security.adapter.jwt.login-type` must match the token issuer's `brainid.token.jwt.login-type` (both default to `login`).
- `brainid-sso` is a Spring Boot application named `SSO` listening on port 7841 (overridable). Its first backend slice wires the communal kernel, identity/authn/session/security, audit, authentication-core, client registry, and OAuth2/OIDC protocol modules. It exposes local password login at `POST /apis/brainid.tolim.cn/{version}/auth/sessions`, current-session read/revoke at `GET`/`DELETE .../auth/sessions/current`, Sa-Token sessions backed by alone-redis, per-login-name rate limiting, audit recording, the hosted OAuth2 consent page, and OIDC discovery under `/.well-known/` (exempt from the API prefix). Liquibase migrates the root `db/` changelog on startup; the production crypto provider, datasource, Redis, and Sa-Token Redis are configured through `BRAINID_*` environment placeholders. No login UI is implemented yet; `brainid.oauth2.login-page` points at a future frontend.
- `brainid-protocol-ldap` loads the JVM default trust store or a configured PKCS12/JKS trust store through the UnboundID trust manager for StartTLS/ldaps; it never uses JCA key stores directly.
- `brainid-authentication-web` owns the auth API shared by both deployable applications: `POST/GET/DELETE /apis/brainid.tolim.cn/{version}/auth/sessions*` and `/auth/password-reset*`, `SessionService`, `PasswordResetService`, and the `brainid.authentication.web.login-rate-limit.*` configuration. Each application registers the `/auth` path prefix once for its own web package plus `AuthenticationWebConfiguration.WEB_PACKAGE` (Spring keys path prefixes by prefix string).
- `brainid-sso-mgt` is a Spring Boot application named `MGT` on port 7842. It assembles the communal web/data/cache/crypto/captcha/ratelimit stack, identity/authn/session/lifecycle/security, audit, authentication-core plus the email and SMS code channels, and the shared auth web API, so the management console signs in against its own backend while sharing the Sa-Token Redis session store (`sa-token.token-name=brainid-sso`, alone-redis database 1) and the same PostgreSQL schema with `brainid-sso`. Its own web API lives under the versioned `/mgt` prefix; the first endpoint is `GET .../mgt/dashboard/overview?days=N` (session-guarded), returning active account/tenant/client totals with in-range creation counts, today's successful sign-ins, an in-range success rate and success/failure counts, a per-day success/failure sign-in trend and method distribution derived from `brainid_audit_events` details (`method`/`channel`/`provider`), recent successful sign-ins with account names, and per-application consent counts. Device distribution is returned empty until sign-in events carry a device identifier. The dashboard contract is part of the committed OpenAPI document and the generated `DashboardApi`; the security variant `GET .../mgt/dashboard/security?days=N` returns failure totals, today's failures, a per-day failure trend, failure-reason distribution, sensitive audit event counts, recent failures and top failed accounts. `GET .../mgt/monitor/host` returns live host metrics from OSHI (CPU ticks, memory, disk and network rates), JVM memory/thread/GC/class metrics, host hardware details, Hikari pool and Redis memory/hit-rate figures, plus a 60-minute trend from a 30-second in-process sampler. Management provisioning APIs are still pending.
- `./gradlew build` passes with the full communal test suite, including Testcontainers PostgreSQL/Redis integration tests. The build applies the `brainid.java-conventions` plugin to every subproject. The SSO and gateway modules additionally apply the Spring Boot plugin and build executable boot jars.

## Next Steps

1. Add the SSO login UI and point `brainid.oauth2.login-page` at it; then expose email/SMS verification-code login, Feishu/DingTalk redirect/callback, and MFA challenge endpoints.
2. Host SAML2, CAS, SCIM 2.0, and optional LDAP in `brainid-sso` by importing their configuration and controller beans and supplying their base URLs.
3. Add the management provisioning APIs to `brainid-sso-mgt`.
4. Add gateway route tables for `brainid-sso` and `brainid-sso-mgt`, and review the forwarded-header trust model for the deployment topology (the gateway sets `X-Forwarded-*` from the immediate connection).
5. Remaining tiny modules intentionally have 2–3 packages because they contain only a few classes; do not create empty packages just to reach four.
