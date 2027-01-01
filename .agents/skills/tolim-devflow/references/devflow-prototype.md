---
name: devflow-prototype
description: "Stage 4 of the devflow methodology — prototype design. Trigger when the page list needs to be turned into low-fidelity wireframes/prototypes, or each page's layout, information architecture, and interaction flow need to be determined, or the user says \"prototype design\", \"wireframes\", \"page layout\", \"draw a prototype\", or \"interaction flow\". Outputs each page's layout structure, information hierarchy, interaction flow, and state descriptions, providing a blueprint for frontend development. General methodology, tool-agnostic."
version: 1.0.0
---

# devflow Prototype Design

## Positioning
Before writing code, use low-fidelity prototypes to think through "what goes on each page, how information is arranged, how users operate, and how the system responds." Prototypes are the cheapest form of trial and error—changing a wireframe is much faster than changing a screen of code. This stage produces structural and interaction blueprints, not visual polish (visuals are left to the design style stage).

## When to use
- Layouts and interactions need to be designed after the page list is finalized
- Complex flows need their interaction path validated first
- Interface expectations need to be aligned with the requester before development

## Deliverables
A wireframe description for each page (layout structure + information hierarchy + interaction flow + states), expressible as text, ASCII wireframes, or HTML/image prototypes.

## Execution steps

### 1. Page-by-page breakdown (for each page)
- **Page goal**: What the user comes to this page to accomplish.
- **Information architecture**: What information needs to be displayed, its primary/secondary hierarchy, what is collapsed/paginated/lazy-loaded.
- **Layout structure**: Region division (navigation/header/main area/sidebar/footer), positions of key components.
- **Interaction flow**: User action → system response → next step, described step by step.
- **State coverage**: Empty state, loading state, error state, no-permission state, edge cases (very long text/large amounts of data).

### 2. Connect key flows
- Draw cross-page core flows (e.g., login → create → approve → complete) as flowcharts, marking the page and navigation for each step.
- Verify flows are closed loops with no dead ends or breaks.

### 3. Low-fidelity principles
- Use grayscale/placeholder blocks; do not fuss over colors and pixels.
- The focus is whether the structure and interactions are right, not whether it looks good.
- Produce fast, review fast, revise fast.

### 4. Forms of expression (choose based on conditions)
- Text + ASCII wireframes: fastest, suitable for communicating structure with AI/engineers.
- Static HTML prototype: clickable, suitable for validating interaction flows.
- Images/tool wireframes: suitable for showing non-technical requesters.

### 5. Review and iteration
- Walk through the prototype against the PRD's core scenarios one by one, confirming every requirement has a corresponding interface to support it.
- Gather feedback, iterate until the requester confirms, then move into development.

## Handoff
- → devflow-design-style: After the prototype fixes the structure, the design stage gives it a visual language.
- → devflow-frontend-dev: The prototype is the direct blueprint for page implementation.
- Upstream dependency: the page list from devflow-product-definition.

## Key pitfalls
- Pursuing high-fidelity visuals too early → slow to change, deviating from the "fast trial and error" purpose.
- Missing empty/loading/error/no-permission states → developers are at a loss and the experience is incomplete.
- Only doing single pages without connecting flows → broken transitions between pages.
- Prototype not aligned with PRD scenarios → requirements without an interface to support them.

## Verification
- Every page covers layout/information hierarchy/interaction flow/the four states.
- Core cross-page flows are closed loops with no breaks.
- The prototype walkthrough covers all core PRD scenarios, and the requester has confirmed it.
