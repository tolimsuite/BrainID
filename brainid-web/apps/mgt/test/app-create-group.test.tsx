import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AppCreate from '../src/modules/app/app-create';
import AppGroup from '../src/modules/app/app-group';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAppTemplateList: vi.fn(),
  getAppGroupList: vi.fn()
}));

vi.mock('../src/modules/app/app-create/service', () => ({
  getAppTemplateList: mocks.getAppTemplateList,
  createApp: vi.fn()
}));

vi.mock('../src/modules/app/app-group/service', () => ({
  getAppGroupList: mocks.getAppGroupList,
  getAppGroup: vi.fn(),
  createAppGroup: vi.fn(),
  updateAppGroup: vi.fn(),
  removeAppGroup: vi.fn()
}));

vi.mock('../src/modules/app/app-detail/service', () => ({
  getAllAppGroupList: vi.fn().mockResolvedValue([])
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
  mocks.getAppTemplateList.mockResolvedValue({
    list: [
      {
        code: 'oidc',
        name: 'OIDC 单点登录',
        protocol: 'OIDC',
        type: 'standard',
        icon: '',
        desc: '基于 OAuth 2.0 / OIDC 标准'
      }
    ],
    total: 1
  });
  mocks.getAppGroupList.mockResolvedValue({
    list: [{ id: 'agroup-1', name: '门户应用', code: 'portal_apps', appCount: 1 }],
    total: 1
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AppCreatePage', () => {
  it('renders the standard templates and opens the add dialog', async () => {
    renderWithProviders(<AppCreate />);

    expect(await screen.findByText('OIDC 单点登录')).toBeDefined();
    expect(await screen.findByText('标准协议')).toBeDefined();

    fireEvent.click(await screen.findByText('OIDC 单点登录'));
    expect(await screen.findByText('添加应用')).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入应用名称')).toBeDefined();
    expect(mocks.getAppTemplateList).toHaveBeenCalled();
  });

  it('clears the applied template search when the query filter is reset', async () => {
    renderWithProviders(<AppCreate />);
    await screen.findByText('OIDC 单点登录');

    fireEvent.change(screen.getByLabelText('模版名称'), { target: { value: 'OIDC' } });
    fireEvent.click(screen.getByRole('button', { name: /查\s?询/ }));
    await waitFor(() => {
      expect(mocks.getAppTemplateList).toHaveBeenLastCalledWith(
        expect.objectContaining({ name: 'OIDC' })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /重\s?置/ }));
    await waitFor(() => {
      expect(mocks.getAppTemplateList).toHaveBeenLastCalledWith(
        expect.objectContaining({ name: undefined })
      );
    });
  });
});

describe('AppGroupPage', () => {
  it('renders the app group table and opens the create dialog', async () => {
    renderWithProviders(<AppGroup />);

    expect(await screen.findByText('门户应用')).toBeDefined();
    expect(await screen.findByText('portal_apps')).toBeDefined();

    fireEvent.click(await screen.findByRole('button', { name: /创建分组/ }));
    expect(await screen.findByText('添加分组')).toBeDefined();
    expect(await screen.findByPlaceholderText('请输入分组名称')).toBeDefined();
    expect(mocks.getAppGroupList).toHaveBeenCalled();
  });
});
