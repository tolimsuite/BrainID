export const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)';

export const MOTION_DURATION = {
  fast: 0.12,
  base: 0.18,
  slow: 0.28,
  ambient: 12
} as const;

export const MOTION_EASE = {
  emphasized: [0.16, 1, 0.3, 1],
  standard: [0.4, 0, 0.2, 1]
} as const;

export const MOTION_DISTANCE = {
  xs: 4,
  sm: 8,
  md: 16,
  lg: 24,
  xl: 32
} as const;

export const MOTION_STAGGER = {
  fast: 0.03,
  base: 0.05,
  slow: 0.08
} as const;

export const GSAP_EASE = {
  emphasized: 'power3.out',
  standard: 'power2.out',
  inOut: 'power2.inOut',
  ambient: 'sine.inOut'
} as const;

export const EMERGE_TRANSITION = {
  duration: MOTION_DURATION.slow,
  ease: MOTION_EASE.emphasized
} as const;

export const AMBIENT_GLOW_TRANSITION = {
  duration: MOTION_DURATION.ambient,
  repeat: Number.POSITIVE_INFINITY,
  ease: 'easeInOut'
} as const;

export function prefersReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false;
  }
  return window.matchMedia(REDUCED_MOTION_QUERY).matches;
}

export function reducedMotionDuration(duration: number, reduced: boolean): number {
  return reduced ? 0 : duration;
}
