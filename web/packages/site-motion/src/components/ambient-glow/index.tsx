import { motion } from 'motion/react';
import type { CSSProperties, ReactElement } from 'react';

import { useReducedMotion } from '../../provider';
import { AMBIENT_GLOW_TRANSITION } from '../../tokens';

const GLOW_BACKGROUND =
  'radial-gradient(ellipse at 0% 18%, color-mix(in srgb, var(--brainid-accent) 14%, transparent), transparent 40%), radial-gradient(ellipse at 100% 100%, color-mix(in srgb, var(--brainid-accent) 9%, transparent), transparent 44%)';

const GLOW_STYLE: CSSProperties = {
  position: 'absolute',
  inset: 0,
  zIndex: 0,
  overflow: 'hidden',
  pointerEvents: 'none',
  background: GLOW_BACKGROUND
};

export interface AmbientGlowProps {
  className?: string;
  fixed?: boolean;
}

export function AmbientGlow({ className, fixed = false }: AmbientGlowProps): ReactElement {
  const shouldReduceMotion = useReducedMotion();

  return (
    <motion.div
      aria-hidden="true"
      className={className}
      style={fixed ? { ...GLOW_STYLE, position: 'fixed' } : GLOW_STYLE}
      initial={false}
      animate={{ opacity: shouldReduceMotion ? 0.62 : [0.45, 0.75, 0.45] }}
      transition={shouldReduceMotion ? { duration: 0 } : AMBIENT_GLOW_TRANSITION}
    />
  );
}
