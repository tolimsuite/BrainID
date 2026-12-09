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

## Governance

- Do not add a library outside the approved list without an explicit rule change recorded in the
  repository.
- State the concrete need for a new dependency in the change description.
- Declare versions in the project's single dependency management location and reference them
  through the catalog or manifest. Do not pin versions in individual module build files.
- Keep platform-managed versions versionless in the catalog.
- Before adding a dependency, confirm the platform does not already provide the capability, and
  state why the existing options are insufficient.