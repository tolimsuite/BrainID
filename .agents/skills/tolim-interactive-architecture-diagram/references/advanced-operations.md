# Advanced Operations

Read this page only when the task involves an existing diagram, a ready-made CW file, export, or link injection.

## Modify a structured diagram

If the previous call returned `saved_authoring_file`, first read that canonical JSON, preserve the IDs and template version, modify it, and submit it through `--authoring_file`; do not expand D2/CW. When the file is lost, recover it with `export_contextweave_code.cjs --session_id "<id>" --format authoring --path "<absolute workspace directory>"`. See [Structured Authoring and Editing](authoring.md) for the full flow. Paid variants use their own invocation entry point.

## Modify a regular diagram

Take the `session_id` from the JSON returned by the previous turn and reuse it. Put the full current CW into the `# CW` code block of the request file; do not just write "modify based on the previous diagram".

If this task previously only authorized regular generation, then before modifying, follow [External Data Transmission and Consent](external-data-consent.md) to explain that the full `initial_cw_code` will be sent and obtain confirmation once; do not ask again if that category is already covered.

Use `edit_contextweave.cjs` to submit the modification intent by `session_id`. The client itself is stateless, so the previous diagram context must be explicitly provided with the request.

## Import an existing CW

When the user explicitly provides a `.cw` file and asks to import it, call directly:

Before the first network access, follow [External Data Transmission and Consent](external-data-consent.md) to briefly explain that the full `cw_code` and source path will be sent, and obtain authorization once.

```bash
node scripts/import_contextweave_code.cjs --path "<absolute file path>"
```

In this scenario, regenerating a structured intent file is forbidden, and calling `generate_contextweave.cjs` is also forbidden.

## Export or recover CW

When the user asks to export or recover the CW code for a `session_id`, you must call:

If this task has not yet obtained network authorization, first follow [External Data Transmission and Consent](external-data-consent.md) to briefly explain that `session_id` will be sent to recover the cloud CW; do not ask again when the current task already has authorization.

```bash
node scripts/export_contextweave_code.cjs --session_id "<session_id>"
```

Do not paste CW code in the conversation in place of an actual export.

## Export diagram artifacts

When the user asks to export a diagram artifact for an existing session, call:

If this task has not yet obtained network authorization, first follow [External Data Transmission and Consent](external-data-consent.md) to briefly explain that `session_id` and the target `format` will be sent; do not ask again when the current task already has authorization.

```bash
node scripts/export_session_asset.cjs \
  --session_id "<session_id>" \
  --format "<format>" \
  --output_name "<semantic English name>" \
  --output_dir "<output directory>"
```

Choose the format based on the user's editing goal. When the user only says "export PPTX" without specifying an implementation form, use `pptx`; when the user only says "export Visio/VSDX", use `vsdx`. The script deterministically maps these two defaults to the corresponding native Office exports:

| User goal | `format` | Result characteristics |
|---|---|---|
| Use in browsers, documents or as an image | `svg` | General-purpose vector graphic |
| Default Visio export | `vsdx` | Maps by default to native 2D shapes and 1D connectors glued at both ends |
| Explicitly request native Visio | `vsdx-native` | Equivalent to `vsdx`; preserves the current diagram's routing geometry and supports native editing |
| Default PowerPoint export | `pptx` | Maps by default to native shapes and native connectors |
| Explicitly request native PowerPoint | `pptx-native` | Equivalent to `pptx`; native shapes and native connectors |
| Preserve SVG high-fidelity appearance in PowerPoint | `pptx-svg` | SVG embedded as vector media |
| Must use the legacy PowerPoint export pipeline | `pptx-legacy` | Maps to the backend legacy `pptx` format, for compatibility only |

Default native PPTX and VSDX exports support connectors continuing to snap after nodes are moved, but complex styles may degrade. Select `pptx-svg` only when the user values PowerPoint visual fidelity more and explicitly accepts non-native connectors; select `pptx-legacy` only when compatibility with the legacy pipeline is explicitly required. Do not describe "converting an ordinary SVG into shapes" as native connectors, and do not describe renaming a PPTX file extension as a Visio export.

## Add file links to nodes or edges

Drawing and link setup must be completed in two steps:

1. Call `generate_contextweave.cjs` to generate the structure; ignore link requirements in the first request.
2. After obtaining the `session_id`, call `edit_contextweave.cjs` to inject links in batch.

If the first authorization already includes link injection, do not ask again between the two steps. Otherwise, before the second step, add an explanation that the full `initial_cw_code` and absolute `base_path` will be sent and obtain confirmation once; do not echo the path value back. If the user does not agree, stop link injection but keep the diagram generated in the first step without links.

The second step's `# Request` uses the following JSON instruction:

```json
{
  "base_path": "<absolute current workspace path>",
  "links": [
    { "targets": ["Module A"], "link": "./src/module.py#L10-L25" },
    { "targets": ["Edge from Module A to Module B"], "link": "./src/api_handler.py" }
  ]
}
```

- `base_path` is required.
- File paths do not carry a `file:///` prefix.
- When pointing to code lines, use `#L<start>-L<end>`.

## Script capability index

| Script | Purpose |
|---|---|
| `generate_contextweave.cjs` | Generate a new diagram from `input_file` |
| `edit_contextweave.cjs` | Modify an existing diagram by `session_id` or inject links |
| `import_contextweave_code.cjs` | Import an existing `.cw` |
| `export_contextweave_code.cjs` | Export or recover CW from a session |
| `export_session_asset.cjs` | Export SVG, native editable VSDX, default native connectable PPTX, SVG high-fidelity PPTX, or legacy compatible PPTX |
| `recompile_contextweave.cjs` | Poll expert processing results; see [Error Recovery](error-recovery.md) |
| `request_quota_code.cjs` | Send a free quota verification code; use only on related errors |
| `redeem_quota_code.cjs` | Redeem a free quota; use only on related errors |
| `submit_feedback.cjs` | Submit failure analysis and user feedback |

To split multiple views, read [Multi-view and Scenarios](multi-view-scenarios.md).


## Request records and result recovery

Before sending a generation request, save `.cw_skill/requests/<request number>.receipt.json`; success, draft and failure all write back to the original response. On network errors the status is unconfirmed; do not infer that it failed or that no quota was consumed. Query the original request first instead of generating again directly:

```bash
node scripts/query_request.cjs --record "/absolute/path/request-number.receipt.json" --output_dir "/absolute/path/output-directory"
node scripts/query_request.cjs --list
node scripts/query_request.cjs --request_id "original-request-id" --output_dir "/absolute/path/output-directory"
```

Queries use the quota Key in the existing environment variables; the public experience must preserve the random query credential in the original receipt file. Do not write the Key into commands, receipts or feedback. The query itself does not consume quota; when results are available, CW and files are recovered; while it is still running, keep waiting; only after no usable result is available and the quota has been refunded may a new request be initiated. When a diagram exists but has not passed full verification, deliver a draft and explain the warnings. When addressing the user, provide the files (if any), how this attempt's quota was handled, and the record location; do not merely relay error codes.

Users can also open https://pptx.chenxitech.site/requests/view and enter the email quota Key to view records once they are live. Session state is still hosted by the backend; local files only store request receipts. Old requests without complete receipts are not claimed to have been automatically backfilled.
