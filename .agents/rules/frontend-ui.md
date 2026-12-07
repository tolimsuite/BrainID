# Frontend UI Rules

These rules apply to the frontend under `brainid-web`, including the shared UI package
`@brainid/share-ui` in `packages/share-ui` and page components in `apps/*`.

## Mandatory Base

- Build every UI on **shadcn/ui** with the fixed preset:
  `npx shadcn@latest init --preset b1Yobvg0G --base ui-sdk --template vite`.
- Treat this preset as immutable. Do not change the preset id, the `ui-sdk` base, the `vite`
  template, or any value it generates: `style: ui-sdk-nova`, `baseColor: mist`,
  `menuColor: default`, `menuAccent: subtle`, `iconLibrary: lucide`, `rtl: false`, CSS variables,
  the Raleway font, and the `shadcn/tailwind.css` import.
- The SCSS build order (Sass → postcss-import → Tailwind) and the monorepo package aliases are the
  only allowed adaptations. Do not replace them with the template's CSS or `@tailwindcss/vite`.
- Add components with the `shadcn` CLI using the `components.json` in `packages/share-ui`, and
  commit the generated source. Do not hand-edit preset configuration.
- When a page or composition needs a component that
  `packages/share-ui/src/components/ui` does not provide yet, add it with the official shadcn CLI
  from `packages/share-ui` (for example `npx shadcn@latest add badge progress`). Do not hand-write
  the primitive, copy it from another component library, or import it from a package outside
  `@brainid/share-ui`.
- Do not add a second component library, including Ant Design, MUI, Chakra UI, Element Plus,
  NG-ZORRO, and Bootstrap. Do not copy components from them.
- Do not hand-roll a primitive that shadcn/ui already provides; extend the generated component
  instead.

## Structure

- Keep generated shadcn/ui components in `packages/share-ui/src/components/ui`.
- Put shared compositions such as layout, table, form, empty state, and error page in
  `packages/share-ui/src/components`. Keep app-specific compositions in the app.
- Keep the `cn` helper (clsx + tailwind-merge) in `packages/share-ui/src/lib/utils.ts`; do not
  duplicate it per app.
- Use `lucide-react` for icons.

## App Page Modules

- Organize each page feature under `brainid-web/apps/<app>/src/modules/<feature>/`:
  - `index.tsx` is the page entry. Keep it to layout wiring, early-return states, and composing
    module hooks and components. Do not put field markup, request handlers, or long effects in it.
  - `components/` holds the feature UI, including stateful form and panel components.
  - `hooks/` holds feature-private state, effects, and submit logic as `use-*` modules.
  - `model.ts` holds the feature types, constants, and pure helpers.
  - A subfeature that needs several files may keep its own directory with an `index.tsx` entry.
- Keep route definitions in `src/routes`; page modules do not own router configuration.
- Keep everything a module uses inside that module. Promote a component or hook to `src/components`
  or `src/hooks` only when at least two modules use it. Do not import between sibling module
  directories.
- Only create `components/` or `hooks/` when they contain files; do not commit empty directories.
- Keep the existing module `index.tsx` export name, such as `LoginPage`, so lazy routes keep
  resolving `import('../../modules/<feature>')`.
- Apply this layout when adding or restructuring a page module. Leave untouched modules unchanged.

## Styling

- Author styles in SCSS only, starting from `packages/share-ui/src/styles/globals.scss`. Do not add
  `.css` files.
- Build order is Sass, then `postcss-import`, then Tailwind via `@tailwindcss/postcss`. Do not use
  `@tailwindcss/vite` to process `.scss` directly.
- Import `tw-animate-css` as `@import url('tw-animate-css/dist/tw-animate.css')` so Sass leaves it
  for PostCSS. Do not let Sass resolve or inline it.
- Style with Tailwind utilities and the semantic tokens defined as CSS variables in the SCSS entry.
- Do not hard-code colors, spacing, or radii that the theme already defines.
- Express variants with CVA. Do not build variant class strings with manual conditionals.
- Do not override component internals through global CSS selectors. Pass `className` or adjust the
  component source instead.

## Motion

- Use GSAP (`gsap` with `@gsap/react` `useGSAP`) for every transition and orchestration effect:
  route and page enters, tab panel switches, asynchronous state reveals, and progress or loading
  transitions.
- Do not add `motion` (Framer Motion) or any other animation library. GSAP is the only animation
  engine.
- Match motion to spatial context: page content fades with a subtle scale, tab panels slide
  horizontally in the switching direction, and overlays fade or scale in. Do not apply the same
  vertical offset to unrelated elements.
- Keep GSAP usage in shared animated components under `packages/share-ui` or in the owning feature
  component. Do not create a separate animation wrapper package.
- Keep preset component micro-states (hover, focus, disabled, checked) on their bundled Tailwind
  `transition-*` utilities. The shadcn preset is immutable; do not rewrite preset components with
  GSAP. Third-party components such as Sonner keep their own CSS animations.
- Read durations and easing from the CSS variables in `packages/share-ui/src/styles/globals.scss`
  through `readMotionTokens()`; register the easing once from `--motion-ease-standard` with
  `CustomEase`. Do not scatter magic numbers across components.
- Every animation must respect `prefers-reduced-motion`: use `prefersReducedMotion()` or
  `gsap.matchMedia()` with a `reduce` branch that applies the final state instantly.
- Animate `transform` and `opacity` only; do not animate layout properties. Progress bars scale an
  inner element with `scaleX`.
- Do not run two competing animations on the same element. Kill tweens and matchMedia contexts when
  a component unmounts.

## Charts

- Build charts with `EChart` from `@brainid/share-ui`. Do not add another chart library.
- Chart colors come from `--chart-1` to `--chart-5` and the shared palette. Do not hard-code chart
  colors or duplicate the ECharts theme.
- `EChart` derives the theme from CSS variables and re-themes on dark-mode changes. Keep app code
  free of per-chart theme wiring.
- Size the container with `className` and set `ariaLabel` on every non-decorative chart.

## Notifications

- Use the official shadcn Sonner toast from `@brainid/share-ui`: the `Toaster` component and the
  `toast` API. Do not build or use a custom toast viewport.
- Mount `Toaster` once in each app root with
  `<Toaster position="top-right" richColors closeButton offset={16} />`. Toasts render in the
  top-right corner. Do not use inline banners, alert strips, or block-level error boxes for
  transient messages.
- Use `toast.success`, `toast.info`, `toast.warning`, and `toast.error` for severity. Pass
  `description` for supporting text.
- Use a stable `id` so repeated messages replace the previous toast instead of stacking. Use
  `duration` for errors that must stay visible longer.
- Use `action: { label, onClick }` when the user can recover, such as retrying.
- Persistent page states, such as invalid tickets or 404 pages, may render inline content, but their
  error details must also be raised as a toast.

## Accessibility

- Keep the `@ui-sdk/react` primitive behavior intact. Do not remove ARIA attributes, focus
  management, or keyboard handlers.
- Every interactive component must be reachable and operable by keyboard.

## Dependencies

- Before adding a UI dependency, confirm shadcn/ui or `@ui-sdk/react` does not already cover the
  need.
- Keep Tailwind CSS, `@ui-sdk/react`, and shadcn versions aligned with
  `packages/share-ui/package.json`.

## Review

- Confirm the shadcn preset (`b1Yobvg0G`, `ui-sdk`, `ui-sdk-nova`, `mist`) and its generated theme
  are unchanged.
- Confirm no second component library appears in any `package.json` under `brainid-web`.
- Confirm new UI uses shadcn/ui components or documented extensions of them.
- Confirm styling uses theme tokens, SCSS sources, and preserves keyboard and ARIA behavior.
- Confirm `npm run styles:check --workspace @brainid/share-ui` passes when styles change.
- Confirm transitions use GSAP through `useGSAP` or the shared helpers, preset micro-states keep
  Tailwind transitions, and `prefers-reduced-motion` is honored.
- Confirm charts use `EChart`, theme tokens, and no additional chart library.
- Confirm transient messages use top-right toasts instead of inline banners.
- Confirm new or restructured page modules follow the App Page Modules layout.
