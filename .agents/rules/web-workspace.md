# Web Workspace Rules

These rules apply to the Bun workspace, web applications and shared frontend packages under
`web/`. UI design rules live in `.agents/rules/frontend-ui.md`; rendered-page review lives in
`.agents/rules/frontend-visual-review.md`.

- `web` is a Bun workspaces monorepo; apps live under `web/apps/`, packages
  under `web/packages/`, and the Playwright E2E suite under `web/e2e/`. Run Bun
  commands from `web/` and commit `bun.lock`, not `package-lock.json`.
- Bun manages dependencies and scripts; Node.js 24 remains required to run Umi, Vitest, and
  Playwright. Keep the hoisted `node_modules` layout configured by `bunfig.toml`; Umi's
  `npmClient` option does not accept `bun`, so leave `npmClient: 'npm'` in its config.
- Web verification: run `bun install --frozen-lockfile`, `bun run typecheck`, `bun run test`,
  and `bun run build:api-client` — none are part of `bash scripts/verify-all.sh`.
- E2E smoke: `bun run test:e2e` (workspace `@brainid/e2e`). It expects the Authentication Center
  on `http://localhost:1990`, the User Center on `http://localhost:1989`, and the Admin Console on
  `http://localhost:1898`; sign-in runs through the Authentication Center's login page. Override
  with `BRAINID_E2E_AUTH_URL`, `BRAINID_E2E_MGT_URL`, and `BRAINID_E2E_UC_URL`, and install the
  browser once with `bunx playwright install chromium` or point `BRAINID_E2E_BROWSER_CHANNEL` at
  an installed browser channel (for example `chrome`). The suite signs the administrator in,
  completes the forced password reset when the account is flagged, and then walks every page. Set
  `BRAINID_E2E_ADMIN_PASSWORD` to the administrator's current password and
  `BRAINID_E2E_TARGET_PASSWORD` to the password used after a forced reset. The suite drives the
  UI only; apart from the bootstrapped baseline administrator it needs no pre-populated data.
- `@brainid/api-client` is the checked-in axios client under `web/packages/api-client`
  (`src/` and `entry/api-client.ts`). Keep it in sync with the committed OpenAPI contract and
  verify it with `bun run openapi:check` from `web/` (which runs the Rust
  `openapi-client-check` tool). The entry exports `apiBasePath`; build URLs for endpoints
  outside the contract (login, logout, OTP) from it instead of hardcoding the versioned prefix.
- `web/apps/mgt` is the Admin Console (MGT, Umi Max SPA, port 4300). It signs
  administrators in through the Authentication Center's OIDC provider (registration `mgt`); the
  mgt chain maps the ID token subject to an ADMIN identity. The user table is shared with the
  User Center, so an administrator account can also sign in to the User Center.
  It renders
  a ProLayout side menu derived from the `name`/`icon` metadata in `config/routes.tsx`, and
  reuses the UC auth-state pattern (`AuthProvider`, route guard, 401 handling). Menu routes
  live in `config/routes.tsx`; the menu covers the dashboard, account (users, user groups,
  identity sources), apps (list, groups, create), audit, authentication providers, MFA,
  authentication policies, security
  (administrators, password policy, settings), session monitoring, and settings (geoip, message,
  storage). Each new module adds its menu branch to this file when it lands.
- Frontend apps use React 19 with Umi Max 4 (client-side SPA), Ant Design 6, and Pro
  Components 3.x (3.1.x is the antd 6 line, published under the `beta` tag; the 2.x line only
  supports antd 4/5). Keep every package on one antd major. Shared packages export TypeScript
  source directly; they do not build to `dist/`.
- Production builds run `BrainIdObfuscatorPlugin` from `web/config/obfuscation.ts` through each
  app's Umi `chainWebpack`. It obfuscates application-owned JavaScript chunks (route/layout chunks
  and shared workspace-package chunks) with `javascript-obfuscator`; the vendor-heavy `umi` entry
  and vendor-only chunks stay minified for runtime performance. Keep obfuscation enabled in
  production builds; set `BRAINID_OBFUSCATION=false` only while debugging a local build.
- `@brainid/site-ui` is the shared design system built on Ant Design and Pro Components; theme
  tokens, layout shells, and shared components live there, and app code consumes them instead
  of re-implementing primitives. Its motion components re-export `@brainid/site-motion` for
  backwards compatibility.
- `@brainid/site-motion` is the shared motion library for React and React DOM 19.3 or newer. It
  owns the motion tokens, reduced-motion handling and reusable animation primitives, combining
  Motion (`motion/react`) for declarative enter/exit, presence, stagger and hover/tap feedback
  with GSAP (`gsap` + `@gsap/react`) for timelines, scroll-driven effects, split text, number
  counters and pointer interactions. The package root exports the Motion-backed primitives and
  tokens; `@brainid/site-motion/gsap` exports the registered GSAP engine and GSAP-backed
  components. Do not import `motion` or `gsap` directly in application code, and never animate
  the same element with both engines. Every app root wraps `SiteMotionProvider`; mgt routes use
  the `PageTransition` in `basic-layout`, while UC and auth use their `page-motion-layout`.
  `@brainid/site-ui` `PageContainer` runs its content through `Cascade` so the route transition
  chains into content reveals; tab and detail panels use keyed `PageTransition` transitions.
- `@brainid/site-i18n` is the in-house i18n package; do not add a third-party i18n library.
  It exposes the core API, React bindings under `@brainid/site-i18n/react`, and the Ant Design
  locale mapping under `@brainid/site-i18n/antd`. It resolves the locale on the server from
  the `Locale-x122avmn` cookie and the Accept-Language header, and stores preferences in
  localStorage plus the same cookie so a server render (if added later) and the client agree.
- Locale resources are flat modules of dot-separated keys default-exported from a TypeScript
  file (Ant Design Pro style), for example `export default { 'component.tagSelect.expand': '展开' }`;
  nested message trees are also accepted. Load them with `createObjectLoader` or the `messages`
  option. In `@brainid/site-ui` each locale lives at `src/locales/<locale>/<locale>.ts`
  (for example `src/locales/zh-CN/zh-CN.ts`).
- `@brainid/site-utils` holds the shared browser utilities (cookie, Blob download, clipboard,
  random strings, UUIDs, table sort/filter param converters, tree helpers, shallow object
  `omit`) plus `aesGcmEncrypt`/`aesGcmDecrypt`, which mirror the backend `brainid-support`
  AES-GCM wire format (base64 of a 12-byte IV followed by the ciphertext). Use WebCrypto; do not add
  `crypto-js`, `lodash`, or another utility/crypto library.
- `@brainid/site-authentication` holds the authentication flow: the current user
  (`/session/current_user`), password login (fetch the login secret from `/public_secret`,
  AES-GCM-encrypt the password, POST the form to `/login`), logout, the 401 unauthorized
  handler, and the action filter. React bindings live under `@brainid/site-authentication/react`
  (`AuthProvider`, `useAuth`, `useCurrentUser`, `useIsAuthenticated`). The login routes are
  backend endpoints outside the OpenAPI contract; apps must build those URLs from the
  `apiBasePath` exported by `@brainid/api-client`. Logout uses the unified auth entry
  `/connect/logout`, which is the default logout URL. The defaults in
  `packages/site-authentication/src/constants.ts` are only a fallback.
- `@ahooksjs/use-url-state` only declares React 18 peers; the root `overrides` widens that peer
  edge to React 19. Do not remove the override or bypass installs with legacy peer resolution.
- The root `overrides` also pin patched versions for transitive advisories reported by
  Dependabot (for example the axios 0.27.x copy inside the Umi plugin chain, immer 8,
  maplibre-gl 3, react-router 6.3, and tooling such as glob, minimatch, path-to-regexp,
  esbuild, and terser). Keep them until the upstream packages raise their own floors.
  `elliptic` has no patched release, and react-router advisories above 6.30.x require v7,
  which the Umi webpack build cannot resolve; both are accepted upstream risks.
- Approved web dependencies: `axios` and `qs` for the HTTP runtime; `react`, `react-dom`,
  `antd` 6, `@ant-design/pro-components`, `@ant-design/icons`, `@ant-design/plots`,
  `@ant-design/maps`, `echarts`, `ahooks`, `@ahooksjs/use-url-state`, `antd-style`,
  `antd-img-crop`, `classnames`, `react-fast-marquee` (announcement banner), `motion` and
  `gsap` with `@gsap/react` (shared motion library `@brainid/site-motion`: Motion for
  declarative React transitions and GSAP for timelines, scroll effects, split text, counters and
  pointer interactions; both engines are owned by that package), `lucide-react` (shared UI icons),
  `zustand` (persisted UI preferences), `dayjs` (the date engine Ant Design pickers use;
  picker values are dayjs objects), and `google-libphonenumber` (phone number parsing and
  validation) for frontend code; plus `typescript`, `vitest`, `jsdom`,
  `@testing-library/react`, `@testing-library/jest-dom`, `@testing-library/user-event`,
  `@playwright/test` (E2E smoke), `javascript-obfuscator` (production frontend code
  obfuscation through `web/config/obfuscation.ts`), and `rimraf` for tooling. Do not add another HTTP client,
  i18n library, router, UI, animation, state, icon or charting library without recording the
  decision here. Umi remains the router and `@brainid/site-i18n` the only i18n layer, so do not
  import react-router-dom or i18next. QwenPaw is the visual reference for semantic warm neutral
  surfaces, one orange accent and restrained motion; the shared theme tokens and providers live
  in `@brainid/site-ui/src/theme`, and the motion tokens and primitives live in
  `@brainid/site-motion`. The API client is validated by the Rust `openapi-client-check`
  tool; do not add an external OpenAPI generator.
