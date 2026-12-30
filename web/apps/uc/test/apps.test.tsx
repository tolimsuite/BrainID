import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import type { AuthServiceLike } from '@brainid/site-authentication';
import { AuthProvider } from '@brainid/site-authentication/react';
import { App } from 'antd';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import type { ReactElement } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { AccountPage } from '../src/modules/account';
import { AppsPage } from '../src/modules/apps';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getCurrentUser: vi.fn(),
  fetchAppList: vi.fn(),
  fetchAppGroups: vi.fn(),
  createAccessRequest: vi.fn(),
  cancelAccessRequest: vi.fn()
}));

vi.mock('../src/modules/apps/requests', () => ({
  fetchAppList: mocks.fetchAppList,
  fetchAppGroups: mocks.fetchAppGroups,
  createAccessRequest: mocks.createAccessRequest,
  cancelAccessRequest: mocks.cancelAccessRequest
}));

const user = {
  username: 'alice',
  fullName: 'Alice Chen'
};

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderWithApp(element: ReactElement, path = '/apps') {
  window.history.replaceState({}, '', path);
  const service: AuthServiceLike = {
    getCurrentUser: mocks.getCurrentUser,
    login: vi.fn(async () => ({ success: true })),
    logout: vi.fn(async () => undefined)
  };
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <AuthProvider service={service}>{element}</AuthProvider>
      </App>
    </I18nProvider>
  );
}

function renderPage() {
  return renderWithApp(<AppsPage />);
}

function pageOf(items: unknown[], total = items.length) {
  return { items, total, current: 1 };
}

beforeEach(() => {
  mocks.getCurrentUser.mockResolvedValue(user);
  mocks.fetchAppGroups.mockResolvedValue([
    { id: 'group-1', name: '办公应用', appCount: 2 },
    { id: 'group-2', name: '研发平台', appCount: 1 }
  ]);
  mocks.fetchAppList.mockResolvedValue(
    pageOf([
      {
        id: 'app-authorized',
        name: '审批门户',
        description: '发起和查看审批流程',
        protocol: 'OIDC',
        authorizationType: 'authorization',
        accessStatus: 'authorized',
        initLoginUrl: 'https://approval.example.com/login',
        loginCount: 3
      },
      {
        id: 'app-pending',
        name: '数据看板',
        description: '查看业务指标',
        protocol: 'SAML',
        authorizationType: 'approval',
        accessStatus: 'pending',
        requestId: 'req-1',
        requestReason: '需要查看季度数据'
      },
      {
        id: 'app-rejected',
        name: '代码仓库',
        protocol: 'CAS',
        authorizationType: 'approval',
        accessStatus: 'rejected',
        requestReason: '需要提交代码',
        reviewRemark: '请补充项目名称',
        reviewedTime: '2026-01-02T03:04:00Z'
      },
      {
        id: 'app-apply',
        name: '知识库',
        protocol: 'FORM',
        authorizationType: 'approval',
        accessStatus: 'apply',
        loginCount: 0
      }
    ])
  );
  mocks.createAccessRequest.mockResolvedValue({ success: true });
  mocks.cancelAccessRequest.mockResolvedValue({ success: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  vi.restoreAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AppsPage', () => {
  it('renders app cards with statuses and opens authorized apps in a new tab', async () => {
    const open = vi.spyOn(window, 'open').mockReturnValue(null);
    renderPage();

    expect(await screen.findByText('审批门户')).toBeDefined();
    expect(screen.getByText('数据看板')).toBeDefined();
    expect(screen.getByText('代码仓库')).toBeDefined();
    expect(screen.getByText('知识库')).toBeDefined();
    expect(screen.getByText('已开通')).toBeDefined();
    expect(screen.getByText('审批中')).toBeDefined();
    expect(screen.getByText('已驳回')).toBeDefined();
    expect(screen.getByText('未开通')).toBeDefined();
    expect(screen.getByText('申请理由：需要查看季度数据')).toBeDefined();
    expect(screen.getByText('驳回原因：请补充项目名称')).toBeDefined();
    expect(screen.getByText('已登录：3 次')).toBeDefined();
    expect(screen.getAllByText('已登录：0 次').length).toBeGreaterThan(0);
    expect(screen.getByText('BrainID统一身份')).toBeDefined();
    const navigation = screen.getByRole('navigation', { name: '主导航' });
    expect(navigation).toBeDefined();
    expect(screen.getByRole('link', { name: '应用中心' }).getAttribute('aria-current')).toBe(
      'page'
    );
    expect(screen.getByRole('link', { name: '我的账户' }).getAttribute('href')).toBe(
      '/account'
    );

    fireEvent.click(screen.getByRole('button', { name: /进入应用/ }));

    expect(open).toHaveBeenCalledWith(
      'https://approval.example.com/login',
      '_blank',
      'noopener,noreferrer'
    );
  });

  it('searches apps and filters by app group', async () => {
    renderPage();
    await screen.findByText('审批门户');

    const searchInput = screen.getByPlaceholderText('搜索应用名称');
    fireEvent.change(searchInput, { target: { value: '代码' } });
    fireEvent.click(screen.getByRole('button', { name: /搜\s*索/ }));

    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenCalledWith({
        name: '代码',
        groupId: undefined,
        loginState: 'all',
        current: 1,
        pageSize: 12
      });
    });

    fireEvent.mouseDown(screen.getByRole('combobox', { name: '应用分组' }));
    fireEvent.click(await screen.findByText('研发平台'));

    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenCalledWith({
        name: '代码',
        groupId: 'group-2',
        loginState: 'all',
        current: 1,
        pageSize: 12
      });
    });
  });

  it('cancels a pending request and refreshes the list', async () => {
    renderPage();
    await screen.findByText('数据看板');

    fireEvent.click(screen.getByRole('button', { name: '取消申请' }));
    fireEvent.click(await screen.findByRole('button', { name: /确认取消/ }));

    await waitFor(() => {
      expect(mocks.cancelAccessRequest).toHaveBeenCalledWith('req-1');
    });
    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenCalledTimes(2);
    });
  });

  it('submits an access request with a reason and refreshes the list', async () => {
    renderPage();
    await screen.findByText('知识库');

    fireEvent.click(screen.getByRole('button', { name: /申请使用/ }));
    expect(await screen.findByText('申请使用 知识库')).toBeDefined();

    const reason = await screen.findByPlaceholderText('请填写申请理由（可选）');
    fireEvent.change(reason, { target: { value: '  需要查阅文档  ' } });
    fireEvent.click(screen.getByRole('button', { name: /提交申请/ }));

    await waitFor(() => {
      expect(mocks.createAccessRequest).toHaveBeenCalledWith('app-apply', '  需要查阅文档  ');
    });
    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenCalledTimes(2);
    });
  });

  it('re-applies with the previous request reason prefilled', async () => {
    renderPage();
    await screen.findByText('代码仓库');

    fireEvent.click(screen.getByRole('button', { name: /重新申请/ }));
    expect(await screen.findByText('重新申请 代码仓库')).toBeDefined();
    expect(await screen.findByDisplayValue('需要提交代码')).toBeDefined();

    fireEvent.click(screen.getByRole('button', { name: /提交申请/ }));
    await waitFor(() => {
      expect(mocks.createAccessRequest).toHaveBeenCalledWith('app-rejected', '需要提交代码');
    });
  });

  it('shows an error state with retry when loading fails', async () => {
    mocks.fetchAppList.mockRejectedValueOnce(new Error('network'));
    renderPage();

    expect(await screen.findByText('加载应用列表失败')).toBeDefined();
    fireEvent.click(screen.getByRole('button', { name: /重\s?试/ }));

    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenCalledTimes(2);
    });
    expect(await screen.findByText('审批门户')).toBeDefined();
  });

  it('shows an empty state when no apps match', async () => {
    mocks.fetchAppList.mockResolvedValue(pageOf([]));
    renderPage();

    expect(await screen.findByText('没有找到应用')).toBeDefined();
  });
  it('filters apps by login state', async () => {
    renderPage();
    await screen.findByText('审批门户');

    fireEvent.click(screen.getByRole('radio', { name: '已登录过' }));
    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenLastCalledWith({
        name: undefined,
        groupId: undefined,
        loginState: 'logged_in',
        current: 1,
        pageSize: 12
      });
    });

    fireEvent.click(screen.getByRole('radio', { name: '尚未登录' }));
    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenLastCalledWith({
        name: undefined,
        groupId: undefined,
        loginState: 'never_logged_in',
        current: 1,
        pageSize: 12
      });
    });

    fireEvent.click(screen.getByRole('radio', { name: '全部' }));
    await waitFor(() => {
      expect(mocks.fetchAppList).toHaveBeenLastCalledWith({
        name: undefined,
        groupId: undefined,
        loginState: 'all',
        current: 1,
        pageSize: 12
      });
    });
  });

  it('renders the app center inside the account page for /apps', async () => {
    renderWithApp(<AccountPage />, '/apps');

    expect(await screen.findByText('审批门户')).toBeDefined();
    expect(screen.getByRole('heading', { level: 1, name: '我的账户' })).toBeDefined();
    expect(screen.getByRole('heading', { level: 2, name: '我的应用' })).toBeDefined();
    expect(screen.getAllByRole('menuitem')).toHaveLength(6);
    expect(
      screen.getByRole('menuitem', { name: '我的应用' }).classList.contains('ant-menu-item-selected')
    ).toBe(true);
    expect(window.location.pathname).toBe('/apps');
  });
});
