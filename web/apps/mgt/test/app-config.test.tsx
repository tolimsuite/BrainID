import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AppConfig from '../src/modules/app/app-detail/components/app-config';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAllAppGroupList: vi.fn(),
  updateApp: vi.fn()
}));

vi.mock('../src/modules/app/app-detail/service', () => ({
  getAllAppGroupList: mocks.getAllAppGroupList,
  updateApp: mocks.updateApp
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
  mocks.getAllAppGroupList.mockResolvedValue([]);
  mocks.updateApp.mockResolvedValue({ success: true, result: true });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('AppConfig', () => {
  it('renders approval authorization and login consent settings and saves them', async () => {
    const onUpdate = vi.fn();
    renderWithProviders(
      <AppConfig
        app={{
          id: 'app-1',
          name: '审批应用',
          protocol: 'oidc',
          authorizationType: 'approval',
          requireAuthConsent: true,
          logoutNotificationUrl: 'https://app.example.com/logout',
          openApiScopes: [],
          openApiOrganizationIds: []
        }}
        onUpdate={onUpdate}
      />
    );

    expect(await screen.findByText('审批授权')).toBeDefined();
    expect(screen.getByText('登录授权确认')).toBeDefined();

    const consentSwitch = screen.getByRole('switch');
    expect(consentSwitch.getAttribute('aria-checked')).toBe('true');
    fireEvent.click(consentSwitch);

    const submitButton = screen
      .getAllByRole('button')
      .find((button) => /提\s?交|保\s?存/.test(button.textContent ?? ''));
    expect(submitButton).toBeDefined();
    fireEvent.click(submitButton as Element);

    await waitFor(() => {
      expect(mocks.updateApp).toHaveBeenCalledWith(
        expect.objectContaining({
          id: 'app-1',
          authorizationType: 'approval',
          requireAuthConsent: false
        })
      );
    });
    await waitFor(() => {
      expect(onUpdate).toHaveBeenCalledWith(
        expect.objectContaining({
          id: 'app-1',
          authorizationType: 'approval',
          requireAuthConsent: false
        })
      );
    });
  });
});
