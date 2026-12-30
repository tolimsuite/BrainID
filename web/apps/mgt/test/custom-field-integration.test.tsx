import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { CreateOrganization } from '../src/modules/account/user-list/components/create-organization/create-organization';
import { UpdateOrganization } from '../src/modules/account/user-list/components/update-organization/update-organization';
import { CreateUser } from '../src/modules/account/user-list/components/create-user/create-user';
import { UpdateUser } from '../src/modules/account/user-list/components/update-user/update-user';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  mgtCustomFieldGetCustomFieldList: vi.fn(),
  getOrganization: vi.fn(),
  getUser: vi.fn(),
  createUser: vi.fn(),
  updateUser: vi.fn(),
  userParamCheck: vi.fn(),
  passwordGenerate: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    customField: {
      mgtCustomFieldGetCustomFieldList: mocks.mgtCustomFieldGetCustomFieldList
    }
  }
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getOrganization: mocks.getOrganization,
  getUser: mocks.getUser,
  createUser: mocks.createUser,
  updateUser: mocks.updateUser,
  userParamCheck: mocks.userParamCheck,
  passwordGenerate: mocks.passwordGenerate
}));

const definitions = [
  {
    id: 'user-no',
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
    id: 'org-region',
    scope: 'ORGANIZATION',
    key: 'region',
    label: '区域',
    fieldType: 'TEXT',
    required: true,
    options: [],
    enabled: true,
    sort: 100
  },
  {
    id: 'org-level',
    scope: 'ORGANIZATION',
    key: 'level',
    label: '级别',
    fieldType: 'NUMBER',
    required: false,
    options: [],
    enabled: true,
    sort: 110
  },
  {
    id: 'org-hired',
    scope: 'ORGANIZATION',
    key: 'hired_on',
    label: '成立日期',
    fieldType: 'DATE',
    required: false,
    options: [],
    enabled: true,
    sort: 120
  },
  {
    id: 'org-active',
    scope: 'ORGANIZATION',
    key: 'active',
    label: '启用中',
    fieldType: 'BOOLEAN',
    required: false,
    options: [],
    enabled: true,
    sort: 130
  },
  {
    id: 'org-grade',
    scope: 'ORGANIZATION',
    key: 'grade',
    label: '等级',
    fieldType: 'SELECT',
    required: false,
    options: ['A', 'B'],
    enabled: true,
    sort: 140
  }
];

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

async function selectOption(combobox: HTMLElement, label: string): Promise<void> {
  fireEvent.mouseDown(combobox);
  fireEvent.focus(combobox);
  const option = await waitFor(() => {
    const found = Array.from(document.querySelectorAll('.ant-select-item-option')).find(
      (element) => element.textContent?.trim() === label
    );
    if (!found) {
      throw new Error(`option ${label} not found`);
    }
    return found;
  });
  fireEvent.click(option);
}

async function waitForFormReady(dialog: HTMLElement): Promise<void> {
  await waitFor(() => {
    expect(dialog.querySelectorAll('[data-pro-field-loading="true"]').length).toBe(0);
  });
}

beforeEach(() => {
  mocks.mgtCustomFieldGetCustomFieldList.mockImplementation(
    async (params: { scope?: string }) => ({
      data: {
        success: true,
        result: {
          list: definitions.filter((definition) => definition.scope === params.scope),
          pagination: { total: 1 }
        }
      }
    })
  );
  mocks.getOrganization.mockResolvedValue({
    id: 'org-1',
    name: '研发部',
    type: 'department',
    code: 'RD',
    order: 1,
    desc: '',
    customFields: {
      region: '华东',
      level: 3,
      hired_on: '2026-12-30',
      active: true,
      grade: 'A'
    }
  });
  mocks.getUser.mockResolvedValue({
    id: 'user-1',
    username: 'alice',
    fullName: '爱丽丝',
    email: 'alice@example.com',
    customFields: { employee_no: 'E-001' }
  });
  mocks.createUser.mockResolvedValue({ success: true });
  mocks.updateUser.mockResolvedValue({ success: true });
  mocks.userParamCheck.mockResolvedValue({ success: true, result: true });
  mocks.passwordGenerate.mockResolvedValue({ success: true, result: 'generated-password' });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('organization custom fields integration', () => {
  it('renders organization custom fields and submits normalized values when creating', async () => {
    const onFinish = vi.fn().mockResolvedValue(true);
    renderWithProviders(
      <CreateOrganization
        visible
        currentNode={{ id: 'root', name: '根组织' }}
        onCancel={vi.fn()}
        onFinish={onFinish}
      />
    );

    const dialog = await screen.findByRole('dialog');
    await waitForFormReady(dialog);
    await waitFor(() => {
      expect(mocks.mgtCustomFieldGetCustomFieldList).toHaveBeenCalledWith({
        current: 1,
        pageSize: 200,
        scope: 'ORGANIZATION',
        enabled: true
      });
    });
    expect(await within(dialog).findByPlaceholderText('请输入区域')).toBeDefined();

    await selectOption(within(dialog).getAllByRole('combobox')[0], '部门');
    fireEvent.change(within(dialog).getByPlaceholderText('请输入组织名称'), {
      target: { value: '研发部' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /确\s*认/ }));

    expect(await within(dialog).findByText('区域为必填项')).toBeDefined();
    expect(onFinish).not.toHaveBeenCalled();

    fireEvent.change(within(dialog).getByPlaceholderText('请输入区域'), {
      target: { value: '华东' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /确\s*认/ }));

    await waitFor(() => {
      expect(onFinish).toHaveBeenCalledWith(
        expect.objectContaining({
          name: '研发部',
          type: 'department',
          customFields: { region: '华东' }
        })
      );
    });
  });

  it('prefills organization custom fields when editing and submits them back', async () => {
    const onFinish = vi.fn().mockResolvedValue(true);
    renderWithProviders(
      <UpdateOrganization
        visible
        currentNode="org-1"
        onCancel={vi.fn()}
        onFinish={onFinish}
      />
    );

    const dialog = await screen.findByRole('dialog');
    await waitForFormReady(dialog);
    expect(await within(dialog).findByDisplayValue('华东')).toBeDefined();
    expect(within(dialog).getByDisplayValue('3')).toBeDefined();
    await waitFor(() => {
      expect(
        (within(dialog).getByPlaceholderText('请选择成立日期') as HTMLInputElement).value
      ).toBe('2026-12-30');
    });
    expect(within(dialog).getByRole('switch').getAttribute('aria-checked')).toBe('true');

    fireEvent.click(within(dialog).getByRole('button', { name: /确\s*认/ }));

    await waitFor(() => {
      expect(onFinish).toHaveBeenCalledWith(
        expect.objectContaining({
          id: 'org-1',
          customFields: {
            region: '华东',
            level: 3,
            hired_on: '2026-12-30',
            active: true,
            grade: 'A'
          }
        })
      );
    });
  });
});

describe('user custom fields integration', () => {
  it('renders and submits user custom fields when creating a user', async () => {
    const onFinish = vi.fn();
    renderWithProviders(
      <CreateUser
        visible
        organization={{ id: 'org-1', name: '研发部' }}
        onCancel={vi.fn()}
        onFinish={onFinish}
      />
    );

    const dialog = await screen.findByRole('dialog');
    await waitForFormReady(dialog);
    expect(await within(dialog).findByPlaceholderText('请输入工号')).toBeDefined();

    fireEvent.change(await within(dialog).findByPlaceholderText('请输入用户名'), {
      target: { value: 'alice' }
    });
    fireEvent.change(within(dialog).getByPlaceholderText('请输入姓名'), {
      target: { value: '爱丽丝' }
    });
    fireEvent.change(await within(dialog).findByPlaceholderText('请输入登录密码'), {
      target: { value: 'Password123!' }
    });
    fireEvent.change(within(dialog).getByPlaceholderText('请输入邮箱'), {
      target: { value: 'alice@example.com' }
    });
    fireEvent.change(within(dialog).getByPlaceholderText('请输入工号'), {
      target: { value: 'E-001' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /确\s*认/ }));

    await waitFor(() => {
      expect(mocks.createUser).toHaveBeenCalledWith(
        expect.objectContaining({ customFields: { employee_no: 'E-001' } })
      );
    });
  });

  it('prefills and preserves user custom fields when updating a user', async () => {
    const onFinish = vi.fn();
    renderWithProviders(
      <UpdateUser
        visible
        id="user-1"
        onCancel={vi.fn()}
        afterClose={vi.fn()}
        onFinish={onFinish}
      />
    );

    const dialog = await screen.findByRole('dialog');
    await waitForFormReady(dialog);
    expect(await within(dialog).findByDisplayValue('E-001')).toBeDefined();
    fireEvent.click(within(dialog).getByRole('button', { name: /确\s*认/ }));

    await waitFor(() => {
      expect(mocks.updateUser).toHaveBeenCalledWith(
        expect.objectContaining({
          id: 'user-1',
          customFields: { employee_no: 'E-001' }
        })
      );
    });
  });
});
