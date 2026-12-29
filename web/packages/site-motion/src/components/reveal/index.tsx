import { motion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { getMotionOffset } from '../../direction';
import type { MotionDirection } from '../../direction';
import { useReducedMotion } from '../../provider';
import { EMERGE_TRANSITION, MOTION_DISTANCE } from '../../tokens';

export interface RevealProps {
  children: ReactNode;
  className?: string;
  delay?: number;
  direction?: MotionDirection;
  distance?: number;
  duration?: number;
}

export function Reveal({
  children,
  className,
  delay = 0,
  direction = 'up',
  distance = MOTION_DISTANCE.sm,
  duration = EMERGE_TRANSITION.duration
}: RevealProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();
  const offset = getMotionOffset(direction, distance);

  return (
    <motion.div
      className={className}
      initial={shouldReduceMotion ? false : { opacity: 0, ...offset }}
      animate={{ opacity: 1, x: 0, y: 0 }}
      transition={
        shouldReduceMotion
          ? { duration: 0 }
          : {
              duration,
              ease: EMERGE_TRANSITION.ease,
              delay: Math.min(Math.max(delay, 0), 0.2)
            }
      }
    >
      {children}
    </motion.div>
  );
}
