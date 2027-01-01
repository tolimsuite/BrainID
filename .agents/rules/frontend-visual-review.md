# Frontend Visual Review Rules

These rules apply to every frontend change: files under `web/apps/**`, UI code in
`web/packages/**`, styles, themes, layout, assets, and backend-rendered HTML pages (login,
consent, logout, error and popup completion pages).

## Version Fingerprint and Evidence

- Before round 1, fix the version fingerprint with this canonical recipe: `git rev-parse HEAD`,
  plus the SHA-256 of the full working-tree state (`git diff HEAD` including every untracked
  file, not filtered to UI files), plus the SHA-256 of the served production build output
  (`dist`). Record the exact commands and both digests in the temporary evidence directory
  (`mktemp -d`; never tracked paths). Any change to any component — source or build — invalidates
  the fingerprint, creates a new version and resets the review count to zero.
- Build a capture manifest derived from the full diff: one row per route × viewport (desktop and
  narrow/mobile, with exact dimensions) × locale (`zh-CN`, `en-US`) × theme (light, and dark when
  supported) × state -> absolute screenshot/log path, or `N/A` with the reason and how each state
  was induced. Use neutral filenames and descriptions; never encode author conclusions.

## Look at the Rendered Page

- Source code is not evidence of how a page looks. Run the application (and the API/proxy when
  the page needs it), open every affected route in a real browser (the browser tools or
  Playwright) and take screenshots yourself before asking for completion.
- Required matrix: desktop and a narrow/mobile viewport; both `zh-CN` and `en-US`; light and dark
  themes when the page supports both; empty, loading, success, validation error, server error,
  disabled, hover, focus, open modal/popover/popup and long-text states where relevant; the full
  page and the focused component or region. Also save the browser console messages and failed
  network requests for each route.
- Check what the user would notice: layout and alignment, spacing, typography, hierarchy,
  contrast, overflow and truncation, empty and loading states, keyboard focus, i18n strings,
  console errors and failed network requests.
- Save screenshots, console logs and the manifest as temporary evidence; never commit them.

## Severity Scale

- `P0`: unmet user requirement or acceptance criterion, security breach, data loss, unusable page
  or broken build.
- `P1`: violation of a required standard or of this rule, missing manifest coverage, user-visible
  visual, accessibility or responsive defect, console error, failed request or wrong flow
  behavior.
- `P2`: minor polish that does not violate a required standard.
- `P3`: nit.

PASS requires zero P0/P1 findings and every acceptance criterion met; every listed REJECT ground
and acceptance-criterion finding is at least P1.

## Independent Review, Five Times

- Hand each version to independent subagents that start with no prior conversation context (a
  fresh subagent, never a fork of the author's chat). Give the reviewer only: the version
  fingerprint, the original user request and acceptance criteria verbatim (and the spec/OpenSpec
  path when one exists; the author must not rewrite, weaken or omit criteria), the full diff and
  commit range, the manifest path, screenshot and log paths, and the standards
  (`.agents/rules/frontend-visual-review.md`, `.agents/rules/frontend-ui.md`, `AGENTS.md` and the
  design principles and anti-patterns in `.agents/skills/tolim-frontend-design-pro/SKILL.md`). Do
  not include the author's reasoning, fix summaries or self-assessment.
- The reviewer must first verify the manifest covers every route, viewport, locale, theme and
  state required by this rule and the diff, then judge the rendered pages against the standards.
  Be critical and reject freely: missing coverage, visual or layout defects,
  typography/spacing/token/contrast violations, accessibility or keyboard issues, responsive
  breakage, hardcoded copy, console errors, failed requests, or deviation from the original
  requirements are all grounds for `REJECT`.
- Verdict contract: `PASS` requires zero P0/P1 findings and every acceptance criterion met. Any
  P0/P1 finding or unmet requirement forces `REJECT`. P2/P3 findings are non-blocking only when
  the reviewer explicitly labels them non-blocking; the author may not downgrade or close them
  unilaterally.
- Five reviews are the minimum, not a formality. A version may pass only after five independent
  review rounds have approved that same version fingerprint. Any `REJECT`, or any UI change that
  alters the fingerprint, invalidates the version: fix the findings, rebuild, recapture the
  manifest and restart at round 1 for the new fingerprint. A review of a superseded build does
  not count. Do not collapse five reviewers into one round; each round is its own fresh review.
- Keep the ledger: version fingerprint, round, fresh reviewer/session identifier, dispatch prompt
  path, verbatim response path, verdict, findings and resolution. A ledger without the retained
  prompts and verbatim reviewer outputs does not count.
- Only the final passing version is reported as done, with the review tally and residual
  non-blocking findings.

## Tools

- Use the `tolim-frontend-visual-review` skill for the orchestration (fingerprint, manifest,
  fresh reviewer prompts and five-round ledger). Use
  `.agents/skills/tolim-real-flow-testing/references/runbook.md` to start the real stack,
  `tolim-frontend-design-pro` for design-quality criteria and `.agents/rules/real-flow-testing.md`
  for exercising real interactions.
