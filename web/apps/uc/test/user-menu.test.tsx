import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { message } from 'antd';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  useAuth: vi.fn(),
  replace: vi.fn()
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

vi.mock('@brainid/site-ui', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@brainid/site-ui')>();
  return {
    ...actual,
    AvatarDropdown: ({
      onLogout,
      children
    }: {
      onLogout?: () => void | Promise<void>;
      children?: ReactNode;
    }) => (
      <div>
        {children}
        <button data-testid="logout" type="button" onClick={() => void onLogout?.()} />
      </div>
    )
  };
});

vi.mock('@@/core/history', () => ({
  history: { push: vi.fn() }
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
  it('navigates to the returned SSO logout url', async () => {
    renderMenu();

    fireEvent.click(screen.getByTestId('logout'));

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

    fireEvent.click(screen.getByTestId('logout'));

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

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(error).toHaveBeenCalledWith('退出失败，请重试。');
    });
    expect(mocks.replace).not.toHaveBeenCalled();

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('https://auth.example/logout');
    });
  });
});
