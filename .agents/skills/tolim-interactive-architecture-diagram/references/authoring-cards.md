# Hierarchical Cards

For partitioned architecture, capability inventories and nested grids, such as AIOps and trusted data spaces. Node titles should preserve the user's terminology and responsibilities; do not invent edges when there are no real relationships.

Thin HTML example:

```html
<main data-kind="cards" data-template="stack-arch" data-template-version="2" data-title="Platform Capabilities" data-columns="2">
  <section id="business" data-title="Business Capabilities">
    <p>Order Management</p>
    <p>Inventory Management</p>
  </section>
  <section id="technical" data-title="Technical Capabilities">
    <p>Event Processing</p>
    <p>Rule Engine</p>
  </section>
  <a data-from="business" data-to="technical">Invoke</a>
</main>
```

Equivalent JSON (choose only one in an actual call):

```json
{"kind":"cards","template":"stack-arch","template_version":2,"title":"Platform Capabilities","columns":2,"items":[{"id":"business","title":"Business Capabilities","items":["Order Management","Inventory Management"]},{"id":"technical","title":"Technical Capabilities","items":["Event Processing","Rule Engine"]}],"edges":[{"from":"business","to":"technical","label":"Invoke"}]}
```

- `main` is the only root; `section` denotes a partition; `p` denotes a leaf node; `a` under the root denotes a real relationship, not a web link.
- New diagrams use template version 2; first confirm that the template's `versions` in `/capabilities` includes 2. Old canonical models retain their `template_version`; version 1 defaults to a single column, and old diagrams must not be silently upgraded.
- v2 root defaults to a single column preserving vertical layering; inner defaults or `columns: "auto"` / `data-columns="auto"` let the renderer automatically choose columns based on measured sizes; the LLM does not need to compute rows and columns. To have the root also auto-arrange, explicitly set the root to auto.
- Write an integer `columns` only when the user explicitly requests it or a structural constraint is confirmed; an explicit 1 is likewise preserved. `flow` is `row` or `column`, specifying the reading/fill order, and is not the same as a fixed column count. Protected regions with real edges etc. will not be forced into multiple columns.
- `data-template` / `template` support `stack-arch` (default) and `trusted-space`; the template is responsible for color hierarchy and layout dimensions.
- Relationship endpoints use explicit unique `id`; identifiers start with an English letter or underscore followed by alphanumerics or underscores.
- `data-role` / `role` can specify `section`, `group`, `entity`, `layout`; pure layout wrappers use `layout` and cannot serve as business edge endpoints. Do not express business identity through nesting depth.
- Do not write CSS, `style`, coordinates, width/height, fonts or D2 classes. Tags and attributes outside the format will be rejected.
- When modifying, read the saved canonical JSON and preserve IDs, rather than regenerating from the original string list.
