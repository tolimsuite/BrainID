# Composition Skeleton Planning

## Joint Generation v2 (Requires Backend Capability Declaration)

When the backend `/capabilities.co_design` declares both `versions` including `2` and `execution: "joint"`, prefer v2 to hand off the complete original text, macro suggestions and rules. The client automatically queries before submission; when capability is missing it returns `CO_DESIGN_UNSUPPORTED` and does not automatically downgrade to v1. v1's empty cross-region relationship ledger is still the whitelist, and cannot be directly replaced by v2's "not yet expanded".

v2 does not require the user side to enumerate all leaves or connections. The backend jointly subdivides content, establishes relationships and arranges the entire D2 in one main creation; repairs look at the diagnostics and actual rendering of the same candidate. Ordinary natural-language requests, compatibility `enable_plan` and external macro contracts enter the same execution flow. Full structure compilation for strict authoring still uses `--authoring_file`; this version does not support mixed fixed authoring fragments.

```json
{
  "outline_intent_version": 2,
  "source": "The application domain contains the customer portal, and the service domain contains the order service. The customer portal calls the order service. The two domains are arranged from left to right.",
  "focus": "Clearly see the responsibilities of the two domains and the call direction",
  "regions": [
    {"id":"app","label":"Application Domain","source_quote":"The application domain contains the customer portal","suggestions":{"grid_columns":2},"open":["layout","granularity","grouping","routing","style"]},
    {"id":"service","label":"Service Domain","source_quote":"the service domain contains the order service","open":["layout","granularity","grouping","routing","style"]}
  ],
  "relationships":"required",
  "requirements":[
    {"id":"call","kind":"edge","target":"Customer Portal","related":"Order Service","origin":"source","strength":"hard","source_quote":"The customer portal calls the order service"},
    {"id":"order","kind":"relative_position","target":"Application Domain","related":"Service Domain","value":"left","origin":"user","strength":"hard","source_quote":"The two domains are arranged from left to right"}
  ],
  "budget":{"model_repairs":2,"handoffs":1,"layout_candidates":4,"max_tokens":64000,"seconds":600},
  "target_width":1600,"target_height":900,"min_font_size":10
}
```

- Save it as JSON in the workspace and pass the absolute path through `--outline_file`. `source` keeps the complete requirements material, and `source_quote` must match that original text; an ordinary `user_request` may supplement the edit instruction for this turn. The client will not replace the complete original text with a shorter summary.
- `hard` is only for explicit user requirements or facts in the original text; the Agent's own choices use `origin: "agent", strength: "soft"` or region `suggestions`. Changing a suggestion requires adjustment reasons. `open` indicates dimensions that may be decided; it does not authorize deleting content. Fixed dimensions for the first generation are expressed as hard rules; narrowing `open` requires existing accepted regions and bindings, and the backend explicitly rejects it when a baseline is missing.
- Relationship states: `unexpanded` allows continuing to identify relationships according to the original text; `required` is the minimum coverage; `forbidden` prohibits physical connections. All physical edges must have evidence, required directions cannot be reversed, and labels cannot substitute for required lines.
- Currently checkable: `content`, `parent`, `edge`, `forbid_edge`, `highlight`, `grid_columns`, `grid_rows`, `direction`, `shared_boundary`, `relative_position`, `track_span`. `parent/edge/forbid_edge` use `related` to express the other end; the shared boundary `value` is `left/right/top/bottom`, and positions are `left/right/above/below/same_row/same_column`. For `track_span`, `target` is the partition, `related` is the shared track container, and `value` is an inclusive `"1:3"`; extract only spans explicit in the original text. The backend measures the partition boundaries at each place on the same track and the track order; it does not require equal-height tracks, and this is not mixed authoring compilation. Use it only when `hard_dimensions` declared by the capability includes `track_span`.
- `co_design.status: needs_revision` means it did not pass; keep the candidate for revision, do not claim a finished diagram and do not enter the expert queue. Revisions carry the returned `--co_design_revision` and may only change one's own soft suggestions; hard rules and used budget are retained; old versions and over-budget requests are rejected. Accepted diagrams can use `--session_id`, the current revision and natural-language editing; `--co_design_edit_paths '["actual path"]'` limits the edit scope.
- `--co_design_upstream_usage '{"total_tokens":1234,"elapsed_seconds":10}'` only fills in the real usage reported by the platform for this user-side call, and incremental usage when continuing; omit it when no usage is available, and the backend records it as unreported; do not write estimates as actual consumption. Model failures and retries also count in the experiment record.
- Passing geometry does not mean passing business or visual acceptance. `not_run` in the check results must be listed separately, and verify the complete content, reading order, text, boundaries and routes of the final SVG. Failure, cancellation or timeout will not overwrite accepted source code with a candidate.

Measured paired example: [original text, macro handoff, complete D2 and soft adjustment reasons](co-design-examples/soft-grid.md).

### Versioned Regional Visual Scheme

When the backend `co_design.presentation_presets` declares support, `red-gold-compact-v1` or `blue-compact-v1` can be selected through the existing `--base_palette`. Add optional `style_role` to the existing macro `regions`: `frame` (title/sidebar), `foundation` (foundation), `planning` (planning), `business` (business). For example `{"id":"services","label":"Business Services","source_quote":"Business Services","style_role":"business"}`. There is no need to assign colors leaf by leaf; regions actually bound inherit to visible child items, nested regions take the nearest role, and explicit hard highlights take precedence. Unknown roles, missing schemes or unsupported backends will error, and must not silently degrade.

The visual scheme is saved in the session by the program; subsequent revisions inherit it without adding a model call. The compact scheme uses 18 px fonts, straight borders and no shadows, and limits extra vertical whitespace in leaf cells in the existing real rendering checks; the model still handles real content, layout and relationships. Structural misalignment goes through the original feedback; passing structure cannot rely on colors. When shared boundaries and precise cross-row alignment are needed, prefer authoring `shared-tracks` according to actual content, paired with a theme of the same name and matrix `style_role`, rather than fixing to seven central columns. For the CRRC-style structure see the [shared-track example](enterprise-central-example.md), and adjust columns and partitions to actual content. Joint generation themes themselves do not guarantee matrix boundary alignment.

## v1 Compatibility Planning

Read this reference when the content suits a skeleton and you are preparing a recommendation, or when you need to implement a user selection / layout authorization. Reading and proposing schemes does not require the user to name a skeleton first; actual OutlineIntent generation follows the selection process under "Composition skeleton" in `SKILL.md`. OutlineIntent is a top-level intent constraint, not a complete node diagram, nor a planner that lets the Skill guess business relationships.

## How Schemes Map

- `layered`: use layered presentation. Usually use `guided`; use `locked` only when the complete rows and columns are specified by the user or accepted with a specific recommendation.
- `three_lane`: use three lanes, or a central main chain with fixed left and right side tracks. Use `locked` for fixed side tracks; the three lanes must occupy columns 1, 2 and 3 respectively and share the same row span.
- `stage_grid`: use a multi-row stage grid. Use `locked` when the user specifies or accepts an explicit complete row-and-column arrangement such as 2×2; use `guided` when only a compact staged layout is requested or the Agent is authorized to arrange freely.

Do not create an OutlineIntent for ordinary container grouping, ordinary single-axis flows, or merely when "the content is complex, there are many nodes, and the text is long". `guided` preserves partition identity and order and allows the backend compact adjustments; `locked` fixes the complete top-level Grid. The row-by-row reading order must preserve the stage order and branches in the original text, and business flows must not be invented to fill the grid.

## Recommendation Example

When the original text has four stages — prepare, execute, verify and roll back — each with comparable inputs and results, you can say:

> Each of these four stages has inputs and results; arranging them in two rows and two columns makes stage-by-stage comparison easier; the main flow and rollback branches still connect as in the original text. You can adopt this arrangement, or keep the ordinary flow layout.

When the user accepts the two-row two-column arrangement, use `stage_grid + locked` without confirming rows and columns again; when they only agree to a compact staged layout, use `guided`. If the user has already authorized the layout decision, explain the reason for choosing the stage grid and adopt `guided` directly. If there are only four consecutive actions with no partition reading benefit, generate an ordinary flow directly.

## v1 Minimal Contract

Save the JSON inside the workspace, for example `.cw_skill/requests/outline_<timestamp>.json`, then pass its absolute path to the generation command through `--outline_file`.

```json
{
  "outline_intent_version": 1,
  "focus": "One sentence stating the key point the reader must see",
  "layout_policy": {
    "preset": "layered",
    "grid_mode": "guided"
  },
  "edge_policy": {
    "mode": "sparse_semantic",
    "focus": ["main_backbone", "explicit_dependencies"],
    "preferred_range": [2, 5],
    "inferred_scope": "local_only"
  },
  "content": [
    {
      "item_name": "application",
      "label": "Application Layer",
      "type": "grid",
      "grid-rows": "[1]",
      "grid-columns": "[1]",
      "content_generation_prompt": "Only fill in the application layer content explicitly listed in the user's original text"
    }
  ],
  "global_relationships": []
}
```

Constraints:

- `preset` is only `layered`, `three_lane`, `stage_grid` or `auto`; when the Skill generates proactively, use one of the first three explicit skeletons.
- `grid_mode` is only `guided` or `locked`.
- `edge_policy.mode` is only `sparse_semantic`, `ordered_flow` or `explicit_only`, defaulting to preferring `sparse_semantic`; `inferred_scope` uses only `local_only`.
- `item_name` and relationship endpoints use unique ASCII IDs (starting with a letter or underscore, followed by digits, `_`, `-`); Grid is an ascending list of positive integers, and top-level partitions must not occupy the same cell.
- `global_relationships` only holds cross-region facts explicitly expressed by the user and that must be preserved. Each item uses `from`, `to`, optional `label`, required `evidence_quote` and optional `kind`; endpoints must reference `content.item_name`.
- `evidence_quote` must be original text that can be located verbatim in `# Request`. Hierarchy order, spatial adjacency and belonging to the same container are not relationship evidence.
- Connections are a scarce resource. Do not automatically turn layering order into an N-1 call chain, and do not let generic support components fan out to all layers; pure side-track description cards do not get edges by default. Systems participating in real calls or causal relationships must not be treated as unconnected description cards just to fit three lanes; user-specified relationships must still be preserved.
- `preferred_range` is a soft target and cannot delete explicit user relationships; do not create unsupported relationships just to reach the edge count.

## Three Short Examples

- `6b` layered architecture: choose `layered + guided + sparse_semantic`. The seven semantic layers each become top-level partitions; preserve the explicitly stated clients → gateway → application → service → infra backbone, plus the two integration relationships Application/Service → Starter. Generic support descriptions for Nacos/Redis stay in the source partition and do not spread into multiple edges.
- `e9` central main chain with left/right descriptions: choose `three_lane + locked + explicit_only`. Left descriptions, the central 13-step main chain and right-side risk rules each occupy one column; description cards do not get edges, real risks and negation conditions are kept as text, and technical wrapper partitions such as `phase_*` and `risk_group_*` must not be added.
- `670` four-stage 2×2: choose `stage_grid + locked`, with the four stages occupying `[1]/[1]`, `[1]/[2]`, `[2]/[1]`, `[2]/[2]` in row-major order. Use `ordered_flow` only when the user explicitly declares the stage order; keep the Allen branches and safety qualifications as in the original text.
