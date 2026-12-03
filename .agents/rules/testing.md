# Testing Rules

These rules apply to all test changes.

## Required Coverage

- Add or update tests for every behavior change. A bug fix must include a regression test that
  demonstrates the failure.
- Do not weaken, delete, or skip a test merely to make a build pass.
- Treat context-loading tests as wiring checks, not as coverage for application behavior.

## Test Design

- Mirror production packages under `src/test/java` and name classes `<ClassUnderTest>Test`.
- Name tests after the behavior and condition, without a `test` prefix.
- Prefer a plain unit test when the unit can be isolated. Use `@SpringBootTest` only when the
  application context or cross-bean wiring is the subject.
- Use Spring test slices when they test the intended boundary more precisely.
- Use JUnit Jupiter and AssertJ. Use Mockito only for collaborators that cannot be replaced with a
  simple fake.
- Keep tests deterministic and independent. Do not depend on execution order, wall-clock time,
  shared mutable files, or a live network.
- Do not use `Thread.sleep` to wait for behavior. Use the project's async test facilities.
- Database integration tests run against an externally provisioned PostgreSQL configured through
  `BRAINID_TEST_DATABASE_URL`, `BRAINID_TEST_DATABASE_USERNAME` and `BRAINID_TEST_DATABASE_PASSWORD`;
  do not substitute H2 for semantics that only the production database provides.

## Assertions

- Assert observable behavior instead of private implementation details.
- Test one logical behavior per test. Multiple assertions are allowed when they describe that
  behavior.
- Assert the specific value or exception. Do not use `assertNotNull` as the only outcome check.

## Verification

- Run `./gradlew test` before handing off Java, resource, or Gradle changes.
- A focused `./gradlew test --tests '<pattern>'` run is useful during development, but it does not
  replace the full suite.
- Report any test that could not run and why. Never present an unexecuted test as passing.
