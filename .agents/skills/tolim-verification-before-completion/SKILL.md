---
name: tolim-verification-before-completion
description: Verify that work is actually complete by running the relevant verification commands and confirming their output before making any success claims. Use when about to claim work is complete, fixed, or passing, before committing or creating PRs. Also use when the user says "verify", "is it passing", "run the checks", "before you say it's done", or asks whether work is verified.
metadata:
  author: tolim
  version: "1.0.0"
---

Require fresh verification evidence before any claim of completion or success. Run the verification command and read its output in this message before asserting that anything passes.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. The verification commands are defined in `.agents/rules/testing.md`, `.agents/rules/web-workspace.md`, `.agents/rules/platform-sdks.md`, `.agents/rules/release.md` and `.agents/rules/api-documentation.md` (indexed by `AGENTS.md`). From the repository root run `bash scripts/verify-all.sh` (format, clippy, workspace tests, deploy/config regression tests, and the auth HTTP contract smoke test, which needs local PostgreSQL and Redis). For web changes also run, from `web/`: `bun install --frozen-lockfile`, `bun run typecheck`, `bun run test`, and `bun run build:api-client`. `.agents/rules/testing.md` requires the full verification after every completed change, even a documentation-only change; skip it only when the user explicitly waives testing. Report the command and its actual result; if it cannot run, say so. For behavior changes, verification also requires the real main-flow run in `.agents/rules/real-flow-testing.md`; for frontend changes it also requires the screenshot-based, five-round fresh independent visual review in `.agents/rules/frontend-visual-review.md`. Unit tests and a compiling build do not prove completion.

## Overview

**Core principle:** Evidence before claims, always.

**Violating the letter of this rule is violating the spirit of this rule.**

## The Iron Law

```
NO COMPLETION CLAIMS WITHOUT FRESH VERIFICATION EVIDENCE
```

If you haven't run the verification command in this message, you cannot claim it passes.

## The Gate Function

```
BEFORE claiming any status or expressing satisfaction:

1. IDENTIFY: What command proves this claim?
2. RUN: Execute the FULL command (fresh, complete)
3. READ: Full output, check exit code, count failures
4. VERIFY: Does output confirm the claim?
   - If NO: State actual status with evidence
   - If YES: State claim WITH evidence
5. ONLY THEN: Make the claim

Skip any step = lying, not verifying
```

## Common failures

| Claim | Requires | Not sufficient |
|---|---|---|
| Tests pass | Test command output: 0 failures | Previous run, "should pass" |
| Linter clean | Linter output: 0 errors | Partial check, extrapolation |
| Build succeeds | Build command: exit 0 | Linter passing, logs look good |
| Bug fixed | Test original symptom: passes | Code changed, assumed fixed |
| Regression test works | Red-green cycle verified | Test passes once |
| Agent completed | VCS diff shows changes | Agent reports "success" |
| Requirements met | Line-by-line checklist | Tests passing |

## Red Flags - STOP

- Using "should", "probably", "seems to"
- Expressing satisfaction before verification ("Great!", "Perfect!", "Done!", etc.)
- About to commit/push/PR without verification
- Trusting agent success reports
- Relying on partial verification
- Thinking "just this once"
- Tired and wanting work over
- **ANY wording implying success without having run verification**

Stop and run the verification before proceeding.

## Rationalization prevention

| Excuse | Reality |
|---|---|
| "Should work now" | RUN the verification |
| "I'm confident" | Confidence ≠ evidence |
| "Just this once" | No exceptions |
| "Linter passed" | Linter ≠ compiler |
| "Agent said success" | Verify independently |
| "I'm tired" | Exhaustion ≠ excuse |
| "Partial check is enough" | Partial proves nothing |
| "Different words so rule doesn't apply" | Spirit over letter |

## Key patterns

**Tests:**
```
Correct: [Run test command] [See: 34/34 pass] "All tests pass"
Wrong: "Should pass now" / "Looks correct"
```

**Regression tests (TDD Red-Green):**
```
Correct: Write -> Run (pass) -> Revert fix -> Run (MUST FAIL) -> Restore -> Run (pass)
Wrong: "I've written a regression test" (without red-green verification)
```

**Build:**
```
Correct: [Run build] [See: exit 0] "Build passes"
Wrong: "Linter passed" (linter doesn't check compilation)
```

**Requirements:**
```
Correct: Re-read plan -> Create checklist -> Verify each -> Report gaps or completion
Wrong: "Tests pass, phase complete"
```

**Agent delegation:**
```
Correct: Agent reports success -> Check VCS diff -> Verify changes -> Report actual state
Wrong: Trust agent report
```

## When to apply

**ALWAYS before:**
- ANY variation of success/completion claims
- ANY expression of satisfaction
- ANY positive statement about work state
- Committing, PR creation, task completion
- Moving to next task
- Delegating to agents

**Rule applies to:**
- Exact phrases
- Paraphrases and synonyms
- Implications of success
- ANY communication suggesting completion/correctness

## Guardrails

- Require fresh verification evidence produced in this message only; previous runs do not count.
- Do not use "should", "probably", or "seems to" in a completion claim.
- Report the exact command and its actual result.
- If verification was skipped or failed, say so explicitly; do not report the task as complete.
- Verify agent claims independently through the VCS diff and your own checks.
