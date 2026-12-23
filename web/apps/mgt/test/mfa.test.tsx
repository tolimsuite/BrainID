import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import MfaPage from '../src/modules/authn/mfa';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getMfaConfiguration: vi.fn(),
  saveMfaConfiguration: vi.fn()
}));

vi.mock('../src/modules/authn/mfa/service', () => ({
  getMfaConfiguration: mocks.getMfaConfiguration,
  saveMfaConfiguration: mocks.saveMfaConfiguration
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
  mocks.getMfaConfiguration.mockResolvedValue({
    enabledMethods: [],
    supportedMethods: ['SMS', 'EMAIL', 'OTP']
  });
  mocks.saveMfaConfiguration.mockResolvedValue({ success: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('MfaPage', () => {
  it('renders all methods and keeps unsupported biometric methods disabled', async () => {
    renderWithProviders(<MfaPage />);

    expect(await screen.findByText('短信验证码')).toBeDefined();
    expect(screen.getByText(/Multi Factor Authentication/)).toBeDefined();
    expect(screen.queryByText('已支持')).toBeNull();
    expect(screen.getByText('电子邮箱验证')).toBeDefined();
    expect(screen.getByText('OTP 口令')).toBeDefined();
    expect(screen.getByText('人脸识别')).toBeDefined();
    expect(screen.getByText('指纹')).toBeDefined();
    expect(screen.getAllByText('暂未接入')).toHaveLength(2);
    expect(
      (screen.getByRole('switch', { name: '人脸识别' }) as HTMLButtonElement).disabled
    ).toBe(true);
    expect(
      (screen.getByRole('switch', { name: '指纹' }) as HTMLButtonElement).disabled
    ).toBe(true);
  });

  it('saves the complete enabled method list after a toggle', async () => {
    renderWithProviders(<MfaPage />);

    const smsSwitch = await screen.findByRole('switch', { name: '短信验证码' });
    await waitFor(() => expect((smsSwitch as HTMLButtonElement).disabled).toBe(false));
    fireEvent.click(smsSwitch);

    await waitFor(() => {
      expect(mocks.saveMfaConfiguration).toHaveBeenCalledWith(['SMS']);
    });
    expect(await screen.findByText('多因素验证配置已保存')).toBeDefined();
  });

  it('keeps the previous switch state when saving fails', async () => {
    mocks.saveMfaConfiguration.mockResolvedValue({ success: false });
    renderWithProviders(<MfaPage />);

    const smsSwitch = await screen.findByRole('switch', { name: '短信验证码' });
    await waitFor(() => expect((smsSwitch as HTMLButtonElement).disabled).toBe(false));
    fireEvent.click(smsSwitch);

    await waitFor(() => {
      expect(mocks.saveMfaConfiguration).toHaveBeenCalledWith(['SMS']);
    });
    await waitFor(() => {
      expect(
        screen.getByRole('switch', { name: '短信验证码' }).getAttribute('aria-checked')
      ).toBe('false');
    });
  });
});
