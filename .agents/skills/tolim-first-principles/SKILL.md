---
name: tolim-first-principles
description: "Before writing code, especially before patching a symptom, re-analyze the problem from first principles: design the ideal solution assuming the current implementation did not exist, compare it with the existing code, find the earliest point where the problem was introduced and fix there. Use when a fix feels like a patch, a design decision is contested, or the user says 'first principles', 'root cause', '第一性原理', or 'don't patch it'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/.
metadata:
  author: tolim
  version: "1.0.0"
---

Replace symptom patches with a first-principles analysis of the problem, its contract and the
earliest point where the implementation went wrong.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. Read
`.agents/rules/first-principles.md`, `.agents/rules/code-style.md`,
`.agents/rules/architecture-decoupling.md` and the rules for the affected area before editing.
Do not commit or push unless the user explicitly asks.

## Steps

1. **Stop before patching.** When the next idea is a guard, retry, special case, wrapper or
   extra branch around a symptom, pause and write the problem down first.
2. **Restate from first principles.** Record: the user-visible behavior needed, inputs and
   outputs of the boundary, invariants and constraints, failure semantics and side effects.
   Include evidence from reproduction, logs, tests and the current code. Do not describe the
   solution in terms of the existing implementation yet.
3. **Design the ideal solution.** Assume the current implementation did not exist. For example:
   "If this module were written fresh, where would this rule live, what type would carry it, and
   what would its contract be?" Write the smallest correct design and its contract.
4. **Compare with the current implementation and trace the divergence.** Name the earliest point
   where the current code or contract diverged from the needed behavior — the root cause, not the
   place where the symptom appeared — with file and line. Check callers, data shapes, ownership
   and tests to confirm. For bugs, test failures and unexpected behavior, run the
   `tolim-systematic-debugging` investigation alongside this design analysis.
5. **Write and show the analysis before the first code edit.** Record the problem, ideal contract,
   earliest divergence and decision in the task summary (and carry it into the final summary).
   An analysis written after the patch does not count.
6. **Choose the change point.** Prefer fixing the earliest responsible layer or contract so the
   symptom cannot recur. A local patch is allowed only for a concrete blocking constraint
   (legacy data, compatibility, or a scope boundary explicitly declared by the user or an existing
   spec/rule, never an author-chosen scope), and never when the divergence lies in code
   introduced or modified by this change. Any exception must name the owning root-cause layer,
   the exact blocking constraint and an explicit tracked follow-up (a task/PR record with an
   owner and a concrete trigger or follow-up condition); high-risk areas (authentication,
   cryptography, persistent data or migrations, protocol or SDK contracts) require the user to
   accept the exception. Keep the patch at the narrowest point.
7. **Check the blast radius.** If the change alters an interface, persisted format, cache key,
   event or route, follow `.agents/rules/architecture-decoupling.md` and update every consumer and
   contract fixture. Respect the security, encryption, data and protocol rules.
8. **Implement the smallest change that follows the analysis.** Verify the change lands at the
   named earliest layer and do not rewrite unrelated layers. For bug or behavior fixes, add a
   regression test that fails before the fix and proves the root behavior after it; for new
   features, add tests exercising the new contract; for behavior-preserving refactors, existing
   contract tests must pass before and after per `.agents/rules/architecture-decoupling.md`. Then
   run the real main-flow check from `.agents/rules/real-flow-testing.md` and the repository's
   full verification commands.
9. **Report briefly.** In the task summary or PR, give the problem, the earliest divergence, the
   chosen layer and why, plus any local-fix constraint and follow-up; `tolim-review` checks that
   this evidence is present. Code comments follow `.agents/rules/comment.md`; no essays in source.

## Analysis template

```text
Problem (from first principles): <behavior needed, inputs/outputs, invariants>
Ideal design assuming no legacy code: <...>
Current implementation and earliest divergence: <file:line — root cause>
Decision: <fix at root | justified local patch with constraint> — contract impact: <none|list>
Proof: <bug/behavior fix: failing-before regression test | new feature: new-contract tests | refactor: existing contract tests before and after> + <real main-flow result> + <verification commands>
```

## Guardrails

- Do not start implementation before the problem, contract, earliest divergence and decision are
  written and shown; an analysis written after the patch does not count.
- A localized patch needs a concrete blocking constraint; it is not allowed when the divergence
  lies in code introduced or modified by this change, and an author-chosen scope boundary is not
  an exception. Name the root-cause layer, constraint and explicit tracked follow-up (owner and
  trigger/condition) in the PR/task summary; high-risk areas also need the user's acceptance.
- Do not rewrite unrelated code under the name of first principles; keep the final diff scoped.
- Do not commit or push; use `tolim-commit` only when the user explicitly asks.
