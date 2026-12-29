# Dependency and Library Rules

These rules apply whenever a dependency or third-party library is added, replaced, or removed.

## Approved Selection

- The project maintains one approved library list in a version-controlled location, such as a
  dependency catalog or the build manifest. Treat that list as the source of truth.
- Use one library per concern. Do not add a second library for a capability already provided by
  the standard library, the platform, or an approved dependency.
- Prefer the approved library even when another library is more familiar.
- Do not import or expose a vendor SDK's bundled JSON, HTTP, logging, or utility libraries in
  application code; use the project's approved abstractions instead.
- Test-only dependencies follow the same approval rule. Integration tests should use the same
  dependency the production system uses when the test depends on that dependency's semantics.

## Platform SDK Boundaries

- Keep the core of each official SDK free of third-party runtime dependencies as defined in
  `platform/SDK_CONTRACT.md`: Python core uses the standard library (RabbitMQ consumption is an
  optional `pika` extra); Java core uses the JDK (Jakarta Servlet and Spring Boot are
  compile-only adapters, RabbitMQ uses `amqp-client`); Rust is an independent Cargo package with
  optional `axum` and `rabbitmq` (`lapin`) features.
- Do not add a web framework, broker client, or JSON/HTTP utility library to an SDK core, and do
  not import server workspace crates or server dependencies into the SDK packages.
- SDK manifests are independent dependency locations: keep SDK-only dependencies in the SDK
  manifest, extra, or feature and do not add them to the root workspace unless server code uses
  them. Test-only fixtures and test dependencies stay out of production runtime dependencies.

## Governance

- Do not add a library outside the approved list without an explicit rule change recorded in the
  repository.
- State the concrete need for a new dependency in the change description.
- Declare versions in the project's single dependency management location and reference them
  through the catalog or manifest. Do not pin versions in individual module build files.
- Keep platform-managed versions versionless in the catalog.
- Before adding a dependency, confirm the platform does not already provide the capability, and
  state why the existing options are insufficient.