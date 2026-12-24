import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AppDetail from '../src/modules/app/app-detail';
import AppListPage from '../src/modules/app/app-list';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAppList: vi.fn(),
  getApp: vi.fn(),
  getAppConfig: vi.fn(),
  getAppAccountList: vi.fn(),
  getAppAccessPolicyList: vi.fn(),
  getAllAppGroupList: vi.fn()
}));

vi.mock('../src/modules/app/app-list/service', () => ({
  getAppList: mocks.getAppList,
  enableApp: vi.fn(),
  disableApp: vi.fn(),
  removeApp: vi.fn()
}));

vi.mock('../src/modules/app/app-detail/service', () => ({
  getApp: mocks.getApp,
  updateApp: vi.fn(),
  getAppConfig: mocks.getAppConfig,
  saveAppConfig: vi.fn(),
  getCertList: vi.fn().mockResolvedValue([]),
  getAppAccountList: mocks.getAppAccountList,
  createAccount: vi.fn(),
  removeAccount: vi.fn(),
  updateAppAccountActivateDefault: vi.fn(),
  updateAppAccountDeactivateDefault: vi.fn(),
  getAppAccessPolicyList: mocks.getAppAccessPolicyList,
  createAppAccessPolicy: vi.fn(),
  enableAppAccessPolicy: vi.fn(),
  disableAppAccessPolicy: vi.fn(),
  removeAppAccessPolicy: vi.fn(),
  getAllAppGroupList: mocks.getAllAppGroupList,
  searchUsers: vi.fn().mockResolvedValue([]),
  fetchUsersByIds: vi.fn().mockResolvedValue([]),
  fetchUserGroups: vi.fn().mockResolvedValue({ data: [], total: 0 })
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getRootOrganization: vi.fn().mockResolvedValue({ id: 'root', name: 'BrainID', isLeaf: false }),
  getChildOrganization: vi.fn().mockResolvedValue([])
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
  mocks.getAppList.mockResolvedValue({
    list: [
      {
        id: 'app-1',
        name: '统一用户中心',
        protocol: 'oidc',
        enabled: true,
        remark: '企业统一用户中心'
      }
    ],
    total: 1
  });
  mocks.getApp.mockResolvedValue({
    id: 'app-2',
    name: '运营后台',
    protocol: 'jwt',
    template: 'jwt',
    type: 'custom_made',
    enabled: true,
    clientId: 'client_ops_002',
    clientSecret: 'secret_ops_002',
    code: 'ops_admin'
  });
  mocks.getAppConfig.mockResolvedValue({
    redirectUrl: 'https://ops.example.com/sso',
    bindingType: 'post',
    idTokenSubjectType: 'user_id',
    idTokenTimeToLive: 300,
    protocolEndpoint: { idpSsoEndpoint: 'https://sso.example.com/jwt/sso' }
  });
  mocks.getAppAccountList.mockResolvedValue({ list: [], total: 0 });
  mocks.getAppAccessPolicyList.mockResolvedValue({ list: [], total: 0 });
  mocks.getAllAppGroupList.mockResolvedValue([]);
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AppListPage', () => {
  it('renders the application list', async () => {
    renderWithProviders(<AppListPage />);

    expect(await screen.findByText('统一用户中心')).toBeDefined();
    expect(await screen.findByText('已启用')).toBeDefined();
    expect(await screen.findByText('企业统一用户中心')).toBeDefined();
    expect(mocks.getAppList).toHaveBeenCalled();
    expect(screen.getByRole('link', { name: '管理' }).getAttribute('href')).toBe('#');
  });

  it('clears the applied search when the query filter is reset', async () => {
    renderWithProviders(<AppListPage />);
    await screen.findByText('统一用户中心');

    fireEvent.change(screen.getByLabelText('应用名称'), { target: { value: '统一' } });
    fireEvent.click(screen.getByRole('button', { name: /查\s?询/ }));
    await waitFor(() => {
      expect(mocks.getAppList).toHaveBeenLastCalledWith(
        expect.objectContaining({ name: '统一' })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /重\s?置/ }));
    await waitFor(() => {
      expect(mocks.getAppList).toHaveBeenLastCalledWith(
        expect.objectContaining({ name: undefined })
      );
    });
  });
});

describe('AppDetailPage', () => {
  it('renders the JWT protocol configuration for the app', async () => {
    window.history.replaceState({}, '', '/app/list/detail?id=app-2&type=protocol_config');
    renderWithProviders(<AppDetail />);

    expect(await screen.findByText('协议配置')).toBeDefined();
    expect(await screen.findByText('SSO 绑定类型')).toBeDefined();
    expect(await screen.findByText('id_token 主体类型')).toBeDefined();
    expect(await screen.findByText('目标链接地址')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getAppConfig).toHaveBeenCalledWith('app-2');
    });
    expect(await screen.findByText('应用账户')).toBeDefined();
    expect(await screen.findByText('访问授权')).toBeDefined();
  });

  it('renders the CAS protocol configuration for the app', async () => {
    mocks.getApp.mockResolvedValue({
      id: 'app-3',
      name: '旧版系统',
      protocol: 'cas',
      template: 'CAS',
      type: 'standard',
      enabled: true
    });
    mocks.getAppConfig.mockResolvedValue({
      serviceUrls: ['https://legacy.example.com/cas'],
      ticketTimeToLive: '60',
      protocolEndpoint: {
        idpLoginEndpoint: 'https://uc.example.com/cas/login'
      }
    });
    window.history.replaceState({}, '', '/app/list/detail?id=app-3&type=protocol_config');
    renderWithProviders(<AppDetail />);

    expect(await screen.findByText('允许的服务地址')).toBeDefined();
    expect(await screen.findByText('服务票据有效期')).toBeDefined();
    expect(await screen.findByText('CAS 登录地址')).toBeDefined();
    expect(screen.queryByText('应用账户')).toBeNull();
  });

  it('renders the SAML protocol configuration for the app', async () => {
    mocks.getApp.mockResolvedValue({
      id: 'app-4',
      name: 'SaaS 应用',
      protocol: 'saml',
      template: 'SAML',
      type: 'standard',
      enabled: true
    });
    mocks.getAppConfig.mockResolvedValue({
      spEntityId: 'https://sp.example.com',
      acsUrl: 'https://sp.example.com/acs',
      nameIdFormat: 'email',
      nameIdValueType: 'email',
      assertionTimeToLive: '300',
      signAssertion: true,
      protocolEndpoint: {
        idpMetadataEndpoint: 'https://uc.example.com/saml/metadata'
      }
    });
    window.history.replaceState({}, '', '/app/list/detail?id=app-4&type=protocol_config');
    renderWithProviders(<AppDetail />);

    expect(await screen.findByText('SP 实体 ID')).toBeDefined();
    expect(await screen.findByText('断言消费服务地址')).toBeDefined();
    expect(await screen.findByText('IdP 元数据地址')).toBeDefined();
    expect(screen.queryByText('应用账户')).toBeNull();
  });
});
