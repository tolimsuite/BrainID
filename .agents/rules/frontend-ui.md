# Frontend UI Rules

These rules apply to every frontend application and shared UI package in the repository.

## Design System

- Build on one component library and one design-token source. Do not mix component libraries or
  copy primitives from another library.
- Put shared components and tokens in the shared UI package; app code consumes them instead of
  re-implementing primitives.
- Extend a library component instead of hand-rolling the same primitive.
- Before adding a UI dependency, confirm the existing library does not already cover the need.
- Keep library and token versions aligned across apps in one place.

## Styling

- Style with the design tokens defined in the shared token source (CSS variables, theme file, or
  the chosen styling system). Do not hard-code colors, spacing, radii, or shadows the theme
  already defines.
- Use one styling approach across the frontend; do not mix competing styling systems.
- Express component variants through the established variant mechanism, not manual class-string
  conditionals.
- Do not override component internals through global selectors; pass the supported props or
  adjust the component source.

## Source Layout

- Follow the frontend workspace layout documented in the repository. Keep app-wide shared
  components and hooks in shared locations and feature code under feature directories.
- Only create a directory when it holds files; do not commit empty directories.
- Promote a shared asset or hook out of a feature only when at least two features use it.

## Feature Modules

- Organize each page feature in its own module directory with:
  - an entry file for layout wiring, early-return states, and composing feature hooks and
    components;
  - `components/` for feature UI, including stateful form and panel components;
  - `hooks/` for feature-private state, effects, and submit logic;
  - a model file for feature types, constants, and pure helpers.
- Keep everything a feature uses inside that feature. Do not import between sibling feature
  modules.
- Keep the feature entry export name stable so route entries keep resolving the module.

## Routes

- Keep route definitions in the router directory defined by the project; group them by concern
  with pathless folders where the router supports it.
- Keep route files thin: the route definition, search validation, and wiring to the feature
  entry. Do not put page markup or feature logic in route files.
- The root route owns the document shell and global chrome and must define not-found and error
  fallbacks.

## Permissions

- Every new Admin Console menu entry, page, or action must declare and check an RBAC permission
  code; use `useAdministratorPermission` and never hardcode role names or bypass backend
  `admin_guard` checks.
- When adding a permission code, update `crates/brainid-core/src/security/admin_rbac.rs`, both
  Fluent message bundles, `apps/brainid-mgt/src/admin_guard.rs`, MGT route/menu/page/action
  checks, and tests. Add a backfill migration for existing roles when introducing a new code.

## Theme

- Every app wraps its root in `SiteThemeProvider` from `@brainid/site-ui`; pass the Ant Design
  locale and keep app-level providers inside it. The provider sets `<html data-theme>` and exposes
  light, dark and system modes through `useThemeStore`.
- Consume the semantic custom properties in `web/packages/site-ui/src/theme/tokens.css` or the Ant
  Design theme tokens. Do not add literal colours for theme-sensitive surfaces. Use
  `SITE_CHART_PALETTE` and `SITE_CHART_RAMP` for chart colours instead of local palettes.
- Use `ThemeToggle` for the mode control and include it somewhere reachable in each app shell.
  Use the shared `AmbientGlow`, `PageTransition`, `Reveal` and other primitives from
  `@brainid/site-motion` for the QwenPaw-inspired motion language rather than importing `motion`
  or `gsap` directly in app code.

## Motion

- Use `@brainid/site-motion` as the only motion layer. Do not import `motion` or `gsap` directly in
  app code.
- Divide engines by responsibility: Motion (`motion/react`) in the package root handles declarative
  React enter/exit, presence, stagger and hover/tap feedback; GSAP (`gsap` + `@gsap/react`) through
  `@brainid/site-motion/gsap` handles timelines, scroll-driven effects, split text, number counters
  and pointer interactions. Never animate the same element or property with both engines.
- Animate transform and opacity only; do not animate layout properties.
- Route-level page transitions belong to the app layouts (`basic-layout` in mgt and
  `page-motion-layout` in UC/auth); `PageContainer` cascades page content, and tab or detail
  panels use keyed `PageTransition` transitions. Do not duplicate route transitions in pages.
- Use tokens from `@brainid/site-motion` for durations, distances, stagger and easing; do not
  scatter magic numbers across components.
- Every animation must respect the user's reduced-motion preference and land on the final state
  instantly when motion is reduced.
- Do not run competing animations on the same element; clean up animations on unmount.

## Charts

- Use one charting library and the shared theme. Do not hard-code chart colors; derive them from
  the token palette, including dark mode.
- Size chart containers with layout classes and give every non-decorative chart an accessible
  label.

## Notifications

- Use the shared notification API for transient messages. Do not build a custom toast, and do
  not use inline banners for transient errors.
- Use severity-appropriate variants and stable identifiers so repeated messages replace instead
  of stacking.

## Accessibility

- Every interactive component must be reachable and operable by keyboard, with visible focus
  states.
- Preserve ARIA attributes, focus management, and keyboard handlers provided by the component
  library.
- Do not remove semantic structure; use landmarks, headings, and labels as intended.
- Meet WCAG 2.1 AA contrast for text and interactive elements.

## Copy and Localization

- Every user-facing string and error message uses the `@brainid/site-i18n` resources in both
  `zh-CN` and `en-US`; do not hardcode display strings in components.
- Pass the Ant Design locale through `SiteThemeProvider` using the `@brainid/site-i18n/antd`
  mapping and resolve the initial locale from the `Locale-x122avmn` cookie/`Accept-Language`.
- Keep API paths derived from `apiBasePath` exported by `@brainid/api-client`; do not hardcode
  the versioned `/apis/brainid.tolim.cn/v1` prefix or login/logout endpoints.

## Build

- Production frontend builds keep `BrainIdObfuscatorPlugin` from `web/config/obfuscation.ts` enabled
  through each app's Umi `chainWebpack`. It must obfuscate application-owned chunks; do not remove or
  bypass it in committed configuration or Docker builds. Leave `BRAINID_OBFUSCATION=false` to
  temporary local debugging only.

## Review

- Confirm no second component library, styling system, animation library, or charting library
  appears in any package manifest, and that `motion` and `gsap` imports live only in
  `@brainid/site-motion`.
- Confirm new UI uses shared tokens, preserves keyboard and ARIA behavior, and honors reduced
  motion.
