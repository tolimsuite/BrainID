import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { message } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  useAuth: vi.fn(),
  replace: vi.fn()
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

import { UserMenu } from '../src/components/user-menu';
import { i18n } from '../src/locales';

const originalLocation = window.location;

beforeEach(() => {
  mocks.replace.mockReset();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: { ...originalLocation, replace: mocks.replace }
  });
  mocks.useAuth.mockReturnValue({
    currentUser: { username: 'alice', fullName: 'Alice' },
    logout: vi.fn(async () => 'https://auth.example/logout')
  });
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  Object.defineProperty(window, 'location', {
    configurable: true,
    value: originalLocation
  });
});

function renderMenu() {
  return render(
    <I18nProvider i18n={i18n}>
      <UserMenu />
    </I18nProvider>
  );
}

describe('UserMenu', () => {
  async function openLogoutMenu(): Promise<void> {
    fireEvent.click(screen.getByRole('button', { name: 'Alice' }));
    await screen.findByText('退出登录');
  }

  it('offers only logout while already in the account center', async () => {
    renderMenu();

    await openLogoutMenu();

    expect(screen.queryByText('我的账户')).toBeNull();
  });

  it('navigates to the returned SSO logout url', async () => {
    renderMenu();
    await openLogoutMenu();

    fireEvent.click(screen.getByText('退出登录'));

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('https://auth.example/logout');
    });
  });

  it('stays on the page and reports an error when logout fails', async () => {
    const logout = vi.fn().mockRejectedValue(new Error('network'));
    mocks.useAuth.mockReturnValue({
      currentUser: { username: 'alice', fullName: 'Alice' },
      logout
    });
    const error = vi.spyOn(message, 'error').mockImplementation(() => undefined as never);
    renderMenu();
    await openLogoutMenu();

    fireEvent.click(screen.getByText('退出登录'));

    await waitFor(() => {
      expect(error).toHaveBeenCalledWith('退出失败，请重试。');
    });
    expect(mocks.replace).not.toHaveBeenCalled();
    expect(screen.getByText('Alice')).toBeDefined();
  });

  it('allows retrying logout after a failure and navigates on success', async () => {
    const logout = vi
      .fn()
      .mockRejectedValueOnce(new Error('Logout did not return a redirect URL'))
      .mockResolvedValueOnce('https://auth.example/logout');
    mocks.useAuth.mockReturnValue({
      currentUser: { username: 'alice', fullName: 'Alice' },
      logout
    });
    const error = vi.spyOn(message, 'error').mockImplementation(() => undefined as never);
    renderMenu();
    await openLogoutMenu();

    fireEvent.click(screen.getByText('退出登录'));

    await waitFor(() => {
      expect(error).toHaveBeenCalledWith('退出失败，请重试。');
    });
    expect(mocks.replace).not.toHaveBeenCalled();

    await openLogoutMenu();
    fireEvent.click(screen.getByText('退出登录'));

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('https://auth.example/logout');
    });
  });
});
