---
name: tolim-independent-review
description: "Dispatch fresh independent subagents with cleared conversation context to review a finalized vulnerability check, security review, or security or other high-risk plan. Give them only the artifact, original requirements, applicable code evidence and standards, treat self-review in the original window as invalid, and re-review with a new fresh reviewer after every fix. Use for vulnerability checks, security reviews, finalized high-risk security plans, or when the user says 'independent review', 'clean-room', '独立审核', or 'fresh subagent'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/ and the sub-agent facility of the current environment.
metadata:
  author: tolim
  version: "1.0.0"
---

Have finalized vulnerability checks, security reviews and security or high-risk plans reviewed by
fresh independent subagents that carry no author context. Self-review in the authoring
conversation does not count.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. Read
`.agents/rules/independent-review.md`, `.agents/rules/security.md`, and the rules for the area
under review before dispatching. The rule defines high-risk scope, the P0-P3 severity scale and
acceptance; ordinary implementation plans use `tolim-writing-plans` instead. Do not commit or push
unless the user explicitly asks.

## Steps

1. **Finalize the artifact.** Write the plan, vulnerability review plan, security remediation or
   high-risk proposal as a self-contained artifact: scope, assets/code paths, threat-model
   assumptions, method, claimed findings or actions, constraints and acceptance criteria. Do not
   include your own verdict, severity guess, expected answer or self-review as guidance for the
   reviewer.
2. **Prepare the bounded brief.** The reviewer receives only:
   - the artifact and the original requirements and acceptance criteria verbatim;
   - the code evidence for the case: for an implemented-change review, the base..head commit
     range, the full working-tree diff including untracked files, and the complete changed-file
     list; for a pre-implementation plan or an audit of unchanged code, the baseline commit, the
     full repository or domain scope, the complete affected-file/path list and an instruction to
     challenge whether the scope is complete and inspect beyond the listed paths. Listed paths
     are starting points, not a filter;
   - the applicable standards: `AGENTS.md`, `.agents/rules/*.md`, `platform/SDK_CONTRACT.md` and
     other checked-in contracts when relevant.
   Never paste the author's chat, reasoning, rejected alternatives, earlier review transcripts or
   a proposed answer. If a fact is needed, put it in the artifact as a claim to be verified. Do
   not narrow the code paths offered to the reviewer.
3. **Dispatch fresh reviewers.** Start new independent subagents with cleared history — never a
   fork of your conversation, and do not reuse a reviewer's context after a revision. For a
   vulnerability check or high-risk plan, run as many independent reviewers as the risk warrants,
   each with the same bounded brief. Reviewer prompt:
   ```text
   You are an independent reviewer with no prior conversation context. Review the artifact below
   against the repository code and standards. Do not defer to the author and do not look for
   reasons to approve. Try to refute the plan or findings: missing scope/threats, false
   assumptions, unreachable paths or already-mitigated controls, unsafe remediation, broken
   interfaces or contracts, and repository rules not addressed. Inspect every changed file and
   affected caller; the listed paths are starting points only. Run read-only checks if useful.
   Verdict contract: PASS requires zero P0/P1 findings and every acceptance criterion met; any
   P0/P1 finding or unmet requirement forces REJECT. P2/P3 findings are non-blocking only when you
   explicitly label them non-blocking. Severity scale: P0 = unmet user requirement or acceptance
   criterion, security breach, data loss, unusable page or broken build; P1 = violation of a
   required standard or of this rule, missing scope coverage, user-visible visual, accessibility,
   responsive or real-flow behavior defect, console error or failed request; P2 = minor polish
   not violating a required standard; P3 = nit. Every acceptance-criterion finding is at least
   P1. Return PASS or REJECT first, then numbered findings (P0-P3) with evidence (file:line,
   reproduction or concrete scenario). Do not modify files.

   Standards: <paths>
   Artifact: <plan text or path>
   Original requirements and acceptance criteria (verbatim): <text or path>
   Commit range and diff (implemented change) OR baseline commit + scope + affected files
   (pre-implementation plan or unchanged-code audit): <paths>
   Changed files: <complete list, or all affected paths>
   Scope note: <for pre-implementation reviews, instruct the reviewer to challenge the scope and
   inspect beyond the listed paths>
   Evidence directory: <temporary directory for this round's prompt and response>
   ```
4. **Treat REJECT as blocking.** Address every finding in the artifact or rebut it with concrete
   evidence. After any substantive change, dispatch a new fresh reviewer for the updated artifact
   and the applicable code evidence under the case rules above; never let the author overturn,
   downgrade or close a finding, and never reuse the previous reviewer's context for re-review.
   Only a new fresh reviewer may mark a finding resolved.
5. **Save provenance and record the ledger.** Under a temporary evidence directory (`mktemp -d`;
   never tracked paths), save this round's dispatch prompt and the reviewer's verbatim response.
   Keep artifact version, fresh reviewer/session identifier, prompt and response paths, evidence
   directory, verdict, findings and resolution for the final report and PR/task summary. Report
   the ledger path and verdict tally alongside the conclusion; a review without retained prompt
   and verbatim output does not count:
   ```text
   | Artifact version | Fresh reviewer | Prompt / response paths | Verdict | Findings | Resolution |
   ```
6. **Close the loop.** Only report the plan or review as complete after a fresh reviewer returns
   PASS on the final artifact under the verdict contract. Then continue with the normal
   implementation, real-flow testing and full verification; this review complements, never
   replaces, `tolim-review`, the tests or the security rules.

## Guardrails

- Original-window self-review is not an independent review; do not count it.
- Reviewer context must be fresh and cleared; never give author reasoning, expected verdicts,
  severity hints or a filtered view of the diff, and never let the author close findings.
- A round without a saved dispatch prompt and verbatim response does not count; report the ledger
  and evidence path with the verdict.
- Reviewers are read-only unless the user explicitly asks them to fix; do not commit or push.
