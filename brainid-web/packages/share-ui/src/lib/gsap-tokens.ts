import gsap from 'gsap';
import { CustomEase } from 'gsap/CustomEase';

gsap.registerPlugin(CustomEase);

const FALLBACK_DURATION = 0.18;
const FALLBACK_EASE = 'power2.out';

let standardEase: string | undefined;

function registerStandardEase(value: string): string {
  if (standardEase) {
    return standardEase;
  }
  const match = value.match(/cubic-bezier\(([^)]+)\)/);
  const parts = match?.[1]?.split(',').map((part) => Number.parseFloat(part.trim()));
  if (!parts || parts.length !== 4 || !parts.every((part) => Number.isFinite(part))) {
    standardEase = FALLBACK_EASE;
    return standardEase;
  }
  const [x1, y1, x2, y2] = parts;
  CustomEase.create('brainid-standard', `M0,0 C${x1},${y1} ${x2},${y2} 1,1`);
  standardEase = 'brainid-standard';
  return standardEase;
}

export type MotionTokens = {
  duration: number;
  ease: string;
};

export function readMotionTokens(): MotionTokens {
  if (typeof document === 'undefined') {
    return { duration: FALLBACK_DURATION, ease: FALLBACK_EASE };
  }
  const styles = getComputedStyle(document.documentElement);
  const parsed = Number.parseFloat(styles.getPropertyValue('--motion-duration-normal'));
  return {
    duration: Number.isFinite(parsed) ? parsed / 1000 : FALLBACK_DURATION,
    ease: registerStandardEase(styles.getPropertyValue('--motion-ease-standard').trim())
  };
}

export function prefersReducedMotion(): boolean {
  return (
    typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
  );
}
