import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import IdentitySourceDetail from '../src/modules/account/identity-source-detail';
import IdentitySourceList from '../src/modules/account/identity-source-list';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getIdentityProviderList: vi.fn(),
  getIdentitySource: vi.fn(),
  getIdentitySourceConfig: vi.fn(),
  getIdentitySourceSyncHistoryList: vi.fn(),
  getIdentitySourceEventRecordList: vi.fn()
}));

vi.mock('../src/modules/account/identity-source-list/service', () => ({
  getIdentityProviderList: mocks.getIdentityProviderList,
  createIdentitySource: vi.fn(),
  enableIdentitySource: vi.fn(),
  disableIdentitySource: vi.fn(),
  deleteIdentitySource: vi.fn()
}));

vi.mock('../src/modules/account/identity-source-detail/service', () => ({
  getIdentitySource: mocks.getIdentitySource,
  getIdentitySourceConfig: mocks.getIdentitySourceConfig,
  updateIdentitySource: vi.fn(),
  saveIdentitySourceConfig: vi.fn(),
  identitySourceConfigValidator: vi.fn(),
  executeIdentitySourceSync: vi.fn(),
  getIdentitySourceSyncHistoryList: mocks.getIdentitySourceSyncHistoryList,
  getIdentitySourceSyncRecordList: vi.fn(),
  getIdentitySourceEventRecordList: mocks.getIdentitySourceEventRecordList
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
  mocks.getIdentityProviderList.mockResolvedValue({
    list: [
      {
        id: 'idp-src-1',
        name: '钉钉身份源',
        provider: 'dingtalk',
        enabled: true,
        remark: '总部钉钉',
        code: 'dingtalk_corp',
        createTime: '2026-11-15 10:00:00'
      }
    ],
    total: 1
  });
  mocks.getIdentitySource.mockResolvedValue({
    id: 'idp-src-1',
    name: '钉钉身份源',
    provider: 'dingtalk',
    enabled: true,
    code: 'dingtalk_corp',
    remark: '总部钉钉',
    createTime: '2026-11-15 10:00:00'
  });
  mocks.getIdentitySourceConfig.mockResolvedValue({
    id: 'idp-src-1',
    configured: true,
    basicConfig: {
      corpId: 'ding-corp-001',
      appKey: 'ding-app-key',
      appSecret: 'secret',
      callbackUrl: 'https://example.com/callback'
    },
    strategyConfig: { organization: {}, user: { enabled: true, emailNotify: true } },
    jobConfig: { dayOfWeek: ['always'], mode: 'period', value: '2' }
  });
  mocks.getIdentitySourceSyncHistoryList.mockResolvedValue({ list: [], total: 0 });
  mocks.getIdentitySourceEventRecordList.mockResolvedValue({ list: [], total: 0 });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('IdentitySourceListPage', () => {
  it('renders the identity source list and opens the create dialog', async () => {
    renderWithProviders(<IdentitySourceList />);

    expect(await screen.findByText('钉钉身份源')).toBeDefined();
    expect(await screen.findByText('已启用')).toBeDefined();

    fireEvent.click(await screen.findByRole('button', { name: /添加身份源/ }));
    expect(await screen.findByText('新增身份源')).toBeDefined();
  });
});

describe('IdentitySourceDetailPage', () => {
  it('renders the basic config form for the dingtalk provider', async () => {
    window.history.replaceState(
      {},
      '',
      '/account/identity-source/detail?id=idp-src-1&type=config&provider=dingtalk'
    );
    renderWithProviders(<IdentitySourceDetail />);

    expect(await screen.findByText('同步配置')).toBeDefined();
    expect(await screen.findByText('基本配置')).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入企业ID')).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入应用开发Key')).toBeDefined();
    expect(await screen.findByRole('button', { name: '测试连接' })).toBeDefined();
    await waitFor(() => {
      expect(mocks.getIdentitySourceConfig).toHaveBeenCalledWith('idp-src-1');
    });
  });

  it('renders localized Feishu configuration labels', async () => {
    mocks.getIdentitySource.mockResolvedValue({
      id: 'idp-src-1',
      name: '飞书身份源',
      provider: 'feishu',
      enabled: true,
      code: 'feishu_corp',
      remark: '总部飞书',
      createTime: '2026-11-15 10:00:00'
    });
    mocks.getIdentitySourceConfig.mockResolvedValue({
      id: 'idp-src-1',
      configured: true,
      basicConfig: {
        appId: 'cli_example',
        appSecret: 'secret',
        encryptKey: 'encrypt-key',
        verificationToken: 'verification-token',
        callbackUrl: 'https://example.com/callback'
      },
      strategyConfig: { organization: {}, user: { enabled: true } },
      jobConfig: { dayOfWeek: ['always'], mode: 'period', value: '2' }
    });
    window.history.replaceState(
      {},
      '',
      '/account/identity-source/detail?id=idp-src-1&type=config&provider=feishu'
    );
    renderWithProviders(<IdentitySourceDetail />);

    expect(await screen.findByText('加密密钥')).toBeDefined();
    expect(screen.getByText('验证令牌')).toBeDefined();
  });
});
