import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AdministratorPage from '../src/modules/security/administrator';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAdministratorList: vi.fn(),
  disableAdministrator: vi.fn(),
  enableAdministrator: vi.fn(),
  deleteAdministrator: vi.fn(),
  getAdministrator: vi.fn(),
  resetAdministratorPassword: vi.fn(),
  updateAdministrator: vi.fn(),
  administratorParamCheck: vi.fn(),
  getAllRoles: vi.fn(),
  assignRoles: vi.fn()
}));

vi.mock('../src/modules/security/administrator/service', () => ({
  getAdministratorList: mocks.getAdministratorList,
  createAdministrator: vi.fn(),
  updateAdministrator: mocks.updateAdministrator,
  deleteAdministrator: mocks.deleteAdministrator,
  getAdministrator: mocks.getAdministrator,
  enableAdministrator: mocks.enableAdministrator,
  disableAdministrator: mocks.disableAdministrator,
  resetAdministratorPassword: mocks.resetAdministratorPassword,
  administratorParamCheck: mocks.administratorParamCheck,
  getAllRoles: mocks.getAllRoles,
  assignRoles: mocks.assignRoles,
  searchCandidateUsers: vi.fn(async () => [])
}));

const administratorsPage = {
  list: [
    {
      id: 'admin-1',
      username: 'admin',
      fullName: '张三',
      phone: '+8613800000000',
      phoneVerified: true,
      email: 'admin@brainid.cn',
      emailVerified: true,
      status: 'enabled',
      initialized: true,
      authTotal: 128,
      lastAuthIp: '203.0.113.10',
      lastAuthTime: '2026-12-09 18:22:00',
      remark: '系统初始化管理员',
      roleIds: ['builtin-super-admin'],
      roles: [{ id: 'builtin-super-admin', name: '超级管理员', code: 'super_admin' }]
    },
    {
      id: 'admin-2',
      username: 'ops_admin',
      fullName: '李四',
      phone: '+8613700000001',
      phoneVerified: true,
      email: 'ops@brainid.cn',
      emailVerified: false,
      status: 'enabled',
      initialized: false,
      authTotal: 23,
      lastAuthIp: '',
      lastAuthTime: '2026-12-08 15:10:00',
      remark: '运维管理员',
      roleIds: ['role-viewer'],
      roles: [{ id: 'role-viewer', name: '只读角色', code: 'viewer' }]
    }
  ],
  total: 2
};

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
        <AdministratorPage />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.getAllRoles.mockResolvedValue([
    {
      id: 'builtin-super-admin',
      name: '超级管理员',
      code: 'super_admin',
      builtin: true,
      enabled: true,
      permissions: ['*']
    },
    {
      id: 'role-viewer',
      name: '只读角色',
      code: 'viewer',
      builtin: false,
      enabled: true,
      permissions: ['app:view']
    }
  ]);
  mocks.assignRoles.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('AdministratorPage', () => {
  it('renders the administrator table and disables the switch of the initialized admin', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    renderPage();

    expect(await screen.findByText('admin')).toBeDefined();
    expect(await screen.findByText('ops_admin')).toBeDefined();
    expect(screen.getByText('张三')).toBeDefined();
    expect(screen.getByText('李四')).toBeDefined();
    expect(screen.getByText('系统初始化管理员')).toBeDefined();
    expect(screen.getAllByText('超级管理员').length).toBeGreaterThan(0);
    expect(screen.getAllByText('只读角色').length).toBeGreaterThan(0);
    await waitFor(() => {
      expect(mocks.getAdministratorList).toHaveBeenCalledWith(
        expect.objectContaining({ current: 1, pageSize: 10 })
      );
    });

    const switches = screen.getAllByRole('switch');
    expect((switches[0] as HTMLButtonElement).disabled).toBe(true);
    expect((switches[1] as HTMLButtonElement).disabled).toBe(false);
  });

  it('disables an administrator after confirmation', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    mocks.disableAdministrator.mockResolvedValue({ success: true });
    renderPage();

    const switches = await screen.findAllByRole('switch');
    fireEvent.click(switches[1]);

    expect((await screen.findAllByText('确定禁用该管理员吗？')).length).toBeGreaterThan(0);
    const confirmButtons = await screen.findAllByRole('button', { name: /确\s?认/ });
    fireEvent.click(confirmButtons[confirmButtons.length - 1]);

    await waitFor(() => {
      expect(mocks.disableAdministrator).toHaveBeenCalledWith('admin-2');
    });
  });

  it('opens the create administrator modal', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /添加管理员/ }));

    const dialog = await screen.findByRole('dialog');
    expect(await within(dialog).findByText('选择用户')).toBeDefined();
    expect(await within(dialog).findByText('角色')).toBeDefined();
    expect(
      await within(dialog).findByText('留空时默认授予内置超级管理员角色。')
    ).toBeDefined();
    expect((await within(dialog).findAllByRole('combobox')).length).toBeGreaterThanOrEqual(2);
    await waitFor(() => expect(mocks.getAllRoles).toHaveBeenCalled());
  });

  it('assigns roles from the row action modal', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    renderPage();

    await screen.findByText('ops_admin');
    const secondRow = screen.getByText('ops_admin').closest('tr');
    expect(secondRow).not.toBeNull();
    fireEvent.click(within(secondRow as HTMLElement).getByText('分配角色'));

    const dialog = await screen.findByRole('dialog');
    expect(await within(dialog).findByText('分配角色')).toBeDefined();
    await waitFor(() => expect(mocks.getAllRoles).toHaveBeenCalled());

    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => button.textContent?.includes('确'));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton!);

    await waitFor(() => {
      expect(mocks.assignRoles).toHaveBeenCalledWith('admin-2', ['role-viewer']);
    });
  });

  it('keeps the reset password dialog open when the reset fails', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    mocks.resetAdministratorPassword.mockResolvedValue({ success: false });
    renderPage();

    await screen.findByText('admin');
    fireEvent.click(screen.getAllByText('重置密码')[0]!);
    const dialog = await screen.findByRole('dialog');
    fireEvent.change(await within(dialog).findByPlaceholderText('请输入新密码'), {
      target: { value: 'NewPassword1!' }
    });
    fireEvent.change(await within(dialog).findByPlaceholderText('请输入确认密码'), {
      target: { value: 'NewPassword1!' }
    });
    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => button.textContent?.includes('确'));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton!);

    await waitFor(() => {
      expect(mocks.resetAdministratorPassword).toHaveBeenCalled();
    });
    await screen.findByText('修改失败');
    expect(screen.getByRole('dialog')).toBeDefined();
  });

  it('sends an explicit empty phone when clearing it in the update dialog', async () => {
    mocks.getAdministratorList.mockResolvedValue(administratorsPage);
    mocks.getAdministrator.mockResolvedValue(administratorsPage.list[0]);
    mocks.updateAdministrator.mockResolvedValue({ success: true });
    mocks.administratorParamCheck.mockResolvedValue({ success: true, result: true });
    renderPage();

    await screen.findByText('admin');
    fireEvent.click(screen.getAllByText('修改')[0]!);
    const dialog = await screen.findByRole('dialog');
    const fullNameInput = await within(dialog).findByPlaceholderText('请输入用户姓名');
    const phoneInput = await within(dialog).findByPlaceholderText('请输入手机号');
    await waitFor(() => {
      expect((fullNameInput as HTMLInputElement).value).toBe('张三');
      expect((phoneInput as HTMLInputElement).value).toBe('13800000000');
    });
    fireEvent.change(phoneInput, { target: { value: '' } });
    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => button.textContent?.includes('确'));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton!);

    await waitFor(() => {
      expect(mocks.updateAdministrator).toHaveBeenCalledWith(
        expect.objectContaining({ id: 'admin-1', fullName: '张三', phone: '' })
      );
    });
  });
});
