import { useRef } from 'react';
import type { HTMLAttributes, ReactElement, Ref } from 'react';

import { useReducedMotion } from '../../../provider';
import { EMERGE_TRANSITION, GSAP_EASE, MOTION_DISTANCE, MOTION_STAGGER } from '../../../tokens';
import { SplitText, gsap, useGSAP } from '../../engine';

export type SplitRevealTag = 'span' | 'p' | 'div' | 'h1' | 'h2' | 'h3' | 'h4';
export type SplitRevealBy = 'chars' | 'words' | 'lines';

export interface SplitRevealProps extends Omit<HTMLAttributes<HTMLElement>, 'children'> {
  children: string;
  as?: SplitRevealTag;
  by?: SplitRevealBy;
  delay?: number;
  duration?: number;
  stagger?: number;
  distance?: number;
  start?: string;
  once?: boolean;
}

export function SplitReveal({
  children,
  as: Tag = 'span',
  by = 'words',
  className,
  delay = 0,
  duration = EMERGE_TRANSITION.duration,
  stagger = MOTION_STAGGER.fast,
  distance = MOTION_DISTANCE.sm,
  start = 'top 85%',
  once = true,
  ...rest
}: SplitRevealProps): ReactElement {
  const rootRef = useRef<HTMLElement>(null);
  const textRef = useRef<HTMLSpanElement>(null);
  const shouldReduceMotion = useReducedMotion();

  useGSAP(
    () => {
      const wrapper = rootRef.current;
      const element = textRef.current;
      if (!wrapper || !element) {
        return;
      }
      if (shouldReduceMotion) {
        gsap.set(element, { clearProps: 'opacity,transform' });
        return;
      }
      const split = SplitText.create(element, { type: by, aria: 'auto' });
      const targets = by === 'chars' ? split.chars : by === 'words' ? split.words : split.lines;
      if (targets.length === 0) {
        return;
      }
      const scrollTrigger = once
        ? { trigger: wrapper, start, once: true }
        : { trigger: wrapper, start, once: false, toggleActions: 'play none none reverse' };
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
          scrollTrigger
        }
      );
    },
    {
      dependencies: [
        children,
        shouldReduceMotion,
        by,
        delay,
        duration,
        stagger,
        distance,
        start,
        once
      ],
      scope: rootRef,
      revertOnUpdate: true
    }
  );

  return (
    <Tag ref={rootRef as Ref<never>} className={className} {...rest}>
      <span key={children} ref={textRef}>
        {children}
      </span>
    </Tag>
  );
}
