# Shared-Track Matrix

Suitable for architecture diagrams where regions have different block granularity but need shared alignment boundaries. Prefer canonical JSON; thin HTML is an equivalent input. Column count, column IDs, business partitions and spans are determined by the source text; central seven columns are not required.

## Express structure first, then choose theme

Use `kind:"matrix"` and `template:"shared-tracks"` (the latter may be omitted). Common `rows` and each cell's `start/span` express alignment; the program uniformly computes row heights based on content. Columns can be grouped at different granularities, for example six tracks covered respectively as 3+3, 2+2+2 and 1+1+1+1+1+1. Tracks need not be equal height; authors do not write pixel dimensions.

Choose a theme via `--base_palette '{"style_preset":"red-gold-compact-v1"}'` or `blue-compact-v1`, or save `presentation_preset` in the JSON root object. If both appear they must match, and they must not be mixed with `primary`. First check the backend `authoring.presentation_presets` and `authoring.style_roles`; older backends may support these two themes only for combined generation, and that cannot be used to infer that the matrix supports them too.

`style_role` can be placed on the matrix root, columns, cells or nested nodes: `frame`, `foundation`, `planning`, `business`. Visible content inherits the nearest role; child items may explicitly override it; completely unlabeled content uses `business`. Titles and the optional full-width footer use the frame color; layout wrappers stay transparent. Business IDs are unrelated to colors. Structural `role` is still only `section/group/entity/layout`; do not confuse it with `style_role`.

The same layout can use the red-gold or blue theme; the theme does not prescribe column count or business slots. Shared-track cross-row cells are constrained by alignment and do not use the 64 px vertical spacing cap for combined-generation leaf cells.

The three columns below are only an example; columns, rows and partitions may be added or removed per requirements; there is no required central column, foundation/planning slot or footer.

```json
{
  "kind":"matrix", "template":"shared-tracks", "presentation_preset":"red-gold-compact-v1",
  "title":"R&D Delivery Collaboration", "rows":6,
  "columns":[
    {"id":"governance","title":"Governance Goals","style_role":"frame","cells":[
      {"id":"direction","title":"Unified Direction","span":3},
      {"id":"quality","title":"Quality Loop","span":3}
    ]},
    {"id":"capabilities","title":"Collaboration Capabilities","style_role":"foundation","cells":[
      {"id":"common_services","title":"Common Services","span":2,"role":"group","columns":2,"items":[
        {"id":"standards","title":"Standards & Rules"},{"id":"catalog","title":"Product Catalog"}
      ]},
      {"id":"coordination","title":"Resource Coordination","span":2,"style_role":"planning"},
      {"id":"delivery","title":"Delivery Activities","span":2,"style_role":"business"}
    ]},
    {"id":"teams","title":"Responsible Organizations","style_role":"business","cells":[
      {"title":"Decision Committee"},{"title":"Planning Office"},{"title":"R&D Team"},
      {"title":"Delivery Center"},{"title":"Quality Team"},{"title":"Service Team"}
    ]}
  ]
}
```

## Alignment and editing rules

- `rows` may be a positive integer on creation; the canonical model returns a stable row ID list; preserve IDs when editing. `start` begins at 1; when omitted it follows the previous cell; `span` defaults to 1.
- Each column fully covers all common rows; holes, overlaps or out-of-bounds are not allowed. When adding or removing common rows, update each column's coverage in sync; do not mask gaps with invented business nodes.
- Use `items`, `columns`, `flow` inside cells to organize nested partitions. Business names, column counts and group counts are not fixed.
- `footer` is optional and expresses real full-width content; ordinary business content may also be placed in a column as needed, not forcibly moved to the footer by name.
- Continue editing from the returned canonical model, preserving existing IDs. The program restores omitted theme/roles by ID; new nodes inherit their parent role or may set it explicitly. Explicitly changing the overall diagram theme still requires a new session.
- Currently supported: cross-row within a column and nesting within a cell; arbitrary cross-column merging, 2D tiling and full CSS Grid are not yet supported.

## Thin HTML equivalent syntax

JSON's `presentation_preset/style_role/start/span` correspond to `data-presentation-preset/data-style-role/data-start/data-span`:

```html
<main data-kind="matrix" data-title="Organizational Responsibilities" data-rows="3" data-presentation-preset="blue-compact-v1">
  <section id="department" data-title="Department" data-style-role="frame">
    <p id="headquarters" data-span="2">Headquarters</p>
    <p id="branch">Branch</p>
  </section>
  <section id="activities" data-title="Activities" data-style-role="business">
    <p id="schedule" data-style-role="planning">Planning</p>
    <p id="execute">Execute</p>
    <p id="review">Review</p>
  </section>
</main>
```

Ordinary matrices without a versioned theme can still use a single primary color and existing styles; do not pass `style_role`.

## CRRC-style structure as an ordinary example

See [CRRC-style Procurement Collaboration Example](enterprise-central-example.md) and the accompanying JSON: it uses the same shared tracks, cross-row cells, nesting and role themes; the seven columns are only example data and may be added, removed or reordered.

New diagrams no longer use `enterprise-central-v1` / `crrc-central-v1`. Existing managed CW/D2 source can be read through session import/recovery; the backend one-way converts it into the shared-track canonical model, after which it is edited and re-rendered under the general rules; the original diagram's fixed column widths are no longer preserved. Old JSON/HTML or prototype input must be changed to the new protocol, or export the converted canonical JSON from the original session; do not merely change the name while omitting explicit roles. Failure will not overwrite the old diagram.
