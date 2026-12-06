import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';
import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

type StatusLayoutProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function StatusLayout({ institution, children }: StatusLayoutProps) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLElement>({ opacity: 0, scale: 0.985 });
  const title =
    institution?.frontTitle || institution?.name || institution?.fullName || t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  return (
    <div className="relative flex min-h-svh flex-col overflow-hidden bg-muted/40">
      <div className="pointer-events-none absolute -left-24 top-1/3 size-72 rounded-full bg-brand/10 blur-3xl" />
      <div className="pointer-events-none absolute -right-24 top-16 size-72 rounded-full bg-brand-muted blur-3xl" />

      <header className="relative flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand institution={institution} />
        <LocaleButton />
      </header>

      <main ref={scope} className="relative flex flex-1 items-center justify-center px-6 pb-20">
        <div className="w-full max-w-md">{children}</div>
      </main>

      <footer className="relative px-6 pb-6 text-center text-xs text-muted-foreground">
        BrainID
      </footer>
    </div>
  );
}
