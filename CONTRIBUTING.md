# Contributing to BrainID

Thank you for contributing. BrainID is an identity and authorization platform: security,
correctness and predictable behaviour matter more than feature volume.

## Before you start

- Read [`AGENTS.md`](AGENTS.md) and the rules under [`.agents/rules/`](.agents/rules/) before
  changing code. The Java, database, encryption, web, API routing, error handling, testing and
  comment rules are mandatory.
- Open an issue for non-trivial changes and agree on the scope first.
- Search for an existing abstraction before adding a new one.
- Keep the product boundary: applications declare their permission catalog; roles, role members and
  data policies are configured only in the BrainID management backend. Do not add application-defined
  roles, local login forms or alternative login flows.
- Never commit credentials, private keys, production keystores or production data. Test keystores are
  the only exception, and they must contain test-only material.

## Branching

- `main` is the only long-lived branch and the release branch.
- Branch from the latest `origin/main` using `<type>/<name>`, for example `feat/manifest-retry` or
  `fix/session-cookie`.
- One branch, one task. Rebase on `origin/main` before opening a pull request.
- Do not push directly to `main` or rewrite shared history.

## Commits

- Use single-line Conventional Commits: `<type>: <subject>` or `<type>!: <subject>` for a breaking
  change.
- Use `feat`, `fix`, `refactor`, `docs`, `test`, `build`, `ci`, `perf`, `style` or `chore`.
- Keep the subject lowercase, imperative and at most 72 characters, without a trailing period or
  scope.
- One logical change per commit. Do not add a body, change list or extra trailers.
- Add tests for behaviour changes. Never disable a test to make a change pass.

Examples:

```text
feat: add manifest sync retry controls
fix: keep the session cookie on gateway redirects
refactor: consolidate data policy evaluation
docs: add the bilingual readme
```

## Code rules

- Java 25, Gradle Wrapper 9.9.3 and Spring Boot 4.2. Do not add a second build tool.
- Keep Java packages under `cn.tolim.brainid`. Organize packages by feature; do not create
  root-level `controller`, `service` or `repository` packages.
- Use constructor injection, `jakarta.*` APIs and records for immutable request, response and value
  types. Do not add Lombok, MapStruct or another code-generation library without an explicit
  decision.
- Do not expose persistence entities as HTTP request or response types.
- Keep the dependency direction: `brainid-communal-*` modules are shared libraries;
  `brainid-oauth` and `brainid-mgpt` are deployable applications; `brainid-gateway` only routes
  traffic. Shared modules must not depend on application modules.
- The platform SDK targets Java 17 for external applications. Do not raise the release level of
  `brainid-platform` modules to 25.
- `brainid-platform-sdk-sso` depends on `-core`; `-spring` aggregates `-core`, `-sso` and
  `-manifest`. `brainid-mgpt` depends on `-manifest` only for manifest parsing.
- PostgreSQL is the only relational database. Use lower snake case, prefix tables with `brainid_`
  and Redis keys with `brainid:`. The database schema is provisioned externally; this repository
  does not bundle migrations.
- Every API route starts with `/apis/brainid.tolim.cn/v1alpha1`. Do not wrap successful responses
  in a `data` envelope; failure responses go through the shared error handler.
- Keep controllers thin: bind, validate, call one application service and map the result. No
  business branching, repository calls, transactions or persistence types in a controller.
- Follow [`.agents/rules/defensive-programming.md`](.agents/rules/defensive-programming.md). Validate
  at boundaries, fail loudly and do not add speculative guards.
- Do not reformat or rename unrelated code.

## Tests and checks

Run before opening a pull request:

```bash
./gradlew test
./gradlew clean build
./gradlew :api-docs:validateOpenApiDocs
git diff --check
```

The OpenAPI document is generated, but committed intentionally so clients can consume it. After
changing controllers, request types or response types, run `./gradlew :api-docs:generateOpenApiDocs`
and include the regenerated `api-docs/openapi/v3_0/apis_api_v1alpha1.json`.

Database integration tests are tagged `database` and skipped by default. Enable them with Docker
(Testcontainers) or a test database URL:

```bash
./gradlew test -Pdb=true
BRAINID_TEST_DATABASE_URL=... ./gradlew test -Pdb=true
```

Add or update tests for every behaviour change. A bug fix must include a regression test that
demonstrates the failure. Follow [`.agents/rules/testing.md`](.agents/rules/testing.md):

- mirror production packages and name classes `<ClassUnderTest>Test`;
- use JUnit Jupiter and AssertJ; use Mockito only for collaborators that cannot be replaced by a
  simple fake;
- keep tests deterministic and independent — no live network, wall-clock dependence or
  `Thread.sleep`;
- use Testcontainers when production database behaviour matters; do not substitute H2 for
  PostgreSQL semantics;
- security and failure-path fixes must include regression tests.

## Pull requests

- Keep pull requests small and focused on one problem.
- Describe what changed, affected modules, verification performed, and any migration or manual step.
- PR titles and descriptions are in English.
- A pull request is merged only after review and all comments are addressed. Rebase on `main` before
  merging to keep the history linear.
- Do not include generated files, build output, editor files or unrelated refactoring.
  `api-docs/openapi/v3_0/apis_api_v1alpha1.json` is the intentional exception: it is generated but
  committed for client consumption.

## Security

Please do not disclose vulnerabilities in public issues. Use GitHub's private security advisory at
<https://github.com/tolimsuite/BrainID/security/advisories/new>, or contact TOLIM Technologies Pte.
Ltd. privately with a reproduction and the affected versions.

## License

By submitting a contribution you agree that it is licensed under the repository's
[GNU General Public License, version 3.0](LICENSE), and you confirm that you have the right to submit
it under that license.

Copyright (C) 2026 TOLIM Technologies Pte. Ltd.
