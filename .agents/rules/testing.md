# Testing Rules

These rules apply to all test changes.

## Required Coverage

- Add or update tests for every behavior change. A bug fix must include a regression test that
  demonstrates the failure.
- Do not weaken, delete, or skip a test merely to make a build pass.
- Treat smoke tests and context-loading tests as wiring checks, not as coverage for application
  behavior.
- Cover the failure paths of boundaries: invalid input, missing resources, conflicts, and
  permission denials.

## Test Design

- Mirror the production module structure in the test tree and name test files after the unit
  under test.
- Name tests after the behavior and condition, not after the implementation.
- Prefer a plain unit test when the unit can be isolated. Use integration tests when the subject
  is wiring, persistence, or protocol behavior.
- Use the project's established test framework and assertion library; keep one style across the
  suite.
- Keep tests deterministic and independent. Do not depend on execution order, wall-clock time,
  shared mutable files, or a live network.
- Do not use sleep-based waiting. Use the project's async test facilities or await observable
  conditions.
- Integration tests run against real dependencies (for example the project's database) when only
  that dependency provides the semantics under test; do not substitute an in-memory fake for
  behavior the production system defines.
- Tests must not weaken security controls: do not disable CSRF protection, TLS verification, or
  authorization checks to make a test pass.

## Assertions

- Assert observable behavior instead of private implementation details.
- Test one logical behavior per test. Multiple assertions are allowed when they describe that
  behavior.
- Assert the specific value or error. Do not use a bare not-null assertion as the only outcome
  check.

## Verification

- Run the repository's documented verification commands before handing off source, resource, or
  build changes; a focused subset is useful during development but does not replace the full
  suite.
- Rust/server changes: `bash scripts/verify-all.sh` (includes formatting, Clippy, workspace tests,
  deploy/config regression tests, and the auth HTTP contract smoke test, which needs local
  PostgreSQL and Redis). `cargo build --workspace` builds every crate and application; all four
  services apply pending migrations at startup through `brainid_core::migrations`, and
  `bash scripts/bootstrap-db.sh` is only an optional pre-provisioning path on a fresh PostgreSQL
  instance. Web changes: commands from `web/`, including `bun run version:check`,
  `bun run build:api-client`, `bun run typecheck`, and `bun run test`.
  `cargo run --locked -p openapi-client-check` verifies the checked-in `@brainid/api-client`
  covers every OpenAPI operation and base path. Platform SDK changes:
  `bash platform/verify.sh` (Python `unittest`, Java Gradle tests, Rust `cargo test
  --all-features`); individual commands are `python3 -m unittest discover -s tests` in
  `platform/oapi-sdk-python`, `./gradlew test` in `platform/oapi-sdk-java`, and
  `cargo test --all-features` in `platform/oapi-sdk-rust`. SDK suites are not part of
  `bash scripts/verify-all.sh` or CI.
- Changes to `platform/SDK_CONTRACT.md` or `platform/contract-fixtures/` require conformance
  updates in all three SDK languages together; do not make one SDK pass by diverging from the
  shared contract.
- Report any test that could not run and why. Never present an unexecuted test as passing.

## Real-Flow Verification

- Behavior changes additionally require the real main-flow verification in
  `.agents/rules/real-flow-testing.md` (and the `tolim-real-flow-testing` skill); unit tests alone
  never complete a behavior change.

## Task Completion

- Run the repository's documented full verification commands for every affected area after every
  completed change, before reporting the task as done. The commands compile every affected
  module and run every test.
- The verification must pass for the whole repository, not only the modules touched by the
  change. A task is not complete while any module fails to build or any test fails.
- Run it even when the change looks small or only touches documentation.
- Skip the verification only when the user explicitly says testing is not needed for that task.
- Report the command that was run and its result. If it cannot run, say why, and do not report
  the task as complete.