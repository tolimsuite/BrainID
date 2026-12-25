import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import UserGroupDetail from '../src/modules/account/user-group-detail';
import UserGroupList from '../src/modules/account/user-group-list';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getUserGroupList: vi.fn(),
  getUserGroup: vi.fn(),
  getUserGroupMemberList: vi.fn(),
  getAppAccessPolicyList: vi.fn(),
  previewUserGroupRule: vi.fn(),
  updateUserGroupRule: vi.fn(),
  refreshUserGroup: vi.fn(),
  enableUserGroup: vi.fn(),
  disableUserGroup: vi.fn(),
  getOrganization: vi.fn(),
  createUserGroup: vi.fn()
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getUserGroupList: mocks.getUserGroupList,
  createUserGroup: mocks.createUserGroup,
  getUserGroup: mocks.getUserGroup,
  updateUserGroup: vi.fn(),
  removeUserGroup: vi.fn(),
  getUserGroupMemberList: mocks.getUserGroupMemberList,
  addMemberToUserGroup: vi.fn(),
  removeUserGroupMember: vi.fn(),
  getUserListNotInGroup: vi.fn(),
  getAppAccessPolicyList: mocks.getAppAccessPolicyList,
  removeAppAccessPolicy: vi.fn(),
  previewUserGroupRule: mocks.previewUserGroupRule,
  updateUserGroupRule: mocks.updateUserGroupRule,
  refreshUserGroup: mocks.refreshUserGroup,
  enableUserGroup: mocks.enableUserGroup,
  disableUserGroup: mocks.disableUserGroup,
  getOrganization: mocks.getOrganization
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

const dynamicDetail = {
  id: 'group-1',
  name: '研发一组',
  code: 'dev_team_1',
  remark: '核心研发',
  createTime: '2026-11-01 09:00:00',
  groupType: 'dynamic' as const,
  enabled: true,
  memberCount: 1,
  lastRefreshTime: '2026-11-01 09:00:00',
  filterRule: {
    match: 'all',
    conditions: [{ field: 'username', operator: 'eq', value: 'alice' }]
  }
};

beforeEach(() => {
  mocks.getUserGroupList.mockResolvedValue({
    list: [
      {
        id: 'group-1',
        name: '研发一组',
        code: 'dev_team_1',
        remark: '核心研发',
        createTime: '2026-11-01 09:00:00'
      }
    ],
    pagination: { current: 1, total: 1 }
  });
  mocks.getUserGroup.mockResolvedValue({
    id: 'group-1',
    name: '研发一组',
    code: 'dev_team_1',
    remark: '核心研发',
    createTime: '2026-11-01 09:00:00'
  });
  mocks.getUserGroupMemberList.mockResolvedValue({
    list: [
      {
        id: 'user-1',
        username: 'Brenda',
        fullName: '段誉',
        phone: '+8613100000000',
        email: 'brenda@example.com',
        orgDisplayPath: '/BrainID/研发中心/平台组'
      }
    ],
    pagination: { current: 1, total: 1 }
  });
  mocks.getAppAccessPolicyList.mockResolvedValue({
    list: [
      {
        id: 'pol-1',
        appName: '统一用户中心',
        appIcon: '',
        subjectId: 'group-1',
        subjectType: 'USER_GROUP'
      }
    ],
    pagination: { current: 1, total: 1 }
  });
  mocks.getOrganization.mockResolvedValue(undefined);
  mocks.refreshUserGroup.mockResolvedValue({
    success: true,
    result: { total: 1, added: 0, removed: 0, lastRefreshTime: '2026-11-02 09:00:00' }
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('UserGroupListPage', () => {
  it('renders the user group table and opens the create dialog', async () => {
    renderWithProviders(<UserGroupList />);

    expect(await screen.findByText('研发一组')).toBeDefined();
    expect(screen.getByText('dev_team_1')).toBeDefined();

    fireEvent.click(await screen.findByRole('button', { name: /新增用户组/ }));
    expect(await screen.findByText('新建用户组')).toBeDefined();
  });

  it('renders dynamic group type, member count, status and refresh time', async () => {
    mocks.getUserGroupList.mockResolvedValue({
      list: [
        {
          id: 'group-2',
          name: '市场动态组',
          code: 'market_dynamic',
          groupType: 'dynamic',
          memberCount: 12,
          enabled: false,
          lastRefreshTime: '2026-11-01 10:00:00'
        }
      ],
      pagination: { current: 1, total: 1 }
    });

    renderWithProviders(<UserGroupList />);

    expect(await screen.findByText('市场动态组')).toBeDefined();
    expect(screen.getAllByText('动态').length).toBeGreaterThan(0);
    expect(screen.getAllByText('12').length).toBeGreaterThan(0);
    expect(screen.getAllByText('停用').length).toBeGreaterThan(0);
  });

  it('filters user groups by type', async () => {
    renderWithProviders(<UserGroupList />);
    await screen.findByText('研发一组');

    fireEvent.mouseDown(screen.getByLabelText('类型'));
    const option = await screen.findByText('动态');
    fireEvent.click(option.closest('.ant-select-item-option') as Element);
    fireEvent.click(screen.getByRole('button', { name: /查\s*询/ }));

    await waitFor(() =>
      expect(mocks.getUserGroupList).toHaveBeenLastCalledWith(
        expect.objectContaining({ groupType: 'dynamic' })
      )
    );
  });

  it('switches an existing create dialog to dynamic and submits the rule', async () => {
    mocks.createUserGroup.mockResolvedValue({ success: true, result: true });
    renderWithProviders(<UserGroupList />);
    await screen.findByText('研发一组');

    fireEvent.click(screen.getByRole('button', { name: /新增用户组/ }));
    const dialog = await screen.findByRole('dialog');
    fireEvent.click(within(dialog).getByText('动态用户组'));
    expect(await within(dialog).findByText('筛选规则')).toBeDefined();

    fireEvent.change(within(dialog).getByPlaceholderText('请输入用户组名称'), {
      target: { value: '动态组' }
    });
    const submit = within(dialog)
      .getAllByRole('button')
      .find((button) => (button.textContent ?? '').replace(/\s/g, '').includes('确'));
    fireEvent.click(submit as Element);

    await waitFor(() =>
      expect(mocks.createUserGroup).toHaveBeenCalledWith(
        expect.objectContaining({
          name: '动态组',
          groupType: 'dynamic',
          filterRule: {
            match: 'all',
            conditions: [{ field: 'status', operator: 'in', value: ['enabled'] }]
          }
        })
      )
    );
  });

  it('opens the dynamic create dialog with the rule editor', async () => {
    renderWithProviders(<UserGroupList />);
    await screen.findByText('研发一组');

    fireEvent.click(screen.getByRole('button', { name: /新建动态用户组/ }));

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('筛选规则')).toBeDefined();
    expect(within(dialog).getAllByText('满足全部条件').length).toBeGreaterThan(0);
    expect(within(dialog).getByText('添加条件')).toBeDefined();
  });
});

describe('UserGroupDetailPage', () => {
  it('renders the members tab and switches to the app access tab', async () => {
    window.history.replaceState({}, '', '/account/user-group/detail?id=group-1&type=member');
    renderWithProviders(<UserGroupDetail />);

    expect(await screen.findByText('成员信息')).toBeDefined();
    expect(await screen.findByText('段誉')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getUserGroup).toHaveBeenCalledWith('group-1');
      expect(mocks.getUserGroupMemberList).toHaveBeenCalledWith(
        expect.objectContaining({ id: 'group-1' })
      );
    });

    fireEvent.click(screen.getByRole('tab', { name: '应用权限' }));

    expect(await screen.findByText('统一用户中心')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getAppAccessPolicyList).toHaveBeenCalledWith(
        expect.objectContaining({ subjectId: 'group-1', subjectType: 'USER_GROUP' })
      );
    });
    expect(window.location.search).toContain('type=app_access');
  });

  it('shows the rule tab and read-only members for dynamic groups', async () => {
    mocks.getUserGroup.mockResolvedValue(dynamicDetail);
    window.history.replaceState({}, '', '/account/user-group/detail?id=group-1&type=member');
    renderWithProviders(<UserGroupDetail />);

    expect(await screen.findByText('段誉')).toBeDefined();
    expect(screen.getByRole('tab', { name: '规则配置' })).toBeDefined();
    expect(screen.queryByRole('button', { name: /添加成员/ })).toBeNull();
    expect(screen.queryByText('移除用户')).toBeNull();
    expect(screen.getByText(/动态用户组的成员由规则自动生成/)).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: '立即刷新' }));
    await waitFor(() => expect(mocks.refreshUserGroup).toHaveBeenCalledWith('group-1'));
  });

  it('previews and saves an edited rule and displays the refresh result', async () => {
    mocks.getUserGroup.mockResolvedValue(dynamicDetail);
    mocks.previewUserGroupRule.mockResolvedValue({
      success: true,
      result: {
        total: 21,
        users: [{ id: 'user-9', username: 'alice', fullName: '爱丽丝' }]
      }
    });
    mocks.updateUserGroupRule.mockResolvedValue({
      success: true,
      result: { total: 21, added: 2, removed: 1, lastRefreshTime: '2026-11-02 09:00:00' }
    });
    window.history.replaceState({}, '', '/account/user-group/detail?id=group-1&type=member');
    renderWithProviders(<UserGroupDetail />);

    await screen.findByText('段誉');
    fireEvent.click(screen.getByRole('tab', { name: '规则配置' }));

    expect(await screen.findByText('规则摘要')).toBeDefined();
    expect(await screen.findByText('用户名 等于 alice')).toBeDefined();

    const input = await screen.findByDisplayValue('alice');
    fireEvent.change(input, { target: { value: 'bob' } });
    fireEvent.click(screen.getByRole('button', { name: '预览匹配' }));

    expect(await screen.findByText('共命中 21 人')).toBeDefined();
    expect(await screen.findByText('爱丽丝')).toBeDefined();
    expect(mocks.previewUserGroupRule).toHaveBeenCalledWith({
      match: 'all',
      conditions: [{ field: 'username', operator: 'eq', value: 'bob' }]
    });

    fireEvent.click(screen.getByRole('button', { name: '保存规则' }));

    await waitFor(() =>
      expect(mocks.updateUserGroupRule).toHaveBeenCalledWith('group-1', {
        match: 'all',
        conditions: [{ field: 'username', operator: 'eq', value: 'bob' }]
      })
    );
    expect(
      (await screen.findAllByText(/规则已保存：命中 21 人，新增 2 人，移除 1 人/)).length
    ).toBeGreaterThan(0);
  });

  it('clears the dirty state after save when the API returns reordered rule keys', async () => {
    mocks.getUserGroup.mockResolvedValue(dynamicDetail);
    mocks.updateUserGroupRule.mockImplementation(async () => {
      mocks.getUserGroup.mockResolvedValue({
        ...dynamicDetail,
        filterRule: {
          conditions: [{ value: 'bob', operator: 'eq', field: 'username' }],
          match: 'all'
        }
      });
      return {
        success: true,
        result: { total: 1, added: 0, removed: 0, lastRefreshTime: '2026-11-02 09:00:00' }
      };
    });
    window.history.replaceState({}, '', '/account/user-group/detail?id=group-1&type=member');
    renderWithProviders(<UserGroupDetail />);

    await screen.findByText('段誉');
    fireEvent.click(screen.getByRole('tab', { name: '规则配置' }));
    const input = await screen.findByDisplayValue('alice');
    fireEvent.change(input, { target: { value: 'bob' } });
    const saveButton = screen.getByRole('button', { name: '保存规则' }) as HTMLButtonElement;
    expect(saveButton.disabled).toBe(false);

    fireEvent.click(saveButton);

    const callsBeforeSave = mocks.getUserGroup.mock.calls.length;
    await waitFor(() => expect(mocks.updateUserGroupRule).toHaveBeenCalled());
    await waitFor(() =>
      expect(mocks.getUserGroup.mock.calls.length).toBeGreaterThan(callsBeforeSave)
    );
    await waitFor(() => {
      const save = Array.from(document.querySelectorAll('button')).find(
        (button) => button.textContent === '保存规则'
      ) as HTMLButtonElement | undefined;
      expect(save?.disabled).toBe(true);
    });
  });

  it('shows the API error when saving a rule fails', async () => {
    mocks.getUserGroup.mockResolvedValue(dynamicDetail);
    mocks.updateUserGroupRule.mockResolvedValue({ success: false, message: '规则无效' });
    window.history.replaceState({}, '', '/account/user-group/detail?id=group-1&type=member');
    renderWithProviders(<UserGroupDetail />);

    await screen.findByText('段誉');
    fireEvent.click(screen.getByRole('tab', { name: '规则配置' }));
    const input = await screen.findByDisplayValue('alice');
    fireEvent.change(input, { target: { value: 'bob' } });
    fireEvent.click(screen.getByRole('button', { name: '保存规则' }));

    expect(await screen.findByText('规则无效')).toBeDefined();
  });
});
