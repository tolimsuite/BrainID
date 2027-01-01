# Structured Annotations v1

Use diagram-level annotations for supplementary background, constraints and open questions; business steps, decision conditions, endpoints and relationships still belong in the main diagram and undergo the original completeness checks. Do not demote necessary content into annotations just to shrink the canvas, and do not create ordinary large containers for annotations.

## Input

Regular generation or editing saves a file at an absolute path in the workspace and passes `--annotations_file`:

```json
{"version":1,"items":[
  {"id":"expiry_policy","text":"The strategy for disabling the business entry point after expiry is to be confirmed."},
  {"id":"worker_finish","text":"Accepted background tasks need a clear completion strategy."}
]}
```

The id uses a stable English identifier and stays the same when reordering or rewriting copy; put the full body in text, newlines allowed. At most 128 items per call, at most 20000 characters per item, and total JSON no more than 250000 bytes. Items in a regular multi-view may carry view, whose value must be an explicit, unique scene or layer name; omitting view belongs to the main diagram. Do not mix annotations between different diagrams. The first version has no annotation edges, coordinates or style fields.

```bash
node scripts/generate_contextweave.cjs --input_file "<absolute path to requirements>" --annotations_file "<absolute path to annotations>" --output_name "license_flow" --use_default_palette
node scripts/edit_contextweave.cjs --session_id "<session from machine receipt>" --annotations_file "<absolute path to annotations>" --output_name "license_flow"
```

Use the second call when only annotations changed, without appending a natural-language diagram modification request; the service reuses the saved main-diagram geometry and does not invoke the generation model or main-diagram layout. Omitting annotations means preserve; an explicit `[]` or `{"version":1,"items":[]}` means clear. Paid versions use the current payment entry point to forward the same parameter without bypassing its billing flow.

The structured JSON places the same annotations object at the diagram root. In thin HTML, place `<aside id="expiry_policy">full annotation body</aside>` directly inside main; aside cannot be nested inside business containers. To clear, use `<main ... data-annotations="empty">`. The structured model is single-diagram in the first version and does not support view. The annotations file and authoring body can be submitted together, but if annotations are defined in both places their content must match.

## Display and recovery

- HTML shows the count and a two-line summary in the lower-right corner; click to expand the full text, and long content scrolls within the panel; switching views syncs the corresponding annotations. Pages bound to a session can use "Edit annotations"; saving preserves zoom and main-diagram geometry.
- SVG / PNG append a full-text annotation area below the main diagram, extending the external canvas; main-diagram nodes and routes are preserved.
- Native PPTX / Visio use editable text. When the outer margin is insufficient, append an annotation page immediately following the main diagram, and the main diagram displays a continuation-page indicator. Default PPT containing annotations automatically chooses the native format; for explicit export use pptx-native, since legacy pptx / pptx-svg do not support editable annotations and report a compatibility error explicitly. Page download syncs the current view.
- Annotations are saved in CW versioned metadata and the structured canonical model. Import, cold recovery and re-editing retain the full text and IDs. Do not hand-edit encoded metadata.
- Historical ordinary "note" / "remark" nodes still belong to the original main diagram. Only when the source is explicitly labeled as supplementary annotations may they be manually migrated to annotations; do not auto-delete by name.

The client checks `/capabilities.annotations.versions`, and receipts and renderers confirm `annotations_version=1`. Report `ANNOTATIONS_UNSUPPORTED` when incompatible; annotation-only edits missing cached geometry report `ANNOTATION_LAYOUT_UNAVAILABLE`, requiring an explicit re-export of the original diagram to establish geometry records; do not silently re-layout or discard text. Annotation changes do not lift an existing draft or quality status.

The script JSON remains for Agent parsing and recovery. Provide the user only with real artifact entry points, delivery status and a brief explanation, following the natural-language delivery rules in SKILL.md.
