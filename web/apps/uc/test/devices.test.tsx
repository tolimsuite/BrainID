import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { DevicesView } from '../src/modules/account/components/devices';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  fetchOnlineSessions: vi.fn(),
  removeSessionDevice: vi.fn(),
  removeSession: vi.fn()
}));

vi.mock('../src/modules/account/requests', () => ({
  fetchOnlineSessions: mocks.fetchOnlineSessions,
  removeSessionDevice: mocks.removeSessionDevice,
  removeSession: mocks.removeSession
}));

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderView() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <DevicesView />
      </App>
    </I18nProvider>
  );
}

function isoFromNow(offsetMs: number): string {
  return new Date(Date.now() + offsetMs).toISOString();
}

function createSessions() {
  const loginTime = isoFromNow(-(10 * 60 + 20) * 1000);
  const expireTime = isoFromNow(29 * 24 * 60 * 60 * 1000 + 30 * 1000);
  return [
    {
      id: 'user-1',
      sessionId: 'current-token-abcdefghijklmnop',
      deviceId: 'device-current',
      current: true,
      username: 'alice',
      userAgent: {
        browser: 'Chrome',
        browserMajorVersion: '120',
        platform: 'macOS',
        platformVersion: '14.5'
      },
      geoLocation: {
        ip: '10.0.0.1',
        provinceName: '广东省',
        cityName: '深圳市',
        provider: { name: '中国移动' }
      },
      loginTime,
      expireTime,
      lastRequest: loginTime
    },
    {
      id: 'user-1',
      sessionId: 'other-token',
      deviceId: 'device-2',
      current: false,
      username: 'alice',
      sessionIds: ['session-1', 'session-2'],
      userAgent: {
        browser: 'Safari',
        browserMajorVersion: '17',
        platform: 'iOS',
        platformVersion: '17.4'
      },
      geoLocation: {
        ip: '192.168.1.20',
        provinceName: '上海市',
        cityName: '上海市',
        provider: { provider: '中国电信' }
      },
      loginTime,
      expireTime
    }
  ];
}

beforeEach(() => {
  mocks.fetchOnlineSessions.mockResolvedValue(createSessions());
  mocks.removeSessionDevice.mockResolvedValue({ success: true });
  mocks.removeSession.mockResolvedValue({ success: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('DevicesView', () => {
  it('renders online device details, current device tag and relative times', async () => {
    renderView();

    expect(
      await screen.findByText('当前账号正在 2 个设备在线，你可以选择注销其中一些设备端的登录')
    ).toBeDefined();
    expect(screen.getByRole('columnheader', { name: '会话 Token 令牌' })).toBeDefined();
    expect(screen.getByRole('columnheader', { name: '设备 / 系统' })).toBeDefined();
    expect(screen.getByRole('columnheader', { name: 'IP / 归属地' })).toBeDefined();
    expect(screen.getByRole('columnheader', { name: '登录 / 失效' })).toBeDefined();
    expect(screen.getByRole('columnheader', { name: '操作' })).toBeDefined();

    expect(screen.getByText('current-token-abcdefghijklmnop')).toBeDefined();
    expect(screen.getAllByText('设备：Chrome 120').length).toBeGreaterThan(0);
    expect(screen.getByText('系统：macOS 14.5')).toBeDefined();
    expect(screen.getByText('IP地址：10.0.0.1')).toBeDefined();
    expect(screen.getByText('归属地：广东省深圳市 中国移动')).toBeDefined();
    expect(screen.getByText('设备：Safari 17')).toBeDefined();
    expect(screen.getByText('系统：iOS 17.4')).toBeDefined();
    expect(screen.getByText('IP地址：192.168.1.20')).toBeDefined();
    expect(screen.getByText('归属地：上海市 中国电信')).toBeDefined();
    expect(screen.getAllByText('10分钟前').length).toBeGreaterThan(0);
    expect(screen.getAllByText('29天后').length).toBeGreaterThan(0);

    const currentButton = screen.getByRole('button', { name: '当前设备' });
    expect((currentButton as HTMLButtonElement).disabled).toBe(true);

    const before = mocks.fetchOnlineSessions.mock.calls.length;
    fireEvent.click(screen.getByRole('button', { name: /刷\s?新/ }));
    await waitFor(() => {
      expect(mocks.fetchOnlineSessions).toHaveBeenCalledTimes(before + 1);
    });
  });

  it('shows fallback values when device and location fields are missing', async () => {
    mocks.fetchOnlineSessions.mockResolvedValue([{ sessionId: 'bare-session' }]);
    renderView();

    expect(await screen.findByText('bare-session')).toBeDefined();
    expect(screen.getAllByText('设备：无').length).toBeGreaterThan(0);
    expect(screen.getAllByText('系统：无').length).toBeGreaterThan(0);
    expect(screen.getByText('IP地址：无')).toBeDefined();
    expect(screen.getByText('归属地：未获取')).toBeDefined();
    expect(screen.getAllByText('登录于：无').length).toBeGreaterThan(0);
    expect(screen.getAllByText('失效于：无').length).toBeGreaterThan(0);
  });

  it('logs out another device by deviceId after confirmation and refreshes', async () => {
    mocks.fetchOnlineSessions
      .mockResolvedValueOnce(createSessions())
      .mockResolvedValueOnce([createSessions()[0]]);
    renderView();

    await screen.findByText('other-token');
    fireEvent.click(screen.getByRole('button', { name: /注\s?销/ }));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.removeSessionDevice).toHaveBeenCalledWith('device-2');
    });
    await waitFor(() => {
      expect(mocks.fetchOnlineSessions).toHaveBeenCalledTimes(2);
    });
    expect(mocks.removeSession).not.toHaveBeenCalled();
  });

  it('falls back to sessionIds joined with commas when a device id is missing', async () => {
    mocks.fetchOnlineSessions.mockResolvedValue([
      {
        id: 'user-1',
        sessionId: 'legacy-session',
        sessionIds: ['session-a', 'session-b'],
        username: 'alice'
      }
    ]);
    renderView();

    await screen.findByText('legacy-session');
    fireEvent.click(screen.getByRole('button', { name: /注\s?销/ }));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.removeSession).toHaveBeenCalledWith('session-a,session-b');
    });
    expect(mocks.removeSessionDevice).not.toHaveBeenCalled();
  });

  it('renders an error state with retry and an empty state', async () => {
    mocks.fetchOnlineSessions
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce([]);
    renderView();

    expect(await screen.findByText('加载设备列表失败')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /重\s?试/ }));

    expect(await screen.findByText('暂无在线设备')).toBeDefined();
    expect(mocks.fetchOnlineSessions).toHaveBeenCalledTimes(2);
  });
});
