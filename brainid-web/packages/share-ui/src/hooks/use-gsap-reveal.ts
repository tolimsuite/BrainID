import { useRef } from 'react';

import { useGSAP } from '@gsap/react';
import gsap from 'gsap';

import { prefersReducedMotion, readMotionTokens } from '../lib/gsap-tokens';

export type RevealVars = {
  opacity?: number;
  x?: number;
  y?: number;
  scale?: number;
};

export function useGsapReveal<T extends HTMLElement>(from: RevealVars = {}) {
  const scope = useRef<T>(null);

  useGSAP(
    () => {
      const element = scope.current;
      if (!element || prefersReducedMotion()) {
        return;
      }
      const { duration, ease } = readMotionTokens();
      gsap.fromTo(
        element,
        { opacity: from.opacity ?? 0, x: from.x ?? 0, y: from.y ?? 0, scale: from.scale ?? 1 },
        { opacity: 1, x: 0, y: 0, scale: 1, duration, ease, clearProps: 'transform' }
      );
    },
    { scope }
  );

  return scope;
}
