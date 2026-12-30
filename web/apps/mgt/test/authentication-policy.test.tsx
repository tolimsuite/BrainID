import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import AuthenticationPolicyPage from '../src/modules/authn/authentication-policy';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getPolicyList: vi.fn().mockResolvedValue({ list: [], total: 0 }),
  getRegionOptions: vi.fn().mockResolvedValue([])
}));

vi.mock('../src/modules/authn/authentication-policy/service', () => ({
  getPolicyList: mocks.getPolicyList,
  getPolicy: vi.fn(),
  createPolicy: vi.fn(),
  updatePolicy: vi.fn(),
  deletePolicy: vi.fn(),
  enablePolicy: vi.fn(),
  disablePolicy: vi.fn(),
  getRegionOptions: mocks.getRegionOptions,
  searchPolicyUsers: vi.fn().mockResolvedValue([]),
  fetchPolicyUsersByIds: vi.fn().mockResolvedValue([]),
  fetchPolicyUserGroups: vi.fn().mockResolvedValue({ data: [], total: 0 }),
  fetchPolicyPositions: vi.fn().mockResolvedValue([]),
  fetchPolicyOrgRoot: vi.fn(),
  fetchPolicyOrgChildren: vi.fn()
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

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
  window.history.replaceState({}, '', '/');
});

describe('AuthenticationPolicyConfig entry', () => {
  it('exposes the strategy configuration content from the module entry', async () => {
    renderWithProviders(<AuthenticationPolicyPage />);

    expect(await screen.findByRole('button', { name: /新建策略/ })).toBeDefined();
    expect(screen.queryByRole('button', { name: /保存策略/ })).toBeNull();
  });
});
