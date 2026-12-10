import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import PasswordPolicy from '../src/modules/security/password-policy';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getPasswordPolicyConfig: vi.fn()
}));

vi.mock('../src/modules/security/password-policy/service', () => ({
  getPasswordPolicyConfig: mocks.getPasswordPolicyConfig,
  savePasswordPolicyConfig: vi.fn(),
  getWeakPasswordLib: vi.fn().mockResolvedValue([{ value: '123456' }])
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
  mocks.getPasswordPolicyConfig.mockResolvedValue({
    passwordLeastLength: 8,
    passwordBiggestLength: 32,
    passwordComplexity: '3',
    passwordValidDays: 90,
    passwordValidWarnBeforeDays: 7,
    notSameChars: 3,
    includeAccountCheck: true,
    historyPasswordCheck: true,
    historyPasswordCheckCount: 5,
    illegalSequenceCheck: true,
    weakPasswordCheck: true,
    customWeakPassword: ''
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('PasswordPolicyPage', () => {
  it('renders the policy form with the configured values', async () => {
    renderWithProviders(<PasswordPolicy />);

    expect(await screen.findByText('密码长度限制')).toBeDefined();
    expect(await screen.findByText('密码复杂度')).toBeDefined();
    expect(await screen.findByText('历史密码检查')).toBeDefined();
    expect(await screen.findByText('弱密码检查')).toBeDefined();
    expect(await screen.findByText('内置弱密码库')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getPasswordPolicyConfig).toHaveBeenCalled();
    });
  });
});
