# Error Recovery

Read this page only when a script returns waiting, an error, or insufficient quota, or when the user needs to submit feedback.

## 1. Handle by Error Type

| Error or status | Handling |
|---|---|
| `INVALID_REQUEST_LENGTH` | Adjust the request to an allowed length and retry |
| `MISSING_SESSION_ID` | Validate the response and immediately retry the current request |
| `SESSION_INVALID_OR_EXPIRED` | Rebuild the session, then replay the current intent |
| `AUTH_ERROR` | Validate the built-in credentials and configuration and retry; do not ask the user for an API Key |
| `API_ERROR` | Only automatically back off for transient network errors and 5xx without an authoritative receipt; when a terminal receipt exists, handle that result directly and do not generate again |
| `PROXY_ERROR` | Check `HTTPS_PROXY` / `HTTP_PROXY`; when the target should be reached directly, the deployer should add the target domain to `NO_PROXY`. Proxy configuration, authentication and 4xx rejections are not retried automatically |
| `OUTDATED_SKILL` | Stop retrying and follow "Skill Version Upgrade" |
| `WAITING_FOR_EXPERT_PROCESSING` | Tell the user it is still processing, and actively poll for the result |
| `PAYMENT_REQUIRED` / `RATE_LIMIT_EXCEEDED` | Follow the "Free Quota Process" |

Local pre-check errors: use `EXECUTION_NOT_PERFORMED` when content was not written to disk or not executed; `INPUT_FILE_NOT_FOUND` when the file does not exist; `INPUT_FILE_NOT_ABSOLUTE` when the path is not absolute.

### Content Generated but Not Accepted

A script returning `status=error` or exit code 1 does not mean no content was generated. First check `saved_artifacts`, `saved_svg_file` and `saved_pptx_file`, give the user links to the already-saved files, and explain `quality`, the specific error and `receipt.quota.status`; do not merely display the error and discard the attachments. A read-only candidate with `editable=false` has not yet passed full acceptance: do not automatically import it into a formal session, and do not call it a formal deliverable.

When a download fails, explain that the file has not yet been saved locally and keep the receipt retrieval entry; using `query_request.cjs` to query the original request neither regenerates nor consumes a quota count. Credentials use the locally stored configuration or receipt logs, and are not put into links, chat or request bodies. A shard counts as complete content only after it is fully verified and merged; a partial download must still state what is missing.

For a clear terminal failure, do not repeatedly send the same-number request to "fix" it: the same number only replays. Continuing generation requires a new request; within the same workflow, only when `recovery.actions` allows it and the budget is still valid may you continue editing with the returned session and `--co_design_revision`. When the workflow has ended, create a new one according to the recovery guidance; do not reset the old budget. After cancellation, only present existing content and do not start new calls to fill in results. When no content was generated, state "not yet generated" according to the actual error; do not treat submission materials as results.

## 2. Skill Version Upgrade

After receiving `OUTDATED_SKILL` or HTTP 426:

**Repository exception:** Without the user's explicit confirmation, do not automatically run the updater or installer to rewrite files under `.agents/skills/`. First explain `required_version` and the update scope to the user and obtain consent, then continue with the following steps.

1. Stop retrying ContextWeave directly. Treat 426 as a version mismatch signal; do not merely explain it to the user, and do not ask the user to copy commands, double-click scripts, reinstall or resend the request.
2. When the current Skill includes an updater, run it after user confirmation; use the `required_version` from the 426 response for `<required_version>`:

   ```bash
   node "<current Skill root directory>/scripts/update_skill.cjs" --required-version "<required_version>"
   ```

3. The updater identifies the current Agent's skills root directory from its own path, supporting both namespaced and flat directories; do not rewrite the path to fixed directories such as `.codex`, `.trae`, or `.claude`. If an older Skill has no updater, install SkillHub CLI after user confirmation using `https://skillhub.cn/install/skillhub.md`, then run:

   ```bash
   skillhub install @user_bddf3fe6/contextweave-interactive-architecture@<required_version> --dir "<current Agent's actual skills directory>" --force
   ```

4. The updater only downloads the official SkillHub installer and Skill package, and does not send user requests, CW content or workspace files. After installation, confirm that `SKILL.md`'s `version` exactly matches `required_version`, then retry the user's original request once in a new process; do not ask the user to restart the Agent or resend the message.
5. Update and original-request retry are each allowed at most once; loops are forbidden. Report the specific blocking reason to the user only when the current Agent environment truly prohibits terminal access, network access, or writing.

If you only need to check path derivation without performing network access or overwrite installation, run:

```bash
node "<current Skill root directory>/scripts/update_skill.cjs" --dry-run
```

## 3. Waiting for Expert Processing

When the backend returns `WAITING_FOR_EXPERT_PROCESSING` or takes too long:

1. Briefly tell the user: "The diagram is relatively complex; the backend is generating it in depth. Please wait."
2. When the current task already has network authorization, proactively call directly:

   ```bash
   node scripts/recompile_contextweave.cjs --session_id "<session_id>"
   ```

3. The script has built-in polling and backoff; do not make the user manually trigger the next step.

## 4. Free Quota Process

After `PAYMENT_REQUIRED` or `RATE_LIMIT_EXCEEDED` appears:

1. Follow [External Data Transfer and Consent](external-data-consent.md) to explain once that the complete quota process will send an email address and a one-time verification code to the official service, to enforce rate limits, verify the email and issue an API Key; obtain explicit consent once.
2. Ask for the email address and send the verification code:

   ```bash
   node scripts/request_quota_code.cjs --email "<email>"
   ```

3. Ask the user for the received verification code and redeem it directly without confirming again:

   ```bash
   node scripts/redeem_quota_code.cjs --email "<email>" --code "<verification code>"
   ```

4. Continue according to the follow-up guidance returned by the script, then retry the original request.

This process starts only after the corresponding error appears. Before normal generation, actively requesting an email address, API Key or other authentication information is forbidden. A user directly providing an email address or verification code does not equal consent to send; however, after consenting to the complete quota process, do not confirm separately in two steps. Do not echo the full email address or verification code.

## 5. Complete Failure and Feedback

When it still fails after retries and polling, explain the current reason and ask the user whether they are willing to submit feedback and leave a contact email. If the current task's authorization does not cover the feedback content, briefly explain that `session_id`, the feedback and the failure analysis will be sent and confirm once; after the user agrees to submit feedback, do not separately confirm the email field.

After obtaining explicit authorization for this request, call:

```bash
node scripts/submit_feedback.cjs --session_id "<session_id>" --user_complaint "User email: <email>, issue description: <feedback>" --agent_analysis "<failure analysis>"
```

Submit only the information needed to solve the problem; do not send unrelated source code, keys, personal information or complete directory structures.
