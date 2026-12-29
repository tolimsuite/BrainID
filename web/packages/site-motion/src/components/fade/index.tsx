import { AnimatePresence, motion } from 'motion/react';
import type { ReactElement, ReactNode } from 'react';

import { useReducedMotion } from '../../provider';
import { MOTION_DURATION, MOTION_EASE } from '../../tokens';

export interface FadeProps {
  show: boolean;
  children: ReactNode;
  className?: string;
  duration?: number;
}

export function Fade({
  show,
  children,
  className,
  duration = MOTION_DURATION.base
}: FadeProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();

  return (
    <AnimatePresence initial={false}>
      {show ? (
        <motion.div
          key="fade"
          className={className}
          initial={shouldReduceMotion ? false : { opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={shouldReduceMotion ? undefined : { opacity: 0 }}
          transition={{ duration: shouldReduceMotion ? 0 : duration, ease: MOTION_EASE.standard }}
        >
          {children}
        </motion.div>
      ) : null}
    </AnimatePresence>
  );
}
