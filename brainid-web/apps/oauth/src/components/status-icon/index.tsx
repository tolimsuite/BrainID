import type { ReactNode } from 'react';

export type StatusTone = 'brand' | 'success' | 'danger' | 'muted';

const TONE_CLASS: Record<StatusTone, string> = {
  brand: 'rounded-2xl bg-brand-soft text-brand',
  success: 'rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400',
  danger: 'rounded-full bg-destructive/10 text-destructive',
  muted: 'rounded-full bg-muted text-muted-foreground'
};

export function StatusIcon({ tone, children }: { tone: StatusTone; children: ReactNode }) {
  return (
    <span className={`grid size-12 place-items-center ${TONE_CLASS[tone]}`} aria-hidden>
      {children}
    </span>
  );
}
