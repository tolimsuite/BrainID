import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import IdentityProvider from '../src/modules/authn/identity-provider';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getIdpList: vi.fn()
}));

vi.mock('../src/modules/authn/identity-provider/service', () => ({
  getIdpList: mocks.getIdpList,
  getIdentityProvider: vi.fn(),
  createIdentityProvider: vi.fn(),
  updateIdentityProvider: vi.fn(),
  enableIdentityProvider: vi.fn(),
  disableIdentityProvider: vi.fn(),
  removeIdentityProvider: vi.fn()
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
  mocks.getIdpList.mockResolvedValue({
    list: [
      {
        id: 'idp-1',
        name: '钉钉认证',
        type: 'dingtalk_oauth',
        enabled: true,
        displayed: true,
        remark: '总部钉钉登录'
      }
    ],
    total: 1
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('IdentityProviderPage', () => {
  it('renders the enterprise providers and opens the create dialog', async () => {
    window.history.replaceState({}, '', '/authn/identity-provider');
    renderWithProviders(<IdentityProvider />);

    expect(await screen.findByText('钉钉认证')).toBeDefined();
    expect(await screen.findByText('已启用')).toBeDefined();
    expect(mocks.getIdpList).toHaveBeenCalledWith(
      expect.objectContaining({ category: 'enterprise' })
    );

    fireEvent.click(await screen.findByRole('button', { name: /添加认证源/ }));
    expect(await screen.findByText('创建认证源')).toBeDefined();
    expect(await screen.findByPlaceholderText('请填写AppKey')).toBeDefined();
    expect(await screen.findByPlaceholderText('请填写AppSecret')).toBeDefined();
  });
});
