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
  fetchLoginRecords: vi.fn(),
  changeBaseInfo: vi.fn()
}));

vi.mock('../src/modules/account/requests', () => ({
  fetchBoundIdpList: mocks.fetchBoundIdpList,
  unbindIdp: vi.fn(),
  fetchOnlineSessions: mocks.fetchOnlineSessions,
  removeSessionDevice: mocks.removeSessionDevice,
  removeSession: mocks.removeSession,
  fetchLoginRecords: mocks.fetchLoginRecords,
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
  mocks.fetchLoginRecords.mockResolvedValue({ items: [], total: 0, current: 1 });
  mocks.fetchBoundIdpList.mockResolvedValue([]);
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

  it('does not render session management inside security settings', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account?type=security');

    expect(await screen.findByText('账户密码')).toBeDefined();
    expect(screen.queryByText('登录设备管理')).toBeNull();
    expect(mocks.fetchOnlineSessions).not.toHaveBeenCalled();
  });

  it('renders the device management section', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account?type=devices');

    expect(
      await screen.findByRole('heading', { level: 2, name: '设备管理' })
    ).toBeDefined();
    expect(
      await screen.findByText('当前账号正在 0 个设备在线，你可以选择注销其中一些设备端的登录')
    ).toBeDefined();
    expect(mocks.fetchOnlineSessions).toHaveBeenCalledTimes(1);
  });

  it('renders the login records section', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account?type=loginRecords');

    expect(
      await screen.findByRole('heading', { level: 2, name: '登录记录' })
    ).toBeDefined();
    expect(await screen.findByText('暂无登录记录')).toBeDefined();
    expect(mocks.fetchLoginRecords).toHaveBeenCalledWith({ current: 1, pageSize: 10 });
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

  it('renders the six account sections in order inside the account card', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account');

    await screen.findByDisplayValue('alice');
    const menu = screen.getByRole('menu');
    expect(menu.style.borderInlineEnd).toBe('0px');
    const items = screen.getAllByRole('menuitem');
    expect(items).toHaveLength(6);
    expect(items.map((item) => item.textContent?.trim())).toEqual([
      '我的应用',
      '基本设置',
      '账号绑定',
      '安全设置',
      '设备管理',
      '登录记录'
    ]);
  });

  it('renders the header capsule navigation with the account section active', async () => {
    mocks.getCurrentUser.mockResolvedValue(user);
    renderPage('/account');

    await screen.findByDisplayValue('alice');
    expect(screen.getByRole('navigation', { name: '主导航' })).toBeDefined();
    expect(screen.getByRole('link', { name: '我的账户' }).getAttribute('aria-current')).toBe(
      'page'
    );
    expect(screen.getByRole('link', { name: '应用中心' }).getAttribute('href')).toBe('/apps');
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
