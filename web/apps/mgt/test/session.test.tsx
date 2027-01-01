import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Session from '../src/modules/monitor/session';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getSessionList: vi.fn(),
  removeSessions: vi.fn(),
  removeByDevice: vi.fn(),
  removeAllByUser: vi.fn()
}));

vi.mock('../src/modules/monitor/session/service', () => ({
  getSessionList: mocks.getSessionList,
  removeSessions: mocks.removeSessions,
  removeByDevice: mocks.removeByDevice,
  removeAllByUser: mocks.removeAllByUser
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
  mocks.removeSessions.mockResolvedValue({ success: true, result: true });
  mocks.removeByDevice.mockResolvedValue({ success: true, result: true });
  mocks.removeAllByUser.mockResolvedValue({ success: true, result: true });
  mocks.getSessionList.mockResolvedValue({
    list: [
      {
        id: 'user-1',
        userId: 'user-1',
        sessionId: 'sess_1000',
        sessionIds: ['sess_1000', 'sess_1001'],
        username: 'Brenda',
        userType: 'user',
        appCode: 'mgt',
        appCodes: ['mgt', 'uc'],
        loginType: 'sso_client',
        loginTypes: ['sso_client', 'sso'],
        deviceId: 'device-1',
        deviceIds: ['device-1', 'device-2'],
        current: true,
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
    expect(await screen.findByText('mgt')).toBeDefined();
    expect(await screen.findByText('uc')).toBeDefined();
    expect(await screen.findByText('sso_client')).toBeDefined();
    expect(await screen.findByText('sso')).toBeDefined();
    expect(await screen.findByText('当前设备')).toBeDefined();
    expect(await screen.findByText('device-1')).toBeDefined();
    expect(await screen.findByText('device-2')).toBeDefined();
    expect(await screen.findByText('下线会话')).toBeDefined();
    expect(await screen.findByText('全部下线')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getSessionList).toHaveBeenCalled();
    });
  });

  it('falls back to the single app code and login type when lists are absent', async () => {
    mocks.getSessionList.mockResolvedValueOnce({
      list: [
        {
          id: 'user-2',
          userId: 'user-2',
          sessionId: 'sess_2000',
          username: 'Alice',
          appCode: 'legacy-app',
          loginType: 'cas',
          loginTime: '2026-12-09 09:00:00',
          lastRequest: '2026-12-09 18:22:00'
        }
      ],
      total: 1
    });

    renderWithProviders(<Session />);

    expect(await screen.findByText('legacy-app')).toBeDefined();
    expect(await screen.findByText('cas')).toBeDefined();
  });

  it('terminates a device after confirmation', async () => {
    renderWithProviders(<Session />);

    const row = (await screen.findByText('Brenda')).closest('tr');
    expect(row).not.toBeNull();
    fireEvent.click(within(row as HTMLElement).getByText('下线设备'));

    expect((await screen.findAllByText('确定要下线该设备吗？')).length).toBeGreaterThan(0);
    const confirmButtons = await screen.findAllByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(mocks.removeByDevice).toHaveBeenCalledWith({
        userId: 'user-1',
        deviceId: 'device-1,device-2'
      });
    });
  });

  it('terminates every grouped session id when terminating a session', async () => {
    renderWithProviders(<Session />);

    const row = (await screen.findByText('Brenda')).closest('tr');
    expect(row).not.toBeNull();
    fireEvent.click(within(row as HTMLElement).getByText('下线会话'));

    const confirmButtons = await screen.findAllByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(mocks.removeSessions).toHaveBeenCalledWith('sess_1000,sess_1001');
    });
  });

  it('terminates every grouped session id when batch terminating selected rows', async () => {
    mocks.getSessionList.mockResolvedValueOnce({
      list: [
        {
          id: 'user-1',
          userId: 'user-1',
          sessionId: 'sess_1000',
          sessionIds: ['sess_1000', 'sess_1001'],
          username: 'Brenda',
          loginTime: '2026-12-09 09:00:00',
          lastRequest: '2026-12-09 18:22:00'
        },
        {
          id: 'user-2',
          userId: 'user-2',
          sessionId: 'sess_2000',
          sessionIds: ['sess_2000', 'sess_2001'],
          username: 'Alice',
          loginTime: '2026-12-09 09:10:00',
          lastRequest: '2026-12-09 18:25:00'
        }
      ],
      total: 2
    });
    renderWithProviders(<Session />);

    const brendaRow = (await screen.findByText('Brenda')).closest('tr');
    const aliceRow = (await screen.findByText('Alice')).closest('tr');
    expect(brendaRow).not.toBeNull();
    expect(aliceRow).not.toBeNull();
    fireEvent.click(within(brendaRow as HTMLElement).getByRole('checkbox'));
    fireEvent.click(within(aliceRow as HTMLElement).getByRole('checkbox'));

    fireEvent.click(await screen.findByText('批量下线'));
    expect(await screen.findByText('确定要批量下线选中用户吗？')).toBeDefined();
    fireEvent.click(await screen.findByRole('button', { name: '是' }));

    await waitFor(() => {
      expect(mocks.removeSessions).toHaveBeenCalledWith('sess_1000,sess_1001,sess_2000,sess_2001');
    });
  });

  it('terminates all sessions for a user after confirmation', async () => {
    renderWithProviders(<Session />);

    const row = (await screen.findByText('Brenda')).closest('tr');
    expect(row).not.toBeNull();
    fireEvent.click(within(row as HTMLElement).getByText('全部下线'));

    expect((await screen.findAllByText('确定要下线该用户的全部会话吗？')).length).toBeGreaterThan(0);
    const confirmButtons = await screen.findAllByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(mocks.removeAllByUser).toHaveBeenCalledWith({
        userId: 'user-1',
        username: 'Brenda'
      });
    });
  });
});
