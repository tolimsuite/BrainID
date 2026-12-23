import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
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
  getAppAccessPolicyList: vi.fn()
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getUserGroupList: mocks.getUserGroupList,
  createUserGroup: vi.fn(),
  getUserGroup: mocks.getUserGroup,
  updateUserGroup: vi.fn(),
  removeUserGroup: vi.fn(),
  getUserGroupMemberList: mocks.getUserGroupMemberList,
  addMemberToUserGroup: vi.fn(),
  removeUserGroupMember: vi.fn(),
  getUserListNotInGroup: vi.fn(),
  getAppAccessPolicyList: mocks.getAppAccessPolicyList,
  removeAppAccessPolicy: vi.fn()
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
});
