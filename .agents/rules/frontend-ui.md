# Frontend UI Rules

These rules apply to every frontend application and shared UI package in the repository.

## Design System

- Build on one component library and one design-token source. Do not mix component libraries or
  copy primitives from another library.
- Put shared components and tokens in the shared UI package once the frontend exists; app code
  consumes them instead of re-implementing primitives.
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

## App Source Layout

- Keep app source under these top-level buckets in `brainid-web/apps/<app>/src`: `components`,
  `context`, `hooks`, `i18n`, `lib`, `modules`, `routes`, `stores`, and `styles`. Only create a
  bucket when it holds files; do not commit empty directories.
- Keep route definitions in `src/routes`; feature modules do not own router configuration.
- Put app-wide shared components and hooks in `src/components` and `src/hooks`. Promote a shared
  asset or hook out of a module only when at least two modules use it.

## App Page Modules

- Organize each page feature under `src/modules/<feature>/`:
  - `index.tsx` is the page entry. Keep it to layout wiring, early-return states, and composing
    module hooks and components. Do not put field markup, request handlers, or long effects in it.
  - `components/` holds the feature UI, including stateful form and panel components.
  - `hooks/` holds feature-private state, effects, and submit logic as `use-*` modules.
  - `model.ts` holds the feature types, constants, and pure helpers.
  - A subfeature that needs several files may keep its own directory with an `index.tsx` entry.
- Keep everything a module uses inside that module. Do not import between sibling module
  directories.
- Only create `components/` or `hooks/` when they contain files; do not commit empty directories.
- Keep the module `index.tsx` export name stable, such as `LoginPage`, so route entries keep
  resolving the module.
- Data boards live under `src/modules/databoard/<board>/` (for example `modules/databoard/overview`
  and `modules/databoard/security`), monitoring boards under `src/modules/monitor/<board>/` (for
  example `modules/monitor/host`), and both follow the same `index.tsx`/`components`/`hooks`/
  `model.ts` layout.
- Apply this layout when adding or restructuring a page module. Leave untouched modules unchanged.

## Routes

- Keep TanStack file routes in `src/routes` and group them by concern with pathless folders:
  `(auth)/` for sign-in, password reset, MFA, and device-code pages, `(oauth)/` for consent,
  callback, and logout pages, `(errors)/` for error pages, and `(mgt)/` for the
  authenticated management console shell and its pages. Group names never appear in URLs.
- Name each route id with its group path, such as `createFileRoute("/(auth)/login")`.
- Keep route files thin: the route definition, search validation, and wiring to the page module
  entry. Do not put page markup or feature logic in route files. Import page entries as
  `../../modules/<feature>` from grouped folders.
- `__root.tsx` owns the document shell and global chrome and must define the `notFoundComponent`
  and `errorComponent` fallbacks. `index.tsx` owns the `/` entry behavior.

## Motion

- Use one animation engine across the frontend. Do not add a second animation library.
- Animate transform and opacity only; do not animate layout properties.
- Use tokens for durations and easing; do not scatter magic numbers across components.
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

## Review

- Confirm no second component library, styling system, animation library, or charting library
  appears in any package manifest.
- Confirm new UI uses shared tokens, preserves keyboard and ARIA behavior, and honors reduced
  motion.