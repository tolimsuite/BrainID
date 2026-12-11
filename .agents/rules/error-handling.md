# Error Handling Rules

These rules define how a failure becomes a response. They apply to transport handlers,
application services, and infrastructure adapters.

## Error Types

- Keep shared error types in one location: a base domain error carrying a stable `code`, plus the
  concrete unauthorized, forbidden, not-found, conflict, and validation errors when those
  distinctions exist.
- Write `code` in upper snake case, for example `ORDER_NOT_FOUND`. A code is part of the API
  contract; do not rename one without a migration note.
- Throw the most specific domain error. Do not signal failure with a boolean, a null return, an
  error field in a success body, or a transport-specific exception.
- Human-readable descriptions are internationalized: resolve them with
  `Messages.get("error.<module>.<condition>", args)` from
  `cn.tolim.brainid.support.i18n.Messages`. Never hardcode a description sentence. Both the
  Chinese default bundle and the English bundle (under
  `brainid-communal/src/main/resources/i18n/`) must carry every key.
- Bean Validation annotations use message keys of the form `{validation.<module>.<rule>}`; Spring
  resolves them from the same bundles.

## Boundaries

- Translate errors to responses in one transport-level handler (for HTTP, a single exception
  handling component). Do not add `try`/`catch` to individual handlers.
- Application services throw domain errors. Persistence and transport adapters translate
  infrastructure errors into domain errors.
- Map each domain error type to one status code in the boundary handler; services do not choose
  status codes.
- Let unexpected errors reach the boundary handler and become a generic server error. Do not
  catch the broadest exception type to turn it into a client error.

## Error Body

- Use one error envelope for the whole API, aligned with RFC 9457 Problem Details: `type`,
  `title`, `status`, `detail`, `code`, and `traceId`. Do not define a second error shape.
- Return a `detail` only for client errors, and only text written for the caller. Never return
  the message of an infrastructure error.
- For server errors, return no error message, stack trace, SQL, or class name. Return the
  `traceId` and a fixed `title`.
- Do not include `code` and `traceId` in a success body.

## Logging

- Log a failure once, in the boundary handler. Do not also log it in the service.
- Log client errors at `INFO` without a stack trace; log server errors at `ERROR` with the error.
- Include the method, path, `code`, and `traceId`. Do not log request bodies, headers, tokens, or
  credentials. Message text follows `.agents/rules/logging.md` and resolves through the shared
  message bundles.

## Validation

- Map boundary validation failures to `400` with the field names. Do not repeat those checks in
  the service.
- Keep rules the domain owns out of the request type; validate them in the domain type or the
  service.

## Review

- Confirm there is one boundary handler, one handler per error type, and no error response
  outside the shared envelope.
- For every added `catch`, confirm it translates an error or adds context; otherwise delete it.