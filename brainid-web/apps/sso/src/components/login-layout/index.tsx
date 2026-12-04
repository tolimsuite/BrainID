import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';
import { Card } from '@brainid/share-ui';

import identityIllustration from '../../assets/illustrations/identity.svg';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';
import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

type LoginLayoutProps = {
  institution?: InstitutionSummary;
  size?: 'default' | 'compact';
  footer?: ReactNode;
  children: ReactNode;
};

export function LoginLayout({ institution, size = 'default', footer, children }: LoginLayoutProps) {
  const { t } = useI18n();
  const title =
    institution?.frontTitle || institution?.name || institution?.fullName || t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  const scope = useGsapReveal<HTMLElement>({ opacity: 0, scale: 0.985 });

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand institution={institution} />
        <LocaleButton />
      </header>

      <main
        ref={scope}
        className="mx-auto flex w-full max-w-[96rem] flex-1 items-center justify-center gap-16 px-6 pb-16 lg:justify-between lg:px-10"
      >
        <section className="hidden flex-1 lg:block">
          <div className="max-w-[536px] text-center">
            <h1 className="text-4xl font-bold leading-tight">{t('login.heroTitle')}</h1>
            <p className="mt-4 text-lg text-muted-foreground">{t('login.heroSubtitle')}</p>

            <img src={identityIllustration} alt="" className="mt-8 w-full" />
          </div>
        </section>

        <section className={size === 'compact' ? 'w-full max-w-md' : 'w-full max-w-[760px]'}>
          <Card className="w-full overflow-hidden rounded-2xl border bg-card p-0 shadow-xl">
            {children}
          </Card>
          {footer}
        </section>
      </main>

      <footer className="px-6 pb-6 text-center text-xs text-muted-foreground">BrainID</footer>
    </div>
  );
}
