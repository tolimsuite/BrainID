import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, describe, expect, it, vi } from 'vitest';

import UserList from '../src/modules/account/user-list';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  getRootOrganization: vi.fn(),
  getChildOrganization: vi.fn(),
  getUserList: vi.fn(),
  disableUser: vi.fn(),
  mergeUser: vi.fn(),
  searchMergeTargets: vi.fn()
}));

vi.mock('../src/modules/account/user-list/requests', () => ({
  getRootOrganization: mocks.getRootOrganization,
  getChildOrganization: mocks.getChildOrganization,
  getSearchOrganizationTree: vi.fn(),
  getOrganization: vi.fn(),
  createOrganization: vi.fn(),
  updateOrganization: vi.fn(),
  removeOrganization: vi.fn(),
  moveOrganization: vi.fn(),
  getUserList: mocks.getUserList,
  getUser: vi.fn(),
  createUser: vi.fn(),
  updateUser: vi.fn(),
  mergeUser: mocks.mergeUser,
  searchMergeTargets: mocks.searchMergeTargets,
  removeUser: vi.fn(),
  removeBatchUser: vi.fn(),
  userParamCheck: vi.fn(),
  enableUser: vi.fn(),
  disableUser: mocks.disableUser,
  unlockUser: vi.fn(),
  userResetPassword: vi.fn(),
  passwordGenerate: vi.fn()
}));

const usersPage = {
  list: [
    {
      id: 'u1',
      username: 'alice',
      fullName: '陈晓',
      phone: '13800000000',
      phoneVerified: true,
      email: 'alice@example.com',
      emailVerified: true,
      dataOrigin: 'input',
      orgDisplayPath: 'BrainID/研发中心',
      status: 'enabled',
      lastAuthTime: '2026-12-10 10:00:00'
    }
  ],
  pagination: { current: 1, total: 1 }
};

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <UserList />
      </App>
    </I18nProvider>
  );
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('UserListPage', () => {
  it('renders the organization tree and the user table', async () => {
    mocks.getRootOrganization.mockResolvedValue({ id: 'root', name: 'BrainID', isLeaf: false });
    mocks.getChildOrganization.mockResolvedValue([
      { id: 'org-1', name: '研发中心', isLeaf: false },
      { id: 'org-2', name: '产品部', isLeaf: true }
    ]);
    mocks.getUserList.mockResolvedValue(usersPage);
    renderPage();

    expect((await screen.findAllByText('BrainID')).length).toBeGreaterThan(0);
    expect(await screen.findByText('研发中心')).toBeDefined();
    expect(await screen.findByText('alice')).toBeDefined();
    expect(screen.getByText('陈晓')).toBeDefined();
    await waitFor(() => {
      expect(mocks.getUserList).toHaveBeenCalledWith(
        expect.objectContaining({ organizationId: 'root', inclSubOrganization: true })
      );
    });
  });

  it('filters users by the selected organization', async () => {
    mocks.getRootOrganization.mockResolvedValue({ id: 'root', name: 'BrainID', isLeaf: false });
    mocks.getChildOrganization.mockResolvedValue([
      { id: 'org-1', name: '研发中心', isLeaf: false }
    ]);
    mocks.getUserList.mockResolvedValue(usersPage);
    renderPage();

    fireEvent.click(await screen.findByText('研发中心'));

    await waitFor(() => {
      expect(mocks.getUserList).toHaveBeenCalledWith(
        expect.objectContaining({ organizationId: 'org-1' })
      );
    });
  });

  it('keeps organization menu colors on the active theme', async () => {
    mocks.getRootOrganization.mockResolvedValue({ id: 'root', name: 'BrainID', isLeaf: false });
    mocks.getChildOrganization.mockResolvedValue([
      { id: 'org-1', name: '研发中心', isLeaf: false },
      { id: 'org-2', name: '产品部', isLeaf: true }
    ]);
    mocks.getUserList.mockResolvedValue(usersPage);
    renderPage();

    await screen.findByText('产品部');
    fireEvent.click(document.querySelectorAll('.account-organization-dropdown-more')[2]);
    await waitFor(() => {
      expect(document.querySelector('.account-organization-dropdown')).not.toBeNull();
    });

    const menu = document.querySelector<HTMLElement>('.account-organization-dropdown')!;
    const action = menu.querySelector<HTMLElement>('.account-organization-item-action')!;
    expect(action).not.toBeNull();
    expect(getComputedStyle(menu).color).not.toBe('rgb(41, 51, 80)');
    expect(getComputedStyle(menu).borderColor).not.toBe('rgb(234, 235, 238)');
    expect(getComputedStyle(menu).boxShadow).not.toContain('rgb(243, 245, 248)');
    expect(getComputedStyle(action).color).not.toBe('rgb(41, 51, 80)');
  });

  it('disables a user after confirmation', async () => {
    mocks.getRootOrganization.mockResolvedValue({ id: 'root', name: 'BrainID', isLeaf: false });
    mocks.getChildOrganization.mockResolvedValue([]);
    mocks.getUserList.mockResolvedValue(usersPage);
    mocks.disableUser.mockResolvedValue({ success: true });
    renderPage();

    fireEvent.click(await screen.findByText('禁用'));
    fireEvent.click(await screen.findByRole('button', { name: /确\s?认/ }));

    await waitFor(() => {
      expect(mocks.disableUser).toHaveBeenCalledWith('u1');
    });
  });
});
