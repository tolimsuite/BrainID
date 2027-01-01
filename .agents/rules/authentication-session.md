# Authentication and Session Rules

These rules apply whenever code touches authentication, sessions, tokens, permissions, or SSO
flows. Authentication Center behavior, admin RBAC, password policies, positions and identity-data
rules live in `.agents/rules/authentication-center.md`.

## Framework Ownership

- Use BD-Token, the project's approved authentication and session kernel (`vendor/bd-token`,
  integrated through `brainid-bd-token`), for login state, session and token lifecycle, cookie
  slot envelopes, permission checks and SSO/SLO flows. Do not hand-roll parallel session, cookie,
  or token mechanisms.
- Integrate through the kernel's official integration crate. Do not add a second authentication,
  session, or SSO framework or another session store.
- Keep every artifact of that framework on the same version, declared once in the single
  dependency management location.

## Sessions and Tokens

- Configure token name, timeout, activity timeout, concurrency policy, and token style through
  the framework's configuration. Do not scatter these values as constants in code.
- Persist sessions through the framework's session store abstraction. Production uses the
  approved server-side store; local runs and tests may use an in-memory implementation.
- Store application sessions and OIDC/OAuth2 token records under `brainid:bdtoken:v1:`. Auth
  uses login type `sso`; UC and MGT use `sso_client`. Never write new sessions to the retired
  `brainid:auth:session`, `brainid:mgt:session` or `brainid:session` keys.
- Do not put long-lived personal data in session values or token payloads; store identifiers and
  resolve details server-side.
- Logout and kick-out must revoke server-side state, not only clear the client cookie.
- Every application, including UC and MGT, registers a `logout_notification_url`; sessions record
  app participation in `brainid_session_application`, and every session-ending event enqueues one
  RS256 `logout+jwt` per participating app for HTTP POST and RabbitMQ delivery.

## Authorization

- Register one interceptor, filter, or equivalent at the transport boundary for route-level
  rules, and use the framework's authorization annotations or checks on handlers.
- Permission and role data comes from the project's own authorization model; never trust
  authorization claims supplied by clients.
- Open API management routes require an application access token with an explicit Open API scope;
  user self-service routes require a user OIDC JWT access token whose type and user state are
  verified through auth introspection.
- Deny by default: a protected route must carry an explicit check.

## SSO

- `brainid-auth` is the only component that owns protocol endpoints and the login chain.
  Protocol endpoints authenticate by reading or terminating the existing session through
  dedicated bridges; they never perform a second password login.
- UC, MGT, `brainid-open-api` and business applications are protocol clients only. They complete
  SSO through `/connect/{appCode}/...`, use `/connect/{appCode}/login` as the unified login entry
  and `/connect/logout` as the single logout entry, and never host BrainID protocol endpoints.
- Business systems integrate through the official SDKs in `platform/`, which implement the shared
  contract: five-protocol login, local `sid -> session` mapping, back-channel logout receiving
  and verification with `/connect/jwks`, L1 challenge-response, L2 session check, local logout
  handoff, and bearer revocation checks. Do not hand-roll a parallel implementation in business
  code.
- Protocol tickets and assertions are owned by their protocol modules. Do not enable a second
  SSO mechanism on top of the session framework without an explicit decision.
- All redirect, callback, and logout targets are validated against configuration or a client
  registration allowlist; never echo an unvalidated target back to the client.
- When cross-system tickets, assertions, or messages are signed or encrypted, use the approved
  cryptography facade described in `.agents/rules/encryption.md`.

## Review

- Confirm no parallel token or session mechanism was introduced.
- Confirm protected routes carry an explicit authorization check.
- Confirm SSO redirect and callback targets are allowlisted.
- Confirm session storage and timeouts are configuration, not code paths.
- Confirm protocol endpoints reject missing `logout_notification_url` configurations and that
  logout notification handling verifies signature and full claims before clearing sessions.