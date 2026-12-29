# @brainid/site-motion

Shared motion library for BrainID web applications. It owns the motion tokens, reduced-motion
handling and reusable animation primitives, and provides one consistent API over two engines:

- **Motion** (`motion/react`) for declarative React animations: enter transitions, presence,
  stagger and hover/tap feedback.
- **GSAP** (`gsap` + `@gsap/react`) for timelines, scroll-driven effects, split text, number
  counters and pointer-follow interactions.

Requires React and React DOM **19.3 or newer**. The package exports TypeScript source directly,
like the other `@brainid/*` shared packages.

## Entry points

| Import | Contents |
| --- | --- |
| `@brainid/site-motion` | Tokens, `SiteMotionProvider`, `useReducedMotion`, Motion-backed components and `Presence` |
| `@brainid/site-motion/gsap` | Registered GSAP engine (`gsap`, `useGSAP`, `ScrollTrigger`, `Flip`, `SplitText`) and GSAP-backed components |

The GSAP entry point is separate so applications that only need transforms or page transitions do
not load the GSAP plugins. Do not import `motion` or `gsap` directly in application code.

## Tokens and provider

```tsx
import {
  SiteMotionProvider,
  MOTION_DURATION,
  MOTION_EASE,
  MOTION_DISTANCE,
  MOTION_STAGGER,
  GSAP_EASE
} from '@brainid/site-motion';
```

| Export | Purpose |
| --- | --- |
| `MOTION_DURATION` | Shared durations in seconds: `fast`, `base`, `slow`, `ambient` |
| `MOTION_EASE` | Motion cubic-bezier curves (`emphasized`, `standard`) |
| `GSAP_EASE` | Matching GSAP ease names (`emphasized`, `standard`, `inOut`, `ambient`) |
| `MOTION_DISTANCE` | Shared transform offsets (`xs` to `xl`) |
| `MOTION_STAGGER` | Shared stagger intervals (`fast`, `base`, `slow`) |
| `EMERGE_TRANSITION` / `AMBIENT_GLOW_TRANSITION` | Existing bridge tokens used by `@brainid/site-ui` |
| `useReducedMotion()` | Returns `true` when the OS prefers reduced motion or the provider forces it |
| `prefersReducedMotion()` | Non-hook media-query check for imperative code |
| `reducedMotionDuration(duration, reduced)` | Returns `0` when motion is reduced |
| `SiteMotionProvider` | Wraps Motion's `MotionConfig` and exposes `preference: 'user' \| 'reduce' \| 'no-preference'` |

All components respect `prefers-reduced-motion` on their own. `SiteMotionProvider` is optional; use
it to force a preference for tests, previews or embedded layouts:

```tsx
<SiteMotionProvider preference="user">
  <App />
</SiteMotionProvider>
```

## Motion components

```tsx
import {
  Reveal,
  PageTransition,
  AmbientGlow,
  Stagger,
  StaggerItem,
  Fade,
  Presence,
  HoverLift
} from '@brainid/site-motion';
```

| Component | Behavior |
| --- | --- |
| `Reveal` | Mount enter transition with `direction`, `distance`, `delay` and `duration`; defaults match the original site-ui reveal |
| `PageTransition` | Re-keyed page enter transition (`transitionKey`) |
| `AmbientGlow` | Decorative ambient glow layer (`fixed`, `className`) |
| `Stagger` / `StaggerItem` | Container/child pair that staggers direct items with shared direction and duration |
| `Fade` | Conditional fade in/out through `AnimatePresence` (`show` prop) |
| `Presence` | Re-export of `AnimatePresence` for custom exit animations |
| `HoverLift` | Transform-only hover lift and tap feedback for cards and buttons |

```tsx
<Stagger stagger={0.05}>
  <StaggerItem>
    <StatsCard />
  </StaggerItem>
  <StaggerItem>
    <ActivityCard />
  </StaggerItem>
</Stagger>
```

## GSAP components

```tsx
import {
  AnimatedNumber,
  Cascade,
  Magnetic,
  Parallax,
  ScrollReveal,
  SplitReveal,
  gsap,
  useGSAP,
  ScrollTrigger,
  Flip,
  SplitText
} from '@brainid/site-motion/gsap';
```

| Export | Behavior |
| --- | --- |
| `Cascade` | Mount-time GSAP timeline that staggers direct children or a custom `selector`; `restartKey` replays the sequence and `display: contents` preserves the parent layout |
| `ScrollReveal` | Viewport-triggered reveal through `ScrollTrigger`; `once` defaults to `true` |
| `Parallax` | Scrubbed vertical parallax tied to the scroll position |
| `SplitReveal` | Splits text with `SplitText` (`chars`, `words` or `lines`) and staggers the parts into place; keeps an accessible label |
| `AnimatedNumber` | Tweened number counter with locale/prefix/suffix/decimals or a custom `format` |
| `Magnetic` | Pointer-following transform with `quickTo`-style pointer movement and automatic cleanup |
| `gsap` / `useGSAP` | Registered GSAP instance and React hook for custom timelines inside components |
| `ScrollTrigger` / `Flip` / `SplitText` | GSAP plugins already registered by this package |

```tsx
<ScrollReveal direction="up" start="top 80%">
  <SplitReveal as="h2" by="words">
    One identity across every system
  </SplitReveal>
</ScrollReveal>
```

Every GSAP animation is created inside `useGSAP`, so tweens, ScrollTriggers and SplitText
instances are reverted when the component unmounts or its dependencies change.

## Motion rules

- Animate `transform` and `opacity` only; do not animate layout properties.
- Use the shared tokens instead of local magic numbers.
- Never animate the same element or property with both Motion and GSAP.
- Every animation must land on the final state immediately when motion is reduced.
- Do not run competing animations on the same element, and clean up animations on unmount.

## Verification

From `web/`:

```bash
bun run --filter @brainid/site-motion typecheck
bun run --filter @brainid/site-motion test
```
