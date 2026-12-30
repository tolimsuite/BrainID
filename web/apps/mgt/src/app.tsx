import { getAntdLocale } from '@brainid/site-i18n/antd';
import { I18nProvider, useClientLocaleSync, useLocale } from '@brainid/site-i18n/react';
import { AuthProvider } from '@brainid/site-authentication/react';
import { SiteMotionProvider } from '@brainid/site-motion';
import { SiteThemeProvider, SystemConfigProvider } from '@brainid/site-ui';
import { App } from 'antd';
import { Component } from 'react';
import type { ReactNode } from 'react';

import { AdministratorPermissionProvider } from '@/components/administrator-permission';
import { RouteGuard } from '@/components/route-guard';
import { useApiErrorFeedback, useUnauthorizedRedirect } from '@/hooks';
import { i18n } from '@/locales';
import { fetchSystemBranding } from '@/system-config';
import { GeneralErrorPage } from '@/modules/error';
import { authService } from '@/requests';
import '@/styles/global.css';

class ErrorBoundary extends Component<Readonly<{ children: ReactNode }>, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError(): { failed: boolean } {
    return { failed: true };
  }

  render(): ReactNode {
    return this.state.failed ? <GeneralErrorPage /> : this.props.children;
  }
}

function ApiErrorFeedback(): null {
  useApiErrorFeedback();
  return null;
}

function AppShell({ children }: Readonly<{ children: ReactNode }>) {
  useClientLocaleSync();
  useUnauthorizedRedirect();
  const locale = useLocale();

  return (
    <SiteThemeProvider locale={getAntdLocale(locale)}>
      <SiteMotionProvider>
        <SystemConfigProvider loader={fetchSystemBranding}>
          <App>
            <ApiErrorFeedback />
            <AuthProvider service={authService}>
              <AdministratorPermissionProvider>
                <RouteGuard>{children}</RouteGuard>
              </AdministratorPermissionProvider>
            </AuthProvider>
          </App>
        </SystemConfigProvider>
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
