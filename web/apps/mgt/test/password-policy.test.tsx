import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import PasswordPolicy from '../src/modules/security/password-policy';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getPasswordPolicyConfig: vi.fn(),
  savePasswordPolicyConfig: vi.fn(),
  getPasswordPolicyList: vi.fn(),
  createPasswordPolicy: vi.fn(),
  updatePasswordPolicy: vi.fn(),
  deletePasswordPolicy: vi.fn(),
  enablePasswordPolicy: vi.fn(),
  disablePasswordPolicy: vi.fn(),
  sortPasswordPolicies: vi.fn()
}));

vi.mock('../src/modules/security/password-policy/service', () => ({
  getPasswordPolicyConfig: mocks.getPasswordPolicyConfig,
  savePasswordPolicyConfig: mocks.savePasswordPolicyConfig,
  getPasswordPolicyList: mocks.getPasswordPolicyList,
  getPasswordPolicy: vi.fn(),
  getAllPasswordPolicyIds: vi.fn(async () => ['p1', 'p2']),
  createPasswordPolicy: mocks.createPasswordPolicy,
  updatePasswordPolicy: mocks.updatePasswordPolicy,
  deletePasswordPolicy: mocks.deletePasswordPolicy,
  enablePasswordPolicy: mocks.enablePasswordPolicy,
  disablePasswordPolicy: mocks.disablePasswordPolicy,
  sortPasswordPolicies: mocks.sortPasswordPolicies,
  getWeakPasswordLib: vi.fn().mockResolvedValue([{ value: '123456' }]),
  searchPolicyUsers: vi.fn().mockResolvedValue([]),
  fetchPolicyUsersByIds: vi.fn().mockResolvedValue([]),
  fetchPolicyUserGroups: vi.fn().mockResolvedValue({ data: [], total: 0 }),
  fetchPolicyPositions: vi.fn().mockResolvedValue([]),
  fetchPolicyOrgRoot: vi.fn(),
  fetchPolicyOrgChildren: vi.fn()
}));

const firstPolicy = {
  id: 'p1',
  name: '研发策略',
  description: '研发团队密码策略',
  priority: 10,
  userScope: 'CUSTOM',
  subjects: [{ subjectType: 'USER_GROUP', subjectId: 'g1' }],
  excludedUserIds: [],
  enabled: true,
  updateTime: '2026-12-10 10:00:00',
  passwordLeastLength: 8,
  passwordBiggestLength: 24,
  passwordComplexity: '3'
};

const secondPolicy = {
  ...firstPolicy,
  id: 'p2',
  name: '普通策略',
  description: '普通用户密码策略',
  priority: 20,
  userScope: 'ALL_USERS',
  subjects: [],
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

beforeEach(() => {
  mocks.getPasswordPolicyConfig.mockResolvedValue({
    passwordLeastLength: 8,
    passwordBiggestLength: 32,
    passwordComplexity: '3',
    passwordValidDays: 90,
    passwordValidWarnBeforeDays: 7,
    notSameChars: 3,
    includeAccountCheck: true,
    historyPasswordCheck: true,
    historyPasswordCheckCount: 5,
    illegalSequenceCheck: true,
    weakPasswordCheck: true,
    customWeakPassword: ''
  });
  mocks.getPasswordPolicyList.mockResolvedValue({
    list: [firstPolicy, secondPolicy],
    total: 2
  });
  mocks.createPasswordPolicy.mockResolvedValue({ success: true, result: 'p-new' });
  mocks.updatePasswordPolicy.mockResolvedValue({ success: true, result: true });
  mocks.deletePasswordPolicy.mockResolvedValue({ success: true, result: true });
  mocks.enablePasswordPolicy.mockResolvedValue({ success: true, result: true });
  mocks.disablePasswordPolicy.mockResolvedValue({ success: true, result: true });
  mocks.sortPasswordPolicies.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('PasswordPolicyPage', () => {
  it('renders the global policy form with the configured values', async () => {
    renderWithProviders(<PasswordPolicy />);

    expect(await screen.findByText('密码长度限制')).toBeDefined();
    expect(await screen.findByText('密码复杂度')).toBeDefined();
    expect(await screen.findByText('历史密码检查')).toBeDefined();
    expect(await screen.findByText('弱密码检查')).toBeDefined();
    expect(await screen.findByText('内置弱密码库')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getPasswordPolicyConfig).toHaveBeenCalled();
    });
  });

  it('rejects a minimum length greater than the maximum length', async () => {
    renderWithProviders(<PasswordPolicy />);

    const maxInput = await screen.findByLabelText('最大长度');
    fireEvent.change(maxInput, { target: { value: '7' } });
    fireEvent.click(screen.getByRole('button', { name: /提\s?交/ }));

    expect((await screen.findAllByText('最小长度不能大于最大长度')).length).toBeGreaterThan(0);
    expect(mocks.savePasswordPolicyConfig).not.toHaveBeenCalled();
  });

  it('lists fine-grained policies and moves a policy down by sorting ordered ids', async () => {
    renderWithProviders(<PasswordPolicy />);

    fireEvent.click(await screen.findByRole('tab', { name: '细粒度策略' }));

    expect(await screen.findByText('研发策略')).toBeDefined();
    expect(screen.getByText('普通策略')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getPasswordPolicyList).toHaveBeenCalledWith(
        expect.objectContaining({ current: 1, pageSize: 10 })
      );
    });

    const firstRow = screen.getByText('研发策略').closest('tr');
    expect(firstRow).not.toBeNull();
    fireEvent.click(within(firstRow as HTMLElement).getByText('下移'));

    await waitFor(() => {
      expect(mocks.sortPasswordPolicies).toHaveBeenCalledWith(['p2', 'p1']);
    });
  });

  it('creates a fine-grained policy with the default all-users scope', async () => {
    renderWithProviders(<PasswordPolicy />);

    fireEvent.click(await screen.findByRole('tab', { name: '细粒度策略' }));
    fireEvent.click(await screen.findByRole('button', { name: /新建策略/ }));

    const nameInput = await screen.findByPlaceholderText('请输入策略名称');
    fireEvent.change(nameInput, { target: { value: '研发策略' } });
    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    await waitFor(() => {
      expect(mocks.createPasswordPolicy).toHaveBeenCalledWith(
        expect.objectContaining({
          name: '研发策略',
          priority: 100,
          userScope: 'ALL_USERS',
          subjects: [],
          passwordLeastLength: 6,
          passwordBiggestLength: 20,
          passwordComplexity: '0'
        })
      );
    });
    expect(mocks.updatePasswordPolicy).not.toHaveBeenCalled();
  });

  it('requires scope targets when the custom user scope is selected', async () => {
    renderWithProviders(<PasswordPolicy />);

    fireEvent.click(await screen.findByRole('tab', { name: '细粒度策略' }));
    fireEvent.click(await screen.findByRole('button', { name: /新建策略/ }));

    fireEvent.change(await screen.findByPlaceholderText('请输入策略名称'), {
      target: { value: '自定义策略' }
    });
    fireEvent.click(screen.getByRole('radio', { name: '自定义' }));

    expect(await screen.findByText('请选择用户')).toBeDefined();
    expect(screen.getByRole('button', { name: /添加用户范围/ })).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: /保存策略/ }));

    expect((await screen.findAllByText('请选择范围对象')).length).toBeGreaterThan(0);
    expect(mocks.createPasswordPolicy).not.toHaveBeenCalled();
  });

  it('offers positions as a custom scope subject type', async () => {
    const { container } = renderWithProviders(<PasswordPolicy />);

    fireEvent.click(await screen.findByRole('tab', { name: '细粒度策略' }));
    fireEvent.click(await screen.findByRole('button', { name: /新建策略/ }));
    fireEvent.change(await screen.findByPlaceholderText('请输入策略名称'), {
      target: { value: '岗位策略' }
    });
    fireEvent.click(screen.getByRole('radio', { name: '自定义' }));
    expect(await screen.findByText('请选择用户')).toBeDefined();

    const typeInput = container.querySelector('input[id$="subjects_0_subjectType"]');
    expect(typeInput).not.toBeNull();
    fireEvent.mouseDown(typeInput as HTMLInputElement);
    fireEvent.click((await screen.findAllByTitle('岗位')).at(-1) as HTMLElement);

    await waitFor(() => expect(screen.getByText('请选择岗位')).toBeDefined());
    expect(screen.queryByText('请选择用户')).toBeNull();
  });

  it('toggles and deletes a fine-grained policy after confirmation', async () => {
    renderWithProviders(<PasswordPolicy />);

    fireEvent.click(await screen.findByRole('tab', { name: '细粒度策略' }));
    const firstRow = (await screen.findByText('研发策略')).closest('tr');
    expect(firstRow).not.toBeNull();

    fireEvent.click(within(firstRow as HTMLElement).getByText('停用'));
    await waitFor(() => {
      expect(mocks.disablePasswordPolicy).toHaveBeenCalledWith('p1');
    });

    const secondRow = screen.getByText('普通策略').closest('tr');
    expect(secondRow).not.toBeNull();
    fireEvent.click(within(secondRow as HTMLElement).getByText('删除'));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.deletePasswordPolicy).toHaveBeenCalledWith('p2');
    });
  });
});
