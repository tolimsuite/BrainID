export { useReducedMotion } from 'motion/react';

export const MOTION_DURATION = {
  fast: 0.12,
  base: 0.18,
  slow: 0.28,
  ambient: 12
} as const;

export const EMERGE_TRANSITION = {
  duration: MOTION_DURATION.slow,
  ease: [0.16, 1, 0.3, 1]
} as const;

export const AMBIENT_GLOW_TRANSITION = {
  duration: MOTION_DURATION.ambient,
  repeat: Number.POSITIVE_INFINITY,
  ease: 'easeInOut'
} as const;
