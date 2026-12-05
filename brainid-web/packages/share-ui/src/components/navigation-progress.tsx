import * as React from 'react';
import { useGSAP } from '@gsap/react';
import gsap from 'gsap';
import { cn } from 'cn';

import { prefersReducedMotion, readMotionTokens } from '../lib/gsap-tokens';

type NavigationProgressProps = {
  active: boolean;
  ariaLabel?: string;
  className?: string;
};

function NavigationProgress({ active, ariaLabel = 'Loading', className }: NavigationProgressProps) {
  const [visible, setVisible] = React.useState(active);
  const [value, setValue] = React.useState(active ? 12 : 0);
  const barRef = React.useRef<HTMLDivElement>(null);

  React.useEffect(() => {
    if (active) {
      setVisible(true);
      setValue((current) => (current >= 100 || current === 0 ? 12 : current));
      return;
    }
    setValue((current) => (current > 0 ? 100 : 0));
  }, [active]);

  React.useEffect(() => {
    if (!active) {
      return;
    }
    const timer = window.setInterval(() => {
      setValue((current) => Math.min(90, current + Math.max((90 - current) * 0.16, 2)));
    }, 200);
    return () => window.clearInterval(timer);
  }, [active]);

  React.useEffect(() => {
    if (active || !visible) {
      return;
    }
    const styles = getComputedStyle(document.documentElement);
    const slow = Number.parseFloat(styles.getPropertyValue('--motion-duration-slow'));
    const timer = window.setTimeout(
      () => {
        setVisible(false);
        setValue(0);
      },
      Number.isFinite(slow) ? slow : 260
    );
    return () => window.clearTimeout(timer);
  }, [active, visible]);

  useGSAP(
    () => {
      const bar = barRef.current;
      if (!bar) {
        return;
      }
      const scaleX = value / 100;
      const opacity = value >= 100 ? 0 : 1;
      if (prefersReducedMotion()) {
        gsap.set(bar, { scaleX, opacity });
        return;
      }
      const { duration, ease } = readMotionTokens();
      gsap.to(bar, { scaleX, opacity, duration, ease, overwrite: true });
    },
    { dependencies: [value], revertOnUpdate: false }
  );

  if (!visible) {
    return null;
  }

  return (
    <div
      role="progressbar"
      aria-label={ariaLabel}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(value)}
      data-slot="navigation-progress"
      className={cn(
        'pointer-events-none fixed inset-x-0 top-0 z-50 h-0.5 overflow-hidden bg-primary/15',
        className
      )}
    >
      <div
        ref={barRef}
        className="h-full w-full origin-left scale-x-0 rounded-r-full bg-primary opacity-0"
      />
    </div>
  );
}

export { NavigationProgress };
