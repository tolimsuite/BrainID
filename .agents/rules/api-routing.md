# API Routing Rules

These rules apply to every controller, protocol endpoint, gateway route, and generated endpoint URL.

## Mandatory Prefix

- Every API route must start with `ApiVersion.PREFIX`, whose value is
  `/apis/brainid.tolim.cn/v1alpha1`.
- In Java production code, use `ApiVersion.PREFIX`; never repeat the literal prefix.
- Do not expose an unprefixed API alias. Interactive login, OAuth, CAS, SAML, JWT, token, and
  management endpoints are all API routes and must use the prefix.
- When `ApiPathPrefixAutoConfiguration` applies, declare only the resource-relative path.
- When it is disabled, such as in the OAuth application and protocol modules, prepend
  `ApiVersion.PREFIX` explicitly to the class or method mapping.
- Generated URLs for metadata, discovery documents, redirects, logout endpoints, and gateway
  routes must use the same prefix.

## Gateway

- Gateway business routes may only expose paths starting with `ApiVersion.PREFIX`.
- Do not add `RewritePath` or `StripPrefix` aliases that expose an unprefixed API path.
- Actuator, OpenAPI documentation, health checks, and static resources are not business APIs and
  remain outside the prefix.

## Exemptions

- `/actuator/**`, `/swagger-ui/**`, `/v3/api-docs/**`, `/error`, and static resources are exempt.
- HTML page controllers in `cn.tolim.brainid.communal.web.endpoint` are exempt and must not be
  `@RestController`.
- A new exemption requires an explicit rule change; do not add one silently in code.

## Enforcement

- `ApiRoutePrefixAutoConfiguration` rejects every non-prefixed business request at the servlet
  boundary with `404`, even if an unprefixed controller mapping is added accidentally.
- Run `./gradlew test` after route changes.
- Review route changes with:

```bash
rg -n --glob '*.java' '@(RequestMapping|GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping)' \
  brainid-mgpt/src/main/java brainid-oauth/src/main/java brainid-communal
```
