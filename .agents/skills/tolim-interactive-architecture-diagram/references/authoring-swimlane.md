# Sequential Swimlane

Suitable for multiple roles handing off tasks in one definite sequence, possibly across multiple phases. Prefer JSON; no need for the model to compute time slots, connector paths or blank placeholders.

```json
{
  "kind":"swimlane",
  "title":"Order Handoff",
  "lanes":[{"id":"wms","label":"WMS","kind":"system"},{"id":"operator","label":"Operator","kind":"person"}],
  "phases":[{"label":"Dispatch and Confirmation","steps":[{"lane":"wms","text":"Dispatch task","next_label":"Task order"},{"lane":"operator","text":"Confirm receipt","next_kind":"reply"},{"lane":"wms","text":"Record confirmation result"}]}]
}
```

- `lanes` are ordered as the swimlanes in the picture, 2–10; `id` is unique and must match `[A-Za-z][A-Za-z0-9_]{0,31}`, referenced by an action's `lane`.
- `phases` are ordered by phase, 1–12; each phase's `steps` are ordered by execution order, 2–120 steps in the whole diagram.
- `next_label` and `next_kind` describe the handoff from that action to the next action; `next_kind` is `flow` (default) or `reply`. The last step omits successor fields.
- `orientation` is optional: `vertical` (default) or `horizontal`; all other width/height, wrapping and routing are determined by the template.
- Branches, concurrency, loops and multiple independent paths are not suited to this version. Preserve complete business requirements and use general; do not force them into a single path.
- The canonical model wraps it as fields `kind: "swimlane"`, `template`, `template_version`, `spec`, etc., and fills in IDs; subsequently edit `spec` in the canonical model directly, preserving existing IDs.
