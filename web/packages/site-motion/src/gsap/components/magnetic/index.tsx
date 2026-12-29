import { useRef } from 'react';
import type { PointerEvent as ReactPointerEvent, ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../../provider';
import { GSAP_EASE } from '../../../tokens';
import { gsap, useGSAP } from '../../engine';

export interface MagneticProps {
  children: ReactNode;
  className?: string;
  strength?: number;
}

export function Magnetic({ children, className, strength = 12 }: MagneticProps): ReactElement {
  const rootRef = useRef<HTMLDivElement>(null);
  const shouldReduceMotion = useReducedMotion();
  const { contextSafe } = useGSAP({ scope: rootRef });

  const handlePointerMove = contextSafe((event: ReactPointerEvent<HTMLDivElement>) => {
    const element = rootRef.current;
    if (!element || shouldReduceMotion) {
      return;
    }
    const rect = element.getBoundingClientRect();
    if (rect.width === 0 || rect.height === 0) {
      return;
    }
    const x = ((event.clientX - rect.left) / rect.width - 0.5) * 2 * strength;
    const y = ((event.clientY - rect.top) / rect.height - 0.5) * 2 * strength;
    gsap.to(element, {
      x,
      y,
      duration: 0.25,
      ease: GSAP_EASE.standard,
      overwrite: 'auto'
    });
  });

  const handlePointerLeave = contextSafe(() => {
    const element = rootRef.current;
    if (!element || shouldReduceMotion) {
      return;
    }
    gsap.to(element, {
      x: 0,
      y: 0,
      duration: 0.35,
      ease: GSAP_EASE.emphasized,
      overwrite: 'auto'
    });
  });

  return (
    <div
      ref={rootRef}
      className={className}
      onPointerMove={handlePointerMove}
      onPointerLeave={handlePointerLeave}
    >
      {children}
    </div>
  );
}
