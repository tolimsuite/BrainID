# Changelog

All notable changes to BrainID are documented here.

## [1.0.1.1+R2027] - 2027-01-02

### New Features

- **First stable production release**: BrainID 1.0.1.1+R2027 is the first stable production release of 大脑 ID (BrainID). After the 0.1.x preview iterations and this comprehensive security-hardening pass across the Authentication Center, User Center, Admin Console, Open Platform and official SDKs, the core sign-in, authorization, session, identity-source and OpenAPI capabilities have been verified end to end and are ready for production deployment and upgrades.

### Bug Fixes

- Harden authorization and secret handling across the Authentication Center, User Center, Admin Console and Open Platform: Open-API `application:write` tokens can no longer rewrite their own `open_api_scopes`, organization scope or logout URL (subset of caller scopes and `system:write` required), first-party UC/MGT apps cannot be modified or deleted, delegated admins cannot reset or modify the built-in super admin or grant permissions they do not hold, read-only settings/app/IdP endpoints return masked placeholders with `hasSecret` instead of decrypted secrets (empty or masked saves keep the stored secret), and SCIM/directory export hides administrator accounts by default. Legacy password grants now evaluate the same authentication policies as interactive login and always count failures toward lockout; unknown-user login paths run a dummy Argon2; PKCE defaults on; refresh tokens rotate by default; client assertions enforce `jti` replay protection; implicit flows require `nonce` and reject token-bearing `response_mode=query`; OTP codes are stored as HMAC-SHA256; app client secrets use an Argon2id verifier plus AES-256-GCM envelope; and remember-me no longer accepts MD5 or suffix-keyed SHA-256.
- Harden signing-key and encryption-at-rest management: the internal OIDC JWK stored in Redis and per-app certificate private keys are encrypted with AES-256-GCM (legacy values migrate lazily), Redis keeps only public JWK data plus the encrypted envelope, key creation is atomic, multiple active keys rotate by `kid` and `/connect/jwks` publishes all active public keys; an external 256-bit master key (`BRAINID_SECURITY_AESMASTERKEY` or `_FILE`) takes precedence over the legacy `security.aes_secret` row and is validated at startup; ciphertext uses a versioned `v1:` envelope with legacy decryption and startup re-encryption; IdP app secrets are encrypted at rest; AES-CBC decryption validates PKCS#7 strictly; vendor protocol exceptions are documented; and secret-bearing types gained redacted `Debug` implementations plus `zeroize` buffers.
- Harden protocol handling and SLO: SAML SSO/SLO and unified protocol logins share a per-IP rate limit; SAML XML parsing enforces bounded message size (GET deflate tied to request size, POST cap 256 KiB), node limits, DTD rejection, element-depth limits and fallible depth-limited canonicalization inside bounded blocking tasks; SAML `SessionIndex` now uses the same session hash as logout tokens so SLO reaches SDK sessions; logout tokens omit `sid` for CAS and Form (SDKs fall back to subject deletion when no sid matches); JWT `id_token` carries unique `jti`, `sid` and an echoed `nonce`; the SAML CSRF gate verifies signatures instead of trusting the presence of `ds:Signature`; consent pending tokens bind the initiating user and are consumed atomically and per protocol; SAML replay fails closed; the unified login preserves CAS `service`; Form GET submissions and MD5 credential encoding are rejected for new or updated apps; and `/connect/logout` without `id_token_hint` requires a confirmation page or POST with CSRF.
- Harden the official SDKs in parity (Python, Java, Rust): browser-bound pending login state cookies on all five protocols, configurable opt-in for unsolicited SAML/JWT, validated `jwksUri` overrides (absolute http/https only), `nonce`/`jti`/`sid` handling for JWT, configurable SAML replay store, subject fallback during logout, DOCTYPE rejection (Python), node/depth limits and roxmltree 0.21.3 (Rust), and redacted credential models.
- Harden Rust memory, request resources and builds: request body limits, per-request timeouts, concurrency caps and a `CatchPanicLayer` returning 500 are applied to all four services; health probes bypass the concurrency cap; worker tasks log join errors; CSRF and lock form buffers are bounded; audit middleware avoids extra copies; the browscap ruleset no longer `Box::leak`s 57 MB; storage providers and HTTP clients are cached per settings revision with bounded upload concurrency and zero-copy S3 bodies; MGT admin password hashing runs off the Tokio workers; and the workspace release profile now enables thin LTO, `codegen-units = 1`, symbol stripping and overflow checks (panics stay unwind so a bad request cannot restart the process).
- Fix trusted client IP resolution (issue #166): MGT and UC OIDC callbacks and the audit path now resolve `X-Forwarded-For` through the configured trusted-proxy ranges instead of loopback-only, malformed CIDR entries never grant trust, and auth starts fail on invalid trusted-proxy configuration; Redis rate-limit failures use a bounded in-process per-IP fallback; Redis and RabbitMQ support TLS (`rediss://`, `amqps://`) via `BRAINID_REDIS_TLS` / `BRAINID_RABBITMQ_TLS`.
- Add a shared outbound URL policy for webhooks and logout notifications: HTTPS is required except explicitly opted-in loopback, hostnames are resolved and loopback, private, link-local, metadata, CGNAT, multicast and reserved ranges are rejected by default (`BRAINID_SECURITY_OUTBOUNDALLOWLOOPBACK` / `BRAINID_SECURITY_OUTBOUNDALLOWPRIVATE`), resolved addresses are pinned to prevent rebinding, redirects stay disabled, audit-event delivery is scoped to the subscription application and organization scope with quotas, and export counts use static table mappings.
- Harden the web edge and supply chain: CSP now removes `unsafe-eval` and inline scripts, adds `object-src 'none'`, `base-uri 'self'`, `form-action 'self'` and drops unused third-party origins; nginx sets explicit TLS protocols/ciphers, disables session tickets and hides its version; popups validate `event.origin` and post with explicit target origins; frontend builds disable source maps and reject emitted maps while keeping deterministic obfuscation and leaving anti-debug tricks off; deployment runs nginx and the Rust services as separate users with read-only root filesystems, dropped capabilities, `no-new-privileges`, disabled core dumps, `*_FILE` secret support and digest-pinned base images; CI runs Semgrep with custom Rust rules and WARNING severity, Trivy image scans, `cargo audit`/`cargo deny`, `bun audit`, a vendor bd-token job, SHA-pinned actions and full-history gitleaks with a working positive control; and local release tooling covers cosign signing, SBOMs, checksums and a signed manifest while CI still never touches the registry.
- Rotate the historical deployment credentials exposed in the accessible git history (PostgreSQL, Redis, Elasticsearch and the OIDC client secrets from before `2abab5bf`); gitleaks now extends the default ruleset with an environment-secret rule and scans full history with a commit-qualified baseline, so the leaked commits stay visible to the positive-control check while new leaks block CI.
- Fix OIDC `password` and `refresh_token` grants (and authorization-code exchange) not checking application access policies: users without application access can no longer obtain tokens through the password grant, existing refresh tokens stop issuing new tokens after app access is revoked, and the password grant rejects accounts that still require a password change (`needChangePassword`).
- Fix Open-API routes diverging from the OpenAPI contract: add the five missing User Center self-service endpoints (`GET /account/login_records`, `POST /app/access_request/create`, `DELETE /app/access_request/cancel/{id}`, `GET /app/access_request/my_list`, and `DELETE /session/device/remove`) that previously returned 404, and serve `GET /session/list` and `DELETE /session/remove` as User Center self-service operations (user OIDC JWT with `account:read` / `account:write` scopes) instead of MGT session administration handlers.
- Fix Admin Console (MGT) permission and error handling: HTTP 403 responses from non-ignored APIs no longer force a full-page redirect to `/403` (an error toast is shown instead, while `RouteGuard` still enforces route permissions); cross-domain lookups for custom field definitions, app config organization trees, and detail access-policy lists now check permissions and lazy-load so admins with only a domain-specific view or manage permission are not bounced away.
- Fix MGT online session monitoring terminating the current administrator's own session when signing out, signing out a device, or signing out all sessions on the current device row: termination previously revoked the paired Authentication Center SSO session and triggered back-channel logout, and now skips both the current MGT session and its linked Authentication Center SSO session.
- Fix User Center login records duplicating one Admin Console sign-in into two rows and omitting User Center SSO sign-ins that reuse an existing Authentication Center session: the query only deduplicates paired callback events within a bounded time window, backed by a new `1.13.0` migration creating an index on `brainid_audit (actor_id, event_time)`.
- Fix OIDC application SSO audit events (`brainid:event:app:sso`) trusting the first `X-Forwarded-For` value and allowing client IP and geolocation spoofing: resolve client IPs with the trusted-proxy rules using `X-Real-IP` as the peer address.
- Fix `/user/profile/forget_password_code`, `/user/profile/prepare_forget_password`, and `/user/profile/forget_password` being blocked by login guards in MGT when logged out and failing on Open-API because no session cookie existed: MGT exposes a public reset entry, Open-API serves them per contract with a user JWT and `account:write` scope, creating a session cookie on demand and returning a uniform success response without sending codes to unknown recipients so admin email or phone enumeration and spurious 500 responses are eliminated.
- Fix JWKS verification consistency across official SDKs: Java now force-refreshes JWKS once when a cached `kid` matches no signature (matching Python and Rust), and Python, Java, and Rust all reject empty, `null`, or non-string `kid` values before fetching JWKS, with `SDK_CONTRACT.md` and tests in all three languages updated together.
- Fix Authentication Center MFA send-code and verify endpoints reading `method` and `code` only from the URL query while the login SPA posts form bodies, which caused SMS, email and TOTP challenges to fail with HTTP 400 and made MFA sign-in impossible: both endpoints now accept form bodies as well as query parameters.
- Fix an open redirect in the post-login `redirect` parameter where URL path normalization (for example `/..//evil.com`) bypassed pre-checks and produced a protocol-relative `//evil.com` destination: normalized paths are validated again so post-login redirects stay on site.
- Fix forced password changes (`need_change_password`) applying only to OIDC authorization-code, implicit and password grants: SAML, CAS, JWT and Form protocols as well as the OIDC device authorization flow now check the flag before issuing credentials and guide the user through password reset, resuming the original authorization request afterwards; logout flows remain allowed.
- Fix the OIDC device authorization flow not checking application access policies: both device-code approval and `device_code` token exchange now verify app access, so unauthorized users cannot approve a device and users whose app access is revoked after approval cannot exchange tokens.
- Fix Open-API user disable, status-to-disabled updates and user deletion leaving sessions active: these operations now revoke sessions with the same semantics as MGT. Authentication Center SSO session principal lookup also filters out disabled, locked or expired accounts, and both MGT hard deletion and Open-API soft deletion clear third-party identity bindings so a DingTalk or Feishu identity is not stranded by leftover bindings.
- Fix administrator RBAC privilege escalation: non-super administrators are rejected when assigning the built-in super administrator role, including omitting `roleIds` on administrator creation (which previously defaulted to `super_admin`); only super administrators can grant or default-assign the super administrator role.
- Fix repeated soft-delete conflicts with legacy non-partial unique indexes returning HTTP 500: a new `1.13.1` migration converts the unique indexes on user third-party bindings, application access policies and organization codes into partial unique indexes with `WHERE is_deleted IS NOT TRUE`, so unbinding and rebinding IdP accounts, removing and re-adding app access policies, and recreating and soft-deleting organizations with the same code all succeed repeatedly.
- Fix Open-API organization creation failing when `code` (optional in the contract) was omitted because the database column is `NOT NULL`: a valid code is generated when omitted, and an explicitly duplicated code returns a parameter error instead of an internal server error.
- Fix two password policy bypasses: MGT and Open-API now record the initial password in password history on user creation (and MGT password reset rejects the current password), so the initial password cannot be reused immediately or after a single password change; MGT and Open-API user creation also resolves `CUSTOM` password policies for the target organization so organization-specific password strength rules apply at creation time.
- Fix outbound logout notification and webhook clients following redirects, causing security and delivery-state issues: logout notifications no longer follow 302/307 redirects (a 302 could drop `logout+jwt` yet be marked delivered on a 200 response, and a 307 could forward the signed JWT elsewhere); webhook deliveries only follow same-origin redirects that pass the safe URL validation, blocking cross-origin forwarding of signature headers and payloads as well as blind SSRF that bypassed the non-local HTTP restriction.
- Fix `user_merge` omitting source MFA credentials and dynamic user group exceptions: target MFA credentials of the same method and target-configured group exceptions win on conflict, while source-only MFA credentials and group exceptions move to the target, preventing orphaned credentials on deleted users and unintended group/app access caused by missing exclusions.
- Fix MGT static user group batch member addition lacking deduplication and user-existence checks: duplicate or already-member IDs are skipped idempotently, batches containing nonexistent users return a parameter error without inserting anything, and invisible orphan members can no longer block group deletion. The user-detail Login Audit `eventTime` column sort parameter is now honored.
- Improve OIDC authorization parameter and MFA policy consistency: support `prompt=login`, `prompt=select_account`, `prompt=consent` and `max_age` (forced re-authentication does not loop after login resume), and return `error=login_required` to the client redirect URI when an unauthenticated implicit request carries `prompt=none`; re-evaluate authentication policies when MFA verification succeeds so deny policies added during the challenge window cannot be bypassed; retain SAML replay cache entries long enough to cover the maximum allowed `IssueInstant` window, closing the trailing replay window.
- Fix MGT session monitoring batch termination revoking only each merged row's primary `sessionId`: batch termination now revokes all `sessionIds` of the selected rows. Fix forced password reset dropping the pre-login `redirect` (for example back to `/authorize?token=...`): the reset-password page only carries a validated safe internal `redirect` and restores it on completion.
- Fix multiple cross-language and contract inconsistencies in the official SDKs: Rust now enforces pending matching for assertion `SubjectConfirmationData` `InResponseTo` values and revokes both `sid` and `subject` on local logout; Java rejects username or subject form fields equal to the password field and falls back to `attributes.userId` when CAS `cas:user` is empty; Python uses a content hash for replay protection on SAML responses without an `ID`; Rust `with_clock` propagates to default in-memory stores, JWKS fetches are serialized to prevent duplicate concurrent requests and stale overwrites, and the Rust axum adapter callback body limit is aligned with Java at 8 MiB (the 2 MiB decoded SAML limit is unchanged).

## [0.1.14-ga] - 2026-12-31

### New Features

- Add unified application authorization confirmation across OIDC, SAML, CAS, JWT and Form: users confirm an application authorization page before the first sign-in, with system branding, current account, application details, approve/deny actions and account switching. Applications can toggle login authorization confirmation in the Admin Console, and approved consents are remembered per user and application.
- Add application access approval workflow: applications support an approval authorization mode where users browse the User Center application catalog, submit or cancel access requests with a reason, and administrators review pending requests in the Admin Console; approval automatically grants the user access to the application, with audit events and OpenAPI client support.
- Reorganize the User Center account area into six sections: My apps, Basic settings, Account binding, Security settings, Device management and Login records. My apps adds All / Signed in / Never signed in filters and per-application login counts, Device management lists unified online devices across applications with session token, device, IP/location, login/expiry time and per-device sign-out, and Login records shows paginated User Center, Admin Console and application sign-in history with method, result, device, IP/location and time. The top header retains the capsule navigation between My account and the standalone App Center (`/apps`). Successful OIDC application sign-ins now emit application SSO audit events.

### Improvements

- Standardize service naming: AUTH is the Authentication Center, UC is the User Center, MGT is the Admin Console, and Open-API is the Open Platform, with UI copy (including leftover English abbreviations), audit event labels, READMEs and architecture diagrams updated accordingly.
- Admin Console permissions refresh automatically: the current permissions are reloaded from `/setting/administrator/current` when the window regains focus or becomes visible, and periodically, so menu and page permission changes apply without a manual refresh.
- Application access approval adds dedicated RBAC permissions (`app:access_request:view` / `app:access_request:manage`) for the approval list and review actions, with backfill for existing roles that have application view or manage permissions.
- The role permission selector is now a grouped tree showing the full permission catalog, and RBAC checks cover all Admin Console menus, pages, action controls and backend admin APIs: pages render read-only and write actions are hidden without manage permission, the app create route and authentication policy tab permission mappings are fixed, and mail/SMS test endpoints require `setting:manage`.
- Admin online-session monitoring merges all authentication and client sessions for the same user across devices into one row with all associated device IDs, session IDs, application codes and login types, and adds a per-user “Sign out all” action backed by `DELETE /apis/brainid.tolim.cn/v1/session/remove_all`.

### Bug Fixes

- Fix Admin Console online sessions hiding the current administrator session, which omitted `mgt` from application codes and left current devices unmarked. The current session is now listed and marked as the current device while termination actions still skip it.

### Chores

- Add the 1.11.0 database migration for application consent records, application access requests and the application `require_auth_consent` setting.
- Add the 1.12.0 database migration backfilling application access approval permissions for existing roles.
- Sync the OpenAPI contract and `@brainid/api-client` to 281 operations for application access requests, application authorization settings and application catalog status fields.
- Sync the OpenAPI contract and `@brainid/api-client` to 283 operations for account login records, application login counts and login-state filtering, unified online-session fields and terminating all sessions for a user.

## [0.1.13-ga] - 2026-12-30

### New Features

- Add position management: the admin console supports creating, editing, enabling/disabling, deleting, ordering and maintaining position members (add/remove users), and the management API lists, queries and updates positions and their members. Positions can be used as subjects in application access policies, authentication policies and password policies, and as conditions in dynamic user group rules. Changes are recorded in audit logs and reflected in the OpenAPI contract and API client.
- Add organization and user extension fields: administrators can define extension fields per scope (user or organization) with text, number, date, boolean or select types, required flag, options, ordering and enable/disable state. The console manages definitions, renders them dynamically in user and organization create/edit forms, and shows extension fields and positions on the user detail page. User values are persisted in the user extend JSON and usable by dynamic user group custom-field filters; organization values are stored in the organization table. User and organization create/update APIs, including Open API, validate and expose `customFields`; operations are recorded in audit logs.
- Add configurable system name and system icon settings: administrators can rename the deployment (1–50 characters, HTML/control characters rejected), upload PNG/JPG/SVG/ICO icons up to 2MB (SVG is validated and sanitized against scripts and external references) with preview, removal and restore-defaults support, and refresh deployment-wide configuration. The name and icon apply to browser titles, favicons, login and console branding, the about dialog and mail templates. Public configuration and icon endpoints are served by auth, UC and MGT, while admin changes are restricted to administrators and recorded in audit logs with before/after values.
- Add the official BrainID platform SDKs under `platform/`: Python (`oapi-sdk-python`, Python 3.10+, zero third-party core dependencies), Java (`oapi-sdk-java`, Java 17+, pure JDK core) and Rust (`oapi-sdk-rust`, independent Cargo package). All three implement one shared contract and cover unified login for OIDC (authorization code + PKCE S256), SAML 2.0, CAS, JWT and Form; local sessions and a `sid -> session` mapping; the back-channel logout endpoint with `/connect/jwks` signature and claim validation; L1 challenge-response and L2 session-check go-live verification; local logout handoff to `/connect/logout`; stateless bearer validation with `sid`/`sub`/`jti` revocation and optional introspection; an optional RabbitMQ logout-notification consumer; and an Open API client with token fetch, cache, 401 auto-refresh, introspection, revocation and rotation.
- Add framework adapters for the SDKs: WSGI, ASGI and the standard-library HTTP server for Python; JDK HttpServer, Jakarta Servlet and Spring Boot 3.5 auto-configuration for Java; and an optional axum router, extractors and middleware for Rust.
- Define the cross-language SDK behavior contract in `platform/SDK_CONTRACT.md` and shared conformance fixtures in `platform/contract-fixtures/` (test-only keys, tokens and SAML responses), with `platform/verify.sh` to run all three SDK test suites.
- Add fine-grained password policies: administrators can create multiple priority-ordered policies targeting all users or custom users, user groups and organizations with excluded users, each configuring password length, complexity, validity/reminder days, repeated-character limits, account-info checks, password history, illegal sequences and weak-password checks, with fallback to the global default policy. The admin console supports listing, editing, enable/disable, deletion and ordering, and all password change, reset and expiry flows apply the effective policy per user with audit events.
- Add administrator RBAC: a built-in super administrator role preserves existing admin access, while custom roles, grouped permission catalog, role enable/disable/deletion and role assignment are supported. Admin APIs enforce permissions centrally with deny-by-default checks, and the console hides or guards menus and routes by permission.
- Support per-authentication-policy MFA method restrictions (SMS, email and TOTP): login challenges and verification only allow globally enabled methods permitted by the matched policy, failing closed when none are available; the authentication policy form lets administrators choose allowed MFA methods.
- Extend admin session monitoring and user-center self-service to list BD-Token sessions across applications and devices, and terminate individual sessions or devices with cascading token-session revocation and unified logout notifications.
- Add interface configuration: the former system configuration page is now unified as an Interface configuration page where the system name and icon are the single source for the login title and logo. The login subtitle, background, footer text, copyright and global theme color ship with defaults; background and global theme color are chosen from preset options, with default theme and footer visibility controls, one-step save and restore defaults. The public system configuration endpoint distributes these values and the login page and shared theme apply them.

### Improvements

- Align the system configuration page with the card layout used by the other settings pages, adjust the form column widths, and keep the page-level action buttons.

### Bug Fixes

- Fix built-in UC/Console applications appearing in application lists with the OIDC template icon: admin and user-center application lists and overview app counts now exclude built-in applications, and seeded first-party apps receive the BrainID default icon.
- Fix the `__Secure-` session cookie missing the `Secure` attribute when `BRAINID_SESSION_COOKIE_SECURE` was disabled, which caused browsers to discard the login session and produce `EX900005` signature verification failures or password reset 401 responses; the session cookie is now always emitted with `Secure`.
- Fix UC and MGT OIDC login storing only one pending authorization request, which caused `authorization_request_not_found` and Whitelabel 401 pages after multi-tab logins, stale callback refreshes or session rotation. Sessions now keep multiple pending authorization requests, and stale callbacks redirect authenticated sessions home, restart anonymous sessions, or show a retry page.
- Fix repeated login attempts while an account is already locked incrementing the failure counter and extending the lock time. Locked or disabled accounts now receive a clear status message when the correct password is supplied, while wrong passwords still return the generic login failure.

### Chores

- Rewrite the English and Chinese READMEs and architecture diagrams to cover the four Rust services, the unified `/connect` protocol surface, BD-Token session kernel, dynamic user groups, authentication policies/MFA, Open API integration capabilities and the official Python, Java and Rust SDKs.
- Add SDK test fixtures to the secret-scanner allowlists, resolve Semgrep findings in SDK tests, and remove retired internal design documents from the repository.
- Update `AGENTS.md` and every rule under `.agents/rules/` to cover the official platform SDKs, CodeGraph usage and the manual `codegraph sync` fallback, the unified `/connect` protocol surface, the BD-Token session model, versioning and verification commands, and corrected changelog and security guidance.
- Rename the local middleware Compose project to `brainid-middleware` with explicit `brainid-middleware-{postgres,redis,rabbitmq,elasticsearch}` container names, name the application container `brainid`, and update the E2E helper defaults accordingly.
- Add the 1.9.0 database migration for fine-grained password policies and subjects, administrator roles/role permissions/user roles, the authentication policy `mfa_methods` column, and seeding the built-in super administrator role for existing administrators.
- Add the 1.10.0 database migration for positions and position members, extension field definitions and the organization `custom_fields` column.
- Sync the OpenAPI contract and `@brainid/api-client` to 275 operations, adding position management, extension fields, user/organization `customFields` and the `POSITION` policy subject enum, along with audit event types, RBAC permissions and bilingual copy.
- Sync the OpenAPI contract and `@brainid/api-client` to 257 operations, adding password policies, administrator RBAC, session device logout, system UI configuration, new audit event types and bilingual copy.

## [0.1.12-ga] - 2026-12-28

### New Features

- Add dynamic user groups: combine filters on user attributes, account status, time, organization departments (including subdepartments) and linked third-party identities, with all/any condition groups, rule preview, immediate refresh, enable/disable and a read-only member list. Membership recalculates automatically after rule, user or department changes, takes effect in authentication and app access policies, and Open API user writes trigger a refresh.
- Add the dynamic user group admin experience for creation, rule editing and preview, enable/disable and refresh, with bilingual copy; update the management API, audit events, OpenAPI contract and API client accordingly.
- Extend dynamic user groups with asynchronous recalculation and a calculating state, rule change history, manual include/exclude exceptions, nested user-group conditions and custom extension field filters. Recalculation now runs on a background queue; the admin shows its status and refreshes automatically, so saving a rule no longer waits for a full calculation.
- Unify the external protocol surface: OIDC, SAML, CAS, JWT and Form endpoints now live under the `/connect/{appCode}/...` namespace, with OIDC discovery, SAML metadata, CAS validation and protocol callbacks derived from the application base URL. The unified login entry is `/connect/{appCode}/login`, the single logout entry is `/connect/logout`, and the legacy `/oauth2/*`, `/userinfo`, `/sso/*` and `/apis/.../authorize/*` routes and their nginx locations are retired.
- Add the unified login entry: `/connect/{appCode}/login` dispatches to the existing OIDC, SAML, CAS, JWT or Form protocol handler based on the application protocol, preserving protocol query parameters, authentication requests, session confirmation and CSRF validation while all five protocols remain externally supported.
- Complete the business Open API: while keeping the original 20 endpoints, expose 203 MGT, UC and Auth business operations covering user groups, the full user lifecycle, organizations, applications and protocol configuration, authentication policies/MFA/identity providers, identity-source synchronization, sessions and tokens, audit and statistics, settings/storage, administrators, user self-service profiles and password reset. `/app/list` supports both the management list and the current user's applications based on the presented token type.
- Isolate Open API management capabilities with explicit scopes (directory, application, authentication, identity source, session, audit, statistics, settings, administrator, storage, integration). User self-service endpoints require a user OIDC JWT access token, and Open API verifies the token type and user state through auth introspection; the admin application configuration page exposes all new scopes with bilingual labels.
- Add application access token management endpoints for introspection/expiry lookup, revocation and rotation/renewal; an application can only inspect or revoke its own tokens.
- Add business integration capabilities: signed webhook subscriptions, delivery history and test delivery, retries/backoff and audit-driven user/organization/user-group events; read-only SCIM 2.0 Users/Groups incremental synchronization, full/incremental directory export, and per-application integration settings for webhooks, SCIM and export.
- Add unified single logout: `/connect/logout` is the only logout entry; ending a central session revokes all sessions and grants for the account across every device and application, then sends an RS256-signed `logout+jwt` to every participating application through the unified session-application registry. Logout notifications are delivered both by HTTP POST to the application `logout_notification_url` and by RabbitMQ `brainid.logout.notification`, with timeout, retry, idempotency and per-application issuer/audience validation.
- Make logout notification onboarding mandatory: every application (including UC and MGT) must configure a logout notification URL, or admin updates/enabling and OIDC, SAML, CAS, JWT and Form logins are rejected. UC and MGT are seeded as ordinary application records by the initializer and follow the same logout contract, with no internal client or dedicated `/sso/slo` receiver.

### Bug Fixes

- Fix logout notifications failing when no RabbitMQ consumer is bound to `brainid.logout.notification`: the event copy is now published without mandatory routing, while HTTP delivery status is no longer marked failed by an absent subscriber.
- Fix RabbitMQ publisher connections disconnecting after 60 seconds of idle time by moving blocking command waits off the lapin runtime, keeping heartbeat and IO tasks running.

### Chores

- Add group type, filter rule, enabled state and last refresh time to user groups (1.6.0 database migration).
- Add tables and columns for refresh state, rule history, manual exceptions, session-application registration and logout notification delivery (1.7.0 database migration).
- Add Open API integration configuration, webhook subscription/delivery/cursor tables (1.8.0 database migration), and run identity-source synchronization, dynamic user-group refresh and webhook workers from open-api.
- Ship the in-house BD-Token authentication and authorization kernel: it unifies application sessions, OIDC/OAuth2 access and refresh token records, the cookie slot envelope, SSO/SLO state and permission checks under the `brainid:bdtoken:v1:` storage prefix. The implementation lives in `vendor/bd-token`, the Rust integration crate is `brainid-bd-token`, the OIDC adapter module is `oidc_bdtoken.rs`, the environment variable is renamed to `BRAINID_OIDC_BDTOKEN_MODE`, and the database storage table is renamed to `bd_token_storage`. Existing sessions and tokens are not reused across the prefix change, so users must sign in again; configure the renamed environment variable and migrate any old database storage table.
- Merge the user-group module into `brainid-core::user_group`: remove the standalone `brainid-user-group` crate, move the rule engine, evaluation, reference validation, refresh state machine and integration tests into `brainid-core`, switch MGT and open-api to `brainid_core::user_group`, and remove the workspace member and dependencies.
- Remove block comments, doc comments, author tags, banners and template comments from BD-Token related Rust sources, vendored manifests and SQL according to the repository comment rules; delete obsolete migration planning documents and proof-of-concept files.
- Remove built-in UC/MGT OIDC client registrations, signed S2S SLO push and `/sso/slo` receivers; update deployment compose files, nginx templates, e2e scripts, fixture seeds and the migration contract document for unified routes, mandatory logout notifications and RabbitMQ logout events.
- Update unit tests, integration tests, the OpenAPI client check and deployment regression tests for unified `/connect` routes, mandatory logout notification onboarding and delivery, MQ message format and the merged `brainid_core::user_group` module.
- Extend the OpenAPI contract and `@brainid/api-client` to 228 operations, adding integration and token management endpoints, security declarations and Open API capability documentation; add open-api router construction, authorization mapping and integration unit tests.
- Stabilize the sliding-session-expiry assertion to remove a CI timing flake, and refresh `Cargo.lock` after the dependency merges.
- Update workspace and web dependencies, including lapin 4, rand 0.10, getrandom 0.4, p256 0.14, x509-parser 0.18, roxmltree 0.21, toml 1.2, num-bigint 0.5, antd, @umijs/max, axios and rimraf.

## [0.1.11-ga] - 2026-12-24

### New Features

- Add light, dark and system themes across the authentication service, user center and admin console. The choice is remembered, and forms, dialogs, alerts and charts follow the active theme.

### Improvements

- Redesigned the authentication sign-in page with a rounded split layout. The left panel plays a brand video as a muted, automatic, seamless loop and keeps only the brand and the “One identity. Every access.” headline; the right panel preserves every sign-in and verification flow. Pill tabs, inputs and primary buttons now follow the BrainID warm orange theme and adapt to mobile screens, light/dark modes and reduced motion.
- Unified the authentication service, user center and admin console around warm neutral surfaces and the BrainID orange accent with shared color, radius, shadow, spacing and restrained-motion tokens. Refreshed the user-center account page and the admin sidebar, header, cards, user menu, theme and language controls, with compact navigation for narrow screens.
- Updated admin dashboard cards and charts to follow the active theme, improved their visual hierarchy, and made charts resize automatically with their containers instead of overflowing.
- Polished controls across sign-in and password reset: aligned the brand with the utility group, removed the white brand capsule and standardized input icons, buttons and page styling.
- Improved keyboard access and resilience: account menus open by click or Enter/Space, crash fallbacks keep the active theme, and corrupted stored theme preferences safely fall back to the system setting.

### Bug Fixes

- Fixed logout from the user center after the same user signed in again, which previously returned `invalid_token` when an older ID token's session ID no longer matched the current session. Logout still verifies the token's client, post-logout redirect URI and current subject, then ends the current session normally.
- Fixed leftover blue two-tone icons in the forgot-password code and new-password fields and the identity-binding password field by using the neutral themed outline icon. Also fixed collapsed-sidebar icon alignment, scrollbar placement, organization-tree popup colors and theme consistency on error and reset-password pages.

### Chores

- Updated the frontend development rules and approved dependency list for the shared theme, motion, icons and state management, and switched the admin chart library to `@ant-design/plots`.

## [0.1.10-ga] - 2026-12-24

### Bug Fixes

- Fixed OIDC security and protocol consistency: PKCE no longer implicitly allows `none` client authentication and that exemption is removed from saved configurations; disabled applications can no longer keep refreshing tokens; ID token, access token and logout token `sub` values all use the immutable user ID; device authorization re-checks application access policy and requires a CSRF-confirmed POST, and existing consent no longer skips the confirmation page; the implicit flow enforces consent; the ID token `sid` is bound to the authorizing session; password grant failures no longer distinguish whether a username exists; refresh token replay revokes the whole token family.
- Fixed login and session security: forged remember-me cookies no longer accumulate account login failures and automatic sign-in rotates the session ID; OTP login matches accounts by the email or SMS channel; TOTP failures accumulate per user; unknown login regions follow the outside-region policy; password changes and resets revoke auth SSO sessions; `/user/update` can no longer modify the built-in administrator; audit records no longer store raw session IDs.
- Fixed UC protocol endpoints: protocol SLO GET requests now show a read-only confirmation page and POST requires CSRF or a signed protocol credential; protocol endpoints enforce request-size limits, a parameter allowlist and per-IP rate limits; anonymous JWKS refresh is cooled down and no longer blocks login JWKS; SAML LogoutResponse validates the IdP SLO Destination; SAML text nodes are merged consistently with canonicalization; signed SAML SSO POST and signed LogoutRequest remain supported.
- Fixed OpenAPI and synchronization services: app-account listing and creation enforce the organization scope; access_token rate-limit keys normalize client_id case; synchronized users without a default password get a random one instead of the literal `null`, and sync/audit logs no longer emit password hashes or personal data; out-of-order callbacks retry, Feishu users without a phone number are tolerated, and the audit queue is bounded.
- Fixed MGT: audit multi-select filters, sorting and RFC3339 time ranges work; session validity and concurrent-session limits take effect; administrator password reset uses a JSON body; partial administrator updates no longer clear contact details unexpectedly; app-account passwords accept URL-safe Base64; the password policy rejects min>max; GeoIP can switch back to the system default.
- Fixed the core layer and deployment: RabbitMQ session revocation and config refresh use per-instance queues and missing handlers no longer ACK silently; locked routes read the request body only when needed and cap it at 2 MiB; global responses are no longer fully buffered; database and RabbitMQ credentials no longer fall back to hardcoded defaults.
- Hardened the remaining protocol boundaries: authenticated browser protocol SSO POSTs without a CSRF token now get a same-origin confirmation page that preserves the original fields while anonymous requests still continue to login and signed SAML AuthnRequests proceed directly; the anonymous-session rate limit is shared through Redis and uses the configured trusted-proxy IP resolution; SAML `ForceAuthn` triggers reauthentication without loops and `IsPassive` returns a signed `NoPassive` Response.
- Fixed the frontend: failed UC/MGT logout no longer lands back on the auto-login entry point; forgot-password reports success only when the server actually succeeded; time ranges carry a timezone; UserSelect keeps its options during multi-select; the dashboard drops stale responses; the initial locale is persisted to the cookie; password-policy min/max is validated in the UI; the GeoIP system default can be restored.

### Chores

- The administrator password reset endpoint now takes `id` and `password` in a JSON body instead of query parameters; the OpenAPI contract and api-client were updated accordingly.
- Corrected the stale migration README range that still said 1.1.0–1.5.0.
- After upgrading to 0.1.10, once all old instances are stopped delete the legacy shared RabbitMQ queues `brainid.config.refresh`, `brainid.session.revoked` and `brainid.config.refresh.retry` with `cargo run -p brainid-rabbitmq --example prune_legacy_queues` (dry run by default; `--apply` deletes only zero-consumer queues with an `if_unused` guard). The new version declares per-instance queues and broadcasts events, so these legacy queues would keep receiving messages without a consumer. Database and RabbitMQ credentials must now be configured explicitly; startup fails when they are missing instead of falling back to `brainid/brainid`.

## [0.1.9-ga] - 2026-12-24

### Bug Fixes

- Fixed SAML signature validation being bypassable via signature wrapping and Exclusive C14N canonicalization issues, and tightened validation of signature references, algorithms and transforms while accepting Java/OpenSAML WithComments C14N and ECDSA-SHA256/384/512 signatures.
- Restored 0.1.7 OAuth2 compatibility: openid-only ID Tokens keep the username as `sub`, existing device consent skips the confirmation page, implicit requests accept the legacy nonce and `response_mode=query` behavior, refresh-token replay no longer revokes the whole token family, and retired-token revocation/introspection return safely; legacy Java `OAuth2Authorization` Redis JSON can be read. Password-grant failures now count toward account lockout only with the opt-in `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` switch (off by default); IP rate limiting remains active.
- Restored the 0.1.7 Form MD5 credential encoding and SameSite=None default; MGT `PUT /user/update` applies the submitted `status` again and revokes sessions on disable; auto-unlock preserves manual-lock protection and also handles legacy auto-lock records that used the pre-upgrade `update_time` rule.
- Fixed concurrent OTP replay, session termination missing auth JSON sessions, the concurrent session limit being bypassable via OIDC authorization, auto-unlock clearing manual locks, and OTP infrastructure errors being reported as invalid codes.
- Fixed OIDC application allowlists not being clearable; mail, object-storage, DingTalk and Feishu identity-source credentials not being decrypted with `security.aes_secret` (identity-source secrets are re-encrypted on save while the API stays plaintext); legacy `portal` audit records and UC cookie slots not being readable after the `portal`→`uc` rename; saved CSP settings not taking effect; and password complexity rules being weaker than configured.
- Fixed all object-storage upload/download providers being unimplemented, and the OpenAPI client putting File into the query string and breaking uploads.
- Fixed CAS one-time ticket replay with an atomic Lua fallback for Redis 6.0/6.1, UC local sessions not rechecking account status, too-short identity-source webhook windows/missing replay protection and Feishu callbacks lacking legacy metadata, and UC OTP sending always failing and blocking contact changes. DingTalk callbacks now decrypt with AppKey, no longer require CorpId, and still accept CorpId as a fallback owner key.
- Fixed audit IPs being spoofable via X-Forwarded-For, one-sided date filters being ignored, audit write failures being silently dropped, missing timeouts for Elasticsearch/SMS clients, and unused Elasticsearch credentials; Elasticsearch timeouts are restored to Java's 10s/30s, reversed time ranges return empty results again, and the GeoIP setting key is consistently `geoip.config`.
- Fixed RabbitMQ session-revocation and configuration-refresh queues losing messages while offline and acknowledging failed messages; fixed sync continuing after losing its distributed lock and scheduled sync tasks surviving identity-source deletion.
- Fixed non-transactional OpenAPI user create/delete and made user/detail updates atomic in one transaction; app-account creation no longer rejects 0.1.7 clients without an organization scope; the access_token endpoint keeps the legacy HTTP 200 envelope with configurable rate limiting/backoff; and MGT OIDC refreshes JWKS for unknown kids.
- Fixed MGT user-detail inline status updates bypassing session revocation, organization access policies expanding authorization through cascader ancestor paths, authentication policies limited to the first entry, ignored filter parameters, inconsistent email validation and stuck user-picker loading/error states.
- Fixed MGT initialization races, Dockerfile/CI Node version mismatch, known default secrets in the generic compose file, the TLS 8080 server still serving static pages, migration lock conflicts with bootstrap, and unverified bootstrap downloads; MGT/UC rendered pages and nginx static pages now send CSP headers.
- Moved backend log and error messages to the bilingual i18n resources and routed direct cryptographic calls in protocol code through the shared facade.
- Fixed third-party login reading an identity provider's JSON config as TEXT and returning to the login page after clicking Feishu or DingTalk login.
- Fixed soft-deleted users still occupying the phone, email and username unique indexes, which made identity-source sync fail and roll back with a `uk_user_phone` conflict when removing users that no longer exist upstream; the user unique indexes now apply only to non-deleted users. A pre-upgrade migration deterministically soft-deletes duplicate non-deleted users, clears conflicting contact fields and backfills `is_deleted`, so the 1.5.1 partial unique indexes can always be created.

### Chores

- Added scripts/tests deployment and version-consistency regression tests and wired them into bash scripts/verify-all.sh.
- Updated route-coverage.py to read the contract version from VERSIONS; version:check now verifies the Node version, Dockerfile and route coverage script.
- The generic compose deployment now requires copying deploy/.env.example to .env and setting the required secrets; the README and AGENTS.md were updated.
- Added `BRAINID_AUTH_PASSWORD_GRANT_LOCKOUT` (default `false`), `BRAINID_OPENAPI_ACCESSTOKENRATELIMIT` (default `60`) and `BRAINID_OPENAPI_ACCESSTOKENFAILURETHRESHOLD` (default `5`) settings with README documentation.

## [0.1.8-ga] - 2026-12-23

### New Features

- Add multi-factor authentication (MFA): under Authentication → MFA, administrators can enable
  SMS code, email code and OTP (SHA-256 TOTP, with first-use enrollment). When an authentication
  policy requires a second factor, the sign-in flow opens an MFA challenge where users choose an
  available method. Face recognition and fingerprint are shown as not integrated. Challenges
  expire after five minutes and become invalid after too many failed attempts, requiring a fresh
  sign-in.
- Add sign-in authentication policies under Security → General Security → Authentication Policy.
  Policies can target users, user groups or organizations (including sub-organizations), exclude
  users, and filter by time range and province-level sign-in region; the effect is allow or deny,
  optionally requiring MFA. Enabled policies are evaluated by priority and the first match wins;
  unmatched sign-ins are allowed by default, and policies apply only to new interactive sign-ins.

### Improvements

- Rebuilt the backend in Rust (axum + Tokio): authentication, sessions, single sign-on,
  OIDC/OAuth2, JWT/CAS/SAML hosting, user center, management console and OpenAPI are now served
  by four independent Rust services while keeping the existing HTTP API, database schema and
  frontend calls compatible.
- Much faster startup: in local measurements each service reaches its listening socket in
  about 51 ms (auth), 45 ms (mgt), 12 ms (uc) and 10 ms (open-api), all within 0.06 s; the
  previous implementation took 5.6–7.3 s on the same machine in its startup logs, roughly a
  100x improvement. The deployment image no longer includes a JVM, so new instances become
  ready faster and use fewer resources.
- Faster, steadier hot paths: async I/O and pooled PostgreSQL/Redis connections replace the
  previous runtime, removing thread-scheduling and JVM GC pauses. Login, session lookup, OIDC
  callbacks, permission checks and audit writes respond faster, with more stable throughput
  and tail latency under concurrent sign-ins and large session counts.
- Lighter session and token handling: sessions, OpenAPI access tokens and protocol records use
  Rust-native JSON and plain-text Redis keys, removing the old binary serialization and
  deserialization cost while lowering CPU usage and making stored data directly observable.
- Stronger security: password policy, login rate limits, trusted-proxy checks, MFA, sign-in
  authentication policies and session revocation run through the Rust authentication flow;
  sign-in, OTP, identity binding and protocol authorization share one policy path and continue
  to be covered by secret scanning, code scanning and end-to-end checks.
- Simpler deployment and operations: defaults live in `config/default.toml` and can be
  overridden by environment variables. First startup creates the root organization, default app
  groups, default settings and administrator, with the initial password written to an
  owner-only file.
- Stronger quality assurance: Rust unit tests and HTTP contract tests against real PostgreSQL
  and Redis cover sign-in, sessions, authorization and protocol flows. After upgrading, existing
  Redis sessions and OAuth authorizations need to sign in again.

## [0.1.7-ga] - 2026-12-21

### Bug Fixes

- Fix an intermittent logout race: `AuthProvider` no longer clears the current user before the browser
  navigates to the SSO logout URL, so route guards cannot start a new OIDC authorization request and
  sign the user back in.

## [0.1.6-ga] - 2026-12-21

### Bug Fixes

- Fix the 0.1.5-ga open-api startup failure when an identity source is enabled: the identity-source
  event post-processor no longer requires session beans that only some applications expose.

## [0.1.5-ga] - 2026-12-21

### Bug Fixes

- Fix the 0.1.4-ga startup failure of auth and open-api: the identity-source user post-processor no
  longer requires session beans that only some applications provide, and auth now exposes
  `SsoSessionManager`.

## [0.1.4-ga] - 2026-12-21

### New Features

- Add a unified parent-domain session cookie (one cookie with a session slot per application)
  and companion remember-me, last-login-identity and visit-id cookies. Cookie names carry a
  random suffix; `BRAINID_SESSION_COOKIE_DOMAIN` configures the shared parent domain.
  Existing sessions need a fresh login.
- Open API access tokens now use per-application scopes (read/write for users, organizations and
  app accounts) and organization-subtree data isolation. The application configuration page can
  grant scopes and select the manageable organization subtree; access is denied until configured.

### Bug Fixes

- Fix reflected XSS in the SAML RelayState and JWT target_url redirect pages; preserve the
  original SAML Redirect query string when replaying a saved request after login so signature
  validation still succeeds.
- Reject disabled or locked accounts on OTP, identity-provider login and identity binding.
- Fix a null pointer in audit actor lookup that broke every Open API write endpoint annotated
  with `@Audit`; prevent Open API from reading or modifying administrator accounts; access-token
  authentication now verifies that the application exists and is enabled and reports the real
  remaining expiry.
- Fix the infinite loop and null-time failures in the password expiry lock task and time
  handling in the password expiry warning task.
- Resolve the client IP from the right side of X-Forwarded-For through trusted proxies only,
  add the trusted-proxy-cidrs setting, and cover login, OTP, password reset, identity binding
  and password-grant rate limits; fix account enumeration through OTP send frequency.
- Stop acknowledging final mail/SMS delivery failures or swallowing session-revocation
  failures, and keep OIDC back-channel session mappings when delivery fails.
- Normalize phone number and country code when the UC or management console changes a
  phone number.
- Prevent moving an organization below its own descendants, expire sessions after disabling,
  deleting or merging users and identity-source removals, and fix password-policy
  validation/display/reset and app-account duplicate checks.
- Fix JWT USER_ID subjects, JWT single logout callback configuration and the application
  protocol filter.
- Fix OIDC session-fixation rekeying overwriting fresh mappings, the implicit response_mode
  check, dropped per-app authorization-code/device-code TTL settings, ignored
  idTokenTimeToLive and the session authorization index TTL.
- Fix SAML/CAS unauthenticated 401 short-circuiting, SAML replay consumption before login and
  the missing SAML logout NameID check.
- Fix the frontend forced-password-reset guard, use of Math.random for generated passwords,
  phone validation, QueryFilter reset, audit time range and sorting, and missing
  forgot-password error handling.
- Fix SPA entry caching and index.html fallback for missing assets, the nginx actuator path
  bypass, the shared UC/MGT session namespace, and initial administrator password file
  permissions.
- Add bounded delayed retries and automatic DLQ replay for failed mail/SMS delivery and session
  revocation (up to 3 attempts, 30 seconds apart) so transient failures do not drop messages.
- Add nonce, auth_time and sid claims to implicit-flow ID tokens; concurrent refresh-token
  rotation with reuseRefreshTokens=false now lets only one request succeed.
- Make all remaining links without href keyboard accessible across the console, UC and auth
  pages.

### Chores

- Set `BRAINID_SESSION_COOKIE_DOMAIN=.slainc.cn` for the 1Panel deployment; the generic compose
  session cookie now defaults to `Secure=true`; `BRAINID_AUTH_REMEMBER_ME_KEY` can pin the
  remember-me token signing key.
- Add a Liquibase migration for JWT post_logout_redirect_uri and expose the JWT logout redirect
  in the management console.
- Add the brainid.server.trusted-proxy-cidrs (BRAINID_SERVER_TRUSTEDPROXYCIDRS) setting;
  remove the connection-shared nginx login limiter in favour of the application Redis limiter.
- Add RabbitMQ to E2E CI with readiness probes and extend regression test coverage.
- Paginate the Open API organization-children response and regenerate the OpenAPI contract and
  TypeScript client.
- Require `BRAINID_SERVER_TRUSTEDPROXYCIDRS` in the 1Panel compose file (refusing to start when
  empty) and document that it must contain the proxy ranges that connect to the container (for
  example `172.18.0.0/16`).
- Add a Liquibase migration for the Open API scope and organization-scope columns on
  `brainid_app`; existing applications must be granted permissions in the console after upgrade.

## [0.1.3-ga] - 2026-12-18

### New Features

- Add the `brainid-rabbitmq` module and RabbitMQ topology for cross-service messaging:
  configuration refresh is broadcast to every instance, auth-session destruction publishes a
  session revocation event that clears UC/MGT OIDC sessions, and mail and SMS delivery
  uses durable queues with single-active-consumer, TTL, and dead-letter handling. OIDC
  back-channel logout remains in use for OIDC clients.
- Mail and SMS service settings now let administrators choose the language (Chinese or
  English) used for outgoing messages; legacy mail configuration defaults to Chinese.

### Bug Fixes

- Retry transient SMTP failures and serialize mail delivery through a single-active-consumer
  RabbitMQ queue with pacing so batches no longer fail with an SMTP 451 response.
- Persist UC and MGT OIDC session mappings in Redis and keep ID token logout hints for the
  maximum configurable browser-session lifetime, so RP-initiated and back-channel logout still
  terminate app sessions after service restarts.
- Terminate the auth SSO session when an administrator forces a user offline or when a UC
  user changes their password, and clear the UC/MGT local sessions as part of logout.
- Restore the real client IP through nginx forwarded headers and use it consistently for audit
  logs, login geolocation, session records, and authentication rate limiting instead of the
  Docker gateway address.
- Remove the static nginx CSP override and apply the storage-configured CSP to HTML pages as
  well as API responses, so configured object-storage avatars are allowed.
- Add the missing verification-code translations to the UC password-change dialog.
- Clarify the missing SMS template error with the administration path and reject template
  entries without a code.

### Chores

- Regenerate the OpenAPI contract and TypeScript client for the mail language fields, and add
  regression coverage for mail retries, OIDC logout session persistence, forwarded client IP
  handling, CSP headers, message language settings, and UC OTP translations.
- Document the required RabbitMQ broker and its connection variables in both Compose stacks,
  include RabbitMQ in each application's readiness probe, and add tests for the RabbitMQ
  topology, config-refresh broadcasts, session revocation consumption, and mail/SMS payloads.
- Use the Chinese project name `大脑 ID` in the Feishu release card title and replace the
  application icon assets in all three web apps with the new BrainID SVG.

## [0.1.2-ga] - 2026-12-18

### Bug Fixes

- Fix Feishu, DingTalk, email/SMS code and identity-binding logins missing
  `FactorGrantedAuthority`, which made OIDC `/oauth2/token` fail with
  `authenticationTime cannot be null` while generating ID tokens (HTTP 500) and caused
  UC login callback 401 errors; legacy authorizations and password sessions missing
  the factor authority are backfilled automatically.
- Fix Feishu identity-source synchronization rolling back the whole batch when updating an
  account without an expiry date, such as the initial administrator, because `expireDate`
  was passed to `Date.valueOf` while null.

### Chores

- Added regression tests for authentication factor authorities, legacy authorization
  backfill, ID token `auth_time`, and null expiry dates during user synchronization.

## [0.1.1-ga] - 2026-12-18

### Bug Fixes

- Register the authentication Jackson module for OIDC authorization records, fixing
  deserialization of authorizations containing identity-provider authentication information,
  the resulting token-endpoint 500 errors, and the UC login callback 401.
- Fix back-channel logout behind a 1Panel HTTP-only reverse proxy where the internal logout
  request was downgraded to HTTP; the HTTP nginx template now preserves the externally
  terminated HTTPS protocol, and UC and MGT use their configured public base URLs for
  the logout loopback, so single logout no longer requires a second attempt.
- Feishu identity-source synchronization now prefers the enterprise email
  (`enterprise_email`) and falls back to `email` when no enterprise email is available.

### Chores

- Added regression tests for OIDC authorization principal serialization and Feishu email
  preference.

## [0.1.0-ga] - 2026-12-18

### New Features

- Manual account merging is now available in the management console. Identity-source links,
  third-party login bindings, organizations, user groups, app permissions and accounts,
  password history, and missing profile fields can move to the target account before the
  source account is soft-deleted.

### Improvements

- The public API prefix is now fixed at `/apis/brainid.tolim.cn/v1` and no longer follows the
  application version, so external integrations do not need to update their URL for each release.
- User selection for adding administrators and merging accounts now supports search by username,
  full name, phone, or email across all pages; user lists also include accounts not assigned
  to an organization.

### Bug Fixes

- Feishu and DingTalk login callbacks now use the auth service public URL, fixing 404 pages
  caused by redirecting to the UC versioned path.
- Updating an email or phone through verification now marks it as verified, so the administrator
  list no longer shows a stale verification indicator.
- Emails and phone numbers imported from Feishu and DingTalk identity sources are marked as
  verified, and later synchronizations refresh the verification status of previously imported
  accounts.
- Localized display labels for management-console and backend enums, mail/SMS templates, and
  audit events have been polished.

### Chores

- Build and verification now use the generator runtime, Node.js 25, updated GitHub Actions, the build toolchain, and updated frontend/backend dependencies.
- Container publishing builds multi-architecture images for linux/amd64 and linux/arm64 and
  pushes them to Tencent Cloud Container Registry.
- Regenerated the OpenAPI contract and TypeScript client for the fixed v1 API prefix and bumped
  the application version to 0.1.0-ga.
- Added regression tests for account merging, user search, and identity-source verification status.

## [0.1.0-beta.3] - 2026-12-15

### New Features

- CAS 2.0/3.0 and SAML 2.0 protocol support for business applications, including CAS login/logout,
  service validation, proxy-ticket issuance and validation, SAML metadata, SP-initiated and
  IdP-initiated SSO, and single logout.
- CAS proxy ticket support with PGT callbacks, PGT/PT storage in Redis, PGT and ticket TTL
  configuration, and registration checks for proxy target services.
- SAML request signing validation, signed assertion and response generation with embedded
  `KeyInfo`, assertion encryption using RSA-OAEP and AES-256, replay protection, and SP signing
  and encryption certificate configuration.
- Management console configuration for CAS and SAML applications, including protocol endpoints,
  service allowlists, ticket lifetimes, NameID settings, and SP certificates.
- The session validity period in security basic settings is now editable and enforced for auth,
  UC, and console sessions; accepted values range from 300 to 604800 seconds.

### Improvements

- Application protocol templates now have localized Chinese and English descriptions, and
  application descriptions in the admin console follow the current UI language.

### Bug Fixes

- SAML LogoutResponse destination validation now compares against the configured SP SLO URL
  instead of the IdP SLO endpoint.
- UC login now resumes the original GET or POST protocol request after OIDC authentication,
  including replaying saved POST parameters as an auto-submit form.
- Audit event groups, event type names, audit target types, mail and SMS template names and
  descriptions, default mail template content, mail security options, and other backend enum
  display labels such as application protocols, organization types, and identity sources now
  follow the current UI language instead of displaying hardcoded English.

### Chores

- Automated interoperability tests use the Apereo CAS client 4.1.1 and OpenSAML-based SP-side
  flows covering service tickets, proxy tickets, signed AuthnRequests, encrypted assertions, and
  SLO.
- Database migrations 1.4.0 through 1.4.2 add CAS/SAML configuration storage and SAML encryption
  fields.
- CAS tickets are stored in Redis under hashed keys, consumed once, and protected by ticket TTLs;
  PGT callbacks are restricted to the allowed service origin, and proxy target services must be
  registered CAS service URLs.
- SAML requests are validated with signature algorithm allowlists, XSW-safe signature profile
  validation, replay caches, and signed LogoutRequest enforcement; assertions and responses can be
  signed and encrypted with configured SP certificates.
- SAML metadata advertises `WantAuthnRequestsSigned` when signed requests are required.
- Changelog entries are grouped into New Features, Improvements, Bug Fixes, and Chores, and
  GitHub releases render bilingual notes with category anchors and a Full Changelog link.
 - Feishu release notifications now use a structured card with collapsible panels for each
   changelog category; the first panel is expanded by default and each panel toggles on click.

## [0.1.0-beta.2] - 2026-12-14

### Bug Fixes

- OIDC authorization-code redemption is serialized across instances, refresh-token values are
  compared in constant time, rotated tokens remove stale correlation keys, and logout and
  password-change flows invalidate stored OIDC authorizations.
- Account, organization, administrator, application-account, identity-binding, and session
  operations now enforce ownership and application scope for reads, defaults, updates, and
  deletions.
- Audit payloads redact passwords, OTPs, tokens, secrets, cookies, and session identifiers before
  persistence and indexing.
- The 1Panel compose stack no longer embeds production credentials and requires all seven secret
  environment variables at startup. Credentials that appeared in earlier revisions must be
  rotated before deployment.
- Password reset flows now enforce password policy and password history transactionally and
  consistently clear forced-change state; OTP password resets reject reuse of the current
  password, and account-password changes revoke sessions and their OIDC authorizations.
- External user and organization IDs are scoped by identity source, and organization deletion
  removes member and access-policy records. DingTalk and Feishu callbacks return accurate HTTP
  errors and propagate processing failures for provider retries, while Feishu URL verification
  returns only the challenge and business events return an empty acknowledgement.
- Long-running `@Lock` operations atomically renew their Redis lease and keep retrying after
  transient Redis failures; very short TTLs now produce a positive renewal interval.
- Audit index failures no longer discard the PostgreSQL audit record, and audit context is
  cleared even when the audited method throws.
- Version updates now invalidate all legacy compilation tasks so versioned API routes, OpenAPI
  paths, and generated clients stay aligned after an incremental build.
- UC and MGT distinguish 401 responses from transient failures: only 401 redirects to OIDC,
  while 5xx responses and timeouts show a retryable unavailable page. Session bootstrap no longer
  starts duplicate OIDC redirects, and the console reads app groups from its paginated management
  endpoint.
- The bundled nginx normalizes forwarding headers and honors `BRAINID_HTTPS_PUBLIC_PORT` in
  redirects; deployment scripts derive public URLs with the same port, and the generic compose
  stack publishes the configured HTTPS port.

### Chores

- CI now installs the generator runtime and rejects drift in both the generated API client and version-bearing
  workspace files. `npm run version:sync` and `npm run version:check` manage those version
  metadata files against `VERSIONS`.
- Regression tests cover OIDC authorization-code exchange and refresh-token rotation, password
  resets, account ownership boundaries, identity-provider callbacks, Redis lock renewal, audit
  redaction, and web session recovery.

## [0.1.0-beta.1] - 2026-12-14

### New Features

- Login and OTP endpoints are rate-limited per client IP with Redis counters, in addition to the
  account lockout and per-recipient OTP throttling. The per-minute limits can be tuned with
  `brainid.security.rate-limit-login`, `brainid.security.rate-limit-otp-send`, and
  `brainid.security.rate-limit-otp-verify`.
- Passwords are hashed with Argon2 (`{argon2}`); existing bcrypt and pbkdf2 hashes remain
  verifiable.

### Bug Fixes

- Pagination requests are validated at the boundary: the page size is limited to 1-200, sort and
  filter lists are capped, and sort field names must be identifier-shaped.
- The console mail-template preview renders inside a sandboxed iframe instead of injecting raw
  HTML into the page.
- Scheduled maintenance tasks guard cross-instance execution with a Redis lock whose key no
  longer depends on the in-memory bean identity; the user-unlock scan only loads users past
  their automatic unlock time.
- The UC and console build OIDC redirect URIs from their configured public base URLs, so
  non-default ports survive proxying and token exchange.
- First-party CORS permits `PUT`, `PATCH`, and `DELETE`, allowing the forced password reset to
  complete.
- The bundled nginx preserves the caller's port in `Host` and `X-Forwarded-Host` in both HTTP and
  TLS configurations.
- The generic compose stack resolves the local `*.localhost` domains inside the application
  container.
- Storage file endpoints report failures through the shared error boundary instead of returning
  infrastructure error messages to clients.
- Open entity manager in view is disabled in every application, so requests no longer hold
  transactions for their whole lifetime.
- Deprecated `RandomStringUtils` static calls are replaced with the explicit secure instances
  API.

### Chores

- Automated tests cover the Redis-backed OIDC authorization service, the storage endpoints, the
  pagination validation, password encoding, lock key stability, and the mail template preview.
- Security configurer defaults and the prefixed Redis serializer are shared from the core and
  support modules instead of being duplicated per application.

## [0.1.0-alpha.4] - 2026-12-12

### New Features

- Self-contained access tokens and ID tokens now carry a `user_type` claim (`user` or `admin`),
  and the userinfo endpoint exposes it, so relying parties can branch on the account type.

### Improvements

- Creating a system administrator now promotes a selected existing user instead of creating a new
  account; removing the administrator demotes the account back to a user.
- The organization user list no longer includes administrators; they only appear on the system
  administrator page.

## [0.1.0-alpha.3] - 2026-12-12

### New Features

- The UC and console check the session status every 25 seconds; when the user signs out in
  another window, the affected application redirects to sign-in within about half a minute
  instead of waiting for the next user action.

### Bug Fixes

- The bundled nginx no longer forwards `X-Forwarded-Port`; behind an external TLS proxy that
  port was the container-local `8080`, so applications built `redirect_uri` values like
  `https://uc.example:8080/...` that fail the auth service's OIDC redirect validation.
- The UC account-binding entries now return absolute authorization URLs pointing at the auth
  service; the binding popup previously opened the relative `/apis/.../authn/...` path on the
  UC origin and rendered the UC 404 page.
- Unauthenticated visitors no longer see the console or UC layout while the session state
  resolves; the route guard shows a full-page loading indicator and then redirects to sign-in.

## [0.1.0-alpha.2] - 2026-12-12

### Bug Fixes

- The bundled nginx now forwards the caller's `X-Forwarded-Proto` header instead of overwriting
  it with the container-local scheme, so applications behind an external TLS proxy derive https
  public URLs; this fixes the OIDC `redirect_uri` mismatch that the authorization endpoint
  answered with 400.

## [0.1.0-alpha.1] - 2026-12-12

Initial public release.

### New Features

- `brainid-auth` single sign-on service and OpenID Connect provider: password, email/SMS OTP,
  DingTalk and Feishu sign-in, identity binding, and the login SPA.
- `brainid-uc` and `brainid-mgt` as OIDC clients with local sessions, RP-initiated and
  OIDC back-channel logout, and a shared user table across the two applications.
- `brainid-mgt` administration console covering accounts, user groups, identity sources,
  applications, audit, authentication providers, security, session monitoring, and settings.
- `brainid-open-api` with OpenAPI access tokens and a committed OpenAPI contract validated by
  the build.
- Identity source synchronization and audit modules.
- Localized backend exceptions, logs, and Bean Validation messages
  (`messages.properties` / `messages_en.properties`) and the shared `@brainid/site-i18n`
  frontend locale package.
- Web workspace (`web`) with `@brainid/site-ui`, `@brainid/site-utils`,
  `@brainid/site-authentication`, and the generated `@brainid/api-client`.
- Single container deployment bundling the four boot jars, the built SPAs, and nginx under
  supervisord, running as an unprivileged user, with TLS templates, readiness probes, and an
  initial administrator password generated at first start.
- GitHub Actions CI: backend build and tests, OpenAPI contract drift check, web typecheck and
  unit tests, Playwright E2E smoke pass, and Semgrep/Trivy/gitleaks scans.
- Release pipeline that publishes the container image to Alibaba Cloud Container Registry.

### Chores

- Passwords are submitted AES-GCM-encrypted with a per-session secret; sessions are not shared
  between applications and SSO flows through OIDC redirects only.
- The container image runs as an unprivileged user and the project ships under the GPL-3.0
  license.
