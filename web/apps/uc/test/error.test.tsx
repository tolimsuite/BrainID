import { I18nProvider } from '@brainid/site-i18n/react';
import { useThemeStore } from '@brainid/site-ui';
import { cleanup, render, screen } from '@testing-library/react';
import type { ReactElement } from 'react';
import { afterEach, describe, expect, it } from 'vitest';

import { i18n } from '../src/locales';
import { ErrorPage, ForbiddenPage, GeneralErrorPage, NotFoundPage } from '../src/modules/error';

function renderPage(page: ReactElement) {
  return render(<I18nProvider i18n={i18n}>{page}</I18nProvider>);
}

afterEach(() => {
  cleanup();
  useThemeStore.setState({ mode: 'system' });
  document.documentElement.removeAttribute('data-theme');
});

describe('error pages', () => {
  it('renders the forbidden page with a link back home', () => {
    renderPage(<ForbiddenPage />);

    expect(screen.getByText('无权限访问')).toBeDefined();
    expect(screen.getByText('你没有访问该页面或执行此操作的权限。')).toBeDefined();
    expect(screen.getByRole('link', { name: '返回首页' }).getAttribute('href')).toBe('/account');
  });

  it('renders the not-found page with a link back to sign-in', () => {
    renderPage(<NotFoundPage />);

    expect(screen.getByText('页面不存在')).toBeDefined();
    expect(screen.getByText('你访问的页面不存在或已被移除。')).toBeDefined();
    expect(screen.getByRole('link', { name: '重新登录' }).getAttribute('href')).toBe(
      '/oauth2/authorization/uc'
    );
  });

  it('renders the general error page', () => {
    renderPage(<GeneralErrorPage />);

    expect(screen.getByText('页面出错了')).toBeDefined();
    expect(screen.getByText(/页面渲染出现异常/)).toBeDefined();
  });

  it('keeps the selected theme on the general error fallback', () => {
    useThemeStore.setState({ mode: 'dark' });
    renderPage(<GeneralErrorPage />);

    expect(document.documentElement.dataset.theme).toBe('dark');
  });

  it('renders an optional error code', () => {
    renderPage(<ErrorPage code="EX900005" />);

    expect(screen.getByText('出错了')).toBeDefined();
    expect(screen.getByText('EX900005')).toBeDefined();
  });
});
