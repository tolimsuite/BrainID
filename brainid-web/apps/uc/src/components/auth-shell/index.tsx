import type { ReactNode } from 'react';

import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

type AuthShellProps = {
  children: ReactNode;
};

export function AuthShell({ children }: AuthShellProps) {
  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="mx-auto flex w-full max-w-md flex-1 items-center justify-center px-6 pb-16">
        <div className="w-full rounded-2xl border border-border bg-card p-8 shadow-xl">
          <div className="flex flex-col items-center gap-3 text-center">{children}</div>
        </div>
      </main>
    </div>
  );
}
