import { motion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../provider';
import { EMERGE_TRANSITION, MOTION_DISTANCE } from '../../tokens';

export interface PageTransitionProps {
  children: ReactNode;
  transitionKey: string;
  className?: string;
}

export function PageTransition({
  children,
  transitionKey,
  className
}: PageTransitionProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();

  return (
    <motion.div
      key={transitionKey}
      className={className}
      initial={shouldReduceMotion ? false : { opacity: 0, y: MOTION_DISTANCE.sm }}
      animate={{ opacity: 1, y: 0 }}
      transition={shouldReduceMotion ? { duration: 0 } : EMERGE_TRANSITION}
    >
      {children}
    </motion.div>
  );
}
