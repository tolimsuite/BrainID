import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  AMBIENT_GLOW_TRANSITION,
  EMERGE_TRANSITION,
  MOTION_DISTANCE,
  MOTION_DURATION,
  MOTION_EASE,
  MOTION_STAGGER,
  REDUCED_MOTION_QUERY,
  prefersReducedMotion,
  reducedMotionDuration
} from '../src/tokens';

const originalMatchMedia = window.matchMedia;

afterEach(() => {
  window.matchMedia = originalMatchMedia;
});

describe('motion tokens', () => {
  it('keeps the shared duration, distance and stagger scales', () => {
    expect(MOTION_DURATION).toEqual({
      fast: 0.12,
      base: 0.18,
      slow: 0.28,
      ambient: 12
    });
    expect(MOTION_DISTANCE).toEqual({ xs: 4, sm: 8, md: 16, lg: 24, xl: 32 });
    expect(MOTION_STAGGER).toEqual({ fast: 0.03, base: 0.05, slow: 0.08 });
    expect(EMERGE_TRANSITION.duration).toBe(MOTION_DURATION.slow);
    expect(EMERGE_TRANSITION.ease).toEqual(MOTION_EASE.emphasized);
    expect(AMBIENT_GLOW_TRANSITION.duration).toBe(MOTION_DURATION.ambient);
  });

  it('reads the reduced-motion media query', () => {
    window.matchMedia = vi.fn((query: string) => ({
      matches: query === REDUCED_MOTION_QUERY,
      media: query,
      onchange: null,
      addListener: vi.fn(),
      removeListener: vi.fn(),
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      dispatchEvent: vi.fn()
    })) as unknown as typeof window.matchMedia;

    expect(prefersReducedMotion()).toBe(true);
    expect(window.matchMedia).toHaveBeenCalledWith(REDUCED_MOTION_QUERY);
  });

  it('returns zero duration when motion is reduced', () => {
    expect(reducedMotionDuration(MOTION_DURATION.slow, true)).toBe(0);
    expect(reducedMotionDuration(MOTION_DURATION.slow, false)).toBe(MOTION_DURATION.slow);
  });
});
