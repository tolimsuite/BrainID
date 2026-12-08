# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- This repository hosts the Unified Authentication Center: the SSO single sign-on and unified
  authentication service for the platform.
- The stack is Java 25, Spring Boot 4, and Gradle. Authentication, sessions, and SSO are built
  on Sa-Token (`cn.dev33`). Cryptographic operations use spissatus4j
  (`cn.tolim.spissatus4j`).
- The codebase is being rebuilt from scratch on this branch. The previous implementation is
  history, not a reference: do not assume its modules, package names, or code layout.
- The module layout is established as the project takes shape. When a structural decision is
  made, record it in the repository and keep these rules aligned.

## Rule Loading

Read the rules that apply before changing files:

- `.agents/rules/code-style.md` before writing or changing source code.
- `.agents/rules/dependencies.md` before adding, replacing, or removing a dependency or
  third-party library.
- `.agents/rules/defensive-programming.md` before writing or changing production or test code.
- `.agents/rules/security.md` before changing authentication, authorization, session, token, or
  secret-handling code.
- `.agents/rules/satoken.md` before changing authentication, session, token, permission, or SSO
  flow code.
- `.agents/rules/encryption.md` before changing encryption, decryption, hashing, signature, or
  key-management code.
- `.agents/rules/web.md` before changing HTTP endpoints or request and response types.
- `.agents/rules/api-routing.md` before changing API routes, protocol endpoints, gateway routes,
  or generated URLs.
- `.agents/rules/database.md` before changing schemas, migrations, storage names, or cache keys.
- `.agents/rules/error-handling.md` before changing exception handling or error responses.
- `.agents/rules/frontend-ui.md` before changing frontend UI code, components, styles, motion,
  charts, or UI dependencies.
- `.agents/rules/testing.md` before adding or changing tests.
- `.agents/rules/comment.md` before adding, changing, or reviewing comments.
- `.agents/rules/logging.md` before adding or changing log statements.
- `.agents/rules/commit.md` before staging or committing.
- `.agents/rules/pull-request.md` before drafting or creating a pull request.

Rules are mandatory. When a nested `AGENTS.md` gives more specific instructions, follow it within
that directory.

## Workflow

- Inspect existing code and tests before adding abstractions or dependencies.
- Keep changes scoped; do not reformat or refactor untouched code.
- After completing a change, run the full-repository smoke test (`./gradlew build`, which
  compiles every module and runs all tests) and report the task as done only when it passes.
  Skip it only when the user explicitly waives testing for that task. If the verification
  cannot run, say so and do not report the task as complete.
- Use the `review` skill for code reviews and pre-commit quality gates.
- Use the `commit` skill only when the user explicitly asks to commit.
- Commit on a dedicated branch; create one from the current `HEAD` when on the main branch.