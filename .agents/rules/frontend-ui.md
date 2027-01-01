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
- Each app splits its application-owned shell (`web/apps/<app>/src`, excluding generated `.umi`
  files, and `web/packages/*`) out of the vendor-heavy Umi entry into the initial
  `brainid-app-shell` chunk via `optimization.splitChunks` in `config/config.ts`. The plugin
  traverses concatenated module inner modules and obfuscates a chunk only when it contains
  application-owned code whose size is not dwarfed by vendor bytes; vendor-only chunks and the
  vendor part of the Umi entry stay minified for runtime performance.
- Obfuscation is friction, not a security boundary. Browser anti-debug options (`debugProtection`,
  `selfDefending`, `deadCodeInjection`, `disableConsoleOutput`) stay off: they rely on eval or
  `Function`, break debugging and assistive technology, and are bypassable by patching. Keep the
  deterministic obfuscation seed so release builds remain reproducible. Security relies on server
  controls (HttpOnly envelope cookie, CSRF, session revocation), CSP and Origin validation.
- All apps set `devtool: false`; the obfuscator plugin fails the build if any `.map` asset is
  emitted, and nginx never serves source maps.
- Keep `javascript-obfuscator` pinned to an exact version in `web/package.json`; `bunfig.toml`
  declares the same npm mirror registry that the sha512-pinned `bun.lock` records, and the root
  `trustedDependencies` list stays empty so dependency lifecycle scripts do not run. Switching
  registry requires regenerating `bun.lock` and re-running web verification.
- The SPA Content-Security-Policy in `deploy/nginx/http.conf.template` and
  `deploy/nginx/tls.conf.template` must stay identical to `CSP` in
  `crates/brainid-core/src/web.rs` and `SECURITY_DEFENSE_POLICY_DEFAULT_CONTENT` in
  `crates/brainid-core/src/setting/security_setting_constants.rs`: `script-src 'self'` (production
  HTML has no inline scripts), no `'unsafe-eval'`, and `style-src 'unsafe-inline'` only for Ant
  Design CSS-in-JS. The admin-configurable defense policy in MGT overrides only HTML rendered by
  the Rust services; static SPA files served by nginx use the built-in policy.
- Backend-rendered HTML that needs an inline script (the popup completion page) must carry a
  per-response CSPRNG nonce in both the `ContentSecurityPolicyNonce` response extension and the
  script attribute; never add `'unsafe-inline'` or a timestamp "nonce".
- Popup messages must validate `event.origin` against the origin serving the popup URL and
  `event.source` against the popup window, and post with an explicit http(s) `targetOrigin`, never
  `'*'`. Keep the opener only for popups whose protocol returns a result through `postMessage`;
  other links use `noopener`. Do not set `Cross-Origin-Opener-Policy: same-origin` on the
  Authentication Center or User Center: UC identity binding relies on a cross-origin popup keeping
  its opener and returning its result through an origin-validated `postMessage`.
- The nginx TLS template enforces TLS 1.2/1.3, a modern ECDHE/DHE cipher list,
  `ssl_prefer_server_ciphers on`, `ssl_session_tickets off`, a shared session cache and
  `server_tokens off`. HSTS deliberately keeps `max-age=31536000` without `includeSubDomains` or
  `preload` because sibling services on the shared parent domain may still serve plain HTTP; OCSP
  stapling stays disabled until a deployment resolver is configured.
- Login password AES-GCM encryption with the per-request `/public_secret` key is defense-in-depth
  so plaintext passwords stay out of access and proxy logs; it is not a boundary against a
  compromised client or a missing TLS link. Server TLS, CSRF, rate limits and Argon2 verification
  remain the security controls.

## Review

- Confirm no second component library, styling system, animation library, or charting library
  appears in any package manifest, and that `motion` and `gsap` imports live only in
  `@brainid/site-motion`.
- Confirm new UI uses shared tokens, preserves keyboard and ARIA behavior, and honors reduced
  motion.
- Run the rendered-page visual review required by `.agents/rules/frontend-visual-review.md`:
  screenshot every affected route, state, viewport and locale, and obtain five fresh independent
  subagent approvals of the same version before completion.
