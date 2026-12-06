import { useEffect, type CSSProperties, type ReactNode } from 'react';

import type { InstitutionSummary } from '@brainid/authentication';
import { Card, cn } from '@brainid/share-ui';

import identityIllustration from '../../assets/illustrations/identity.svg';
import type { LoginBranding } from '../../utils/branding';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';
import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

type LoginLayoutProps = {
  institution?: InstitutionSummary;
  branding?: LoginBranding | null;
  size?: 'default' | 'compact';
  footer?: ReactNode;
  children: ReactNode;
};

export function LoginLayout({
  institution,
  branding,
  size = 'default',
  footer,
  children
}: LoginLayoutProps) {
  const { t } = useI18n();
  const title =
    branding?.displayName ||
    institution?.frontTitle ||
    institution?.name ||
    institution?.fullName ||
    t('app.name');

  useEffect(() => {
    document.title = `${title} · ${t('app.subtitle')}`;
  }, [title, t]);

  const customCss = branding?.customCss;

  useEffect(() => {
    if (!customCss) {
      return undefined;
    }
    const styleElement = document.createElement('style');
    styleElement.setAttribute('data-login-branding', 'true');
    styleElement.textContent = customCss;
    document.head.appendChild(styleElement);
    return () => styleElement.remove();
  }, [customCss]);

  const brandStyle = {
    '--brand': branding?.primaryColor,
    '--login-background': branding?.backgroundColor
  } as CSSProperties;

  const scope = useGsapReveal<HTMLElement>({ opacity: 0, scale: 0.985 });

  return (
    <div
      className={cn(
        'flex min-h-svh flex-col',
        branding?.backgroundColor ? 'bg-[var(--login-background)]' : 'bg-muted/40'
      )}
      style={brandStyle}
    >
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand institution={institution} branding={branding} />
        <LocaleButton />
      </header>

      <main
        ref={scope}
        className="mx-auto flex w-full max-w-[96rem] flex-1 items-center justify-center gap-16 px-6 pb-16 lg:justify-between lg:px-10"
      >
        <section className="hidden flex-1 lg:block">
          <div className="max-w-[536px] text-center">
            <p className="text-4xl font-bold leading-tight">{t('login.heroTitle')}</p>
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

      <footer className="px-6 pb-6 text-center text-xs text-muted-foreground">
        {branding?.footerText || 'BrainID'}
      </footer>
    </div>
  );
}
