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

## Structure

- Organize app code by feature module. Keep route definitions in the routing layer; feature
  modules do not own router configuration.
- Keep a feature's components, hooks, and types inside its module. Promote to shared folders only
  when a second module uses them.
- Keep page entries thin: layout wiring, state selection, and composition. Move request handling
  and long effects into hooks.
- Do not create empty directories.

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