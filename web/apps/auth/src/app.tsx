import { getAntdLocale } from '@brainid/site-i18n/antd';
import { I18nProvider, useClientLocaleSync, useLocale, useTranslation } from '@brainid/site-i18n/react';
import { SiteMotionProvider } from '@brainid/site-motion';
import { Result } from 'antd';
import { SiteThemeProvider, SystemConfigProvider } from '@brainid/site-ui';
import { Component } from 'react';
import type { ReactNode } from 'react';

import { i18n } from '@/locales';
import { fetchSystemBranding } from '@/system-config';
import '@/styles/global.css';

function GeneralErrorPage(): ReactNode {
  const t = useTranslation();
  const locale = useLocale();
  return (
    <SiteThemeProvider locale={getAntdLocale(locale)}>
      <Result
        status="error"
        title={t('error.generalTitle')}
        subTitle={t('error.generalDescription')}
      />
    </SiteThemeProvider>
  );
}

class ErrorBoundary extends Component<Readonly<{ children: ReactNode }>, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError(): { failed: boolean } {
    return { failed: true };
  }

  render(): ReactNode {
    return this.state.failed ? <GeneralErrorPage /> : this.props.children;
  }
}

function AppShell({ children }: Readonly<{ children: ReactNode }>) {
  useClientLocaleSync();
  const locale = useLocale();

  return (
    <SiteThemeProvider locale={getAntdLocale(locale)}>
      <SiteMotionProvider>
        <SystemConfigProvider loader={fetchSystemBranding}>{children}</SystemConfigProvider>
      </SiteMotionProvider>
    </SiteThemeProvider>
  );
}

export function rootContainer(container: ReactNode) {
  return (
    <I18nProvider i18n={i18n}>
      <ErrorBoundary>
        <AppShell>{container}</AppShell>
      </ErrorBoundary>
    </I18nProvider>
  );
}
