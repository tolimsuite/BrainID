---
name: tolim-interactive-architecture-diagram
description: "Use ContextWeave to generate or modify architecture diagrams, flowcharts, mind maps and complex infographics, supporting export to CW, SVG, HTML, editable PPTX and native VSDX. Use when the user needs to extract structure and relations from code, files or natural language and actually produce a diagram. Also use when the user says \"draw a diagram\", \"draw an architecture diagram\", \"generate a flowchart\", \"draw a mind map\", \"generate a CW diagram\", or \"visualize this code\". Not suitable for statistical charts, hand-drawn illustrations or pixel-perfect layout; unless stated otherwise, PPTX and Visio export using native shapes and connectors."
license: MIT
compatibility: Requires Node.js and network access to the ContextWeave service.
metadata:
  author: tolim
  version: "1.8.0"
---

This skill is the drawing request client for ContextWeave: it turns the user's requirements into a self-contained drawing intent and generates results through collaboration between local scripts and the cloud backend. The client itself is stateless; session state is hosted by the backend.

HTML and SVG are saved separately; a usable preview that has not passed full acceptance keeps its HTML, and the unaccepted marker on the page remains in effect.

**Repository rules:** `scripts/...` and `references/...` resolve relative to this skill directory (`.agents/skills/tolim-interactive-architecture-diagram/`); keep the workspace as the current directory when executing and invoke scripts by their absolute paths (see `references/authoring.md`). The repository's `AGENTS.md` and `.agents/rules/` (especially `security.md`) take precedence: send only what is necessary to complete the task, never transmit secrets, credentials, personal data or unauthorized source fragments, and follow the external data transfer consent requirements in this document. On `OUTDATED_SKILL`, do not rewrite the skill files in the repository without user confirmation; first explain the required version and impact and obtain agreement. Generated artifacts go in `docs/diagrams/`; temporary request files go in `.cw_skill/requests/` (already in `.gitignore`; never commit them).

Common trigger phrases include: "draw a diagram", "draw an architecture diagram", "generate a flowchart", "draw a mind map", "generate a CW diagram", "visualize this code".

## Structured annotations

When you need side notes, supplementary explanations or items to confirm, read [Structured annotations](references/annotations.md) and use annotations or --annotations_file; do not lay out notes as ordinary business containers. Real steps, decision conditions and relations stay in the main diagram. When only modifying annotations, use the annotation-specific edit call to preserve the main diagram layout and its original acceptance status.

## Structured generation routing

First decide whether the structured path can fully preserve the user's content and relations: sequential cross-role handoffs use swimlanes, partition nesting uses hierarchical cards, and columns sharing rows and spanning rows use the matrix. When it fits, select the structured path automatically — the user does not need to know template names, and you do not need to wait for ordinary skeleton selection; when it does not fit, use ordinary generation and explicitly pass `--diagram_type general`.

Read [Structured invocation and editing](references/authoring.md), then read only one protocol for the current structure: [Swimlane JSON](references/authoring-swimlane.md), [Hierarchical cards](references/authoring-cards.md) or [Shared-track matrix](references/authoring-matrix.md). New swimlanes and shared-track matrices default to JSON; hierarchical cards may use thin HTML; existing JSON is reused directly. Write only one input type each time.

This path uses `--authoring_file` instead of the ordinary flow's request file and CW, and directly expresses content, grouping, order, real relations, necessary layout constraints and spans; do not write D2, dimensions, coordinates or CSS. The canonical model is saved by the script; later edits preserve its IDs. Card column counts are preferably left to automatic Grid; if grouping, primary/secondary status or reading order cannot be determined reliably, present a short structural draft for user confirmation first, then submit. Structures the user has already specified or confirmed are carried over directly; do not ask the user to confirm row and column counts one by one. Only the ordinary path follows `# Request` / `# CW` and the skeleton selection flow described below. Generation and export still use the existing entry points and authorization scope of the current variant.

## Three invariants (core mental model)

Beginners can remember three plain conclusions: **state the background completely, state the relations clearly, and let one diagram answer only one core question**. The formal rules below must be followed in full, and they are also the basis for reasoning about situations not listed here.

### Invariant 1: Dereference Everything

**For beginners:** Do not just tell the backend to "refer to something"; bring what it actually needs into this request.

The backend runs in a cloud/isolated sandbox and **cannot see any of your local files, session history or background knowledge in your head**. It only receives the plain text explicitly provided in this request. Therefore, before sending a request you must dereference every "reference" into self-contained semantic text:

| Dangling reference | Dereference action |
|---|---|
| File path ("please refer to `/path/to/x`") | **You must first read the file yourself with local tools** and flatten its core logic into plain text in `# Request` |
| Proper nouns/abbreviations (undefined terms) | Complete the minimum information set: role (object type and responsibility boundary), layer (module/abstraction layer it belongs to), action (key behavior), upstream/downstream relations |
| Previous-diagram context ("modify based on the last diagram") | For structured diagrams submit the saved canonical model; for ordinary diagrams put the existing CW text in the `# CW` section of `input_file` and submit it with the request; extract `session_id` from the previous round's returned JSON and reuse it — do not ask the user to re-enter it. See [Advanced operations](references/advanced-operations.md) for details |

- Undefined terms must not be output directly as node labels, group titles or relation endpoints (no "listing words as boxes").
- If the input is only a list of terms, complete the minimum information set before making structural decisions.

### Invariant 2: Argue, Don't Display

**For beginners:** A diagram is not a display of nouns; it uses structure to prove the logic among them.

- The diagram structure must serve the semantic argument: conceptual hierarchy, causality and dependency chains are the structural main lines.
- Every relation must be restatable as an explicit sentence (such as "A depends on B", "C triggers D"); never replace a relation definition with "the elements are close to each other".
- Isomorphism check: after removing text labels, the structure itself should still convey the core logic.

### Invariant 3: One Diagram, One Topic (decide the layer, then the granularity)

**For beginners:** First decide what the diagram answers, then decide how detailed it must be.

Drawing on the "multi-level abstraction" principle: a macro diagram shows the overall thread and skeleton, a meso diagram shows the interaction structure between subsystems or modules, and a micro diagram shows concrete execution logic and implementation details. **Do not try to show everything in one diagram.**

- Identify the information focus and abstraction level first, then decide the level of detail.
- When a single diagram cannot hold the content, you must enter the multi-view judgment and follow "Multi-view triggers and confirmation gate" and its reference documents.
- Self-check before output: are the responsibilities of key modules labeled? Are connections explicit?

## Standard single diagram: six steps

### 1. Parse the material

Identify the core question, information focus and files to read. Read only what the user explicitly specified and what is relevant to the diagram, and complete the context per Invariant 1.

### 2. Write a one-sentence focus

For example:

> Show the main path of an order entering the order service from the gateway, completing inventory validation and initiating payment; show logs and monitoring only as supporting components, de-emphasized.

### 3. Determine the presentation, skeleton and colors

Use the plain-language judgment tables in "Core parameters: understand before mapping" to determine the presentation logic and composition morphology, then evaluate the reading benefit of a skeleton per "Composition skeleton". When the requirement is explicit, use the user's choice directly; for a skeleton worth recommending, follow the selection flow below. When the user delegates the choice, decide within that authorization and continue.

### 4. Write the request file

Create `.cw_skill/requests/request_<timestamp>.md` in the current workspace and use an absolute path:

````markdown
# Request
[presentation focus, drawing intent, necessary background, explicit relations and confirmed presentation requirements, 50-5000 characters]

# CW
```cw
```
````

For the first generation `# CW` may be empty. When modifying an existing diagram, put the full current CW text in that code block.

### 5. Run the script

Before the first network call in this task, briefly explain the recipient, purpose and data categories involved per [External data transfer and consent](references/external-data-consent.md) and obtain explicit consent once. Do not ask again within the same task unless new sensitive data categories are added.

```bash
node scripts/generate_contextweave.cjs --input_file "<absolute path>" --output_name "<semantic English name>" --output_dir "docs/diagrams" --use_default_palette
```

- `input_file` must exist and be an absolute path.
- `scripts/...` denotes the script path inside this skill directory; invoke it by absolute path while keeping the user workspace as the current directory.
- `output_name` is required, for example `order_payment_flow`.
- `user_request` defaults to 50-5000 characters and can be adjusted with `CONTEXTWEAVE_MIN_REQUEST_LENGTH` / `CONTEXTWEAVE_MAX_REQUEST_LENGTH`.
- Confirmed presentation logic, composition morphology and precise colors must be passed explicitly per "Core parameters: understand before mapping".
- The script saves `<output_name>.cw` and downloads the SVG/HTML artifacts.
- When the user asks for Visio/VSDX, obtain `session_id`, then read [Advanced operations](references/advanced-operations.md) and call `export_session_asset.cjs --format vsdx`; do not pass off PPTX or embedded SVG as native Visio.

### 6. Deliver to the user

The script's JSON is a machine receipt; after reading it, the Agent delivers to the user in brief natural language. By default provide links to the real, openable HTML/requested files and the necessary reading guide; show JSON only when the user explicitly requests a machine format. Do not echo the full receipt, internal script parameters, empty fields or empty links.

- Accepted: state that it has been generated, provide the diagram entry and briefly describe the core content.
- Viewable draft: first provide the real draft entry, state clearly that it "has not passed full acceptance" and the specific remaining issues; keep the usable export and edit capabilities, and do not call it a final diagram.
- No usable artifact: briefly state the actual failure reason and next step; do not fabricate links, session_id or success status.
- Multiple diagrams: list the actual entries and each status by view name; when views share one interactive page, provide one entry and explain the views that can be switched.
- Facts such as remaining credits or export success are based only on the real receipt. Keep full receipts and recovery IDs in the tool result/local records; do not ask the user to handle internal fields.

Examples (links must be replaced with the real artifacts from this run; do not copy the placeholder links):

> The architecture diagram has been generated. `[Open the interactive diagram](<real HTML path>)`. The main path is application, validation and business release.

> Two discussion drafts have been saved: `[Open the interactive diagram](<real HTML path>)`, where you can switch between the component diagram and the flowchart. The relation evidence and local layout have not yet passed full acceptance; please use them as discussion drafts for now.

> No viewable diagram was generated this time because a relation endpoint in the input does not exist. Correct that endpoint and try again.

## Core parameters: understand before mapping

These terms and color parameters are core capabilities. Judge in natural language first, then use the real script parameters in the tables.

### Presentation logic: what the diagram is mainly about

Presentation logic is passed via `--diagram_style`.

| What the user wants to see | Plain explanation | Parameter |
|---|---|---|
| Relations between components, systems or services | See "who connects to whom" | `--diagram_style topology` |
| Steps, branches, causality or timing | See "how things happen" | `--diagram_style logic` |
| Process and component ownership both matter | See "which system each step happens in" | `--diagram_style hybrid` |
| Expand layer by layer from a central topic | See "how knowledge branches" | `--diagram_style mindmap` |

### Composition morphology: how the image is organized

Composition morphology is passed via `--morphology`.

| How the user wants to present | Plain explanation | Parameter |
|---|---|---|
| Emphasize boundaries with regions and slabs | Emphasize module ownership | `--morphology container` |
| Emphasize signals with connectors and direction | Emphasize data or control flow | `--morphology flow` |
| Carry text with typography and whitespace | Emphasize explanation and argument | `--morphology editorial` |

The two groups of parameters are independent of each other. For example: `topology + container` suits layered architecture, `logic + flow` suits business processes, `hybrid + container` suits cross-system approval, and `topology + editorial` suits research frameworks.

#### Composition skeleton: evaluate the benefit first, then adopt by choice or layout authorization

A skeleton determines how top-level regions are arranged within a single diagram, and is judged separately from multi-view splitting. "One core question, one causal chain" or an already-chosen `hybrid + container` cannot by itself rule out a skeleton; and do not change the original relation semantics just to fit a skeleton.

After determining the presentation logic and composition morphology, evaluate against the source structure:

| Content basis and reading benefit | Skeleton that can be recommended |
|---|---|
| The source has a clear hierarchy of responsibilities, and arranging by layer highlights layers and dependencies | Layered (`layered`) |
| Besides the main chain there are two types of explanations or evidence that can be read independently; columns keep the main chain clear | Central main chain with fixed left and right side tracks (`three_lane`) |
| The source has explicitly named stages, and arranging by row improves stage reading or comparison while preserving the original order and branches | Stage grid (`stage_grid`) |

When the benefit is clear, proactively recommend the best-matching option, explaining the region arrangement, the evidence from the material and the reading benefit in natural language, and keep the ordinary layout option; do not require the user to know parameter names first. When preparing to recommend or apply a skeleton you may read [Composition skeleton planning](references/layout-planning.md) — no need to wait for the user to name it.

- The user has explicitly chosen a skeleton (natural language counts), or has accepted a specific recommendation: adopt it directly without confirming again.
- The user has explicitly authorized the Agent to decide the layout, including answering "you decide" while discussing layout: choose autonomously and briefly state the basis. Authorizing colors alone is not authorization for a skeleton.
- There is a recommendation benefit but no choice or layout authorization yet: present one concrete option once for the user to choose; while waiting for a reply you may organize materials and a request draft, but must not generate an `outline_file` or submit a generation request that depends on that choice. Silence is not acceptance.
- The benefit is not obvious, the user rejects the recommendation, or explicitly asks for ordinary layout: use ordinary generation and do not keep pushing the skeleton.

After adopting a macro plan, choose OutlineIntent according to the version capabilities in [Layout planning](references/layout-planning.md). When joint generation v2 is supported, keep the full source text, user hard requirements, Agent soft suggestions and open dimensions, and let the backend jointly subdivide the whole diagram; v1 only provides existing semantic compatibility. Save the JSON to the workspace and add:

```bash
--outline_file "<absolute path in the workspace>"
```

Ordinary container grouping and ordinary single-axis flows do not need a skeleton attached by default. Many nodes, long text or complex content, as well as the number of stages or system boundaries themselves, are not sufficient to recommend or enable a skeleton. `OutlineIntent` states macro intent and requirements with source evidence; it does not enumerate the final node graph. In v2, unexpanded relations may be identified by the backend from the source text; in v1 an empty ledger forbids cross-region relations — the two must not be mixed. Candidates that fail are revised according to the version and remaining budget; do not use a new session to circumvent the budget of the same workflow.

### Minimum clarification questions

Ask only about open items that would significantly change the result; skeleton choices with a clear reading benefit in "Composition morphology" also fall into this category. The following are dimensions to clarify as needed — do not ask them one by one like a questionnaire:

1. Would you like to see component relations, step flows, a mix of both, or a mind map?
2. Do you emphasize regional grouping, flow, or text explanation? If a skeleton has a clear benefit, recommend a region arrangement based on the specific content.
3. What overall color scheme or primary color would you like?
4. Do you need to highlight specific nodes, groups, semantic categories or paths? What colors for each?

Skip items the user has already specified or delegated. When diagram type, composition morphology and colors are already explicit, you still need to complete the skeleton fit evaluation; when there is no skeleton worth recommending, continue directly. "You decide" is understood for the matter currently under discussion, and in `# Request` briefly state the basis for the actual choice.

### Overall palette: `base_palette`

Besides a single primary color, when the backend declares support you can choose `red-gold-compact-v1` / `blue-compact-v1`: used for macro regions of joint generation and for the root, columns, cells and nested nodes of the `shared-tracks` matrix. Select a role within the theme via `style_role`; children inherit the nearest role; column counts, business IDs and partitions are determined by the content, and the theme does not fix seven columns. Pass only `style_preset`, do not mix in `primary`; follow-up edits in the same session inherit the saved choice. For the matrix, first check the theme/role capabilities under `authoring`; see the matrix protocol for details; for joint generation see layout planning. The CRRC-style structure is an [ordinary example](references/enterprise-central-example.md) of shared tracks — do not select a case-specific preset.

- Overall colors, semantic tones and composite themes are organized into `base_palette` before submission; the prose may keep intent descriptions, but execution choices must not live only in prose. Generic two-color/background is passed via `version:1` `primary`, `secondary` and `background`; check the entry-point capabilities first; see [Structured palette handoff](references/palette.md) for details.
- For a new ordinary diagram with no overall palette specified, explicitly pass `--use_default_palette`; an existing diagram inherits the saved palette and does not re-select the default. When only local highlights exist, the default overall choice can be used together with `accent_targets`.
- When the user gives a 6-digit Hex, a supported color name (red, blue, green, orange, purple or gold, in English or Chinese) or a style preset (`corporate_red` / `corporate_blue` / `tech_blue`), assemble it into `base_palette` and pass it via `--base_palette`.
- Hex color values may appear only in `base_palette` or `accent_targets`, never in `# Request` or other free-text parameters.

Example:

```bash
--base_palette '{"primary":"#C00000","style_preset":"corporate_red"}'
```

### Local highlights: `accent_targets`

When the user specifies highlight objects and colors, assemble them into an array and pass via `--accent_targets`:

```bash
--accent_targets '[{"name":"Payment Gateway","color":"orange"},{"name":"Order Service","color":"#2F6BFF"}]'
```

- `name` uses the name of the node, group or semantic object that should actually appear in the diagram.
- When the user has explicitly specified objects and colors, assemble directly; do not omit them because nodes have not been generated yet, and do not leave the requirement only in `# Request`.
- Ask only when the object or color is genuinely ambiguous; do not pass this parameter when the user has no highlight requirement.

### Presentation intent boundaries

| Can be expressed directly | Must be translated or refused |
|---|---|
| Module grouping, hierarchy, primary/secondary, semantic tones | Exact coordinates, font sizes, line widths, opacity, spacing |
| Primary and highlight colors passed through structured parameters | Hex, RGBA or pixel values scattered in free text |

Translate "put it in the top right corner" into "as a peripheral supporting component, separated from the main path". Element layout and coordinates are decided by the backend; structural correctness takes priority over decorative effect.

## Multi-view triggers and confirmation gate

When any of the following signals appears, stop the ordinary single-diagram flow and read [Multi-view and Scenarios](references/multi-view-scenarios.md):

- The user asks for global, module and execution details at the same time;
- Multiple subsystems need independent views;
- The same set of components needs to highlight multiple paths or states separately;
- Fitting into one diagram would require mixing multiple abstraction levels or hiding key relations.

If you determine that splitting is needed, before creating `input_file` and calling the script you must first present to the user the splitting mechanism, view names, focus of each view, abstraction levels and reason for splitting, and block waiting for explicit confirmation. When the user's original request already specifies the splitting method and view contents explicitly, it may be treated as confirmed.

The core entry point is only responsible for identifying trigger conditions and executing the confirmation gate. Judgments, cases, combination boundaries and single-source-of-truth rules for `layers` and `scenarios` are read from the reference documents on demand.

## On-demand advanced references

| Trigger condition | Required reading |
|---|---|
| Need to split modules, split layers or switch paths on the same architecture | [Multi-view and Scenarios](references/multi-view-scenarios.md) |
| Content fits a skeleton and you are preparing to recommend it, or you need to apply the user's choice/layout authorization | [Composition skeleton planning](references/layout-planning.md) |
| Modify an existing diagram, import/export CW, add file links | [Advanced operations](references/advanced-operations.md) |
| Script timeout, error, waiting for expert processing, insufficient credits or submitting feedback | [Error recovery](references/error-recovery.md) |
| Any operation that is about to send data to the ContextWeave service | [External data transfer and consent](references/external-data-consent.md) |

Read only the documents relevant to the current task; do not load all reference material by default.

## Protocol and security hard constraints

- Send only the data necessary to complete the task to the official service `https://pptx.chenxitech.site`. Before the first network call, briefly explain the data categories and purpose involved in this task and obtain explicit consent; if not authorized, stop before calling the script.
- One authorization covers generation, modification, export and polling for the disclosed data categories within the current task; do not ask again. When full CW, an absolute `base_path`, email addresses, verification codes or feedback content are added later, explain only the newly added categories and confirm once more.
- Data provided directly by the user is not equal to consent to external transmission. When explaining, list only categories; do not echo full verification codes, full CW text or absolute paths; once authorized, you must genuinely write files and run the script.
- Read only input files explicitly specified by the user; paths are restricted to the current workspace, and traversing user directories or unrelated configuration is forbidden.
- Normal generation uses built-in default anonymous credentials; do not proactively ask for an API Key, ask the user to configure environment variables or prompt authentication.
- On script errors, read [Error recovery](references/error-recovery.md); do not guess recovery steps from the error name.

## Full anti-pattern list

| # | Anti-pattern | Violates | Correct approach |
|---|---|---|---|
| 1 | `# Request` contains "please refer to file /path/to/x" | Invariant 1 | Read the file yourself, flatten it into plain text and write it into `# Request` |
| 2 | Undefined terms used directly as node or group labels | Invariant 1 | Complete role, layer, action and upstream/downstream before drawing |
| 3 | Edit does not carry the existing business structure | Invariant 1 | Structured diagrams submit the canonical model; ordinary diagrams carry the full CW and reuse `session_id` |
| 4 | Expressing relations with "the elements are close to each other" | Invariant 2 | Use explicit, directed, restatable relations |
| 5 | Packing all details into one diagram | Invariant 3 | Determine the level by audience; enter multi-view judgment when complex |
| 6 | Promising pixel-level layout or exact styling | Presentation intent boundaries | Translate into semantic-level intent and leave layout to the backend |
| 7 | Outputting only analysis or commands without calling the script | Standard single diagram: six steps; Protocol and security hard constraints | Write files and actually run the corresponding script |
| 8 | Merging drawing and Link injection into one request | Advanced operations | Generate the structure first, then batch-inject links |
| 9 | Leaving the user waiting during long runs or throwing an error directly | Error recovery | Explain the status and proactively call recompile to poll |
| 10 | Leaving the user no feedback channel after a failure | Error recovery | Explain the reason, collect contact details as needed and submit feedback |
| 11 | Splitting into multiple views without confirmation | Multi-view triggers and confirmation gate | Present the splitting plan first and wait for user confirmation |
| 12 | Leaving style decisions entirely to backend guesswork when intent is unclear | Core parameters: understand before mapping | Ask only about options that would change the result, and pass parameters explicitly |
| 13 | Treating user-provided data or a drawing request as external transmission consent | Protocol and security hard constraints | Before the first network call, briefly explain this task's data categories and purpose and obtain explicit consent once |

## Pre-output self-check

- [ ] References to local files and previous diagrams are expanded into backend-understandable content (the structured path uses the canonical model).
- [ ] Proper nouns include role, layer, action and upstream/downstream.
- [ ] Every key relation can be restated as an explicit sentence.
- [ ] The diagram answers only one core question; when splitting is needed, the reference documents have been read and confirmation obtained.
- [ ] On the ordinary path, `--diagram_style` and `--morphology` are set explicitly per user intent; the structured path submits only authoring.
- [ ] On the ordinary path, the reading benefit of a skeleton has been evaluated; when adopted, there is user choice or layout authorization, and the relevant intent is written into the request and passed via `--outline_file`.
- [ ] Color requirements map to actual overall parameters or highlight objects; new ordinary diagrams explicitly choose a palette or the default, composite themes do not lose the secondary color/background, and existing diagrams inherit.
- [ ] This task's external data categories and purpose have been briefly explained and authorized; newly added sensitive categories have been confirmed again.
- [ ] Files have genuinely been written and the script genuinely executed; the machine receipt has been parsed; and the user is given a readable explanation, real artifact entries and accurate quality status.

## FAQ

### 1. How should errors be handled?

- **Missing or incompatible skill version**: on `OUTDATED_SKILL`, stop retrying directly and read the "Skill version upgrade" flow in [Error recovery](references/error-recovery.md). This repository must not automatically rewrite skill files without explicit user confirmation: first explain the required version and impact, then update and retry once after confirmation.
- **Generation timeout or long wait**: when encountering `WAITING_FOR_EXPERT_PROCESSING` or a long generation time, explain that the system is processing a complex structure. Proactively call `recompile_contextweave.cjs` to poll, while briefly telling the user it is still processing.
- **Parse error or execution failure**: check the input text, absolute paths and request length. After repeated failures you may simplify the request or guide a retry.
- **Insufficient credits**: on `PAYMENT_REQUIRED` or `RATE_LIMIT_EXCEEDED`, follow the verification-code flow in [Error recovery](references/error-recovery.md); do not ask for credentials in advance.

### 2. What about network timeouts?

- Transient network errors such as server 5xx, timeouts and connection resets are retried by the script with exponential backoff up to 3 times; deterministic errors such as configuration and authentication are not retried.
- On `PROXY_ERROR`, check `HTTPS_PROXY` / `HTTP_PROXY`; when the target should be reached directly, the deployment adds the target domain to `NO_PROXY`.
- Failures after retrying transient errors usually indicate cloud load or local network issues. When contact details need to be collected and feedback submitted, use the flow in [Error recovery](references/error-recovery.md).

### 3. Which diagram types are not supported?

- **Exact pixel-level layout**: specifying absolute coordinates, width/height, font size or spacing for components is not supported.
- **Purely hand-drawn or special vector illustrations**: hand-drawn illustrations, complex 3D modeling or dynamic animation are not supported.
- **Highly customized statistical charts**: complex line charts, bar charts and scatter charts should use professional data analysis tools.

When a request exceeds the capability boundary, state the limitation directly and, when possible, suggest a more suitable tool type.

### 4. What is the relationship between CW and D2?

CW is a curated subset of D2 syntax, narrowed for stable AI generation and combined with server-side diagnostics and automatic repair to generate diagrams.

## Guardrails

- Send only the data necessary to complete the task to the official service `https://pptx.chenxitech.site`.
- Before the first network call, briefly explain the recipient, data categories and purpose and obtain explicit consent; stop before calling the script when not authorized; confirm again when new sensitive data categories are added.
- Read only input files explicitly specified by the user and located within the current workspace; do not traverse user directories or unrelated configuration.
- On `OUTDATED_SKILL`, do not rewrite skill files in the repository without explicit user confirmation.
- Do not fabricate links, `session_id` or success status; delivery facts are based only on the real receipt.
