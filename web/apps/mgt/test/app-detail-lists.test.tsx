import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import AccessPolicy from '../src/modules/app/app-detail/components/access-policy/access-policy';
import AppAccount from '../src/modules/app/app-detail/components/app-account/app-account';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getAppAccountList: vi.fn(),
  getAppAccessPolicyList: vi.fn()
}));

vi.mock('../src/modules/app/app-detail/service', () => ({
  getAppAccountList: mocks.getAppAccountList,
  getAppAccessPolicyList: mocks.getAppAccessPolicyList,
  createAccount: vi.fn(),
  removeAccount: vi.fn(),
  updateAppAccountActivateDefault: vi.fn(),
  updateAppAccountDeactivateDefault: vi.fn(),
  createAppAccessPolicy: vi.fn(),
  enableAppAccessPolicy: vi.fn(),
  disableAppAccessPolicy: vi.fn(),
  removeAppAccessPolicy: vi.fn(),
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
  mocks.getAppAccountList.mockResolvedValue({ list: [], total: 0 });
  mocks.getAppAccessPolicyList.mockResolvedValue({ list: [], total: 0 });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('app detail list search filters', () => {
  it('passes the app account username and account filters to the request', async () => {
    renderWithProviders(<AppAccount app={{ id: 'app-1' } as never} />);
    await waitFor(() => expect(mocks.getAppAccountList).toHaveBeenCalled());
    expect(screen.queryByLabelText('默认账户')).toBeNull();

    fireEvent.change(screen.getByLabelText('系统用户'), { target: { value: 'alice' } });
    fireEvent.change(screen.getByLabelText('应用账户'), { target: { value: 'corp' } });
    fireEvent.click(screen.getByRole('button', { name: /查\s?询/ }));

    await waitFor(() =>
      expect(mocks.getAppAccountList).toHaveBeenLastCalledWith(
        expect.objectContaining({
          appId: 'app-1',
          username: 'alice',
          account: 'corp'
        })
      )
    );
  });

  it('passes the access policy subject name filter to the request', async () => {
    renderWithProviders(<AccessPolicy app={{ id: 'app-1' } as never} />);
    await waitFor(() => expect(mocks.getAppAccessPolicyList).toHaveBeenCalled());

    fireEvent.change(screen.getByLabelText('授权主体'), { target: { value: '研发' } });
    fireEvent.click(screen.getByRole('button', { name: /查\s?询/ }));

    await waitFor(() =>
      expect(mocks.getAppAccessPolicyList).toHaveBeenLastCalledWith(
        expect.objectContaining({ appId: 'app-1', subjectName: '研发' })
      )
    );
  });

  it('does not show an unsupported enabled search field for access policies', async () => {
    renderWithProviders(<AccessPolicy app={{ id: 'app-1' } as never} />);
    await waitFor(() => expect(mocks.getAppAccessPolicyList).toHaveBeenCalled());

    expect(screen.queryByLabelText('状态')).toBeNull();
  });
});
