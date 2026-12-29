import { useMemo, useRef } from 'react';
import type { ReactElement } from 'react';

import { useReducedMotion } from '../../../provider';
import { EMERGE_TRANSITION, GSAP_EASE } from '../../../tokens';
import { gsap, useGSAP } from '../../engine';

export interface AnimatedNumberProps {
  value: number;
  from?: number;
  duration?: number;
  delay?: number;
  decimals?: number;
  locale?: string;
  prefix?: string;
  suffix?: string;
  format?: (value: number) => string;
  className?: string;
  ariaLabel?: string;
}

export function AnimatedNumber({
  value,
  from = 0,
  duration = EMERGE_TRANSITION.duration,
  delay = 0,
  decimals = 0,
  locale,
  prefix = '',
  suffix = '',
  format,
  className,
  ariaLabel
}: AnimatedNumberProps): ReactElement {
  const ref = useRef<HTMLSpanElement>(null);
  const shouldReduceMotion = useReducedMotion();
  const formatter = useMemo(() => {
    if (format) {
      return format;
    }
    const numberFormat = new Intl.NumberFormat(locale, {
      minimumFractionDigits: decimals,
      maximumFractionDigits: decimals
    });
    return (next: number) => `${prefix}${numberFormat.format(next)}${suffix}`;
  }, [format, prefix, suffix, locale, decimals]);

  useGSAP(
    () => {
      const element = ref.current;
      if (!element) {
        return;
      }
      const render = (next: number) => {
        element.textContent = formatter(next);
      };
      if (shouldReduceMotion || duration <= 0) {
        render(value);
        return;
      }
      const state = { value: from };
      render(from);
      gsap.to(state, {
        value,
        duration: Math.max(duration, 0),
        delay: Math.max(delay, 0),
        ease: GSAP_EASE.emphasized,
        onUpdate: () => render(state.value),
        onComplete: () => render(value)
      });
    },
    {
      dependencies: [value, from, duration, delay, shouldReduceMotion, formatter],
      revertOnUpdate: true
    }
  );

  return (
    <span ref={ref} className={className} aria-label={ariaLabel}>
      {formatter(value)}
    </span>
  );
}
