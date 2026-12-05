import type { ReactNode } from 'react';

import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

type AuthShellProps = {
  label: string;
  children: ReactNode;
};

export function AuthShell({ label, children }: AuthShellProps) {
  return (
    <div className="flex min-h-svh flex-col bg-background">
      <header className="border-b border-border">
        <div className="mx-auto flex h-16 w-full max-w-6xl items-center justify-between border-x border-border px-5">
          <Brand />
          <LocaleButton />
        </div>
      </header>

      <main className="relative flex flex-1 items-center justify-center px-6 py-16">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-[radial-gradient(var(--border)_1px,transparent_1px)] [background-size:20px_20px] opacity-60"
        />
        <div className="relative w-full max-w-sm rounded-xl border border-border bg-card p-8 shadow-sm">
          <p className="text-center font-mono text-[11px] text-muted-foreground">{label}</p>
          <div className="mt-5 flex flex-col items-center gap-3 text-center">{children}</div>
        </div>
      </main>
    </div>
  );
}
