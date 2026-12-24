import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import Setting from '../src/modules/security/setting';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getBasicSettingConfig: vi.fn(),
  getSecurityDefensePolicyConfig: vi.fn(),
  getPolicyList: vi.fn(),
  getRegionOptions: vi.fn()
}));

vi.mock('../src/modules/security/setting/service', () => ({
  getBasicSettingConfig: mocks.getBasicSettingConfig,
  saveBasicSettingConfig: vi.fn(),
  getSecurityDefensePolicyConfig: mocks.getSecurityDefensePolicyConfig,
  saveSecurityDefensePolicyConfig: vi.fn()
}));

vi.mock('../src/modules/authn/authentication-policy/service', () => ({
  getPolicyList: mocks.getPolicyList,
  getPolicy: vi.fn(),
  createPolicy: vi.fn(),
  updatePolicy: vi.fn(),
  deletePolicy: vi.fn(),
  enablePolicy: vi.fn(),
  disablePolicy: vi.fn(),
  getRegionOptions: mocks.getRegionOptions,
  searchPolicyUsers: vi.fn().mockResolvedValue([]),
  fetchPolicyUsersByIds: vi.fn().mockResolvedValue([]),
  fetchPolicyUserGroups: vi.fn().mockResolvedValue({ data: [], total: 0 }),
  fetchPolicyOrgRoot: vi.fn(),
  fetchPolicyOrgChildren: vi.fn()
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
  mocks.getBasicSettingConfig.mockResolvedValue({
    sessionMaximum: 1,
    sessionValidTime: 18000,
    rememberMeValidTime: 2592000,
    verifyCodeValidTime: 5
  });
  mocks.getSecurityDefensePolicyConfig.mockResolvedValue({
    loginFailureDuration: 30,
    loginFailureCount: 5,
    autoUnlockTime: 30,
    contentSecurityPolicy: "default-src 'self'"
  });
  mocks.getPolicyList.mockResolvedValue({ list: [], total: 0 });
  mocks.getRegionOptions.mockResolvedValue([]);
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState(null, '', '/');
});

describe('SecuritySettingPage', () => {
  it('renders the basic tab and switches to the defense policy tab', async () => {
    renderWithProviders(<Setting />);

    expect(await screen.findByText('基础设置')).toBeDefined();
    expect(await screen.findByText('用户并发数')).toBeDefined();
    expect(await screen.findByText('记住我有效时间')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getBasicSettingConfig).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole('tab', { name: '防御策略' }));

    expect(await screen.findByText('连续登录失败持续时间')).toBeDefined();
    expect(await screen.findByText('内容安全策略')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getSecurityDefensePolicyConfig).toHaveBeenCalled();
    });
  });

  it('opens the authentication policy tab directly from the tab query parameter', async () => {
    window.history.replaceState(null, '', '/security/setting?tab=authentication_policy');
    renderWithProviders(<Setting />);

    expect(await screen.findByRole('button', { name: /新建策略/ })).toBeDefined();
    expect(screen.getByRole('tab', { name: '认证策略' }).getAttribute('aria-selected')).toBe(
      'true'
    );
    expect(screen.queryByText('用户并发数')).toBeNull();
    await waitFor(() => {
      expect(mocks.getPolicyList).toHaveBeenCalledWith(
        expect.objectContaining({ current: 1, pageSize: 10 })
      );
    });
  });

  it('shows the authentication policy tab when selected from the tab bar', async () => {
    renderWithProviders(<Setting />);

    fireEvent.click(await screen.findByRole('tab', { name: '认证策略' }));

    expect(await screen.findByRole('button', { name: /新建策略/ })).toBeDefined();
    expect(window.location.search).toBe('?tab=authentication_policy');
    expect(screen.queryByText('用户并发数')).toBeNull();
  });
});
