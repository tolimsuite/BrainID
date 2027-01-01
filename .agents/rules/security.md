# Security Rules

Security is a product concern. These rules apply to every change, with extra scrutiny on code
that handles identity, sessions, tokens, secrets, or authorization decisions. Admin RBAC and
Authentication Center security behavior are detailed in `.agents/rules/authentication-center.md`.

## Baseline

- Follow least privilege and deny by default. An authorization check must be explicit; absence of
  a rule must never grant access.
- Treat every external input as untrusted: validate shape and type at the boundary, and encode
  output for the context it enters (HTML, SQL, shell, URLs, logs).
- Prevent injection by construction: parameterized queries, safe template engines, argument
  arrays instead of shell string building, and no dynamic code evaluation on external input.
- Never trust client-supplied data for security decisions: roles, tenant identifiers, redirect
  targets, and identity claims must be verified server-side.
- Treat cross-site request forgery, cross-site scripting, open redirects, and clickjacking as
  release blockers; use the framework's standard protections instead of custom schemes.
- Do not disable, bypass, or weaken an existing security control to make a test or a flow pass.

## Secrets

- Never commit secrets, private keys, tokens, or credentials. Configuration holds placeholders;
  real values come from the environment or a secret manager.
- Never log secrets, tokens, passwords, session identifiers, or full request headers and bodies
  that may contain them.
- Do not hardcode fallback credentials or development backdoors in production code paths.

## Authentication and Sessions

- Follow `.agents/rules/authentication-session.md` for login, session, and token mechanisms; do
  not build parallel mechanisms.
- Password credentials use an approved memory-hard key-derivation function with parameters kept
  current; never store passwords reversibly.
- Access tokens are short-lived; refresh and session mechanisms support rotation and revocation.
- Session identifiers and reset tokens must come from a cryptographically secure random source
  and be compared in constant time.
- Authentication endpoints enforce rate limiting and return generic failure messages that do not
  reveal whether an account exists.
- Account creation and identity binding follow the project's defined provisioning flow. Do not
  add a self-service registration path unless the project explicitly defines one.

## Authorization

- Centralize authorization decisions; do not scatter ad hoc permission checks.
- Deny on missing, malformed, or expired credentials; fail closed.
- Record authorization decisions that grant access to sensitive operations.

## Audit

- Log authentication and authorization events (login success and failure, token issuance and
  revocation, permission changes) with a stable event code and the acting principal.
- Audit logs must not contain credentials, full tokens, or unnecessary personal data.

## Platform SDKs

- Business-system SDKs verify logout notifications with `/connect/jwks`, validate the full
  issuer, audience, events, `jti` and `iat` claims, and reject missing or invalid signatures.
  Never trust an unsigned or unverified logout token.
- SDK local sessions map verified `sid`/`sub` to local sessions and clear them on back-channel
  logout; L2 `session_check` must return `401` after logout or revocation; L1 challenge-response
  uses `HMAC-SHA256(client_secret, jti)` with constant-time comparison.
- Form protocol handling must never store, log or expose the configured password field. Bearer
  checks enforce `sid`/`sub`/`jti` revocation, and optional introspection failures must fail
  closed.
- Open API clients cache application tokens per configuration, refresh on `401` without logging
  or leaking secrets, and verify TLS according to the host platform.
- Test-only SDK fixtures under `platform/contract-fixtures/` and SDK test directories are
  allowlisted in `.gitleaks.toml`/`.semgrepignore` only for conformance tests; never reuse their
  keys, tokens or certificates in production.

## Review

- For every change, ask what an attacker controls and what the worst-case consequence is.
- Confirm new endpoints, jobs, and internal calls run under an explicit authorization decision.
- Confirm no secret, token, or personal data reaches logs or error responses.
- For vulnerability checks, security reviews and finalized security or other high-risk plans,
  dispatch fresh independent subagents with cleared context and only the artifact, original
  requirements/acceptance criteria, applicable code evidence and standards per
  `.agents/rules/independent-review.md` (`tolim-independent-review`); self-review in the original
  window does not count.