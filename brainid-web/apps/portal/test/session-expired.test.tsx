import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { buildLoginHref } from '../src/modules/session-expired/model';
import { SessionExpiredPage } from '../src/modules/session-expired';
import { redirectTo } from '../src/modules/session-expired/requests';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

vi.mock('../src/modules/session-expired/requests', () => ({
  redirectTo: vi.fn()
}));

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <SessionExpiredPage />
    </I18nProvider>
  );
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  window.history.replaceState({}, '', '/');
});

describe('buildLoginHref', () => {
  it('drops the redirect_uri when it points at the origin root', () => {
    expect(buildLoginHref('http://localhost:3000/', 'http://localhost:3000/')).toBe('/login');
  });

  it('drops the redirect_uri when absent', () => {
    expect(buildLoginHref(undefined, 'http://localhost:3000/')).toBe('/login');
  });

  it('keeps other redirect_uri values', () => {
    expect(buildLoginHref('https://app.example.com/callback', 'http://localhost:3000/')).toBe(
      '/login?redirect_uri=https%3A%2F%2Fapp.example.com%2Fcallback'
    );
  });
});

describe('SessionExpiredPage', () => {
  it('opens the session expired warning', async () => {
    window.history.replaceState({}, '', '/session-expired');
    renderPage();

    const dialog = await screen.findByRole('dialog');
    expect(dialog.textContent).toContain('会话过期');
    expect(dialog.textContent).toContain('您的登录信息已过期，请重新登录。');
  });

  it('returns to sign-in when the redirect_uri belongs to the portal origin', async () => {
    window.history.replaceState({}, '', '/session-expired?redirect_uri=http%3A%2F%2Flocalhost%3A3000%2F');
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    expect(vi.mocked(redirectTo)).toHaveBeenCalledWith('/login');
  });

  it('keeps the redirect_uri for other targets', async () => {
    window.history.replaceState(
      {},
      '',
      '/session-expired?redirect_uri=https%3A%2F%2Fapp.example.com%2Fcallback'
    );
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    expect(vi.mocked(redirectTo)).toHaveBeenCalledWith(
      '/login?redirect_uri=https%3A%2F%2Fapp.example.com%2Fcallback'
    );
  });
});
