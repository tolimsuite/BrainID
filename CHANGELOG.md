# Changelog

All notable changes to BrainID are documented here.

## [Unreleased]

No changes yet.

## [0.1.0-beta.2] - 2026-12-14

### Added

- CI now installs Java 25 and rejects drift in both the generated API client and version-bearing
  workspace files. `npm run version:sync` and `npm run version:check` manage those version
  metadata files against `VERSIONS`.
- Regression tests cover OIDC authorization-code exchange and refresh-token rotation, password
  resets, account ownership boundaries, identity-provider callbacks, Redis lock renewal, audit
  redaction, and web session recovery.

### Security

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

### Fixed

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
- Version updates now invalidate all Java compilation tasks so versioned API routes, OpenAPI
  paths, and generated clients stay aligned after an incremental build.
- Portal and MGT distinguish 401 responses from transient failures: only 401 redirects to OIDC,
  while 5xx responses and timeouts show a retryable unavailable page. Session bootstrap no longer
  starts duplicate OIDC redirects, and the console reads app groups from its paginated management
  endpoint.
- The bundled nginx normalizes forwarding headers and honors `BRAINID_HTTPS_PUBLIC_PORT` in
  redirects; deployment scripts derive public URLs with the same port, and the generic compose
  stack publishes the configured HTTPS port.

## [0.1.0-beta.1] - 2026-12-14

### Added

- Login and OTP endpoints are rate-limited per client IP with Redis counters, in addition to the
  account lockout and per-recipient OTP throttling. The per-minute limits can be tuned with
  `brainid.security.rate-limit-login`, `brainid.security.rate-limit-otp-send`, and
  `brainid.security.rate-limit-otp-verify`.
- Passwords are hashed with Argon2 (`{argon2}`); existing bcrypt and pbkdf2 hashes remain
  verifiable.
- Automated tests cover the Redis-backed OIDC authorization service, the storage endpoints, the
  pagination validation, password encoding, lock key stability, and the mail template preview.

### Changed

- Pagination requests are validated at the boundary: the page size is limited to 1-200, sort and
  filter lists are capped, and sort field names must be identifier-shaped.
- The console mail-template preview renders inside a sandboxed iframe instead of injecting raw
  HTML into the page.
- Scheduled maintenance tasks guard cross-instance execution with a Redis lock whose key no
  longer depends on the in-memory bean identity; the user-unlock scan only loads users past
  their automatic unlock time.
- Security configurer defaults and the prefixed Redis serializer are shared from the core and
  support modules instead of being duplicated per application.

### Fixed

- The portal and console build OIDC redirect URIs from their configured public base URLs, so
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

## [0.1.0-alpha.4] - 2026-12-12

### Added

- Self-contained access tokens and ID tokens now carry a `user_type` claim (`user` or `admin`),
  and the userinfo endpoint exposes it, so relying parties can branch on the account type.

### Changed

- Creating a system administrator now promotes a selected existing user instead of creating a new
  account; removing the administrator demotes the account back to a user.
- The organization user list no longer includes administrators; they only appear on the system
  administrator page.

## [0.1.0-alpha.3] - 2026-12-12

### Added

- The portal and console check the session status every 25 seconds; when the user signs out in
  another window, the affected application redirects to sign-in within about half a minute
  instead of waiting for the next user action.

### Fixed

- The bundled nginx no longer forwards `X-Forwarded-Port`; behind an external TLS proxy that
  port was the container-local `8080`, so applications built `redirect_uri` values like
  `https://portal.example:8080/...` that fail the auth service's OIDC redirect validation.
- The portal account-binding entries now return absolute authorization URLs pointing at the auth
  service; the binding popup previously opened the relative `/apis/.../authn/...` path on the
  portal origin and rendered the portal 404 page.
- Unauthenticated visitors no longer see the console or portal layout while the session state
  resolves; the route guard shows a full-page loading indicator and then redirects to sign-in.

## [0.1.0-alpha.2] - 2026-12-12

### Fixed

- The bundled nginx now forwards the caller's `X-Forwarded-Proto` header instead of overwriting
  it with the container-local scheme, so applications behind an external TLS proxy derive https
  public URLs; this fixes the OIDC `redirect_uri` mismatch that the authorization endpoint
  answered with 400.

## [0.1.0-alpha.1] - 2026-12-12

Initial public release.

### Added

- `brainid-auth` single sign-on service and OpenID Connect provider: password, email/SMS OTP,
  DingTalk and Feishu sign-in, identity binding, and the login SPA.
- `brainid-portal` and `brainid-mgt` as OIDC clients with local sessions, RP-initiated and
  OIDC back-channel logout, and a shared user table across the two applications.
- `brainid-mgt` administration console covering accounts, user groups, identity sources,
  applications, audit, authentication providers, security, session monitoring, and settings.
- `brainid-open-api` with OpenAPI access tokens and a committed OpenAPI contract validated by
  the build.
- Identity source synchronization and audit modules.
- Localized backend exceptions, logs, and Bean Validation messages
  (`messages.properties` / `messages_en.properties`) and the shared `@brainid/site-i18n`
  frontend locale package.
- Web workspace (`brainid-web`) with `@brainid/site-ui`, `@brainid/site-utils`,
  `@brainid/site-authentication`, and the generated `@brainid/api-client`.
- Single container deployment bundling the four boot jars, the built SPAs, and nginx under
  supervisord, running as an unprivileged user, with TLS templates, readiness probes, and an
  initial administrator password generated at first start.
- GitHub Actions CI: backend build and tests, OpenAPI contract drift check, web typecheck and
  unit tests, Playwright E2E smoke pass, and Semgrep/Trivy/gitleaks scans.
- Release pipeline that publishes the container image to Alibaba Cloud Container Registry.

### Security

- Passwords are submitted AES-GCM-encrypted with a per-session secret; sessions are not shared
  between applications and SSO flows through OIDC redirects only.
- The container image runs as an unprivileged user and the project ships under the GPL-3.0
  license.
