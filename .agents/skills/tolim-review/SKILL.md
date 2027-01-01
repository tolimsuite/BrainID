---
name: tolim-review
description: "Review changes against repository standards and the originating spec on two independent axes, covering working-tree pre-commit reviews and diff-since-fixed-point reviews (commit, branch, tag, or merge-base), with optional parallel sub-agents and verification. Use when the user asks for a review, code review, pre-commit review or pre-commit quality gate, or \"review since X\". Also use when the user says \"review\", \"code review\", \"review since X\"."
license: MIT
compatibility: Requires git.
metadata:
  author: tolim
  version: "1.0.0"
---

Review changes against this repository's standards and the originating spec, reporting the two axes separately. Do not modify files unless the user separately asks for fixes.

**Repository rules:** `AGENTS.md` and the applicable files under `.agents/rules/` take precedence over this skill, along with any other checked-in documentation that applies, such as README or contribution docs. Use those documents and the smell baseline below as the standards sources. This repository has no issue-tracker integration; never fetch external systems without user consent.

The review has two independent axes. A change can follow every standard but implement the wrong thing, or match the spec while breaking conventions; report them separately so one cannot mask the other.

- **Standards** — does the change follow this repository's documented coding standards?
- **Spec** — does it faithfully implement the originating issue or spec?

**Steps**

1. **Define the scope**

   If the user names a fixed point (commit SHA, branch, tag, merge-base, `main`, `HEAD~5`, etc.), review the diff since it. Capture the commands once:

   ```bash
   git rev-parse <fixed-point>
   git diff <fixed-point>...HEAD
   git log <fixed-point>..HEAD --oneline
   ```

   Use the three-dot diff so the comparison is against the merge-base. Confirm the ref resolves and the diff is non-empty before reviewing.

   If the user did not name a fixed point, review both staged and unstaged working-tree changes:

   ```bash
   git status --short
   git diff --stat
   git diff --cached --stat
   ```

   Read the applicable rule files before judging the changes:

   - `.agents/rules/codegraph.md`
   - `.agents/rules/code-style.md`
   - `.agents/rules/first-principles.md`
   - `.agents/rules/architecture-decoupling.md`
   - `.agents/rules/dependencies.md`
   - `.agents/rules/defensive-programming.md`
   - `.agents/rules/security.md`
   - `.agents/rules/versioning.md`
   - `.agents/rules/independent-review.md`
   - `.agents/rules/authentication-session.md`
   - `.agents/rules/authentication-center.md`
   - `.agents/rules/encryption.md`
   - `.agents/rules/web.md`
   - `.agents/rules/web-workspace.md`
   - `.agents/rules/api-routing.md`
   - `.agents/rules/api-documentation.md`
   - `.agents/rules/database.md`
   - `.agents/rules/deployment.md`
   - `.agents/rules/error-handling.md`
   - `.agents/rules/frontend-ui.md`
   - `.agents/rules/frontend-visual-review.md`
   - `.agents/rules/internationalization.md`
   - `.agents/rules/testing.md`
   - `.agents/rules/real-flow-testing.md`
   - `.agents/rules/comment.md`
   - `.agents/rules/logging.md`
   - `.agents/rules/platform-sdks.md`
   - `.agents/rules/changelog.md`
   - `.agents/rules/commit.md`
   - `.agents/rules/pull-request.md`
   - `.agents/rules/release.md`

   Read only the rules that apply to the changed files. Also read any other checked-in documentation that applies, such as README or contribution docs. When the change includes frontend UI, real behavior flows, a behavior or design fix, or a vulnerability or security review, also verify the evidence required by `.agents/rules/frontend-visual-review.md`, `.agents/rules/real-flow-testing.md`, `.agents/rules/first-principles.md` and `.agents/rules/independent-review.md`; missing required review evidence is a finding.

   **Find the spec source**

   Look for the originating spec, in this order:

   1. Issue references in the user's request or commit messages (`#123`, `Closes #45`, etc.). This repository has no issue-tracker integration; ask the user for the issue text or path rather than fetching external systems without consent.
   2. A path the user passed as an argument.
   3. A spec file matching the branch name or feature: an OpenSpec change under `openspec/changes/<name>/` (proposal, design, delta specs, tasks), a main spec under `openspec/specs/`, a saved plan under `.agents/plans/`, or a file under `docs/`, `specs/`, or `.scratch/`. When an OpenSpec change is the spec source, use the `openspec` skill conventions to read its artifacts.
   4. If nothing is found, ask the user where the spec is. If they say there isn't one, skip the Spec axis and state "no spec available".

2. **Inspect the change**

   **Standards axis**

   Review correctness, not formatting preferences:

   - Does the change satisfy the requested behavior and preserve existing contracts?
   - Are error, null, transaction, concurrency, and security boundaries correct?
   - Are new dependencies and abstractions justified by a present need?
   - Do tests cover the changed behavior and important failure paths?
   - Are secrets, generated files, temporary files, or unrelated edits included?
   - Do comments follow the comment rule, and did any non-source file gain a comment?

   On top of the repository's documented rules, the Standards axis also carries this **smell baseline** (Fowler, _Refactoring_, ch.3). Two rules bind it:

   - **The repo overrides.** A documented repo standard always wins; where it endorses something the baseline would flag, suppress the smell.
   - **Always a judgement call.** Each smell is a labelled heuristic ("possible Feature Envy"), never a hard violation. Skip anything tooling already enforces.

   Each smell reads *what it is* → *how to fix*; match it against the diff:

   - **Mysterious Name**: a function, variable, or type whose name doesn't reveal what it does or holds. → rename it; if no honest name comes, the design's murky.
   - **Duplicated Code**: the same logic shape appears in more than one hunk or file in the change. → extract the shared shape, call it from both.
   - **Feature Envy**: a method that reaches into another object's data more than its own. → move the method onto the data it envies.
   - **Data Clumps**: the same few fields or params keep travelling together (a type wanting to be born). → bundle them into one type, pass that.
   - **Primitive Obsession**: a primitive or string standing in for a domain concept that deserves its own type. → give the concept its own small type.
   - **Repeated Switches**: the same `switch`/`if`-cascade on the same type recurs across the change. → replace with polymorphism, or one map both sites share.
   - **Shotgun Surgery**: one logical change forces scattered edits across many files in the diff. → gather what changes together into one module.
   - **Divergent Change**: one file or module is edited for several unrelated reasons. → split so each module changes for one reason.
   - **Speculative Generality**: abstraction, parameters, or hooks added for needs the spec doesn't have. → delete it; inline back until a real need shows.
   - **Message Chains**: long `a.b().c().d()` navigation the caller shouldn't depend on. → hide the walk behind one method on the first object.
   - **Middle Man**: a class or function that mostly just delegates onward. → cut it, call the real target direct.
   - **Refused Bequest**: a subclass or implementer that ignores or overrides most of what it inherits. → drop the inheritance, use composition.

   **Spec axis**

   When a spec is available, report:

   - requirements the spec asked for that are missing or partial;
   - behaviour in the diff that wasn't asked for (scope creep);
   - requirements that look implemented but where the implementation looks wrong.

   Quote the spec line for each finding. If the spec is missing, skip this axis and say so.

   **Parallel sub-agents**

   Both axes can run as parallel sub-agents so they don't pollute each other's context. For a non-trivial diff, use the available sub-agent facility.

   **Standards sub-agent prompt** should include:

   - The full diff command and commit list.
   - The list of standards-source files, plus the smell baseline above pasted in full (the sub-agent has no other access to it).
   - The brief: "Report, per file/hunk where relevant, (a) every place the diff violates a documented standard: cite the standard (file + the rule); and (b) any baseline smell you spot: name it and quote the hunk. Distinguish hard violations from judgement calls: documented standard breaches can be hard, but baseline smells are always judgement calls, and a documented repo standard overrides the baseline. Skip anything tooling enforces. Under 400 words."

   **Spec sub-agent prompt** should include:

   - The diff command and commit list.
   - The path or contents of the spec.
   - The brief: "Report: (a) requirements the spec asked for that are missing or partial; (b) behaviour in the diff that wasn't asked for (scope creep); (c) requirements that look implemented but where the implementation looks wrong. Quote the spec line for each finding. Under 400 words."

   If the spec is missing, skip the Spec sub-agent and note this in the final report.

3. **Run verification**

   Run the relevant checks and record their actual results:

   - the repository's documented verification command;
   - `git diff --check` and `git diff --cached --check`.

   If no verification command exists yet, state that instead of claiming a pass. Do not claim a check passed if it was skipped or failed.

4. **Report**

   Lead with findings, ordered by severity:

   - `P0`: correctness, security, data loss, or a broken build.
   - `P1`: likely bug, missing test coverage for changed behavior, or rule violation.
   - `P2`: maintainability concern or concrete suggestion.

   For each finding, include the file and line, the problem, its impact, and the expected fix. Avoid comments that merely restate style preferences not defined by the rules.

   When both axes were reviewed, present the two reports under `## Standards` and `## Spec` headings, verbatim or lightly cleaned. Do **not** merge or rerank findings across the axes. Within each axis, order by severity. End each axis with a one-line summary: total findings and the worst issue in that axis (if any). Do not pick a single winner across axes.

   If there are no findings, say so and list residual risks. End with the verification commands that were run and their results.

**Output**

Present the report from step 4: findings ordered `P0`, `P1`, `P2` with the file and line, problem, impact, and expected fix; the two axes under separate `## Standards` and `## Spec` headings, each ordered by severity and ending with a one-line summary of total findings and the worst issue (if any); residual risks when there are no findings; and the verification commands run with their results.

**Attribution**

The two-axis review workflow and the smell baseline adapt the MIT-licensed `code-review` skill by Matt Pocock. See `references/code-review-LICENSE` and `references/code-review-SOURCE.json`.

**Guardrails**
- Do not modify files unless the user separately asks for fixes.
- Do not merge or rerank findings across the Standards and Spec axes, and do not pick a single winner across them.
- Do not claim a check passed if it was skipped or failed; if no verification command exists yet, state that instead.
- Do not fetch external systems (such as an issue tracker) without user consent; ask the user for the issue text or path instead.
- Do not flag style preferences that the rules do not define.
- A documented repository standard always overrides the smell baseline; baseline smells are always judgement calls, and tooling-enforced issues are skipped.
- If the spec is missing, skip the Spec axis and state "no spec available".
