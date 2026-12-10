import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Session from '../src/modules/monitor/session';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getSessionList: vi.fn()
}));

vi.mock('../src/modules/monitor/session/service', () => ({
  getSessionList: mocks.getSessionList,
  removeSessions: vi.fn()
}));

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderWithProviders(node: ReactNode) {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>{node}</App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.getSessionList.mockResolvedValue({
    list: [
      {
        id: 'session-1',
        sessionId: 'sess_1000',
        username: 'Brenda',
        userType: 'user',
        geoLocation: { ip: '203.0.113.20', countryName: '中国', provinceName: '山东省', cityName: '青岛市' },
        userAgent: { platform: 'macOS', platformVersion: '14.2', browser: 'Chrome', browserMajorVersion: '141', deviceType: 'Desktop' },
        loginTime: '2026-12-09 09:00:00',
        lastRequest: '2026-12-09 18:22:00'
      }
    ],
    total: 1
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('SessionPage', () => {
  it('renders the online session list', async () => {
    renderWithProviders(<Session />);

    expect(await screen.findByText('Brenda')).toBeDefined();
    expect(await screen.findByText('203.0.113.20')).toBeDefined();
    expect(await screen.findByText('Chrome 141')).toBeDefined();
    expect(await screen.findByText('中国.山东省.青岛市')).toBeDefined();
    expect(await screen.findByText('下线会话')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getSessionList).toHaveBeenCalled();
    });
  });
});
