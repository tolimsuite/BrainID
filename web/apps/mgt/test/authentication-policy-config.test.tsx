import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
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
  deletePolicy: vi.fn(),
  enablePolicy: vi.fn(),
  disablePolicy: vi.fn(),
  getRegionOptions: vi.fn(),
  fetchPolicyUserGroups: vi.fn(),
  fetchPolicyPositions: vi.fn()
}));

vi.mock('../src/modules/authn/authentication-policy/service', () => ({
  getPolicyList: mocks.getPolicyList,
  getPolicy: vi.fn(),
  createPolicy: mocks.createPolicy,
  updatePolicy: mocks.updatePolicy,
  deletePolicy: mocks.deletePolicy,
  enablePolicy: mocks.enablePolicy,
  disablePolicy: mocks.disablePolicy,
  getRegionOptions: mocks.getRegionOptions,
  searchPolicyUsers: vi.fn().mockResolvedValue([]),
  fetchPolicyUsersByIds: vi.fn().mockResolvedValue([]),
  fetchPolicyUserGroups: mocks.fetchPolicyUserGroups,
  fetchPolicyPositions: mocks.fetchPolicyPositions,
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
  enabled: true,
  updateTime: '2026-12-10 10:00:00'
};

const secondPolicy = {
  ...existingPolicy,
  id: 'policy-2',
  name: '普通登录策略',
  description: '第二条策略',
  priority: 20,
  requireMfa: false,
  enabled: false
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

async function editPolicy(name: string) {
  const row = (await screen.findByText(name)).closest('tr');
  expect(row).not.toBeNull();
  fireEvent.click(within(row as HTMLElement).getByText('编辑'));
}

beforeEach(() => {
  mocks.getPolicyList.mockResolvedValue({ list: [existingPolicy, secondPolicy], total: 2 });
  mocks.getRegionOptions.mockResolvedValue([{ code: '220000', name: '吉林' }]);
  mocks.createPolicy.mockResolvedValue({ success: true, result: 'policy-new' });
  mocks.updatePolicy.mockResolvedValue({ success: true, result: true });
  mocks.deletePolicy.mockResolvedValue({ success: true, result: true });
  mocks.enablePolicy.mockResolvedValue({ success: true, result: true });
  mocks.disablePolicy.mockResolvedValue({ success: true, result: true });
  mocks.fetchPolicyUserGroups.mockResolvedValue({ data: [], total: 0 });
  mocks.fetchPolicyPositions.mockResolvedValue([]);
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AuthenticationPolicyConfig', () => {
  it('lists all policies without loading the first one into the form', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);

    expect(await screen.findByText('管理员二次验证')).toBeDefined();
    expect(screen.getByText('普通登录策略')).toBeDefined();
    expect(screen.queryByRole('button', { name: /保存策略/ })).toBeNull();
    expect(mocks.updatePolicy).not.toHaveBeenCalled();
    expect(mocks.getPolicyList).toHaveBeenCalledWith(
      expect.objectContaining({ current: 1, pageSize: 10 })
    );
  });

  it('opens the selected policy for editing and updates its own id', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);
    await editPolicy('普通登录策略');

    expect(await screen.findByText('用户范围')).toBeDefined();
    expect(screen.getByDisplayValue('普通登录策略')).toBeDefined();
    expect(mocks.updatePolicy).not.toHaveBeenCalled();

    fireEvent.click(await screen.findByRole('switch'));
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() =>
      expect(mocks.updatePolicy).toHaveBeenCalledWith(
        'policy-2',
        expect.objectContaining({
          name: '普通登录策略',
          description: '第二条策略',
          priority: 20,
          requireMfa: true,
          effect: 'ALLOW'
        })
      )
    );
    expect(mocks.updatePolicy).toHaveBeenCalledTimes(1);
    expect(mocks.createPolicy).not.toHaveBeenCalled();
  });

  it('creates a new policy from the list and returns to the list after saving', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);

    fireEvent.click(await screen.findByRole('button', { name: /新建策略/ }));
    expect(await screen.findByDisplayValue('默认认证策略')).toBeDefined();
    const callsBeforeSave = mocks.getPolicyList.mock.calls.length;
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() =>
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
      )
    );
    expect(mocks.updatePolicy).not.toHaveBeenCalled();
    expect(await screen.findByRole('button', { name: /新建策略/ })).toBeDefined();
    await waitFor(() =>
      expect(mocks.getPolicyList.mock.calls.length).toBeGreaterThan(callsBeforeSave)
    );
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
    await editPolicy('管理员二次验证');

    expect(await screen.findByText('研发用户组')).toBeDefined();
    expect(screen.queryByText('请选择用户')).toBeNull();
  });

  it('resolves position names for a custom position subject', async () => {
    mocks.getPolicyList.mockResolvedValue({
      list: [
        {
          ...existingPolicy,
          userScope: 'CUSTOM',
          subjects: [{ subjectType: 'POSITION', subjectId: 'position-1' }],
          requireMfa: false
        }
      ],
      total: 1
    });
    mocks.fetchPolicyPositions.mockResolvedValue([
      { id: 'position-1', name: '研发工程师', code: 'dev_engineer' }
    ]);
    renderWithProviders(<AuthenticationPolicyConfig />);
    await editPolicy('管理员二次验证');

    expect(await screen.findByText('研发工程师')).toBeDefined();
    await waitFor(() => expect(mocks.fetchPolicyPositions).toHaveBeenCalled());
  });

  it('switches the target picker from users to user groups when the subject type changes', async () => {
    mocks.getPolicyList.mockResolvedValue({ list: [], total: 0 });
    const { container } = renderWithProviders(<AuthenticationPolicyConfig />);

    fireEvent.click(await screen.findByRole('button', { name: /新建策略/ }));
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

  it('disables the MFA requirement when the deny effect is selected', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);
    await editPolicy('管理员二次验证');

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

  it('shows and saves the selected MFA methods for an allowed policy', async () => {
    mocks.getPolicyList.mockResolvedValue({
      list: [{ ...existingPolicy, mfaMethods: ['SMS'] }],
      total: 1
    });
    renderWithProviders(<AuthenticationPolicyConfig />);
    await editPolicy('管理员二次验证');

    expect(await screen.findByText('二次认证方式')).toBeDefined();
    expect(screen.getByText('不勾选表示允许所有已启用的二次认证方式。')).toBeDefined();
    fireEvent.click(await screen.findByRole('checkbox', { name: '邮箱验证码' }));
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() =>
      expect(mocks.updatePolicy).toHaveBeenCalledWith(
        'policy-1',
        expect.objectContaining({
          requireMfa: true,
          mfaMethods: ['SMS', 'EMAIL']
        })
      )
    );
  });

  it('enables, disables, and deletes the selected policy from the list', async () => {
    renderWithProviders(<AuthenticationPolicyConfig />);

    const firstRow = (await screen.findByText('管理员二次验证')).closest('tr');
    fireEvent.click(within(firstRow as HTMLElement).getByText('停用'));
    await waitFor(() => expect(mocks.disablePolicy).toHaveBeenCalledWith('policy-1'));

    const secondRow = screen.getByText('普通登录策略').closest('tr');
    fireEvent.click(within(secondRow as HTMLElement).getByText('启用'));
    await waitFor(() => expect(mocks.enablePolicy).toHaveBeenCalledWith('policy-2'));

    fireEvent.click(within(secondRow as HTMLElement).getByText('删除'));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));
    await waitFor(() => expect(mocks.deletePolicy).toHaveBeenCalledWith('policy-2'));
  });
});
