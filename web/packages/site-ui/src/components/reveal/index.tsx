import { motion, useReducedMotion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { EMERGE_TRANSITION } from '../../theme/motion';

export interface RevealProps {
  children: ReactNode;
  className?: string;
  delay?: number;
}

export function Reveal({ children, className, delay = 0 }: RevealProps): ReactElement {
  const shouldReduceMotion = Boolean(useReducedMotion());

  return (
    <motion.div
      className={className}
      initial={shouldReduceMotion ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={
        shouldReduceMotion
          ? { duration: 0 }
          : { ...EMERGE_TRANSITION, delay: Math.min(delay, 0.2) }
      }
    >
      {children}
    </motion.div>
  );
}
