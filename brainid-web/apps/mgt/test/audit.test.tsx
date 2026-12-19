import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Audit from '../src/modules/audit';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAuditList: vi.fn(),
  getAuditTypes: vi.fn()
}));

vi.mock('../src/modules/audit/service', () => ({
  getAuditList: mocks.getAuditList,
  getAuditTypes: mocks.getAuditTypes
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
  mocks.getAuditTypes.mockResolvedValue([
    { code: 'authentication', name: '认证', types: [{ code: 'login', name: '登录' }] }
  ]);
  mocks.getAuditList.mockResolvedValue({
    list: [
      {
        id: 'audit-1',
        username: 'Brenda',
        userId: 'user-1',
        userType: 'user',
        eventType: 'login',
        eventStatus: 'success',
        eventTime: '2026-12-09 18:22:00',
        userAgent: { platform: 'macOS', browser: 'Chrome 141' },
        geoLocation: { ip: '203.0.113.10', countryName: '中国', provinceName: '山东省' },
        targets: []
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

describe('AuditPage', () => {
  it('renders the user audit tab and switches to the admin tab', async () => {
    renderWithProviders(<Audit />);

    expect(await screen.findByText('用户行为')).toBeDefined();
    expect(await screen.findByText('管理员行为')).toBeDefined();
    expect(await screen.findByText('Brenda')).toBeDefined();
    expect(await screen.findByText('Chrome 141')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getAuditTypes).toHaveBeenCalledWith('user');
      expect(mocks.getAuditList).toHaveBeenCalledWith(
        expect.objectContaining({
          userType: 'user',
          sorts: [{ sorter: 'eventTime', asc: false }]
        })
      );
    });

    fireEvent.click(screen.getByRole('tab', { name: '管理员行为' }));

    await waitFor(() => {
      expect(mocks.getAuditTypes).toHaveBeenCalledWith('admin');
      expect(mocks.getAuditList).toHaveBeenCalledWith(
        expect.objectContaining({ userType: 'admin' })
      );
    });
  });
});
