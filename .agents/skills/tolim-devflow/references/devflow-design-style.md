---
name: devflow-design-style
description: "Stage 5 of the devflow methodology — design style and visual standards. Trigger when the system's visual language needs to be determined (colors, typography, border radius, spacing, icons, component styles, dark mode), or the user says \"design style\", \"visual style\", \"color scheme\", \"UI standards\", \"visual language\", or \"design tokens\". Outputs a complete design token system and component style standards to ensure site-wide visual consistency. General methodology, tool-agnostic."
version: 1.0.0
---

# devflow Design Style and Visual Standards

## Positioning
Give the prototype's "structure" a unified "appearance." The essence of a design style is a set of **reusable constraints (design tokens)**: colors, font sizes, spacing, border radius, shadows, icons, component states. Once tokens are defined, the whole site's visuals stay consistent, and multiple developers/AI will not each write their own styles.

## When to use
- The visual language needs to be defined after the prototype is set
- Establishing or unifying a design system
- Component styles need to be aligned to standards

## Deliverables
A "Design Standards / Design Token Document" containing the color palette, typography, spacing, border radius, shadows, icons, component styles, and responsive and dark mode conventions.

## Execution steps

### 1. Establish the design tone
- Product temperament: professional tool / consumer / data-dense / brand-oriented? Set the style accordingly (restrained and neutral vs lively and vivid).
- Reference baseline: If brand guidelines or a reference product exist, extract its design system first (the ui-designer skill can extract from screenshots).

### 2. Define design tokens (core)
- **Colors**: Primary color (brand/actions), neutral colors (background/border/text grays), semantic colors (success green/warning amber/danger red/info blue). For each, provide specific color values and usage scenarios.
- **Typography**: Font family, type scale (e.g., 12/14/16/20/24/32), font weights, line heights.
- **Spacing**: A unified spacing scale (e.g., multiples of 4: 4/8/12/16/24/32).
- **Border radius**: Radius tiers for cards/buttons/inputs.
- **Shadows/elevation**: Elevation levels.
- **Icons**: A unified icon library and size tiers; mixing multiple icon sets is prohibited.

### 3. Component style standards
- For common components (buttons, inputs, cards, tables, tags/badges, modals, navigation, empty/loading/error states), define appearance and interaction states (default/hover/active/disabled/focus).
- Make component token references explicit; do not hardcode specific values.

### 4. Responsiveness and accessibility
- Breakpoint strategy, mobile/desktop layout differences (e.g., desktop sidebar, mobile bottom navigation).
- Adequate contrast (WCAG AA), visible focus, sufficiently large click targets.
- Dark mode (if needed): define dark token mappings.

### 5. Implementation
- Apply tokens to a concrete technical implementation (CSS variables / Tailwind theme / design system files) for direct reference in the frontend stage.
- Record the concrete token values in the "Project Facts File"; the design standards themselves describe methods.

## Handoff
- → devflow-frontend-dev: The frontend strictly references this stage's tokens; creating custom styles is prohibited.
- Upstream dependency: the page structure from devflow-prototype.

## Key pitfalls
- Writing styles directly without defining tokens → colors/spacing vary wildly across the site and are hard to unify.
- Mixing multiple icon libraries → visual fragmentation.
- Components not covering hover/disabled/focus/empty/error states → incomplete interactions and poor accessibility.
- Ignoring contrast and click target size → poor usability.
- Hardcoding token values in components → global rework when changing themes.

## Verification
- All six token categories—color/typography/spacing/border radius/shadow/icons—are present with clear uses.
- Common components all have style and complete interaction state definitions.
- Responsive breakpoints and accessibility (contrast/focus) conventions are defined.
- Tokens can be directly referenced by the frontend.
