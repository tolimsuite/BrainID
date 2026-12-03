---
name: review
description: Review staged or unstaged changes against repository rules, run verification, and report actionable findings without editing code.
---

# Review

Use this skill when the user asks for a code review or a pre-commit quality gate. Do not modify
files unless the user separately asks for fixes.

## 1. Define the Scope

Identify the changes under review. If the user names a base branch or commit, compare against it;
otherwise review both staged and unstaged changes:

```bash
git status --short
git diff --stat
git diff --cached --stat
```

Read the applicable rule files before judging the changes:

- `.agents/rules/java.md`
- `.agents/rules/web.md`
- `.agents/rules/error-handling.md`
- `.agents/rules/defensive-programming.md`
- `.agents/rules/testing.md`
- `.agents/rules/comment.md`
- `.agents/rules/commit.md`

## 2. Inspect the Change

Review correctness, not formatting preferences:

- Does the change satisfy the requested behavior and preserve existing contracts?
- Are error, null, transaction, and concurrency boundaries correct?
- Are Spring wiring and dependency changes justified?
- Do tests cover the changed behavior and important failure paths?
- Are secrets, generated files, temporary files, or unrelated edits included?
- Do comments follow the Java-only comment rule, and did any non-Java file gain a comment?

## 3. Run Verification

Run the relevant checks and record their actual results:

```bash
./gradlew test
git diff --check
git diff --cached --check
```

For touched Java files, scan for forbidden comment forms:

```bash
rg -n --glob '*.java' '/\*' <touched Java paths>
rg -n -U --glob '*.java' '^\s*//.*\n\s*//' <touched Java paths>
```

Inspect the diff for comment additions in non-Java files:

```bash
git diff --cached -- '*.sql' '*.xml' '*.yml' '*.yaml' '*.json' '*.gradle' '*.sh' '*.md'
```

Omit `--cached` for unstaged changes. Do not claim a check passed if it was skipped or failed.

## 4. Report

Lead with findings, ordered by severity:

- `P0`: correctness, security, data loss, or a broken build.
- `P1`: likely bug, missing test coverage for changed behavior, or rule violation.
- `P2`: maintainability concern or concrete suggestion.

For each finding, include the file and line, the problem, its impact, and the expected fix. Avoid
comments that merely restate style preferences not defined by the rules. If there are no findings,
say so and list residual risks. End with the verification commands that were run and their results.
