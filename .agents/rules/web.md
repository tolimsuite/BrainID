# Web Rules

These rules apply to controllers, HTTP request and response types, and their mapping.

## Controller Role

- A controller binds the request, validates it, calls one application service, and maps the result
  to a status code and response body. Nothing else belongs in it.
- Do not branch on business state, call a repository, open a transaction, or reference a
  persistence type in a controller.
- Use `@RestController` and constructor injection. Do not add `@CrossOrigin` or `@ResponseStatus`.
- Every API route must start with `/apis/brainid.tolim.cn/v1alpha1`; see `api-routing.md`.
- When `ApiPathPrefixAutoConfiguration` applies, declare only the resource-relative path and do not
  repeat the prefix.
- When that configuration is disabled, declare `ApiVersion.PREFIX` explicitly.
- Name the class `<Feature>Controller` and keep it in the feature package.

## Request and Response Types

- Define request and response types as records in the feature package.
- Do not accept or return `Map<String, Object>`, `Object`, `JsonNode`, an entity, or a domain type
  that carries persistence concerns.
- Do not wrap a successful response in an envelope such as `{"data": ...}`.
- Annotate the request record with `jakarta.validation` constraints and add `@Valid` to the
  controller parameter. Do not write manual null, length, or range checks in the controller.
- Apply `@Valid` to nested objects and collection elements.
- Use camelCase field names. Add `@JsonProperty` only when the external contract requires a
  different name.

## Status Codes

- A create returns `201` with a `Location` header and the created representation.
- A delete returns `204` with no body.
- A read or update returns `200` with the representation.
- Never return `200` with a `success` flag or an error field.
- Do not set a status code from the controller for a failure; the error handler owns it.
- Do not type a response as `ResponseEntity<Object>` or `ResponseEntity<?>`.

## Collections

- An endpoint that returns stored resources is paginated.
- Accept explicit `page` and `size` parameters, cap `size`, and return page metadata in the
  response.
- Do not return a bare `List` from an endpoint that reads storage.

## Review

- For each changed controller, confirm it contains no branch on domain state, no repository call,
  and no persistence type.
- Confirm every response type is a record and every failure path returns the shared error body.
