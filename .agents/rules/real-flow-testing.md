# Real Flow Testing Rules

These rules apply to every behavior change across the Rust services, web frontends and SDKs.
They supplement `.agents/rules/testing.md`; unit and integration tests remain required.

## Unit Tests Are Not Completion

- Green unit tests, route tests and a compiling build are necessary but not proof that the feature
  works. After the change, start the real stack and exercise the main flow with real input before
  reporting the task done.
- Do not hand off immediately after writing code or fixing a unit test. Re-run the flow after
  every fix, not once at the start.

## What the Main Flow Run Must Cover

- UI and app flows: open the page and confirm it renders without console errors or failed
  requests; click the real button or link; submit the form and verify both a valid and an invalid
  submission get the right response and visible feedback; navigate forward and back and confirm
  routing, guards and URL state hold; reload and confirm persisted state, cookies and session
  behavior. Use browser automation for real clicks and file uploads where the flow needs them.
- Service and protocol flows: drive the real HTTP endpoints (including cookies, CSRF tokens,
  redirects and headers), callbacks, database/Redis/RabbitMQ side effects and migrations against
  the running stack; verify the resulting response, persistence and audit/notification records.
- Always cover one happy path through the changed feature and at least one realistic failure
  path (validation error, denied permission, expired or duplicate input) through the same entry
  point.

## Evidence and Automation

- Save the evidence: command or URL, seed or account used, screenshots, browser console and
  network traces, server logs, and the observed responses or stored rows. Keep it in temporary
  paths or the ignored E2E report folders; do not commit artifacts.
- Use existing flows first: `web/e2e` (`bun run test:e2e`), `scripts/e2e-*.mjs` and the auth
  HTTP contract test (`BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract`
  with the datasource environment set). If the changed main flow is not covered, add or extend a
  real flow test that exercises it; follow `.agents/rules/testing.md` and never disable CSRF, TLS
  verification or authorization checks to make the flow pass.
- A failing flow is blocking: fix the cause, then re-run the flow plus the repository's documented
  full verification commands. Report the exact commands, what you clicked or called, the observed
  result, and any flow that could not be run and why. Never claim a flow passed without running it.
- A main flow that cannot be run blocks completion. Report the task as incomplete with the reason
  and the missing capability, unless the user explicitly waives the flow; record the waiver and
  what remains unverified in the final report.

Use the `tolim-real-flow-testing` skill and its concrete stack runbook
(`.agents/skills/tolim-real-flow-testing/references/runbook.md`) for the start commands, accounts
and evidence format.
