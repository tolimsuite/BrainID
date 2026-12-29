import { useRef } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../../provider';
import { MOTION_DISTANCE } from '../../../tokens';
import { gsap, useGSAP } from '../../engine';

export interface ParallaxProps {
  children: ReactNode;
  className?: string;
  distance?: number;
  start?: string;
  end?: string;
}

export function Parallax({
  children,
  className,
  distance = MOTION_DISTANCE.lg,
  start = 'top bottom',
  end = 'bottom top'
}: ParallaxProps): ReactElement {
  const rootRef = useRef<HTMLDivElement>(null);
  const shouldReduceMotion = useReducedMotion();

  useGSAP(
    () => {
      const element = rootRef.current;
      if (!element) {
        return;
      }
      if (shouldReduceMotion) {
        gsap.set(element, { clearProps: 'transform' });
        return;
      }
      const offset = Math.max(distance, 0);
      gsap.fromTo(
        element,
        { y: offset },
        {
          y: -offset,
          ease: 'none',
          scrollTrigger: {
            trigger: element,
            start,
            end,
            scrub: true
          }
        }
      );
    },
    {
      dependencies: [shouldReduceMotion, distance, start, end],
      scope: rootRef,
      revertOnUpdate: true
    }
  );

  return (
    <div ref={rootRef} className={className}>
      {children}
    </div>
  );
}
