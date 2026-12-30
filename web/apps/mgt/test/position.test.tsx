import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import PositionPage from '../src/modules/account/position';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  mgtPositionGetPositionList: vi.fn(),
  mgtPositionCreatePosition: vi.fn(),
  mgtPositionUpdatePosition: vi.fn(),
  mgtPositionGetPosition: vi.fn(),
  mgtPositionDeletePosition: vi.fn(),
  mgtPositionEnablePosition: vi.fn(),
  mgtPositionDisablePosition: vi.fn(),
  mgtPositionGetPositionMembers: vi.fn(),
  mgtPositionAddPositionMembers: vi.fn(),
  mgtPositionRemovePositionMembers: vi.fn(),
  mgtPositionGetUserPositions: vi.fn(),
  mgtUserGetUserList: vi.fn(),
  mgtUserBatchGetUser: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    position: {
      mgtPositionGetPositionList: mocks.mgtPositionGetPositionList,
      mgtPositionCreatePosition: mocks.mgtPositionCreatePosition,
      mgtPositionUpdatePosition: mocks.mgtPositionUpdatePosition,
      mgtPositionGetPosition: mocks.mgtPositionGetPosition,
      mgtPositionDeletePosition: mocks.mgtPositionDeletePosition,
      mgtPositionEnablePosition: mocks.mgtPositionEnablePosition,
      mgtPositionDisablePosition: mocks.mgtPositionDisablePosition,
      mgtPositionGetPositionMembers: mocks.mgtPositionGetPositionMembers,
      mgtPositionAddPositionMembers: mocks.mgtPositionAddPositionMembers,
      mgtPositionRemovePositionMembers: mocks.mgtPositionRemovePositionMembers,
      mgtPositionGetUserPositions: mocks.mgtPositionGetUserPositions
    },
    userManagement: {
      mgtUserGetUserList: mocks.mgtUserGetUserList,
      mgtUserBatchGetUser: mocks.mgtUserBatchGetUser
    }
  }
}));

const position = {
  id: 'pos-1',
  name: '后端工程师',
  code: 'backend_engineer',
  sort: 10,
  enabled: true,
  remark: '负责服务端研发',
  memberCount: 1,
  createTime: '2026-12-10 10:00:00'
};

const member = {
  id: 'u1',
  username: 'zhangsan',
  fullName: '张三',
  email: 'zhangsan@example.com',
  phone: '13800000001',
  orgDisplayPath: 'BrainID/研发中心'
};

const users = [
  { id: 'u1', username: 'zhangsan', fullName: '张三' },
  { id: 'u2', username: 'lisi', fullName: '李四' }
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
        <PositionPage />
      </App>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.mgtPositionGetPositionList.mockResolvedValue({
    data: {
      success: true,
      result: { list: [position], pagination: { current: 1, total: 1 } }
    }
  });
  mocks.mgtPositionCreatePosition.mockResolvedValue({ data: { success: true, result: true } });
  mocks.mgtPositionUpdatePosition.mockResolvedValue({ data: { success: true, result: true } });
  mocks.mgtPositionGetPosition.mockResolvedValue({
    data: { success: true, result: position }
  });
  mocks.mgtPositionDeletePosition.mockResolvedValue({ data: { success: true, result: true } });
  mocks.mgtPositionEnablePosition.mockResolvedValue({ data: { success: true, result: true } });
  mocks.mgtPositionDisablePosition.mockResolvedValue({ data: { success: true, result: true } });
  mocks.mgtPositionGetPositionMembers.mockResolvedValue({
    data: {
      success: true,
      result: { list: [member], pagination: { current: 1, total: 1 } }
    }
  });
  mocks.mgtPositionAddPositionMembers.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtPositionRemovePositionMembers.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtUserGetUserList.mockResolvedValue({
    data: {
      success: true,
      result: { list: users, pagination: { current: 1, total: users.length } }
    }
  });
  mocks.mgtUserBatchGetUser.mockResolvedValue({ data: { success: true, result: users } });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('PositionPage', () => {
  it('renders the position list and its columns', async () => {
    renderPage();

    expect(await screen.findByText('后端工程师')).toBeDefined();
    expect(screen.getByText('backend_engineer')).toBeDefined();
    expect(screen.getByText('负责服务端研发')).toBeDefined();
    expect(screen.getByRole('button', { name: /新建岗位/ })).toBeDefined();
    await waitFor(() => {
      expect(mocks.mgtPositionGetPositionList).toHaveBeenCalledWith(
        expect.objectContaining({ current: 1, pageSize: 10 })
      );
    });
  });

  it('validates the create form and submits a valid position', async () => {
    renderPage();
    await screen.findByText('后端工程师');

    fireEvent.click(screen.getByRole('button', { name: /新建岗位/ }));
    const drawer = await screen.findByRole('dialog');
    const nameInput = within(drawer).getByPlaceholderText('请输入岗位名称');
    const codeInput = within(drawer).getByPlaceholderText('请输入岗位编码');

    fireEvent.change(nameInput, { target: { value: '测试工程师' } });
    fireEvent.change(codeInput, { target: { value: '1bad' } });
    fireEvent.click(within(drawer).getByRole('button', { name: /保\s?存/ }));

    expect(
      await within(drawer).findByText(
        '编码需以字母开头，只能包含字母、数字、下划线和横线，长度不超过 64 位'
      )
    ).toBeDefined();
    expect(mocks.mgtPositionCreatePosition).not.toHaveBeenCalled();

    fireEvent.change(codeInput, { target: { value: 'qa_engineer' } });
    fireEvent.click(within(drawer).getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.mgtPositionCreatePosition).toHaveBeenCalledWith({
        positionCreateParam: {
          name: '测试工程师',
          code: 'qa_engineer',
          sort: 100,
          enabled: true,
          remark: undefined
        }
      });
    });
  });

  it('opens the edit drawer with the position values and updates it', async () => {
    renderPage();
    const row = (await screen.findByText('后端工程师')).closest('tr');
    expect(row).not.toBeNull();

    fireEvent.click(within(row as HTMLElement).getByText('编辑'));
    expect((await screen.findByDisplayValue('后端工程师')) as HTMLInputElement).toBeDefined();
    expect((screen.getByDisplayValue('backend_engineer') as HTMLInputElement).value).toBe(
      'backend_engineer'
    );

    fireEvent.change(screen.getByDisplayValue('后端工程师'), {
      target: { value: '高级后端工程师' }
    });
    const drawer = await screen.findByRole('dialog');
    fireEvent.click(within(drawer).getByRole('button', { name: /保\s?存/ }));

    await waitFor(() => {
      expect(mocks.mgtPositionUpdatePosition).toHaveBeenCalledWith({
        positionUpdateParam: {
          id: 'pos-1',
          name: '高级后端工程师',
          code: 'backend_engineer',
          sort: 10,
          enabled: true,
          remark: '负责服务端研发'
        }
      });
    });
  });

  it('adds a member to the position from the members drawer', async () => {
    renderPage();
    const row = (await screen.findByText('后端工程师')).closest('tr');
    expect(row).not.toBeNull();

    fireEvent.click(within(row as HTMLElement).getByText('成员管理'));
    expect(await screen.findByText('岗位成员 - 后端工程师')).toBeDefined();
    expect(await screen.findByText('张三')).toBeDefined();
    await waitFor(() => {
      expect(mocks.mgtPositionGetPositionMembers).toHaveBeenCalledWith(
        expect.objectContaining({ id: 'pos-1', current: 1, pageSize: 10 })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /添加成员/ }));
    const userSelect = await screen.findByRole('combobox');
    fireEvent.mouseDown(userSelect.closest('.ant-select') as Element);
    fireEvent.focus(userSelect);
    const option = (await screen.findByText('李四')).closest('.ant-select-item-option');
    expect(option).not.toBeNull();
    fireEvent.click(option as Element);
    fireEvent.click(screen.getByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.mgtPositionAddPositionMembers).toHaveBeenCalledWith({
        id: 'pos-1',
        userIds: ['u2']
      });
    });
  });
});
