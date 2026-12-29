import { useRef } from 'react';
import type { CSSProperties, ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../../provider';
import { EMERGE_TRANSITION, GSAP_EASE, MOTION_DISTANCE, MOTION_STAGGER } from '../../../tokens';
import { gsap, useGSAP } from '../../engine';

export interface CascadeProps {
  children: ReactNode;
  className?: string;
  selector?: string;
  delay?: number;
  stagger?: number;
  distance?: number;
  duration?: number;
  restartKey?: string | number;
  style?: CSSProperties;
}

export function Cascade({
  children,
  className,
  selector,
  delay = 0,
  stagger = MOTION_STAGGER.base,
  distance = MOTION_DISTANCE.sm,
  duration = EMERGE_TRANSITION.duration,
  restartKey,
  style
}: CascadeProps): ReactElement {
  const rootRef = useRef<HTMLDivElement>(null);
  const shouldReduceMotion = useReducedMotion();

  useGSAP(
    () => {
      const root = rootRef.current;
      if (!root) {
        return;
      }
      const targets = selector
        ? Array.from(root.querySelectorAll<HTMLElement>(selector))
        : Array.from(root.children).filter(
            (child): child is HTMLElement => child instanceof HTMLElement
          );
      if (targets.length === 0) {
        return;
      }
      if (shouldReduceMotion) {
        gsap.set(targets, { clearProps: 'opacity,transform' });
        return;
      }
      gsap.fromTo(
        targets,
        { opacity: 0, y: distance },
        {
          opacity: 1,
          y: 0,
          duration: Math.max(duration, 0),
          delay: Math.max(delay, 0),
          stagger: Math.max(stagger, 0),
          ease: GSAP_EASE.emphasized,
          onComplete: () => gsap.set(targets, { clearProps: 'opacity,transform' })
        }
      );
    },
    {
      dependencies: [
        shouldReduceMotion,
        selector,
        delay,
        stagger,
        duration,
        distance,
        restartKey
      ],
      scope: rootRef,
      revertOnUpdate: true
    }
  );

  return (
    <div ref={rootRef} className={className} style={{ display: 'contents', ...style }}>
      {children}
    </div>
  );
}
