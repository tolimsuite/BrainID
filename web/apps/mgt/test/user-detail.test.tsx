import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import UserDetail from '../src/modules/account/user-detail';
import { toUserUpdateParam } from '../src/modules/account/user-detail/components/user-info/user-info';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getUser: vi.fn(),
  getUserIdpBind: vi.fn(),
  getLoginAuditList: vi.fn(),
  getAppAccessPolicyList: vi.fn(),
  getCustomFieldList: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    customField: {
      mgtCustomFieldGetCustomFieldList: mocks.getCustomFieldList
    }
  }
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getUser: mocks.getUser,
  getUserIdpBind: mocks.getUserIdpBind,
  getLoginAuditList: mocks.getLoginAuditList,
  unbindIdp: vi.fn(),
  getRootOrganization: vi.fn(),
  getChildOrganization: vi.fn(),
  getSearchOrganizationTree: vi.fn(),
  getOrganization: vi.fn(),
  createOrganization: vi.fn(),
  updateOrganization: vi.fn(),
  removeOrganization: vi.fn(),
  moveOrganization: vi.fn(),
  getUserList: vi.fn(),
  createUser: vi.fn(),
  updateUser: vi.fn(),
  removeUser: vi.fn(),
  removeBatchUser: vi.fn(),
  userParamCheck: vi.fn(),
  enableUser: vi.fn(),
  disableUser: vi.fn(),
  unlockUser: vi.fn(),
  userResetPassword: vi.fn(),
  passwordGenerate: vi.fn(),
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

beforeEach(() => {
  mocks.getAppAccessPolicyList.mockResolvedValue({ list: [] });
  mocks.getCustomFieldList.mockResolvedValue({
    data: {
      success: true,
      result: {
        list: [
          {
            id: 'field-1',
            scope: 'USER',
            key: 'employee_no',
            label: '工号',
            fieldType: 'TEXT',
            required: true,
            options: [],
            enabled: true,
            sort: 100
          },
          {
            id: 'field-2',
            scope: 'USER',
            key: 'active',
            label: '在职',
            fieldType: 'BOOLEAN',
            required: false,
            options: [],
            enabled: true,
            sort: 110
          }
        ],
        pagination: { total: 2 }
      }
    }
  });
  mocks.getUser.mockResolvedValue({
    id: 'user-1',
    username: 'Brenda',
    fullName: '段誉',
    email: 'brenda@example.com',
    emailVerified: true,
    phone: '+8613100000000',
    phoneVerified: true,
    status: 'enabled',
    dataOrigin: 'input',
    authTotal: '3',
    createTime: '2026-12-01 10:00:00',
    customFields: { employee_no: 'E-001', active: true },
    positions: [{ id: 'position-1', name: '工程师', code: 'engineer' }]
  });
  mocks.getUserIdpBind.mockResolvedValue([
    { id: 'bind-1', idpName: '飞书', openId: 'brenda', bindTime: '2026-12-01 10:00:00' }
  ]);
  mocks.getLoginAuditList.mockResolvedValue({
    list: [
      {
        id: 'audit-1',
        appName: '用户中心',
        clientIp: '10.0.0.1',
        platform: 'macOS',
        browser: 'Chrome',
        location: '山东 青岛',
        eventTime: '2026-12-10 10:00:00',
        eventStatus: 'success'
      }
    ],
    pagination: { total: 1 }
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('UserDetailPage', () => {
  it('renders the user profile and the identity bindings', async () => {
    window.history.replaceState({}, '', '/account/user/detail?id=user-1&type=user_info');
    render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <UserDetail />
        </App>
      </I18nProvider>
    );

    expect(await screen.findByText('Brenda')).toBeDefined();
    expect(await screen.findByText('段誉')).toBeDefined();
    expect(await screen.findByText('飞书')).toBeDefined();
    expect(await screen.findByText('扩展字段')).toBeDefined();
    expect(await screen.findByText('工号')).toBeDefined();
    expect(screen.getByText('E-001')).toBeDefined();
    expect(screen.getByText('所属岗位')).toBeDefined();
    expect(screen.getByText('工程师')).toBeDefined();
    expect(mocks.getUserIdpBind).toHaveBeenCalledWith('user-1');
  });

  it('shows the sign-in logs on the audit tab', async () => {
    window.history.replaceState({}, '', '/account/user/detail?id=user-1&type=user_info');
    render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <UserDetail />
        </App>
      </I18nProvider>
    );

    await screen.findByText('Brenda');
    fireEvent.click(screen.getByRole('tab', { name: '登录日志' }));

    expect(await screen.findByText('用户中心')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getLoginAuditList).toHaveBeenCalledWith(
        'user-1',
        1,
        10,
        undefined
      );
    });

    const eventTimeHeader = screen
      .getAllByText('登录时间')
      .find((element) => element.closest('th') !== null);
    fireEvent.click(eventTimeHeader!);
    await waitFor(() => {
      expect(mocks.getLoginAuditList).toHaveBeenLastCalledWith('user-1', 1, 10, [
        { sorter: 'eventTime', asc: true }
      ]);
    });
    expect(window.location.search).toContain('type=login_audit');
  });

  it('shows the user status as read-only with no inline edit control', async () => {
    window.history.replaceState({}, '', '/account/user/detail?id=user-1&type=user_info');
    const { container } = render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <UserDetail />
        </App>
      </I18nProvider>
    );

    await screen.findByText('Brenda');
    await waitFor(() =>
      expect(container.querySelectorAll('[data-pro-field-loading="true"]').length).toBe(0)
    );
    const statusLabel = Array.from(container.querySelectorAll('.ant-descriptions-item-label')).find(
      (element) => element.textContent === '用户状态'
    );
    const statusItem = statusLabel?.closest('.ant-descriptions-item');
    expect(statusItem?.textContent).toContain('启用');
    expect(statusItem?.querySelector('.anticon-edit')).toBeNull();
  });

  it('omits status from the user profile update payload', () => {
    const param = toUserUpdateParam({
      id: 'user-1',
      username: 'Brenda',
      fullName: '段誉',
      nickName: 'Brenda',
      email: 'brenda@example.com',
      phone: '+8613100000000',
      remark: '备注',
      status: 'disabled',
      customFields: { employee_no: 'E-001' }
    });

    expect(param).not.toHaveProperty('status');
    expect(param).toMatchObject({
      id: 'user-1',
      fullName: '段誉',
      nickName: 'Brenda',
      email: 'brenda@example.com',
      phone: '+8613100000000',
      remark: '备注',
      customFields: { employee_no: 'E-001' }
    });
  });
});
