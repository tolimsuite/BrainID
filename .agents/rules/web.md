# Web Rules

These rules apply to HTTP handlers, request and response types, and their mapping.

## Handler Role

- A handler binds the request, validates it, calls one application service, and maps the result
  to a status code and response body. Nothing else belongs in it.
- Do not branch on business state, call a repository directly, open a transaction, or reference a
  persistence type in a handler.
- Keep transport framework annotations out of domain types.
- Name handler types after their feature and keep them in the feature module.

## Request and Response Types

- Define request and response types as dedicated, immutable transport types.
- Do not accept or return untyped maps, arbitrary objects, raw data trees, entities, or domain
  types that carry persistence concerns.
- Do not wrap a successful response in an envelope such as `{"data": ...}`.
- Validate the request at the boundary with the framework's standard validation and let the
  error handler map failures. Do not write manual presence, length, or range checks in the
  handler.
- Apply validation to nested objects and collection elements.
- Use camelCase field names in JSON bodies unless the external contract requires otherwise.

## Status Codes

- A create returns `201` with a `Location` header and the created representation.
- A delete returns `204` with no body.
- A read or update returns `200` with the representation.
- Never return `200` with a `success` flag or an error field.
- Do not set a status code from the handler for a failure; the error handler owns it.

## Collections

- An endpoint that returns stored resources is paginated.
- Accept explicit page and size parameters, cap the size, and return page metadata in the
  response.
- Do not return a bare list from an endpoint that reads storage.

## Platform SDK Adapters

- Framework adapters in `platform/oapi-sdk-{python,java,rust}` expose only the configured
  `login_path`, `callback_path`, `logout_path`, `logout_notification_path` and
  `session_check_path` routes, and delegate to the SDK auth handler; do not reimplement protocol
  or session logic in an application adapter.
- Callback handlers accept both query parameters and POST `application/x-www-form-urlencoded`
  form bodies; logout notification handlers accept `application/jwt` and `logout_token` forms as
  defined in `platform/SDK_CONTRACT.md`.
- Form protocol adapters pass configured username/password fields only to the SDK handler and
  must never store, log, or return the password field value.

## Review

- For each changed handler, confirm it contains no branch on domain state, no repository call,
  and no persistence type.
- Confirm every response type is a dedicated transport type and every failure path returns the
  shared error envelope.