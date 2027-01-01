# Structured Authoring v1

Use only when swimlanes, hierarchical cards or shared-track matrices can fully preserve the user's content and relationships. The Skill writes the business structure; the backend validates, computes layout and compiles D2; this generation and structured editing path does not invoke the backend model.

## Input and selection

- For new sequential swimlanes, read [Swimlane Protocol](authoring-swimlane.md); default is JSON.
- For new partitions or nested cards, read [Card Protocol](authoring-cards.md); default is thin HTML.
- When columns need shared row boundaries or span multiple rows, read [Matrix Protocol](authoring-matrix.md); default is thin HTML.
- Existing usable JSON can be reused directly. JSON and thin HTML are two authoring syntaxes for the same model; submit only one per call; do not make the model generate the other copy.
- When key relationships, branches, concurrency, loops or layout requirements cannot be preserved, use the regular request flow and pass `--diagram_type general`; do not delete content to fit a template.
- v1 does not support local `accent_targets`; when the user explicitly requests local highlighting, use general. The overall primary color can still be passed via `--base_palette`.

## Create and modify

Save `.cw_skill/requests/<name>.json` or `.html` in the workspace and pass an absolute path:

Keep the current directory as the user workspace when running, and invoke scripts within the Skill by their absolute paths; `scripts/...` below refers to the script location in the Skill. Do not switch to the Skill directory to run scripts, otherwise the input file will be judged as outside the workspace.

```bash
node scripts/generate_contextweave.cjs --authoring_file "<absolute path>" --output_name "<name>" --output_dir "docs/diagrams"
```

No `# Request`, `# CW`, D2 or extra long natural language is needed. Do not simultaneously pass `--input_file`, `--user_request`, `--outline_file`, `--enable_plan`, `--input_sequence`, `--diagram_style`, `--morphology`, `--diagram_type`, `--accent_targets` or multi-candidate parameters.

The client first queries `/capabilities`, then submits the versioned `authoring`; on unsupported protocol, field validation failure or rendering failure, it reports an explicit error, does not silently fall back to generation, and does not enter the expert queue. Fix the structure according to the field or node location in the error and retry.

On success it returns `saved_authoring_file`, pointing to `<name>.authoring.json` with stable IDs filled in by the backend. Subsequent edits should preferentially read this file, preserving existing entity and row IDs and the template version; new entities may omit IDs. Do not renumber when only changing content or order. Do not read expanded CW to edit a structured diagram.

```bash
node scripts/edit_contextweave.cjs --session_id "<previous return value>" --authoring_file "<absolute path to modified canonical JSON>" --output_name "<name>" --output_dir "docs/diagrams"
```

When the file is lost, recover the business model:

```bash
node scripts/export_contextweave_code.cjs --session_id "<session_id>" --format authoring --path "<absolute directory in workspace>"
```

The script saves expanded CW in a file instead of printing it into the model context; the PPTX variant saves only the business model and PPTX, keeping its export scope. The backend updates the session only after rendering succeeds; on failure the old diagram is preserved.

External data transmission follows this task's existing authorization and the current variant's invocation entry point. Paid versions still forward `--authoring_file` through `contextweave_paid.mjs probe`, also passing `--session_id` when editing, preserving the original payment flow. The script preserves the actual input path and the saved_authoring_file machine field; finally explain the status to the user in natural language and provide artifact links, not reciting machine JSON.


Diagram-level annotations are input via root annotations or aside under main; see [Structured Annotations](annotations.md) for the full protocol. Omitting preserves, an explicit empty list clears; annotations do not enter main-diagram layout or relationship validation.
