# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- This repository is being rebuilt from scratch on this branch. The previous implementation is
  history, not a reference: do not assume its modules, package names, or code layout.
- Choose the implementation language, frameworks, and module layout as the project takes shape.
  When a structural decision is made, record it in the repository and keep these instructions
  and the rules aligned.
- Keep build, test, and local development commands documented in the repository root so agents
  and contributors can run them without guessing.

## Build and Verification

- Full verification: `./gradlew build` — compiles every module, runs every test, and validates
  the committed OpenAPI document.

## API Documentation

- Generate an application fragment: `./gradlew :brainid-portal:generateOpenApiDocs`,
  `./gradlew :brainid-mgt:generateOpenApiDocs`, or
  `./gradlew :brainid-open-api:generateOpenApiDocs`.
- Merge the fragments into the committed contract: `./gradlew :api-docs:generateOpenApiDocs`
  (writes `api-docs/openapi/v3_0/apis_api_<version>.json`).
- Validate the committed contract: `./gradlew :api-docs:validateOpenApiDocs` — also part of
  `check` and `assemble`.
- OpenAPI generation runs the full application context with mocked infrastructure; do not add
  database, Redis, or Elasticsearch connections to these tests.

## Web Workspace

- `brainid-web` is an npm workspaces monorepo; apps live under `brainid-web/apps/` and packages
  under `brainid-web/packages/`. Run npm commands from `brainid-web/`.
- Web verification: `npm run typecheck`, `npm test`, and `npm run build:api-client` — none are
  part of `./gradlew build`.
- `@brainid/api-client` is generated from the committed OpenAPI contract with
  `openapi-generator-cli` (typescript-axios generator, version pinned in `openapitools.json`)
  via `npm run openapi:generate`. The generated `src/` tree and `entry/api-client.ts` are
  committed; do not edit them by hand — adjust the scripts in `packages/api-client/scripts/` or
  the backend contract instead.
- Frontend apps use React 19, TanStack Router/TanStack Start (SSR), Ant Design, and Pro
  Components. Shared packages export TypeScript source directly; they do not build to `dist/`.
- `@brainid/site-i18n` is the in-house i18n package; do not add a third-party i18n library.
  It exposes the core API, React bindings under `@brainid/site-i18n/react`, and the Ant Design
  locale mapping under `@brainid/site-i18n/antd`. It resolves the locale on the server from
  the `brainid.locale` cookie and the Accept-Language header, and stores preferences in
  localStorage plus the same cookie so SSR and the client agree.
- Locale resources are flat modules of dot-separated keys default-exported from a TypeScript
  file (Ant Design Pro style), for example `export default { 'component.tagSelect.expand': '展开' }`;
  nested message trees are also accepted. Load them with `createObjectLoader` or the `messages`
  option.
- Approved web dependencies: `axios` and `qs` for the HTTP runtime; `react`, `react-dom`, and
  `antd` for frontend code; plus `typescript`, `@openapitools/openapi-generator-cli`, `vitest`,
  `jsdom`, `@testing-library/react`, and `rimraf` for tooling. Do not add another HTTP client,
  i18n library, or OpenAPI generator without recording the decision here.

## Rule Loading

Read the rules that apply before changing files:

- `.agents/rules/code-style.md` before writing or changing source code.
- `.agents/rules/dependencies.md` before adding, replacing, or removing a dependency or
  third-party library.
- `.agents/rules/defensive-programming.md` before writing or changing production or test code.
- `.agents/rules/security.md` before changing authentication, authorization, session, token, or
  secret-handling code.
- `.agents/rules/authentication-session.md` before changing authentication, session, token,
  permission, or SSO flow code.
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
- After completing a change, run the repository's documented full verification command and
  report the task as done only when it passes. Skip it only when the user explicitly waives
  testing for that task. If the verification cannot run, say so and do not report the task as
  complete.
- Use the `review` skill for code reviews and pre-commit quality gates.
- Use the `commit` skill only when the user explicitly asks to commit.
- Commit on a dedicated branch; create one from the current `HEAD` when on the main branch.