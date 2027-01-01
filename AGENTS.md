# Repository Instructions

## Scope

These instructions apply to the entire repository.

## Project

- Display names: `大脑 ID` (Chinese; Chinese Feishu release-card title) and `BrainID` (English;
  repository, package identifiers and English copy).
- Canonical service labels in documentation, UI copy, comments and release notes:
  - `AUTH` (`brainid-auth`, `web/apps/auth`, `@brainid/auth`) — 认证中心 / Authentication Center.
  - `UC` (`brainid-uc`, `web/apps/uc`, `@brainid/uc`) — 用户中心 / User Center.
  - `MGT` (`brainid-mgt`, `web/apps/mgt`, `@brainid/mgt`) — 管理后台 / Admin Console.
  - `Open-API` (`brainid-open-api`) — 开放平台 / Open Platform.
  Do not call them 登录中心 / 认证服务 / 管理端 / 管理台 / 管理控制台 or 开放 API 服务. Reserve
  `Open API` for the business API and its scopes, and `OpenAPI` for the specification and
  contract; binary, crate, package and route names stay unchanged.
- Backend: Rust Cargo workspace at the repository root — applications in `apps/` (`brainid-auth`,
  `brainid-uc`, `brainid-mgt`, `brainid-open-api`, axum + Tokio) and shared crates in `crates/`;
  the legacy backend has been removed and the Rust workspace is the only implementation.
- Frontend: `web/` Bun workspace (Node.js 24 required) — applications in `web/apps/{auth,uc,mgt}`,
  shared packages in `web/packages/`, Playwright E2E in `web/e2e/`.
- SDKs: `platform/` — official Python, Java and Rust SDKs (`oapi-sdk-python`, `oapi-sdk-java`,
  `oapi-sdk-rust`) implementing `platform/SDK_CONTRACT.md`.
- Architecture, protocol, runtime-default, deployment, API-contract, SDK and frontend details
  live in the rules below, not in this file. Keep build, test and local-development commands
  documented in the repository root.

## Rules and Skills

Read the rules that apply before changing files. `.agents/rules/*.md` are mandatory;
`.agents/skills/*/SKILL.md` are workflows and never override the rules. A nested `AGENTS.md`
applies within its directory.

### Rules

| Rule | Read before / use when |
| --- | --- |
| `.agents/rules/api-documentation.md` | before changing the OpenAPI contract, typed client or route coverage |
| `.agents/rules/api-routing.md` | before changing API routes, protocol endpoints, gateway routes or generated URLs |
| `.agents/rules/architecture-decoupling.md` | after a major change, or before changing layer, module ownership or interface contracts |
| `.agents/rules/authentication-center.md` | before changing AUTH, BD-Token, sessions/cookies or RabbitMQ events, application protocols, consent or access requests, sign-in/MFA/fine-grained password policies, password hashing, admin RBAC/admin_guard, positions, custom fields, UC/MGT OIDC clients, rate limits, trusted proxies or system/UI settings |
| `.agents/rules/authentication-session.md` | whenever code touches authentication, sessions, tokens, permissions or SSO flows |
| `.agents/rules/changelog.md` | before changing changelog files or published release notes |
| `.agents/rules/code-style.md` | before writing or changing source code |
| `.agents/rules/codegraph.md` | before exploring or indexing the repository with CodeGraph |
| `.agents/rules/comment.md` | before adding, changing or reviewing comments |
| `.agents/rules/commit.md` | before staging or committing |
| `.agents/rules/database.md` | before changing schemas, migrations, storage names or cache keys |
| `.agents/rules/defensive-programming.md` | before writing or changing production or test code |
| `.agents/rules/dependencies.md` | before adding, replacing or removing a dependency or third-party library |
| `.agents/rules/deployment.md` | before changing runtime defaults, the toolchain pin, Dockerfile, compose, container runtime configuration, startup initializers, migration auto-apply, AES master key or initial-password bootstrapping, health endpoints or outbound URL validation |
| `.agents/rules/encryption.md` | before changing encryption, hashing, signatures, random generation or key management |
| `.agents/rules/error-handling.md` | before changing exception handling or error responses |
| `.agents/rules/first-principles.md` | before designing or changing behavior, especially before adding a patch around a symptom |
| `.agents/rules/frontend-ui.md` | before changing frontend UI code, components, styles, motion, charts or UI dependencies |
| `.agents/rules/frontend-visual-review.md` | before changing rendered pages, and before considering a frontend change complete |
| `.agents/rules/independent-review.md` | before finalizing a vulnerability check, security review, or security or other high-risk plan |
| `.agents/rules/internationalization.md` | before adding or changing backend messages, frontend copy or locale resources |
| `.agents/rules/logging.md` | before adding or changing log statements |
| `.agents/rules/platform-sdks.md` | before changing the official Python, Java or Rust SDKs or `SDK_CONTRACT.md` |
| `.agents/rules/pull-request.md` | before drafting or creating a pull request |
| `.agents/rules/real-flow-testing.md` | before changing behavior, and before reporting it done |
| `.agents/rules/release.md` | before changing version bumps, CI or release workflows, container publishing or image signing |
| `.agents/rules/security.md` | before changing authentication, authorization, session, token or secret-handling code |
| `.agents/rules/testing.md` | before adding or changing tests, and before final verification |
| `.agents/rules/versioning.md` | before bumping the version, proposing a release, or changing version format and projections |
| `.agents/rules/web.md` | before changing HTTP endpoints or request/response types |
| `.agents/rules/web-workspace.md` | before changing the Bun workspace, frontend build configuration, shared packages or approved web dependencies |

### Skills

Skills live in `.agents/skills/<name>/SKILL.md`; `.claude/skills/<name>` links to them. Use the
`tolim` router when unsure which skill fits; OpenSpec skills own spec-driven work in `openspec/`.

| Skill | Use when |
| --- | --- |
| `openspec` | entry point for any OpenSpec spec-driven work (explore, propose, apply, verify, sync, archive) |
| `openspec-apply-change` | implement tasks from an OpenSpec change |
| `openspec-archive-change` | archive a completed OpenSpec change |
| `openspec-explore` | explore ideas and requirements before an OpenSpec change |
| `openspec-propose` | propose an OpenSpec change with all artifacts |
| `openspec-sync-specs` | sync delta specs to main specs without archiving |
| `openspec-update-change` | revise an OpenSpec change's planning artifacts |
| `tolim` | start here when unsure which TOLIM skill fits |
| `tolim-architecture-decoupling` | map layer owners and input/output contracts after a major change |
| `tolim-commit` | commit changes the user explicitly asked to commit |
| `tolim-conservative-code-edits` | make the smallest style-preserving change when only a minimal edit is wanted |
| `tolim-devflow` | run the full software development lifecycle for a project |
| `tolim-first-principles` | re-analyze a problem from first principles before patching or redesigning |
| `tolim-frontend-design-pro` | improve frontend design quality; audit, polish or critique UI |
| `tolim-frontend-visual-review` | screenshot the rendered pages and run five fresh independent visual review rounds |
| `tolim-independent-review` | clean-room independent review of a finalized vulnerability check, security review, or security or other high-risk plan |
| `tolim-interactive-architecture-diagram` | generate or modify architecture diagrams, flowcharts or mind maps |
| `tolim-real-flow-testing` | run the real main flow end to end after a change |
| `tolim-review` | two-axis code review and pre-commit quality gate |
| `tolim-systematic-debugging` | find the root cause before proposing fixes for a bug or failing test |
| `tolim-uncle-bob` | apply clean code, SOLID or clean architecture guidance |
| `tolim-verification-before-completion` | verify with fresh evidence before claiming completion |
| `tolim-version-release` | ask whether to release and compute the next hybrid version number after a change |
| `tolim-writing-plans` | write an implementation plan before touching code |

## Workflow

- Read the applicable rules first. Keep changes scoped; do not reformat or refactor untouched
  code; inspect existing code and tests before adding abstractions or dependencies.
- Before writing code, apply `.agents/rules/first-principles.md`: write and show the problem,
  ideal contract, earliest divergence and decision before the first edit, then fix at the
  earliest responsible layer; use the `tolim-first-principles` skill when a fix looks like a
  patch.
- After a major change, ask the user whether to map project relationships and run a layered
  decoupling pass (`.agents/rules/architecture-decoupling.md`,
  `tolim-architecture-decoupling`). During the pass, agree layer owners and input/output contracts
  before changing interfaces; never start a refactor without approval.
- Frontend changes are not complete from source or unit tests: open the rendered pages, capture
  real screenshots with a manifest, and have five fresh independent review rounds approve the
  same version fingerprint (`.agents/rules/frontend-visual-review.md`,
  `tolim-frontend-visual-review`).
- Unit tests are not completion: after each change and fix, run the real main flow end to end —
  real clicks, submit and validation, back and routing, or the real API/protocol flow — with
  captured evidence (`.agents/rules/real-flow-testing.md`, `tolim-real-flow-testing`; runbook in
  its skill references).
- For vulnerability checks, security reviews and finalized security or other high-risk plans,
  dispatch fresh independent subagents with cleared context and only the artifact, original
  requirements/acceptance criteria, applicable code evidence (diff and changed files for
  implemented changes; baseline commit, scope and affected paths for pre-implementation plans)
  and standards per `.agents/rules/independent-review.md` (`tolim-independent-review`); self-review
  in the original window does not count.
- After completing a change, ask the user whether to release a version and give the next version
  number per `.agents/rules/versioning.md` (`tolim-version-release`); never bump `VERSIONS`, tag
  or publish without approval.
- After completing a change, run the repository's documented full verification commands and
  report the task done only when they pass. Skip them only when the user explicitly waives
  testing; if they cannot run, say so and do not report the task as complete. Core checks: Rust
  `bash scripts/verify-all.sh`; web (from `web/`) `bun install --frozen-lockfile`,
  `bun run version:check`, `bun run build:api-client`, `bun run typecheck`, `bun run test`; SDK
  `bash platform/verify.sh`; contract coverage `cargo run --locked -p openapi-client-check` and
  `python3 scripts/route-coverage.py`. Details: `.agents/rules/testing.md`,
  `.agents/rules/web-workspace.md`, `.agents/rules/platform-sdks.md`, `.agents/rules/release.md`
  and `.agents/rules/api-documentation.md`.
- Use the `tolim-review` skill for code reviews and pre-commit quality gates.
- Use the `tolim-commit` skill only when the user explicitly asks to commit.
- Merge pull requests with rebase (or squash) so main stays linear; never create merge commits;
  follow `.agents/rules/pull-request.md`.
- Commit on a dedicated branch; create one from the current `HEAD` when on the main branch.
- Record structural decisions in the repository and keep `AGENTS.md`, the rules and the skills
  aligned.
