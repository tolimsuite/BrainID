import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AuthenticationPolicyConfig from '../src/modules/authn/authentication-policy/config';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getPolicyList: vi.fn(),
  createPolicy: vi.fn(),
  updatePolicy: vi.fn(),
  getRegionOptions: vi.fn(),
  fetchPolicyUserGroups: vi.fn()
}));

vi.mock('../src/modules/authn/authentication-policy/service', () => ({
  getPolicyList: mocks.getPolicyList,
  getPolicy: vi.fn(),
  createPolicy: mocks.createPolicy,
  updatePolicy: mocks.updatePolicy,
  deletePolicy: vi.fn(),
  enablePolicy: vi.fn(),
  disablePolicy: vi.fn(),
  getRegionOptions: mocks.getRegionOptions,
  searchPolicyUsers: vi.fn().mockResolvedValue([]),
  fetchPolicyUsersByIds: vi.fn().mockResolvedValue([]),
  fetchPolicyUserGroups: mocks.fetchPolicyUserGroups,
  fetchPolicyOrgRoot: vi.fn(),
  fetchPolicyOrgChildren: vi.fn()
}));

const existingPolicy = {
  id: 'policy-1',
  name: '管理员二次验证',
  description: '说明',
  priority: 10,
  effect: 'ALLOW',
  userScope: 'ALL_USERS',
  subjects: [],
  excludedUserIds: [],
  timeScope: 'UNLIMITED',
  regionScope: 'UNLIMITED',
  regionCodes: [],
  requireMfa: true,
  enabled: true
};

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
  mocks.getPolicyList.mockResolvedValue({ list: [existingPolicy], total: 1 });
  mocks.getRegionOptions.mockResolvedValue([{ code: '220000', name: '吉林' }]);
  mocks.createPolicy.mockResolvedValue({ success: true, result: 'policy-new' });
  mocks.updatePolicy.mockResolvedValue({ success: true, result: true });
  mocks.fetchPolicyUserGroups.mockResolvedValue({ data: [], total: 0 });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AuthenticationPolicyConfig', () => {
  it('renders the strategy configuration form with the current policy values', async () => {
    window.history.replaceState({}, '', '/authn/authentication-policy');
    renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('用户范围')).toBeDefined();
    expect(screen.getByText('用户范围')).toBeDefined();
    expect(screen.getByText('排除用户')).toBeDefined();
    expect(screen.getByText('时间范围')).toBeDefined();
    expect(screen.getByText('区域范围')).toBeDefined();
    expect(screen.getByText('二次认证')).toBeDefined();
    expect(screen.getByText('策略效果')).toBeDefined();
    expect(await screen.findByText('常开模式下每次登录都需要二次认证。')).toBeDefined();
    expect(mocks.getPolicyList).toHaveBeenCalledWith({ current: 1, pageSize: 100 });
    expect(mocks.getRegionOptions).toHaveBeenCalled();
    expect(await screen.findByRole('radio', { name: '允许' })).toHaveProperty('checked', true);
  });

  it('renders the resolved user group when a custom policy has a user-group subject', async () => {
    mocks.getPolicyList.mockResolvedValue({
      list: [
        {
          ...existingPolicy,
          userScope: 'CUSTOM',
          subjects: [{ subjectType: 'USER_GROUP', subjectId: 'group-1' }],
          requireMfa: false
        }
      ],
      total: 1
    });
    mocks.fetchPolicyUserGroups.mockResolvedValue({
      data: [{ id: 'group-1', name: '研发用户组' }],
      total: 1
    });
    renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('研发用户组')).toBeDefined();
    expect(screen.queryByText('请选择用户')).toBeNull();
  });

  it('switches the target picker from users to user groups when the subject type changes', async () => {
    mocks.getPolicyList.mockResolvedValue({ list: [], total: 0 });
    const { container } = renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('用户范围')).toBeDefined();
    fireEvent.click(screen.getAllByRole('radio', { name: '自定义' })[0]);
    expect(await screen.findByText('请选择用户')).toBeDefined();

    const typeInput = container.querySelector('input[id$="subjects_0_subjectType"]');
    expect(typeInput).not.toBeNull();
    fireEvent.mouseDown(typeInput as HTMLInputElement);
    fireEvent.click((await screen.findAllByTitle('用户组')).at(-1) as HTMLElement);

    await waitFor(() => {
      expect(screen.getByText('请选择用户组')).toBeDefined();
    });
    expect(screen.queryByText('请选择用户')).toBeNull();
  });

  it('creates a default policy when none exists and updates it on the next save', async () => {
    mocks.getPolicyList.mockResolvedValue({ list: [], total: 0 });
    renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('用户范围')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() => expect(mocks.createPolicy).toHaveBeenCalledTimes(1));
    expect(mocks.createPolicy).toHaveBeenCalledWith(
      expect.objectContaining({
        name: '默认认证策略',
        priority: 100,
        effect: 'ALLOW',
        userScope: 'ALL_USERS',
        timeScope: 'UNLIMITED',
        regionScope: 'UNLIMITED',
        requireMfa: false
      })
    );

    await waitFor(() => expect(screen.getByText('认证策略已保存')).toBeDefined());
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));
    await waitFor(() =>
      expect(mocks.updatePolicy).toHaveBeenCalledWith(
        'policy-new',
        expect.objectContaining({ name: '默认认证策略', priority: 100 })
      )
    );
    expect(mocks.createPolicy).toHaveBeenCalledTimes(1);
  });

  it('updates the existing policy while preserving its hidden metadata', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);

    const mfaSwitch = await screen.findByRole('switch');
    expect(mfaSwitch).toHaveProperty('ariaChecked', 'true');
    fireEvent.click(mfaSwitch);
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() =>
      expect(mocks.updatePolicy).toHaveBeenCalledWith(
        'policy-1',
        expect.objectContaining({
          name: '管理员二次验证',
          description: '说明',
          priority: 10,
          requireMfa: false,
          effect: 'ALLOW'
        })
      )
    );
    expect(mocks.createPolicy).not.toHaveBeenCalled();
  });

  it('disables the MFA requirement when the deny effect is selected', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('常开模式下每次登录都需要二次认证。')).toBeDefined();
    fireEvent.click(screen.getByRole('radio', { name: '拒绝' }));

    await waitFor(() => expect(screen.getByRole('switch')).toHaveProperty('disabled', true));
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() =>
      expect(mocks.updatePolicy).toHaveBeenCalledWith(
        'policy-1',
        expect.objectContaining({ effect: 'DENY', requireMfa: false })
      )
    );
  });
});