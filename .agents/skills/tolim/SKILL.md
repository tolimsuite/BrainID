---
name: tolim
description: "The starting point for anything TOLIM. Use when the user asks for TOLIM work without naming a skill, is unsure which repository skill to use, asks where to start or what to do next, or asks for several TOLIM steps at once. Also use when the user says \"tolim\" and no more specific TOLIM skill fits."
compatibility: Requires this repository's AGENTS.md and .agents/rules/.
metadata:
  author: tolim
  version: "1.0.0"
---

TOLIM skills are this repository's shared engineering workflows. They keep work aligned with the repository rules and sit alongside OpenSpec, which owns spec-driven planning under `openspec/`.

Use the reference or workflow skill that matches the request.

**How TOLIM fits together**

- `AGENTS.md` and `.agents/rules/` are the source of truth for every workflow. A skill never overrides them.
- `openspec/` holds the shared specifications and changes. Use the `openspec` skill family for spec-driven work: explore, propose, apply, verify, sync, or archive a change.
- `tolim-*` skills cover the engineering work around that: lifecycle planning, first-principles design, layered decoupling, conservative code edits, debugging, real-flow testing, independent clean-room review, visual review, verification, version release asks, and committing.
- Skills live in `.agents/skills/tolim-*/SKILL.md`; `.claude/skills/tolim` and `.claude/skills/tolim-*` link to them.

**Project check:** Before choosing a workflow or answering a repository question, read `AGENTS.md` and the `.agents/rules/*.md` files that apply to the request. For work on an OpenSpec change, follow the `openspec` skill's project check before acting.

**Pick the skill**

When the user asks for work, find the row that matches, then use that skill and follow its steps.

| The user wants to | Use |
|---|---|
| explore requirements or run the full software development lifecycle | `tolim-devflow` |
| write an implementation plan from a spec or requirements before touching code | `tolim-writing-plans` |
| change existing code with minimal, conservative edits | `tolim-conservative-code-edits` |
| re-analyze a problem from first principles before patching or redesigning | `tolim-first-principles` |
| map layer owners and input/output contracts after a major change | `tolim-architecture-decoupling` |
| exercise the real main flow end to end after a change | `tolim-real-flow-testing` |
| review a frontend version visually with screenshots and five fresh review rounds | `tolim-frontend-visual-review` |
| run a clean-room independent review of a finalized vulnerability check, security review, or security or other high-risk plan | `tolim-independent-review` |
| investigate a bug, test failure, or unexpected behavior | `tolim-systematic-debugging` |
| apply clean code, SOLID, or clean architecture guidance | `tolim-uncle-bob` |
| review changes, run a pre-commit quality gate, or review since a fixed point | `tolim-review` |
| verify work before claiming it is complete or passing | `tolim-verification-before-completion` |
| ask whether to release after a change and compute the next hybrid version number | `tolim-version-release` |
| commit changes the user explicitly asked to commit | `tolim-commit` |
| improve UI/frontend design quality or audit a component | `tolim-frontend-design-pro` |
| generate or modify architecture diagrams, flowcharts, or mind maps | `tolim-interactive-architecture-diagram` |
| plan, implement, verify, sync, or archive a spec-driven change | `openspec` |

- If the request could mean more than one row, ask which, naming the choices.
- If the required skill is unavailable, stop at that step and tell the user which skill is missing. Do not substitute another skill unless the user explicitly requests an alternative.
- When a row points to `openspec`, follow the `openspec` router to pick the specific OpenSpec skill.

**Several steps at once**

For requests with several steps, such as "review this, then commit it" or "propose the change, implement it, then archive it", run them in order, one skill at a time. Follow each skill's instructions and finish it before starting the next. Stop if a skill needs user input or is unavailable, and explain what remains. If you know a later skill is unavailable, mention it before starting.

**Guardrails**
- Never let a skill override `AGENTS.md` or `.agents/rules/`; repository rules win.
- Do not commit, push, or change a remote ref unless the user explicitly asks; use `tolim-commit` for commits.
- For spec-driven planning under `openspec/`, use the OpenSpec skills instead of creating or editing planning artifacts by hand.
- If no specific skill fits, answer normally under the repository rules; do not force a workflow.
