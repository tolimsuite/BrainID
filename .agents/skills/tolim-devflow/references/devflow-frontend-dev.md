---
name: devflow-frontend-dev
description: devflow methodology stage 8 — frontend development. Trigger when pages, components, interactions, state management, data fetching, or visualization need to be implemented, or when the user says "write frontend", "build pages", "implement UI", "components", or "frontend integration". Outputs frontend implementation conventions and templates that follow design tokens, code constraints, and layered architecture, including state handling, data fetching, accessibility, and common page patterns. General methodology, not bound to a specific framework.
version: 1.0.0
---

# devflow Frontend Development

## Positioning
Turns prototypes and design style into a runnable interface. The frontend strictly follows layered architecture: pages/components only handle rendering and interaction, communicate with the backend through the API, and never access the database directly or carry heavy business logic. Visuals strictly reference design tokens; do not invent styles.

## When to Use
- Implementing or modifying any page/component
- Data display and visualization
- Frontend-backend integration

## Deliverables
Pages, components, state, and data-fetching logic that pass build and lint, with contracts aligned with the backend.

## Execution Steps

### 1. Follow Architecture and Directories
- Place files per devflow-architecture layering: pages, reusable components, state, API calls, and utilities each in their proper place.
- Distinguish server-rendered from client-interactive components (per the framework's conventions); only interactive components get the client marker.
- Pages carry no heavy business logic; push complex logic down into hooks/service/lib.

### 2. Styling (aligned with devflow-design-style)
- Strictly reference design tokens (color/spacing/radius/font/icon); no hardcoded colors or invented styles.
- Use one unified styling approach (utility classes / CSS-in-JS / CSS Modules, per the tech stack), never mixing several.
- Use one icon library throughout; remove unused imports.
- Cover all interaction states of every component (default/hover/active/disabled/focus).

### 3. Data Fetching and State
- Fetch through the API layer; handle all four states uniformly: loading / empty / error / success.
- Use component state for local state; use a state-management approach for cross-component sharing (choose a lightweight one per the tech stack).
- Handle request errors per the backend's unified error contract and give friendly user feedback.
- Async loops follow the code conventions: use for...of for sequential awaits, Promise.all for independent concurrency, never forEach+async.

### 4. Common Page Templates (by Type)
- **List/table pages**: filters + pagination + sorting + empty state + row actions.
- **Detail pages**: information sections + related data + action area + status display.
- **Form pages**: field validation (frontend validation + backend validation as a backstop) + submit state + error messages + success feedback.
- **Boards/dashboards**: overview cards + data visualization (hand-built per tokens or using the chosen charting approach) + key metrics.
- **Workflow/approval pages**: current status + executable actions (shown/hidden by permission) + history timeline.
- When rendering rich text/Markdown, escape and sanitize properly to prevent XSS.

### 5. Responsive Design and Accessibility
- Adapt to mobile/desktop using the design spec's breakpoints.
- Semantic tags, keyboard focusable, sufficient contrast, complete alt/aria.

### 6. Self-Check
- Remove all unused state/imports/variables.
- Build + lint pass; all four states are present; no console errors; interactions form a complete loop.

## Handoff
- → devflow-backend-dev: API contracts called must be aligned.
- → devflow-testing: frontend interaction paths are the source for smoke scripts.
- Upstream dependencies: devflow-prototype / devflow-design-style / devflow-code-conventions / devflow-tech-stack.

## Key Pitfalls
- Hardcoded styles, invented colors → visual fragmentation, global rework when theming changes.
- Pages connecting directly to the database / stuffed with business logic → broken layering, hard to test, leaks.
- Handling only the success state, missing loading/empty/error → incomplete experience.
- Frontend validation without a backend backstop → can be bypassed, dirty data enters the database.
- Uncleaned imports/state → lint errors, bloated bundle.
- Writing framework APIs from memory → read the docs for the current version first.

## Verification
- Build/lint pass, pages accessible, no console errors.
- Visuals match design tokens; all four states present; interactions form a complete loop (trigger → feedback → result).
- Responsive design and accessibility meet the standard.
