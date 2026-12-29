# API Routing Rules

These rules apply to every HTTP endpoint, protocol endpoint, gateway route, and generated URL.

## Prefix and Versioning

- Every business API route must start with the fixed public prefix `/apis/brainid.tolim.cn/v1`;
  it is independent of `VERSIONS`.
- The application version has a single source of truth in `VERSIONS`. Do not hardcode the
  version or the full prefix in feature code; derive the prefix once as a shared constant and
  reference it from handlers, configuration, generated URLs and the typed API client.
- Do not expose an unprefixed alias for a business route.
- Generated URLs — discovery documents, redirects, metadata, callback and logout endpoints, and
  gateway routes — must use the derived base URL or app-scoped protocol prefix.
- A version bump is a contract change: do not silently change paths under an existing version.

## Path Design

- Use lowercase kebab-case path segments and plural nouns for resources.
- Model resources as paths and operations as HTTP methods. Avoid verbs in paths for standard
  create, read, update, and delete operations.
- Use query parameters for filtering, sorting, and pagination; do not encode them as path
  segments.
- Keep identifiers opaque in paths; do not expose internal storage keys when a public identifier
  exists.

## Gateway

- Gateway business routes may only expose paths under the versioned prefix.
- Do not add rewrite or strip-prefix aliases that expose an unprefixed API path.
- Health checks, metrics, API documentation, static resources, and protocol discovery documents
  may remain outside the prefix; keep the exemption list explicit and change it only with an
  explicit rule change.
- The unified public protocol surface is `/connect`: per-application protocol bindings live at
  `/connect/{appCode}/...` (OIDC discovery, authorize, token, jwks, userinfo, introspect, revoke
  and device endpoints; SAML `/saml/...`, CAS `/cas/...`, JWT `/jwt/...`, Form `/form/...`), the
  unified login entry is `/connect/{appCode}/login`, the only logout entry is
  `/connect/logout`, and the logout-notification signing keys are at `/connect/jwks`. These are
  protocol routes, not business APIs, and are exempt from the versioned business API prefix.
  Do not add new per-protocol top-level routes outside `/connect` (legacy `/oauth2/*`,
  `/.well-known/*`, `/userinfo`, `/sso/*` and `/apis/.../authorize/*` routes are retired).
- `brainid-auth` is the only application-protocol provider. `brainid-uc`, `brainid-mgt`,
  `brainid-open-api` and business systems are clients only; they never host BrainID protocol
  endpoints.
- Official platform SDKs derive protocol URLs from `auth_base_url`, `auth_internal_base_url`,
  `app_code` and `openapi_base_url`; do not hardcode `/connect/{appCode}/...`,
  `/connect/logout` or `/connect/jwks` in business code. Their local adapter paths
  (`login_path`, `callback_path`, `logout_path`, `logout_notification_path` and
  `session_check_path`) are application routes, not BrainID protocol routes.

## Enforcement

- Enforce the prefix in one place — routing configuration, interceptor, or filter — so a
  misconfigured handler cannot serve an unprefixed business route.
- Update tests and generated clients when routes change.
