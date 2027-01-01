# Independent Review Rules

These rules apply to vulnerability checks and security reviews, and to any finalized security plan
or other high-risk proposal before it is implemented or accepted. High-risk means changes to
authentication, sessions, authorization/RBAC, cryptography, keys or secrets, protocol or SDK
contracts, persistent schema or data migrations, release, signing or container security, or a
security remediation. Ordinary implementation plans follow `tolim-writing-plans`.

## Severity Scale

- `P0`: unmet user requirement or acceptance criterion, security breach, data loss, unusable page
  or broken build.
- `P1`: violation of a required standard or of this rule, missing scope coverage, user-visible
  visual, accessibility, responsive or real-flow behavior defect, console error or failed request.
- `P2`: minor polish that does not violate a required standard.
- `P3`: nit.

Every listed `REJECT` ground and every acceptance-criterion finding is at least `P1`. This scale is
independent of the separate `P0/P1/P2` agenda in `tolim-review`.

## Self-Review Is Not an Independent Review

- Reviewing your own work in the same conversation where you produced it is not an independent
  review. The author is anchored on their reasoning, scope and assumptions; do not present
  self-review as the external check.
- After the artifact is finalized, dispatch independent subagents with a cleared conversation
  history and no carried context. Start fresh agents; never fork the author's chat and never pass
  the author's reasoning, self-assessment, expected verdict or severity as a hint.

## What the Reviewer Receives

- Only the artifact under review, the original requirements and acceptance criteria, the
  applicable code evidence and the standards. Code evidence depends on the case:
  - Pre-implementation plan or audit of unchanged code: the plan or artifact, the baseline
    commit, the full repository or domain scope and the complete affected-file/path list. Tell
    the reviewer to challenge whether the scope is complete and to inspect beyond the listed
    paths.
  - Implemented-change review (remediation or post-fix re-review): the base..head commit range,
    the full working-tree diff including untracked files, and the complete changed-file list.
- Listed paths are starting points only; the reviewer must inspect all changed files and affected
  callers, and the author must not filter what is shown to the reviewer.
- Do not give the author's conclusions or proposed answers. The reviewer reads the code,
  requirements and rules independently.
- The reviewer must try to refute or break the plan: missing threats, false assumptions, blind
  spots in scope, unverified claims, unsafe remediation, contract breaks and unaddressed
  repository rules. It returns `PASS` or `REJECT` with evidence (file and line, reproduction or
  concrete scenario) and a severity from the scale above; uncertainty is reported as a finding,
  not silently resolved.
- Verdict contract: `PASS` requires zero P0/P1 findings and every acceptance criterion met. Any
  P0/P1 finding or unmet requirement forces `REJECT`. P2/P3 findings are non-blocking only when
  the reviewer explicitly labels them non-blocking. The author may not downgrade, close or
  self-accept a finding; only a new fresh reviewer can mark a finding resolved or downgraded,
  including any rebuttal the author submits.

## Record and Repeat

- A `REJECT` is blocking. Fix the artifact or work, then dispatch a new fresh independent reviewer
  with the updated artifact and the applicable code evidence for the case (full diff and changed
  files for implemented changes; baseline commit, scope and affected paths for pre-implementation
  plans); do not reuse the previous reviewer's context and do not let the author overrule a finding
  without evidence.
- Run at least one independent review for every vulnerability check, security review, finalized
  security or other high-risk plan, and security finding set, and re-review after each substantive
  change. Save each round's dispatch prompt and the reviewer's verbatim response under a temporary
  evidence directory, and record the reviewer, artifact, code evidence, prompt/response paths and
  verdict in the ledger.
- Report the ledger and evidence path alongside the verdict tally in the task summary or PR; a
  review without retained prompt and verbatim reviewer output does not count.
- This complements, and does not replace, `.agents/rules/security.md`, the repository test suites
  and `tolim-review`; those checks still apply.

Use the `tolim-independent-review` skill for the dispatch and evidence workflow.
