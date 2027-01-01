---
name: tolim-conservative-code-edits
description: 'Apply a conservative policy when modifying existing project code: make minimal changes, preserve the existing architecture and style, and avoid unrelated refactors and shared-code risk. Use when editing existing project code under a strict conservative-editing policy, when only the smallest necessary change is wanted, or when the risk to shared code must be assessed. Also use when the user says "minimal change", "conservative edit", "do not refactor", "smallest diff", or "keep the existing style".'
license: Apache-2.0
metadata:
  author: tolim
  version: "1.0.0"
---

Modify existing project code with the smallest necessary change, preserving the existing architecture, interaction logic and implementation patterns, and avoiding unrelated refactors and shared-code risk.

**Repository rules:** The repository's `AGENTS.md` and `.agents/rules/` take precedence over this skill; when they conflict, follow the repository rules.

## Coding Principles

- Complete the task with the smallest necessary change, modifying only code directly related to the task.
- By default, keep the existing architecture, interaction logic, state flow, module responsibilities, naming style and implementation patterns.
- Do not perform unrelated refactoring, formatting, optimization or cleanup; do not delete unrelated legacy code that existed before the change.
- Consider the blast radius before editing; after completing the change, run verification per the Verification and Task Completion sections of `.agents/rules/testing.md`. Full verification runs `bash scripts/verify-all.sh`; Web changes also require running `bun install --frozen-lockfile`, `bun run typecheck`, `bun run test` and `bun run build:api-client` in `web/`. Skip only when the user explicitly waives verification.
- Favor simplicity; avoid over-engineering and bloated abstractions.
- When generating replies, use natural, fluent language matching the user's language, without stiff translationese.
- Comments follow `.agents/rules/comment.md`: do not write comments by default; when a "why" explanation is truly needed, write a single-line English comment that does not restate the code, and do not force comments onto new methods.

## Project Hard Rules

- To change the architecture, interaction logic, state flow, module responsibilities or core implementation style, first explain the reason, blast radius and risks, and wait for confirmation; execute changes explicitly requested in the current user request directly without asking again.
- To change shared foundation code, first list the blast radius and wait for confirmation; execute changes explicitly requested in the current user request directly without asking again. Shared foundation code includes: base classes, shared UI components, shared utility classes, the network layer, the storage layer, routing, logging, analytics/tracking, permissions, theming, and so on.
- If the project supports dark mode, do not hardcode fixed UI colors; colors must adapt dynamically and must prefer existing color resources.

## Priority

Explicit user request > Project Hard Rules > Coding Principles.

## Guardrails

- Make only the minimal change directly related to the task; do not refactor, format or clean up unrelated legacy code.
- Before changing the architecture, interaction logic, state flow, module responsibilities, core implementation style or shared foundation code, explain the blast radius and wait for confirmation; when the current user request explicitly asks for it, execute directly without asking again.
- When the project supports dark mode, do not hardcode fixed UI colors; prefer existing color resources.
- Leave comments empty by default and write single-line English comments only to explain "why".
- After completing the change, run verification per `.agents/rules/testing.md`, skipping only when the user explicitly waives it; reply in natural, fluent language matching the user's language.
