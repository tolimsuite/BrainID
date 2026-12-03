import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { useI18n } from '../i18n';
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
        <div className="flex min-w-0 items-center gap-3">
          {institution?.logo ? (
            <img src={institution.logo} alt="" className="size-9 rounded-lg object-contain" />
          ) : (
            <div className="grid size-9 place-items-center rounded-lg bg-primary text-sm font-semibold text-primary-foreground">
              B
            </div>
          )}
          <div className="min-w-0">
            <p className="truncate text-sm font-semibold">{title}</p>
            <p className="truncate text-xs text-muted-foreground">
              {institution?.description || t('app.subtitle')}
            </p>
          </div>
        </div>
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
