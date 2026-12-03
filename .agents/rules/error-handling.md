# Error Handling Rules

These rules define how a failure becomes a response. They apply to controllers, application
services, and persistence adapters.

## Error Types

- Keep shared error types in `cn.tolim.brainid.communal.core.error`: an abstract `DomainException` carrying a
  stable `code`, and the concrete `NotFoundException`, `ConflictException`, and
  `ValidationException`.
- Write `code` in upper snake case, for example `ORDER_NOT_FOUND`. A code is part of the API
  contract; do not rename one without a migration note.
- Throw the most specific domain exception. Do not signal failure with a boolean, a null return, an
  error enum in a success body, or `ResponseStatusException`.

## Boundaries

- Handle exceptions in one `@RestControllerAdvice` named `ApiExceptionHandler`. Do not add
  `try`/`catch` to a controller.
- Application services throw domain exceptions. Persistence and HTTP adapters translate
  infrastructure exceptions into domain exceptions.
- Map each exception type to one status code in the advice: `404`, `409`, `400`. The service does
  not choose a status code.
- Let an unexpected exception reach the advice and return `500`. Do not catch `Exception` to turn it
  into a `4xx`.

## Error Body

- Use `ProblemDetail` from RFC 9457 with `type`, `title`, `status`, `detail`, `code`, and `traceId`.
  Do not define a second error shape.
- Return a `detail` only for `4xx`, and only text written for the caller. Never return the message
  of an infrastructure exception.
- For a `5xx`, return no exception message, stack trace, SQL, or class name. Return the `traceId`
  and a fixed `title`.
- Do not include `code` and `traceId` in a success body.

## Logging

- Log a failure once, in the advice. Do not also log it in the service.
- Log a `4xx` at `INFO` without a stack trace; log a `5xx` at `ERROR` with the exception.
- Include the method, path, `code`, and `traceId`. Do not log request bodies, headers, tokens, or
  credentials.

## Validation

- Map a `@Valid` failure in the advice to `400` with the field names. Do not repeat those checks in
  the service.
- Keep a rule that the service owns out of the request record; validate it in the domain type or the
  service.

## Review

- Inspect every advice and handler annotation:

```bash
rg -n --glob '*.java' '@RestControllerAdvice|@ExceptionHandler' src/main/java
```

- Confirm there is one advice class, one handler per exception type, and no handler returning a
  status other than `400`, `404`, `409`, or `500`.
- For every added `catch`, confirm it translates an exception or adds context; otherwise delete it.
