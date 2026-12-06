import type { ReactNode } from 'react';

import { useGsapReveal, type RevealVars } from '../../hooks/use-gsap-reveal';

type GsapRevealProps = {
  className?: string;
  from?: RevealVars;
  children: ReactNode;
};

export function GsapReveal({ className, from, children }: GsapRevealProps) {
  const scope = useGsapReveal<HTMLDivElement>(from);

  return (
    <div ref={scope} className={className}>
      {children}
    </div>
  );
}
