import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { useI18n } from '../i18n';
import { Brand } from './brand';
import { LanguageToggle } from './language-toggle';

type AuthShellProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function AuthShell({ institution, children }: AuthShellProps) {
  const { t } = useI18n();
  const title =
    institution?.frontTitle || institution?.fullName || institution?.name || t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/30">
      <header className="flex items-center justify-between gap-3 p-4 sm:p-6">
        <Brand institution={institution} />
        <LanguageToggle />
      </header>

      <main className="flex flex-1 items-start justify-center p-4 pt-6 sm:items-center sm:pt-4">
        <div className="w-full max-w-sm rounded-xl border bg-card p-6 text-card-foreground shadow-sm">
          {children}
        </div>
      </main>

      {institution?.fullName ? (
        <footer className="p-4 text-center text-xs text-muted-foreground">
          {institution.fullName}
        </footer>
      ) : null}
    </div>
  );
}
