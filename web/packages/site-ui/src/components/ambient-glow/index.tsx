import { motion } from 'motion/react';
import { createStyles } from 'antd-style';
import classNames from 'classnames';
import type { ReactElement } from 'react';

import { AMBIENT_GLOW_TRANSITION, useReducedMotion } from '../../theme/motion';

const useStyles = createStyles(({ css }) => ({
  glow: css({
    position: 'absolute',
    inset: 0,
    zIndex: 0,
    overflow: 'hidden',
    pointerEvents: 'none',
    background:
      'radial-gradient(ellipse at 0% 18%, color-mix(in srgb, var(--brainid-accent) 14%, transparent), transparent 40%), radial-gradient(ellipse at 100% 100%, color-mix(in srgb, var(--brainid-accent) 9%, transparent), transparent 44%)'
  }),
  fixed: css({
    position: 'fixed'
  })
}));

export interface AmbientGlowProps {
  className?: string;
  fixed?: boolean;
}

export function AmbientGlow({ className, fixed = false }: AmbientGlowProps): ReactElement {
  const { styles } = useStyles();
  const shouldReduceMotion = Boolean(useReducedMotion());

  return (
    <motion.div
      aria-hidden="true"
      className={classNames(styles.glow, fixed && styles.fixed, className)}
      initial={false}
      animate={{ opacity: shouldReduceMotion ? 0.62 : [0.45, 0.75, 0.45] }}
      transition={
        shouldReduceMotion
          ? { duration: 0 }
          : AMBIENT_GLOW_TRANSITION
      }
    />
  );
}
