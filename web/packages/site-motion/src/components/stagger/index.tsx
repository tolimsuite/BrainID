import { motion } from 'motion/react';
import { createContext, useContext, useMemo } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { getMotionOffset } from '../../direction';
import type { MotionDirection } from '../../direction';
import { useReducedMotion } from '../../provider';
import { EMERGE_TRANSITION, MOTION_DISTANCE, MOTION_STAGGER } from '../../tokens';

interface StaggerContextValue {
  reducedMotion: boolean;
  direction: MotionDirection;
  distance: number;
  duration: number;
}

const StaggerContext = createContext<StaggerContextValue>({
  reducedMotion: false,
  direction: 'up',
  distance: MOTION_DISTANCE.sm,
  duration: EMERGE_TRANSITION.duration
});

export interface StaggerProps {
  children: ReactNode;
  className?: string;
  stagger?: number;
  delay?: number;
  direction?: MotionDirection;
  distance?: number;
  duration?: number;
}

export function Stagger({
  children,
  className,
  stagger = MOTION_STAGGER.base,
  delay = 0,
  direction = 'up',
  distance = MOTION_DISTANCE.sm,
  duration = EMERGE_TRANSITION.duration
}: StaggerProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();
  const contextValue = useMemo(
    () => ({
      reducedMotion: shouldReduceMotion,
      direction,
      distance,
      duration
    }),
    [shouldReduceMotion, direction, distance, duration]
  );

  return (
    <StaggerContext.Provider value={contextValue}>
      <motion.div
        className={className}
        initial="hidden"
        animate="visible"
        variants={{
          hidden: {},
          visible: {
            transition: {
              staggerChildren: shouldReduceMotion ? 0 : Math.max(stagger, 0),
              delayChildren: shouldReduceMotion ? 0 : Math.max(delay, 0)
            }
          }
        }}
      >
        {children}
      </motion.div>
    </StaggerContext.Provider>
  );
}

export interface StaggerItemProps {
  children: ReactNode;
  className?: string;
}

export function StaggerItem({ children, className }: StaggerItemProps): ReactElement {
  const { reducedMotion, direction, distance, duration } = useContext(StaggerContext);
  const offset = getMotionOffset(direction, distance);

  return (
    <motion.div
      className={className}
      variants={{
        hidden: reducedMotion ? { opacity: 1, x: 0, y: 0 } : { opacity: 0, ...offset },
        visible: {
          opacity: 1,
          x: 0,
          y: 0,
          transition: reducedMotion
            ? { duration: 0 }
            : { duration, ease: EMERGE_TRANSITION.ease }
        }
      }}
    >
      {children}
    </motion.div>
  );
}
