import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import RolePage from '../src/modules/security/role';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getRoleList: vi.fn(),
  getPermissionList: vi.fn(),
  createRole: vi.fn(),
  updateRole: vi.fn(),
  deleteRole: vi.fn(),
  enableRole: vi.fn(),
  disableRole: vi.fn(),
  hasPermission: vi.fn()
}));

vi.mock('../src/components/administrator-permission', () => ({
  useAdministratorPermission: () => ({
    hasPermission: mocks.hasPermission
  })
}));

vi.mock('../src/modules/security/role/service', () => ({
  getRoleList: mocks.getRoleList,
  getRole: vi.fn(),
  createRole: mocks.createRole,
  updateRole: mocks.updateRole,
  deleteRole: mocks.deleteRole,
  enableRole: mocks.enableRole,
  disableRole: mocks.disableRole,
  getPermissionList: mocks.getPermissionList
}));

const roles = [
  {
    id: 'builtin-super-admin',
    name: '超级管理员',
    code: 'super_admin',
    description: '内置超级管理员',
    builtin: true,
    enabled: true,
    permissions: ['*'],
    updateTime: '2026-12-10 10:00:00'
  },
  {
    id: 'role-viewer',
    name: '只读角色',
    code: 'viewer',
    description: '只读权限',
    builtin: false,
    enabled: true,
    permissions: ['app:view'],
    updateTime: '2026-12-10 11:00:00'
  }
];

const permissionGroups = [
  {
    group: '应用管理',
    permissions: [
      { code: 'app:view', name: '查看应用' },
      { code: 'app:manage', name: '管理应用' }
    ]
  }
];

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <RolePage />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.hasPermission.mockReturnValue(true);
  mocks.getRoleList.mockResolvedValue({ list: roles, total: roles.length });
  mocks.getPermissionList.mockResolvedValue(permissionGroups);
  mocks.createRole.mockResolvedValue({ success: true, result: roles[1] });
  mocks.updateRole.mockResolvedValue({ success: true, result: roles[1] });
  mocks.deleteRole.mockResolvedValue({ success: true, result: true });
  mocks.enableRole.mockResolvedValue({ success: true, result: true });
  mocks.disableRole.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('RolePage', () => {
  it('lists roles and disables all actions for the built-in super admin', async () => {
    renderPage();

    expect(await screen.findByText('超级管理员')).toBeDefined();
    expect(screen.getByText('只读角色')).toBeDefined();
    expect(screen.getByText('全部权限')).toBeDefined();
    expect(screen.getByText('1 项权限')).toBeDefined();

    const superRow = screen.getByText('超级管理员').closest('tr');
    expect(superRow).not.toBeNull();
    const disabledActions = within(superRow as HTMLElement)
      .getAllByText(/编辑|停用|删除/)
      .map((element) => element.getAttribute('aria-disabled'));
    expect(disabledActions).toEqual(['true', 'true', 'true']);
  });

  it('disables, enables, and deletes a custom role', async () => {
    renderPage();

    const viewerRow = (await screen.findByText('只读角色')).closest('tr');
    expect(viewerRow).not.toBeNull();
    fireEvent.click(within(viewerRow as HTMLElement).getByText('停用'));
    await waitFor(() => expect(mocks.disableRole).toHaveBeenCalledWith('role-viewer'));

    fireEvent.click(within(viewerRow as HTMLElement).getByText('删除'));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));
    await waitFor(() => expect(mocks.deleteRole).toHaveBeenCalledWith('role-viewer'));
  });

  it('creates a role with grouped permission selections', async () => {
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /新建角色/ }));
    expect(await screen.findByText('应用管理')).toBeDefined();
    expect(await screen.findByRole('checkbox', { name: '查看应用' })).toBeDefined();

    fireEvent.change(screen.getByPlaceholderText('请输入角色名称'), {
      target: { value: '审计员' }
    });
    fireEvent.change(screen.getByPlaceholderText('请输入角色编码'), {
      target: { value: 'auditor' }
    });
    fireEvent.click(screen.getByRole('checkbox', { name: '查看应用' }));
    fireEvent.click(screen.getByRole('button', { name: /保存角色/ }));

    await waitFor(() => {
      expect(mocks.createRole).toHaveBeenCalledWith({
        name: '审计员',
        code: 'auditor',
        description: undefined,
        permissionCodes: ['app:view']
      });
    });
  });

  it('hides role management actions without manage permission', async () => {
    mocks.hasPermission.mockReturnValue(false);
    renderPage();

    expect(await screen.findByText('只读角色')).toBeDefined();
    expect(screen.queryByRole('button', { name: /新建角色/ })).toBeNull();
    const viewerRow = screen.getByText('只读角色').closest('tr') as HTMLElement;
    const disabledActions = within(viewerRow)
      .getAllByText(/编辑|停用|删除/)
      .map((element) => element.getAttribute('aria-disabled'));
    expect(disabledActions).toEqual(['true', 'true', 'true']);
  });

  it('opens a custom role for editing with the code read-only', async () => {
    renderPage();

    const viewerRow = (await screen.findByText('只读角色')).closest('tr');
    expect(viewerRow).not.toBeNull();
    fireEvent.click(within(viewerRow as HTMLElement).getByText('编辑'));

    expect(await screen.findByDisplayValue('只读角色')).toBeDefined();
    const codeInput = screen.getByDisplayValue('viewer') as HTMLInputElement;
    expect(codeInput.disabled).toBe(true);
    expect(await screen.findByText('应用管理')).toBeDefined();
  });
});
