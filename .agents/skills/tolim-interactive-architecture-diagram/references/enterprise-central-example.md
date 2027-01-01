# CRRC-Style Procurement Collaboration: Shared-Track Modeling Example

This example demonstrates how multiple partitions share row boundaries. It uses the plain `matrix/shared-tracks`, a red-gold theme and explicit `style_role`; "CRRC-style" only describes the content organization of this example, and is not a template or preset name.

[Executable JSON](enterprise-central-example.json) contains seven columns and ten shared tracks. First copy the JSON into the current workspace, modify the content as written in the original text, then submit it through `--authoring_file`. When creating it fresh, you can keep the `presentation_preset` in the body directly without passing a color scheme separately; before submitting, check the backend's matrix theme capability. For the protocol, see [Shared-Track Matrix](authoring-matrix.md).

## How to Split Shared Tracks

First list the horizontal boundaries each region needs to align to, and take the union of the boundaries as the shared tracks. Each column covers these tracks at its own business granularity; columns must not compute independent row heights. The coverage in this example is as follows, and the numbers are spans rather than pixels:

| Example column | Track spans covered in order | Role |
| --- | --- | --- |
| Management benefits, control categories | 3 + 3 + 4 | frame |
| Support and business core | 3 + 3 + 3 + 1 | first two cells foundation, planning; last two cells business |
| Centralized procurement mode | 1 + 7 + 2 | frame |
| Organizational responsibilities | 1 + 1 + 2 + 1 + 2 + 1 + 2 | frame |
| Management levels | 1 + 4 + 5 | frame |
| Legal entity levels | 5 + 5 | frame |

Within the core cells, `items/columns` is used again to express horizontal grouping of 5 or 7 items. Peripheral columns set `style_role:frame`, core columns set `business`, and the foundation and planning cells override explicitly; roles are inherited by child items. Colors are not inferred from business IDs such as `core` or `foundation`.

## How to Adapt It to Your Own Diagram

- Add, remove or reorder columns, or change to three, five or nine columns; each column just needs to fully cover the shared tracks.
- When adding or removing partitions, recompute the union of boundaries and update each column's `start/span` accordingly; do not keep a meaningless "ten rows".
- Changing names or business IDs does not trigger layout or color branches; continued edits to an existing diagram should preserve stable IDs so that role inheritance maps to the original nodes.
- The bottom bar only expresses real full-width items and can be deleted; ordinary business columns can also be added as content requires.
- To use a blue theme, set `presentation_preset` to `blue-compact-v1` when creating a new diagram; structure and roles stay unchanged.

All dimensions are computed by the same general compiler; this example does not reproduce fixed column widths from the old template. The current model supports row spans within columns and nesting within cells; arbitrary cross-column merging is still outside the protocol.
