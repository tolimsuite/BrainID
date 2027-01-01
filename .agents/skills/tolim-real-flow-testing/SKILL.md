---
name: tolim-real-flow-testing
description: "After a change, run the application for real and exercise the main flow end to end: open the page, click buttons, submit and validate forms, navigate back, check routing and verify real API/protocol side effects with captured evidence. Unit tests alone never count as done. Use for every behavior change or when the user says 'run the main flow', 'real test', '跑通主流程', 'click through', or 'e2e'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/; browser automation or Playwright and the local stack for UI flows.
metadata:
  author: tolim
  version: "1.0.0"
---

Prove the changed behavior through the real application entry point, real interactions and real
dependencies — not only through unit tests.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. Read
`.agents/rules/real-flow-testing.md`, `.agents/rules/testing.md`, the
`tolim-verification-before-completion` skill, and the rules for the area you change. Never disable
CSRF, TLS verification or authorization checks to make a flow pass.

## Steps

1. **Define the flow.** List the changed entry points and write the main flow as concrete steps:
   entry URL or command → action → expected visible or observable result → failure case. Record
   the acceptance criteria, seed data or account, and the exact commands that start the stack.
2. **Start the real stack.** Use the concrete runbook in
   `references/runbook.md` (container path matches the CI e2e layout and is recommended for full
   OIDC/CSRF/session flows; source path covers backend/SDK and page-level work). Wait for
   readiness; use the documented account and seed data. If the stack cannot start, stop and
   report that instead of substituting fakes.
3. **Exercise the flow for real.**
   - UI: open the page in a real browser, confirm it renders without console errors or failed
     requests, click the actual button/link, fill and submit the form, verify both valid and
     invalid submissions for visible feedback and correct requests, navigate forward and back and
     check routing/guards/URL state, reload and verify session/cookies/persisted state. Use real
     clicks and file uploads through browser automation (browser MCP tools or Playwright).
   - Services and protocols: drive the real HTTP endpoints with cookies, CSRF tokens, redirects and
     headers; complete callbacks; verify response bodies, status codes, database rows, Redis keys,
     RabbitMQ messages, audit events and logout notifications. Cover one happy path and at least
     one realistic failure path through the same entry point.
4. **Capture evidence.** Save commands/URLs, account and seed used, screenshots, console and
   network logs, server logs, response snippets and stored-row checks under a temporary directory
   (or ignored E2E report paths) — never in tracked files. Redact secrets and tokens.
5. **Make failures blocking.** On any failed step, fix the cause and re-run the flow from the
   start; after the final fix, re-run the whole flow again. For HTTP/protocol checks, the auth
   contract test is `BRAINID_HTTP_SMOKE=1 cargo test -p brainid-auth --test http_contract` with
   the datasource environment set. If the main flow has no automated coverage, add or extend a flow
   test (`web/e2e` / `scripts/e2e-*.mjs` / protocol contract tests) instead of relying only on
   manual clicks.
6. **Finish with full verification.** Run the repository's documented full verification commands
   for every affected area (`bash scripts/verify-all.sh`, web checks from `web/`,
   `bash platform/verify.sh` for SDKs). Report the exact commands, what you clicked/called, the
   observed result and any flow that could not be run and why. Do not report done before these
   pass, unless the user explicitly waives testing. A main flow that cannot be run blocks
   completion: report the task as incomplete with the reason and the missing capability unless
   the user explicitly waives the flow, and record the waiver and what remains unverified.

## Evidence checklist

```text
Flow: <name and requirement>
Entry: <URL/command>  Account/seed: <...>  Stack: <commands and readiness>
Steps: <action → observed result> (happy path and failure path)
Evidence: <screenshot / trace / log / response / DB check paths>
Re-run after fix: <result>  Full verification: <commands and results>
```

## Guardrails

- Unit tests, route tests and a compiling build are not completion on their own.
- Re-run the real flow after every fix, not only once before handoff.
- Do not use in-memory substitutes for production boundaries, do not bypass security controls, and
  do not claim a flow passed if it was skipped or failed.
