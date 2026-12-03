# Java Rules

These rules apply to Java code under `src/main/java` and `src/test/java`.

## Package and Structure

- Keep code under `cn.tolim.brainid`.
- Organize packages by feature once a feature contains multiple types; do not create root-level
  `controller`, `service`, or `repository` packages.
- Keep `BrainIDApplication` in the root package.
- Do not create catch-all `util` or `common` packages. Share code only after a second concrete use
  and place it in a narrowly named package.
- Keep controllers, application services, domain logic, and persistence adapters separate when
  those layers exist. Controllers handle HTTP concerns; transaction boundaries belong in
  application services.

## Spring and Dependencies

- Use constructor injection. Do not use field injection.
- Use `jakarta.*` APIs; do not introduce `javax.*`.
- Do not add Lombok, MapStruct, or another code-generation library without an explicit decision.
- Do not expose persistence entities as HTTP request or response types.
- Prefer records for immutable request, response, and value types.
- Keep Spring annotations out of domain types when they can be avoided.
- Add dependencies only for a concrete need. Do not add a second library for a capability already
  provided by Spring Boot or the JDK.

## Code Quality

- Catch the narrowest exception possible; never swallow exceptions or discard their causes.
- Do not use `System.out`, `System.err`, or `printStackTrace`; use the configured logging API.
- Do not return `null` for collections or arrays; return an empty value.
- Use `java.time` for dates and times.
- Keep mutable state out of singleton beans.
- Use four-space indentation and keep opening braces on the same line as the declaration.
- Do not reformat or rename unrelated code.
- Follow `.agents/rules/comment.md` before adding any Java comment.
