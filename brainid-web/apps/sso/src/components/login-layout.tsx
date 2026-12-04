import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';
import { Card, CardContent, cn } from '@brainid/share-ui';

import { useI18n } from '../i18n';
import { Brand } from './brand';
import { LanguageToggle } from './language-toggle';

type LoginLayoutProps = {
  institution?: InstitutionSummary;
  aside?: ReactNode;
  children: ReactNode;
};

export function LoginLayout({ institution, aside, children }: LoginLayoutProps) {
  const { t } = useI18n();
  const title =
    institution?.frontTitle || institution?.fullName || institution?.name || t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  return (
    <div className="flex min-h-svh flex-col bg-muted">
      <header className="flex items-center justify-between gap-3 p-4 md:p-6">
        <Brand institution={institution} />
        <LanguageToggle />
      </header>

      <main className="flex flex-1 items-center justify-center p-4 pb-10 md:p-10">
        <div className={cn('w-full', aside ? 'max-w-4xl' : 'max-w-sm')}>
          <Card className="overflow-hidden p-0">
            <CardContent className={cn('p-0', aside && 'grid md:grid-cols-2')}>
              <div className="p-6 md:p-8">{children}</div>
              {aside ? (
                <div className="relative hidden flex-col items-center justify-center gap-4 border-l bg-muted/50 p-8 md:flex">
                  {aside}
                </div>
              ) : null}
            </CardContent>
          </Card>

          {institution?.fullName ? (
            <p className="mt-4 text-center text-xs text-muted-foreground">{institution.fullName}</p>
          ) : null}
        </div>
      </main>
    </div>
  );
}
