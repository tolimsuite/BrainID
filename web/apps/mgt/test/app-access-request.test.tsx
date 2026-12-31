import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AppAccessRequestPage from '../src/modules/app/app-access-request';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAppAccessRequestList: vi.fn(),
  approveAppAccessRequest: vi.fn(),
  rejectAppAccessRequest: vi.fn(),
  hasPermission: vi.fn()
}));

vi.mock('../src/modules/app/app-access-request/service', () => ({
  getAppAccessRequestList: mocks.getAppAccessRequestList,
  approveAppAccessRequest: mocks.approveAppAccessRequest,
  rejectAppAccessRequest: mocks.rejectAppAccessRequest
}));

vi.mock('../src/components/administrator-permission', () => ({
  useAdministratorPermission: () => ({
    hasPermission: mocks.hasPermission
  })
}));

const pendingRequest = {
  id: 'req-1',
  appId: 'app-1',
  appName: '运营后台',
  appIcon: '',
  appProtocol: 'OIDC',
  appCode: 'ops_admin',
  userId: 'user-1',
  username: 'alice',
  fullName: '爱丽丝',
  avatar: '',
  reason: '需要处理运营数据',
  status: 'PENDING',
  createTime: '2026-12-30 10:00:00'
};

const approvedRequest = {
  id: 'req-2',
  appId: 'app-2',
  appName: '用户中心',
  appProtocol: 'SAML',
  appCode: 'uc',
  userId: 'user-2',
  username: 'bob',
  fullName: '鲍勃',
  reason: '需要访问用户中心',
  status: 'APPROVED',
  reviewRemark: '已确认',
  reviewerName: '管理员',
  createTime: '2026-12-29 10:00:00',
  reviewedTime: '2026-12-29 11:00:00'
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
  mocks.hasPermission.mockImplementation(
    (code: string) => code === 'app:access_request:manage'
  );
  mocks.getAppAccessRequestList.mockResolvedValue({
    list: [pendingRequest, approvedRequest],
    total: 2
  });
  mocks.approveAppAccessRequest.mockResolvedValue({ success: true, result: true });
  mocks.rejectAppAccessRequest.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('AppAccessRequestPage', () => {
  it('renders applicants, applications, statuses and pending-only actions', async () => {
    renderWithProviders(<AppAccessRequestPage />);

    expect(await screen.findByText('爱丽丝')).toBeDefined();
    expect(screen.getByText('alice')).toBeDefined();
    expect(screen.getByText('运营后台')).toBeDefined();
    expect(screen.getByText('ops_admin')).toBeDefined();
    expect(screen.getByText('OIDC')).toBeDefined();
    expect(screen.getByText('需要处理运营数据')).toBeDefined();
    expect(screen.getByText('待审批')).toBeDefined();
    expect(screen.getByText('已通过')).toBeDefined();
    expect(screen.getByText('已确认')).toBeDefined();
    expect(screen.getByText('管理员')).toBeDefined();
    expect(screen.getByText('鲍勃')).toBeDefined();
    expect(screen.getAllByText('通过')).toHaveLength(1);
    expect(screen.getAllByText('驳回')).toHaveLength(1);
  });

  it('hides review actions without app:access_request:manage permission', async () => {
    mocks.hasPermission.mockReturnValue(false);
    renderWithProviders(<AppAccessRequestPage />);

    await screen.findByText('爱丽丝');
    expect(screen.queryByText('通过')).toBeNull();
    expect(screen.queryByText('驳回')).toBeNull();
  });

  it('approves a request with a remark', async () => {
    renderWithProviders(<AppAccessRequestPage />);

    fireEvent.click(await screen.findByText('通过'));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('通过访问申请')).toBeDefined();

    fireEvent.change(
      await within(dialog).findByPlaceholderText('请输入审批意见（选填，最多 500 个字符）'),
      {
        target: { value: '同意开通' }
      }
    );
    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => (button.textContent ?? '').replace(/\s/g, '').includes('确'));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton as Element);

    await waitFor(() => {
      expect(mocks.approveAppAccessRequest).toHaveBeenCalledWith({
        id: 'req-1',
        remark: '同意开通'
      });
    });
    expect(await screen.findByText('操作成功')).toBeDefined();
  });

  it('rejects a request without requiring a remark', async () => {
    renderWithProviders(<AppAccessRequestPage />);

    fireEvent.click(await screen.findByText('驳回'));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('驳回访问申请')).toBeDefined();

    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => (button.textContent ?? '').replace(/\s/g, '').includes('确'));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton as Element);

    await waitFor(() => {
      expect(mocks.rejectAppAccessRequest).toHaveBeenCalledWith({
        id: 'req-1',
        remark: undefined
      });
    });
  });

  it('keeps the review dialog open when rejecting fails', async () => {
    mocks.rejectAppAccessRequest.mockResolvedValue({
      success: false,
      message: '访问申请已处理'
    });
    renderWithProviders(<AppAccessRequestPage />);

    fireEvent.click(await screen.findByText('驳回'));
    const dialog = await screen.findByRole('dialog');
    const submitButton = within(dialog)
      .getAllByRole('button')
      .find((button) => (button.textContent ?? '').replace(/\s/g, '').includes('确'));
    fireEvent.click(submitButton as Element);

    expect(await screen.findByText('访问申请已处理')).toBeDefined();
    expect(screen.getByRole('dialog')).toBeDefined();
  });
});
