import { useRef } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { getMotionOffset } from '../../../direction';
import type { MotionDirection } from '../../../direction';
import { useReducedMotion } from '../../../provider';
import { EMERGE_TRANSITION, GSAP_EASE, MOTION_DISTANCE } from '../../../tokens';
import { gsap, useGSAP } from '../../engine';

export interface ScrollRevealProps {
  children: ReactNode;
  className?: string;
  direction?: MotionDirection;
  distance?: number;
  duration?: number;
  delay?: number;
  start?: string;
  once?: boolean;
}

export function ScrollReveal({
  children,
  className,
  direction = 'up',
  distance = MOTION_DISTANCE.md,
  duration = EMERGE_TRANSITION.duration,
  delay = 0,
  start = 'top 85%',
  once = true
}: ScrollRevealProps): ReactElement {
  const rootRef = useRef<HTMLDivElement>(null);
  const shouldReduceMotion = useReducedMotion();

  useGSAP(
    () => {
      const element = rootRef.current;
      if (!element) {
        return;
      }
      if (shouldReduceMotion) {
        gsap.set(element, { clearProps: 'opacity,transform' });
        return;
      }
      const offset = getMotionOffset(direction, distance);
      const scrollTrigger = once
        ? { trigger: element, start, once: true }
        : { trigger: element, start, once: false, toggleActions: 'play none none reverse' };
      gsap.fromTo(
        element,
        { opacity: 0, x: offset.x, y: offset.y },
        {
          opacity: 1,
          x: 0,
          y: 0,
          duration: Math.max(duration, 0),
          delay: Math.max(delay, 0),
          ease: GSAP_EASE.emphasized,
          scrollTrigger
        }
      );
    },
    {
      dependencies: [shouldReduceMotion, direction, distance, duration, delay, start, once],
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
