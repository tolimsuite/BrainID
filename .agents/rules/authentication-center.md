# Authentication Center Rules

These rules apply to the Authentication Center (AUTH), BD-Token, application protocols,
sessions, sign-in policies, identity data and related configuration. Session-specific
prohibitions remain in `.agents/rules/authentication-session.md`; routing and URL rules live in
`.agents/rules/api-routing.md`.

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
