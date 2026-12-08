# Sa-Token Rules

The SSO unified authentication system is built on Sa-Token (https://sa-token.cc,
`cn.dev33`). These rules apply whenever code touches authentication, sessions, tokens,
permissions, or SSO flows.

## Framework Ownership

- Use Sa-Token for login state, session and token lifecycle, permission checks, and SSO flows.
  Do not hand-roll parallel session, cookie, or token mechanisms.
- Integrate through the official Spring Boot 4 starter and the official SSO and Redis
  plugins. Do not add a second authentication, session, or SSO framework.
- Keep every `cn.dev33` artifact on the same version, declared once in the single dependency
  management location.

## Sessions and Tokens

- Configure token name, timeout, activity timeout, concurrency policy, and token style through
  `sa-token.*` configuration keys. Do not scatter these values as constants in code.
- Persist sessions through `SaTokenDao`. Production uses `sa-token-redis-template` plus the
  Spring Boot 4 alone-redis plugin (`sa-token-alone-redis-by-spring-boot4`), configured through
  `sa-token.alone-redis.*` so token data uses its own Redis connection. Local runs and tests
  may use the default in-memory implementation.
- Do not put long-lived personal data in session values or token payloads; store identifiers
  and resolve details server-side.
- Logout and kick-out must revoke server-side state, not only clear the client cookie.

## Authorization

- Register one `SaInterceptor` (or equivalent) at the transport boundary for route-level rules,
  and use the framework annotations — `@SaCheckLogin`, `@SaCheckRole`, `@SaCheckPermission`,
  and their mode variants — on handlers.
- Permission and role data comes from the authentication center's own model; never trust
  authorization claims supplied by clients.
- Deny by default: a protected route must carry an explicit check.

## SSO

- Sa-Token remains the single owner of login state and sessions. Protocol endpoints — OAuth2/OIDC
  through Spring Authorization Server, SAML2, and CAS — live in `brainid-protocol-*` and
  authenticate by reading or terminating the existing Sa-Token session through dedicated bridges;
  they never perform a second password login.
- The built-in `sa-token-sso` redirect and ticket plugin is not used; CAS tickets and SAML
  assertions are owned by their protocol modules.
- All redirect, callback, and logout targets are configuration or client-registration validated
  against an allowlist; never echo an unvalidated target back to the client.
- When cross-system tickets, assertions, or messages are signed or encrypted, use spissatus4j
  as described in `encryption.md`.

## Review

- Confirm no parallel token or session mechanism was introduced.
- Confirm protected routes carry an explicit Sa-Token check.
- Confirm SSO redirect and callback targets are allowlisted.
- Confirm session storage and timeouts are configuration, not code paths.