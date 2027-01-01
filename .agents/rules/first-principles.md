# First-Principles Design Rules

These rules apply before writing or changing code, especially when the first idea is to add a
patch, guard, special case, retry or wrapper that makes a symptom disappear.

## Stop Before Patching

- Do not start from the existing implementation and add another local branch. First restate the
  problem from first principles: the behavior the user needs, the invariants and constraints it
  must preserve, and the inputs and outputs of the boundary involved.
- Assume the current implementation did not exist. Design the simplest correct solution for that
  problem and its contract (types, ownership, failure semantics, side effects). Write the design
  down in the task summary or a short plan; do not create repository documents unless asked.
- Compare the fresh design with the current implementation. Name the earliest point where the
  current implementation diverged from the needed behavior or contract: the root cause, not the
  place where the symptom surfaced.
- For bugs, test failures and unexpected behavior, pair this design analysis with the
  `tolim-systematic-debugging` skill's investigation phases: systematic debugging owns
  reproduction and root-cause tracing; this rule owns the design and contract decision and the
  change point.
- The completed analysis — problem, ideal contract, earliest divergence with file and line, and
  decision — must be written and shown before the first code edit and carried into the final
  task or PR summary. An analysis written after the patch does not satisfy this rule.
- Decide where to change: fix the earliest responsible layer or contract so the symptom cannot
  recur. A local fix is allowed only for a concrete blocking constraint (legacy data,
  compatibility, or a scope boundary explicitly declared by the user or an existing spec/rule; an
  author-chosen scope boundary is not an exception), and never when the divergence lies in code
  introduced or modified by this change. Any exception must name the owning root-cause layer, the
  exact blocking constraint and an explicit tracked follow-up — a record in the task or PR summary
  with an owner and a concrete trigger or follow-up condition. High-risk areas (authentication,
  cryptography, persistent data or migrations, protocol or SDK contracts) also require the user
  to accept the exception. Keep the patch at the narrowest point and record why the root cause
  stays out of scope. A patch that leaves the root cause and adds accidental complexity is not
  acceptable.
- Check whether the chosen change alters an interface; if it does, follow
  `.agents/rules/architecture-decoupling.md`.

## After Deciding

- Implement the smallest change that follows the analysis and the repository's existing
  architecture and style; verify the change lands at the named earliest layer and do not rewrite
  unrelated layers in the name of first principles.
- For bug or behavior fixes, add a regression test that fails before the fix and proves the
  root behavior after it; for new features, add tests that exercise the new contract; for
  behavior-preserving refactors, the existing contract tests must pass before and after per
  `.agents/rules/architecture-decoupling.md`. Also run the real main-flow check required by
  `.agents/rules/real-flow-testing.md`.
- Keep the reasoning brief in the PR or task summary: the problem, the earliest divergence, the
  chosen layer and why, and the constraint and follow-up when a local fix is used. `tolim-review`
  checks that the analysis, decision and any local-fix constraint are present. Code comments follow
  `.agents/rules/comment.md`; do not write essays in source.

Use the `tolim-first-principles` skill when a fix feels like a patch or a design decision is
contested.
