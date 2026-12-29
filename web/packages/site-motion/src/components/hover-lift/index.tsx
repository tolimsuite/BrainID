import { motion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../provider';
import { MOTION_DURATION, MOTION_EASE } from '../../tokens';

export interface HoverLiftProps {
  children: ReactNode;
  className?: string;
  lift?: number;
  scale?: number;
  tapScale?: number;
}

export function HoverLift({
  children,
  className,
  lift = -2,
  scale = 1.015,
  tapScale = 0.985
}: HoverLiftProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();

  return (
    <motion.div
      className={className}
      whileHover={shouldReduceMotion ? undefined : { y: lift, scale }}
      whileTap={shouldReduceMotion ? undefined : { scale: tapScale }}
      transition={{ duration: MOTION_DURATION.fast, ease: MOTION_EASE.standard }}
    >
      {children}
    </motion.div>
  );
}
