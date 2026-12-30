import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import type { AuthServiceLike } from '@brainid/site-authentication';
import { AuthProvider } from '@brainid/site-authentication/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AccountPage } from '../src/modules/account';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getCurrentUser: vi.fn(),
  fetchBoundIdpList: vi.fn(),
  fetchOnlineSessions: vi.fn(),
  removeSessionDevice: vi.fn(),
  removeSession: vi.fn(),
  changeBaseInfo: vi.fn()
}));

vi.mock('../src/modules/account/requests', () => ({
  fetchBoundIdpList: mocks.fetchBoundIdpList,
  unbindIdp: vi.fn(),
  fetchOnlineSessions: mocks.fetchOnlineSessions,
  removeSessionDevice: mocks.removeSessionDevice,
  removeSession: mocks.removeSession,
  changeBaseInfo: mocks.changeBaseInfo,
  prepareChangePassword: vi.fn(),
  changePassword: vi.fn(),
  prepareChangePhone: vi.fn(),
  changePhone: vi.fn(),
  prepareChangeEmail: vi.fn(),
  changeEmail: vi.fn(),
  uploadAvatar: vi.fn()
}));

const user = {
  username: 'alice',
  email: 'alice@example.com',
  phone: '+8613800000000',
  fullName: 'Alice Chen',
  nickName: 'ally'
};

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage(path: string) {
  window.history.replaceState({}, '', path);
  const service: AuthServiceLike = {
    getCurrentUser: mocks.getCurrentUser,
    login: vi.fn(async () => ({ success: true })),
    logout: vi.fn(async () => undefined)
  };
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <AuthProvider service={service}>
        <AccountPage />
      </AuthProvider>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.fetchOnlineSessions.mockResolvedValue([]);
  mocks.removeSessionDevice.mockResolvedValue({ success: true });
  mocks.removeSession.mockResolvedValue({ success: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AccountPage', () => {
  it('renders the basic settings with the current user', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account');

    expect(await screen.findByDisplayValue('alice')).toBeDefined();
    expect(screen.getByDisplayValue('alice@example.com')).toBeDefined();
    expect(screen.getByDisplayValue('+8613800000000')).toBeDefined();
    expect(screen.getByDisplayValue('Alice Chen')).toBeDefined();
    expect(screen.getByDisplayValue('ally')).toBeDefined();
    expect(screen.getByText('头像')).toBeDefined();
    expect(screen.getByRole('button', { name: /保\s?存/ })).toBeDefined();
    expect(window.location.search).toBe('?type=base');
  });

  it('shows the bound phone and email on the security settings', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account?type=security');

    expect(await screen.findByText('已绑定手机：+8613800000000')).toBeDefined();
    expect(screen.getByText('已绑定邮箱：alice@example.com')).toBeDefined();
    expect(screen.getByText('账户密码')).toBeDefined();
  });

  it('lists active sessions and signs out a device as a whole', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    const sessions = [
      {
        id: 'user-1',
        sessionId: 'sess-1',
        deviceId: 'dev-1',
        appCode: 'uc',
        loginType: 'sso_client',
        username: 'alice',
        userAgent: {
          browser: 'Chrome',
          browserMajorVersion: '120',
          platform: 'macOS',
          deviceType: 'desktop'
        },
        geoLocation: {
          ip: '127.0.0.1',
          countryName: 'China',
          provinceName: 'Guangdong',
          cityName: 'Shenzhen'
        },
        loginTime: '2026-01-01 12:00:00',
        lastRequest: '2026-01-01 12:05:00'
      }
    ];
    mocks.fetchOnlineSessions.mockResolvedValueOnce(sessions).mockResolvedValueOnce([]);
    renderPage('/account?type=security');

    expect(
      await screen.findByRole('heading', { level: 3, name: '登录设备管理' })
    ).toBeDefined();
    expect(await screen.findByText('Chrome 120 · macOS · desktop')).toBeDefined();
    expect(screen.getByText('uc')).toBeDefined();
    expect(screen.getByText('sso_client')).toBeDefined();
    expect(screen.getByText('IP：127.0.0.1')).toBeDefined();
    expect(screen.getByText('位置：China / Guangdong / Shenzhen')).toBeDefined();
    expect(screen.getByText('登录时间：2026-01-01 12:00:00')).toBeDefined();
    expect(screen.getByText('最近活动：2026-01-01 12:05:00')).toBeDefined();
    expect(screen.getByText('设备 ID：dev-1')).toBeDefined();
    expect(screen.getByText('会话 ID：sess-1')).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: /退出登录/ }));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.removeSessionDevice).toHaveBeenCalledWith('dev-1');
    });
    await waitFor(() => {
      expect(mocks.fetchOnlineSessions).toHaveBeenCalledTimes(2);
    });
    expect(await screen.findByText('暂无其他登录会话')).toBeDefined();
  });

  it('falls back to session-level logout when a session has no device id', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    mocks.fetchOnlineSessions.mockResolvedValue([
      {
        id: 'user-1',
        sessionId: 'sess-legacy',
        username: 'alice',
        loginTime: '2026-01-01 12:00:00'
      }
    ]);
    renderPage('/account?type=security');

    expect(await screen.findByText('未知设备')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /退出登录/ }));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.removeSession).toHaveBeenCalledWith('sess-legacy');
    });
    expect(mocks.removeSessionDevice).not.toHaveBeenCalled();
  });

  it('lists identity providers on the binding settings', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    mocks.fetchBoundIdpList.mockResolvedValue([
      {
        id: '1',
        code: 'feishu',
        name: '飞书',
        type: 'feishu',
        bound: true,
        authorizationUri: 'https://idp.example.com/authorize'
      },
      {
        id: '2',
        code: 'dingtalk',
        name: '钉钉',
        type: 'dingtalk',
        bound: false,
        authorizationUri: 'https://idp.example.com/authorize'
      }
    ]);
    renderPage('/account?type=bind');

    expect(await screen.findByText('飞书')).toBeDefined();
    expect(screen.getByText('已绑定飞书账号')).toBeDefined();
    expect(screen.getByText('未绑定钉钉账号')).toBeDefined();
    expect(screen.getByRole('button', { name: /解\s?绑/ })).toBeDefined();
    expect(screen.getByRole('button', { name: /绑\s?定/ })).toBeDefined();
  });

  it('switches sections through the menu', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    mocks.fetchBoundIdpList.mockResolvedValue([]);
    renderPage('/account');

    await screen.findByDisplayValue('alice');
    fireEvent.click(screen.getByRole('menuitem', { name: '账号绑定' }));

    expect(await screen.findByRole('heading', { name: '账号绑定', level: 2 })).toBeDefined();
    expect(window.location.search).toBe('?type=bind');
    expect(mocks.fetchBoundIdpList).toHaveBeenCalled();
  });

  it('renders a borderless navigation menu inside the account card', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account');

    await screen.findByDisplayValue('alice');
    const menu = screen.getByRole('menu');
    expect(menu.style.borderInlineEnd).toBe('0px');
    expect(screen.getAllByRole('menuitem')).toHaveLength(3);
  });

  it('refreshes the current user after saving the basic settings', async () => {
    mocks.getCurrentUser.mockResolvedValueOnce(user).mockResolvedValueOnce({
      ...user,
      fullName: 'Alice Chen 2'
    });
    mocks.changeBaseInfo.mockResolvedValue({ success: true });
    renderPage('/account');

    const fullName = await screen.findByDisplayValue('Alice Chen');
    fireEvent.change(fullName, { target: { value: 'Alice Chen 2' } });
    fireEvent.click(screen.getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.changeBaseInfo).toHaveBeenCalledWith(
        expect.objectContaining({ fullName: 'Alice Chen 2' })
      );
    });
    await waitFor(() => {
      expect(mocks.getCurrentUser).toHaveBeenCalledTimes(2);
    });
    expect(await screen.findByDisplayValue('Alice Chen 2')).toBeDefined();
  });
});
