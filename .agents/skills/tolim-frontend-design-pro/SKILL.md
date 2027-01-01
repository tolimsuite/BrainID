---
name: tolim-frontend-design-pro
description: Raise frontend and UI design quality with a professional design language spec and an anti-pattern checklist, so AI-generated UI looks intentional and professional, covering audit, polish and critique style design review intents. Use when doing a design review, improving an interface, seeking frontend design advice, making a design look better, or checking design quality. Also use when the user says "review UI design", "improve the interface", "frontend design advice", "make it look better", "check design quality", or mentions /audit, /polish, /critique, /colorize, /animate, /bolder, /quieter, /distill, /delight, /normalize, or /harden.
metadata:
  author: tolim
  version: "1.0.0"
---

A professional frontend design language spec that moves AI-generated UI away from the "same template every time" look.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill; read `AGENTS.md`, `.agents/rules/web-workspace.md`, `.agents/rules/internationalization.md` and `.agents/rules/frontend-ui.md` first. For the mandatory real-page screenshot and five-round fresh independent visual review process, also follow `.agents/rules/frontend-visual-review.md` and the `tolim-frontend-visual-review` skill. The tech stack is fixed at React 19 + Umi Max 4 + Ant Design 6 + Pro Components 3.x; shared components and themes come from `@brainid/site-ui`, and all user-visible copy must come from the `zh-CN` / `en-US` resources of `@brainid/site-i18n`. Use existing design tokens and Ant Design components; do not add fonts, color constants, dependencies, or a second UI library. When the generic guidance below conflicts with repository rules or the design system, the repository wins. Words such as `/audit` in this document are shorthand for user intents, not executable slash commands.

Inspired by [impeccable](https://github.com/pbakaus/impeccable). Originally authored by antonia-sz.

## Common anti-patterns

LLMs learn from the same generic templates, so without guidance they produce the same predictable mistakes:

- Inter font + purple gradients
- Cards nested inside cards inside cards
- Gray text on colored backgrounds
- Bounce/elastic animations (they look dated)

This skill uses a design spec and an anti-pattern checklist to proactively guide AI toward professional design.

## Design principles (core rules)

### Typography

- Use the existing font and font-size tokens from `@brainid/site-ui` / Ant Design; do not introduce fonts yourself
- Establish a typographic scale (modular scale: 1.25 or 1.333)
- Never use more than 2 font families on one page

### Color & Contrast

- Take colors from shared design tokens and support both light and dark themes
- Meet WCAG 2.1 AA contrast; error states must not rely on color alone
- When adding a semantic color, define a token per design system conventions; do not scatter raw color values
- Never use gray text on colored backgrounds

### Spatial Design

- Establish a 4px or 8px base spacing system
- Use whitespace for breathing room; do not crowd elements together
- Content width limits: 65ch for body text, 1280px for wide containers
- Avoid arbitrary padding numbers (13px, 22px)

### Motion Design

- Prefer the design system's motion tokens
- Use cubic-bezier(0.16, 1, 0.3, 1) for easing (fast in, slow out)
- Micro-interaction durations: 100-200ms; page transitions: 300-500ms
- Respect prefers-reduced-motion
- Never use bounce/elastic easing (it looks cheap)
- Never use animations longer than 600ms (too slow)

### Interaction Design

- Focus states must be clearly visible (do not remove the outline)
- Loading states: skeletons over spinners
- Error messages: specific + actionable ("invalid email format" vs "invalid input")
- Never leave a disabled state without explaining why

### UX Writing

- Write copy into both the `zh-CN` and `en-US` resources of `@brainid/site-i18n`; do not hardcode it in components
- Button labels: start with a verb ("Save changes", not "Confirm")
- Empty states: explain why + offer a next step
- Error messages: plain human language, no jargon
- Never use "Please wait..." (say what is actually happening)

## Intent routing

Use these when the user mentions the following words or expressions (they are intent shortcuts, not executable slash commands):

| Command | Function |
|---|---|
| `/audit [component]` | Check accessibility, performance, and responsive issues |
| `/critique [component]` | UX design review: hierarchy, clarity |
| `/polish [component]` | Final polish before release |
| `/distill [component]` | Simplify, remove unnecessary elements |
| `/colorize [component]` | Introduce strategic color |
| `/animate [component]` | Add meaningful motion |
| `/bolder [component]` | Make a flat design bolder |
| `/quieter [component]` | Calm down an overly loud design |
| `/delight [component]` | Add details that bring a smile |
| `/normalize [component]` | Align with design system conventions |
| `/harden [component]` | Add error handling, edge cases and internationalization |

## Execution rules

When the user makes a design-related request:

1. **Apply the design spec automatically**: when generating or modifying UI code, proactively follow the rules above
2. **When you receive these intents**:
   - `/audit`: inspect and list 3-5 concrete issues (with line numbers/component names)
   - `/polish`: output the complete modified code + explain what changed
   - Other commands: first explain what you will change, then output the modified code
3. **Proactively flag anti-patterns**: when you spot anti-patterns in the user's code, point them out briefly
4. **Prefer code**: design advice must land in concrete CSS/code, not stay conceptual

## Example

The user says: "Help me write a login form"

**Output characteristics after applying the spec automatically:**

- Use the existing font and font-size tokens from `@brainid/site-ui` / Ant Design
- Input focus states use shared design tokens or the Ant Design primary color and remain clearly visible
- Button label: "Sign in" rather than "Confirm"
- Error message: "Email format looks incorrect; check the text before and after @" rather than "Invalid input"
- Loading state uses a skeleton, not a spinner
- Spacing uses multiples of 8px (8/16/24/32px)

## Guardrails

- Follow `AGENTS.md` and `.agents/rules/frontend-ui.md`; when generic design advice conflicts with repository rules or the design system, the repository wins
- Do not add fonts, color constants, dependencies, or a second UI library; use existing `@brainid/site-ui` / Ant Design tokens and components
- Write all user-visible copy into the `zh-CN` and `en-US` resources of `@brainid/site-i18n`; do not hardcode it in components
- Prioritize landing design advice as concrete CSS/code, not concepts
- Proactively and briefly flag anti-patterns when you find them
- Words such as `/audit` in this document are intent shortcuts, not executable slash commands
