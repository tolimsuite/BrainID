---
name: tolim-frontend-visual-review
description: "Open the real rendered frontend pages, capture screenshots across views, states and locales, and have fresh independent subagents review them against the standards; require five approving review rounds on the same version fingerprint and reject anything below standard. Use for every frontend change or when the user asks to look at the page, review screenshots, or says '看网页', '截图审', 'visual QA', '审 5 遍', or 'frontend review'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/; browser automation or Playwright for screenshots.
metadata:
  author: tolim
  version: "1.0.0"
---

Look at the real rendered pages, not the source code, and pass a version fingerprint only after
five fresh independent subagent reviews approve that same version.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. Read
`.agents/rules/frontend-visual-review.md`, `.agents/rules/frontend-ui.md`,
`.agents/rules/real-flow-testing.md` and the design principles and anti-patterns in
`.agents/skills/tolim-frontend-design-pro/SKILL.md` first. Do not commit screenshots, logs or
code unless the user explicitly asks.

## Steps

1. **Fix the version fingerprint and verbatim criteria.** Record the canonical version
   fingerprint: `git rev-parse HEAD`; the SHA-256 of the full working-tree state (`git diff HEAD`
   including every untracked file, not filtered to UI files); and the SHA-256 of the served
   production build output (`dist`). Store the exact commands and both digests. Record the
   affected routes, the original user request and acceptance criteria verbatim (and the
   spec/OpenSpec path when one exists; do not rewrite, weaken or omit them). Any change to any
   source or build component invalidates the fingerprint and resets the review count.
2. **Run the real app.** Start the stack the pages depend on using the runbook in
   `.agents/skills/tolim-real-flow-testing/references/runbook.md` (container path) or the README
   "Quick start → Run from source" path for non-authenticated page-level work; authenticated
   browser and OIDC flows require the container path (or the explicit public-base/proxy overrides
   described in the runbook). Wait for readiness; use documented seed data or a test account.
   Never bypass auth, CSRF or TLS. If the stack cannot run, stop and report why instead of
   reviewing source only.
3. **Build the manifest and capture the matrix.** Derive the manifest from the full diff: one row
   per route × viewport (desktop and narrow/mobile, exact dimensions) × locale (`zh-CN`, `en-US`)
   × theme (light, dark when supported) × state -> absolute screenshot/log path, or `N/A` with the
   reason and how the state was induced. Open every affected route in a real browser (browser MCP
   tools or Playwright) and capture screenshots plus console messages and failed requests under a
   temporary evidence directory (`mktemp -d`; never tracked paths). Cover: desktop and
   narrow/mobile; both locales; light and dark when supported; empty, loading, success, validation
   error, server error, disabled, hover/focus, open modal/popover/popup and long-text states; the
   full page and the focused region. Use neutral names and descriptions.
4. **Review five times with fresh subagents.** For each round, start a new independent subagent
   with cleared context — never a fork of your chat — and give it only the artifacts and
   standards below. It must inspect the manifest, screenshots and logs itself, optionally open the
   live page, verify manifest coverage against the diff, and reject harshly.
   ```text
   You are an independent frontend visual reviewer with no prior conversation context.
   Do not assume the implementation is correct or the screenshots acceptable.
   Read the standards: AGENTS.md, .agents/rules/frontend-visual-review.md,
   .agents/rules/frontend-ui.md and the design principles and anti-patterns in
   .agents/skills/tolim-frontend-design-pro/SKILL.md.
   Version fingerprint: <fingerprint>; routes: <routes>;
   original request and acceptance criteria: <verbatim>; spec: <path or none>;
   full diff/commit range: <range and diff path>;
   capture manifest: <path>; screenshots and logs: <paths>.
   First verify the manifest covers every route, viewport, locale, theme and state required by
   .agents/rules/frontend-visual-review.md and the diff, listing any missing coverage. Then judge
   the rendered pages against the standards and the original requirements. Be explicit and harsh:
   reject for missing coverage, visual/layout/token/contrast defects, accessibility or keyboard
   issues, responsive breakage, hardcoded copy, console errors, failed requests or requirements
   not met. Severity scale: P0 = unmet user requirement or acceptance criterion, security breach,
   data loss, unusable page or broken build; P1 = violation of a required standard or of this
   rule, missing manifest coverage, user-visible visual, accessibility or responsive defect,
   console error, failed request or wrong flow behavior; P2 = minor polish not violating a
   required standard; P3 = nit. Every acceptance-criterion finding is at least P1. PASS requires
   zero P0/P1 findings and every acceptance criterion met; any P0/P1 or unmet requirement forces
   REJECT; P2/P3 findings are non-blocking only when you explicitly say so. Return PASS or REJECT
   first, then numbered findings (P0-P3) with route/state/screenshot evidence and the standard
   violated. Do not modify any files.
   ```
5. **Keep the ledger.** Save each round's dispatch prompt and verbatim reviewer response under
   the evidence directory and record:
   ```text
   | Version fingerprint | Round | Fresh reviewer/session id | Prompt / response paths | Verdict | Blocking findings | Resolution |
   ```
   A ledger without the retained prompts and verbatim responses does not count.
6. **Handle a reject or any change.** Any `REJECT`, or any UI change that alters the fingerprint,
   invalidates that version: fix the findings, rebuild, recapture the manifest and screenshot set,
   and restart at round 1 for the new fingerprint. The author must not downgrade or close a
   finding; only a new fresh round can confirm it resolved. Do not reuse the same reviewer context
   and do not count reviews of superseded builds.
7. **Pass only at five.** The version passes only after five independent review rounds approve
   that same fingerprint with zero P0/P1 findings and all acceptance criteria met. Report the
   tally, round verdicts and any residual P2/P3 findings explicitly marked non-blocking. Then run
   the real-flow checks and the repository's full verification before reporting completion.

## Guardrails

- Never claim a visual review from source code, from one viewport, or from fewer than five
  approving fresh-reviewer rounds of the same fingerprint; a ledger without retained reviewer
  outputs does not count.
- Fresh independent subagents only; no author reasoning, self-assessment or rewritten criteria;
  the manifest and standards must be checked by the reviewer before judging.
- Do not keep screenshots, manifests, traces or logs in tracked paths; do not commit or push.
- Do not disable CSP, security headers, auth or TLS to make a page easier to inspect.
