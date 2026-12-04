import { useEffect, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';
import { Card } from '@brainid/share-ui';
import { Building2Icon, KeyRoundIcon, ShieldCheckIcon } from 'lucide-react';

import { useI18n } from '../i18n';
import { Brand } from './brand';
import { LocaleButton } from './locale-button';

type LoginLayoutProps = {
  institution?: InstitutionSummary;
  children: ReactNode;
};

export function LoginLayout({ institution, children }: LoginLayoutProps) {
  const { t } = useI18n();
  const title =
    institution?.frontTitle || institution?.fullName || institution?.name || t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand institution={institution} />
        <LocaleButton />
      </header>

      <main className="mx-auto flex w-full max-w-7xl flex-1 items-center justify-center gap-16 px-6 pb-16 lg:justify-between lg:px-10">
        <section className="hidden max-w-lg flex-1 lg:block">
          <h1 className="text-4xl font-bold leading-tight">{t('login.heroTitle')}</h1>
          <p className="mt-4 text-lg text-muted-foreground">{t('login.heroSubtitle')}</p>

          <ul className="mt-10 space-y-6">
            {[
              {
                Icon: ShieldCheckIcon,
                title: t('login.heroFeatureSecureTitle'),
                description: t('login.heroFeatureSecureDesc')
              },
              {
                Icon: Building2Icon,
                title: t('login.heroFeatureTenantTitle'),
                description: t('login.heroFeatureTenantDesc')
              },
              {
                Icon: KeyRoundIcon,
                title: t('login.heroFeatureSsoTitle'),
                description: t('login.heroFeatureSsoDesc')
              }
            ].map(({ Icon, title, description }) => (
              <li key={title} className="flex gap-4">
                <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-brand-soft text-brand">
                  <Icon className="size-5" />
                </span>
                <div className="space-y-1">
                  <p className="font-semibold">{title}</p>
                  <p className="text-sm leading-6 text-muted-foreground">{description}</p>
                </div>
              </li>
            ))}
          </ul>
        </section>

        <section className="w-full max-w-[760px]">
          <Card className="w-full overflow-hidden rounded-2xl border bg-card p-0 shadow-xl">
            {children}
          </Card>

          {institution?.fullName ? (
            <p className="mt-4 text-center text-xs text-muted-foreground">{institution.fullName}</p>
          ) : null}
        </section>
      </main>

      <footer className="px-6 pb-6 text-center text-xs text-muted-foreground">BrainID</footer>
    </div>
  );
}
