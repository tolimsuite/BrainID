# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- Java 25 with Spring Boot 4.2 and the Gradle 9.9.3 wrapper.
- Root package: `cn.tolim.brainid`.
- Production code lives in `src/main/java`; tests live in `src/test/java`.
- Run verification with `./gradlew test`.

## Rule Loading

Read the rules that apply before changing files:

- `.agents/rules/java.md` before changing Java code.
- `.agents/rules/database.md` before changing SQL, migrations, table names, or Redis keys.
- `.agents/rules/encryption.md` before changing encryption, decryption, hashing, signature, or key-management code.
- `.agents/rules/web.md` before changing controllers or HTTP request and response types.
- `.agents/rules/frontend-ui.md` before changing frontend UI code, components, styles, motion, charts, or UI dependencies under `brainid-web`.
- `.agents/rules/api-routing.md` before changing API routes, protocol endpoints, gateway routes, or generated URLs.
- `.agents/rules/error-handling.md` before changing exception handling or error responses.
- `.agents/rules/defensive-programming.md` before writing or changing production or test code.
- `.agents/rules/testing.md` before adding or changing tests.
- `.agents/rules/comment.md` before adding, changing, or reviewing comments.
- `.agents/rules/commit.md` before staging or committing.
- `.agents/rules/pull-request.md` before drafting or creating a pull request.

Rules are mandatory. When a nested `AGENTS.md` gives more specific instructions, follow it within
that directory.

## Workflow

- Inspect existing code and tests before adding abstractions or dependencies.
- Keep changes scoped; do not reformat or refactor untouched code.
- Run `./gradlew test` after Java, resource, or Gradle changes and report failures instead of
  bypassing them.
- Use the `review` skill for code reviews and pre-commit quality gates.
- Use the `commit` skill only when the user explicitly asks to commit.
- Commit on a dedicated branch; create one from the current `HEAD` when on `main`.
