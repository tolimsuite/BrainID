import { motion, useReducedMotion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { EMERGE_TRANSITION } from '../../theme/motion';

export interface PageTransitionProps {
  children: ReactNode;
  transitionKey: string;
  className?: string;
}

export function PageTransition({ children, transitionKey, className }: PageTransitionProps): ReactElement {
  const shouldReduceMotion = Boolean(useReducedMotion());

  return (
    <motion.div
      key={transitionKey}
      className={className}
      initial={shouldReduceMotion ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={shouldReduceMotion ? { duration: 0 } : EMERGE_TRANSITION}
    >
      {children}
    </motion.div>
  );
}
