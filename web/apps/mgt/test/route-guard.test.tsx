import { I18nProvider } from '@brainid/site-i18n/react';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  fetchSessionStatus: vi.fn(),
  useAuth: vi.fn(),
  hasPermission: vi.fn(),
  permissionLoading: false,
  pathname: '/',
  replace: vi.fn(),
  listeners: [] as Array<() => void>
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

vi.mock('../src/components/administrator-permission', () => ({
  useAdministratorPermission: () => ({
    roles: [],
    permissions: [],
    status: mocks.permissionLoading ? 'loading' : 'ready',
    loading: mocks.permissionLoading,
    hasPermission: mocks.hasPermission
  })
}));

vi.mock('../src/requests', () => ({
  authService: {},
  fetchSessionStatus: mocks.fetchSessionStatus
}));

vi.mock('@@/core/history', () => ({
  history: {
    location: {
      get pathname() {
        return mocks.pathname;
      }
    },
    replace: mocks.replace,
    listen: (listener: () => void) => {
      mocks.listeners.push(listener);
      return () => undefined;
    }
  }
}));

import { RouteGuard } from '../src/components/route-guard';
import { i18n } from '../src/locales';

function authenticatedAuth() {
  return {
    currentUser: { username: 'alice' },
    isAuthenticated: true,
    loading: false,
    login: vi.fn(),
    logout: vi.fn(),
    refresh: vi.fn(),
    sessionError: undefined
  };
}

function guardElement() {
  return (
    <I18nProvider i18n={i18n}>
      <RouteGuard>
        <span>protected page</span>
      </RouteGuard>
    </I18nProvider>
  );
}

beforeEach(() => {
  mocks.pathname = '/';
  mocks.listeners.length = 0;
  mocks.permissionLoading = false;
  mocks.hasPermission.mockReset();
  mocks.hasPermission.mockReturnValue(true);
  mocks.fetchSessionStatus.mockReset();
  mocks.fetchSessionStatus.mockResolvedValue({ status: 'normal' });
  mocks.useAuth.mockReturnValue(authenticatedAuth());
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('RouteGuard', () => {
  it('renders a retry state instead of the protected page when the session is unavailable', () => {
    const refresh = vi.fn().mockResolvedValue(undefined);
    mocks.useAuth.mockReturnValue({
      currentUser: undefined,
      isAuthenticated: false,
      loading: false,
      login: vi.fn(),
      logout: vi.fn(),
      refresh,
      sessionError: new Error('unavailable')
    });

    render(guardElement());

    expect(screen.getByText('出错了')).toBeDefined();
    expect(screen.getByText('页面暂时无法访问，请稍后重试。')).toBeDefined();
    expect(screen.queryByText('protected page')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: /重\s*试/ }));
    expect(refresh).toHaveBeenCalledTimes(1);
  });

  it('waits for the session status check before rendering the protected page', async () => {
    let resolveStatus: (value: { status: string }) => void = () => undefined;
    mocks.fetchSessionStatus.mockReturnValue(
      new Promise<{ status: string }>((resolve) => {
        resolveStatus = resolve;
      })
    );

    render(guardElement());

    expect(screen.queryByText('protected page')).toBeNull();
    expect(mocks.fetchSessionStatus).toHaveBeenCalledTimes(1);

    await act(async () => {
      resolveStatus({ status: 'normal' });
    });

    expect(await screen.findByText('protected page')).toBeDefined();
  });

  it('redirects to the reset password page when the session requires a password reset', async () => {
    mocks.fetchSessionStatus.mockResolvedValue({ status: 'require_reset_password' });

    render(guardElement());

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('/reset-password');
    });
    expect(screen.queryByText('protected page')).toBeNull();
  });

  it('allows the forbidden page to render without a session', () => {
    mocks.pathname = '/403';
    mocks.useAuth.mockReturnValue({
      currentUser: undefined,
      isAuthenticated: false,
      loading: false,
      login: vi.fn(),
      logout: vi.fn(),
      refresh: vi.fn(),
      sessionError: undefined
    });

    render(guardElement());

    expect(screen.getByText('protected page')).toBeDefined();
    expect(mocks.fetchSessionStatus).not.toHaveBeenCalled();
  });

  it('allows the reset password page to render', async () => {
    mocks.pathname = '/reset-password';
    mocks.fetchSessionStatus.mockResolvedValue({ status: 'require_reset_password' });

    render(guardElement());

    expect(await screen.findByText('protected page')).toBeDefined();
    expect(mocks.replace).not.toHaveBeenCalled();
  });

  it('rechecks the session status when the route changes', async () => {
    mocks.pathname = '/account';
    mocks.fetchSessionStatus
      .mockResolvedValueOnce({ status: 'normal' })
      .mockResolvedValueOnce({ status: 'require_reset_password' });

    render(guardElement());
    expect(await screen.findByText('protected page')).toBeDefined();

    mocks.pathname = '/account/user';
    await act(async () => {
      for (const listener of mocks.listeners) {
        listener();
      }
    });

    await waitFor(() => {
      expect(mocks.replace).toHaveBeenCalledWith('/reset-password');
    });
    expect(mocks.fetchSessionStatus).toHaveBeenCalledTimes(2);
    expect(screen.queryByText('protected page')).toBeNull();
  });

  it('keeps the protected page mounted while rechecking after a route change', async () => {
    mocks.pathname = '/account';
    let resolveSecond: (value: { status: string }) => void = () => undefined;
    mocks.fetchSessionStatus
      .mockResolvedValueOnce({ status: 'normal' })
      .mockReturnValueOnce(
        new Promise<{ status: string }>((resolve) => {
          resolveSecond = resolve;
        })
      );

    render(guardElement());
    expect(await screen.findByText('protected page')).toBeDefined();

    mocks.pathname = '/account/user';
    await act(async () => {
      for (const listener of mocks.listeners) {
        listener();
      }
    });

    expect(screen.getByText('protected page')).toBeDefined();
    expect(mocks.fetchSessionStatus).toHaveBeenCalledTimes(2);

    await act(async () => {
      resolveSecond({ status: 'normal' });
    });
    expect(screen.getByText('protected page')).toBeDefined();
  });

  it('shows a retry state after a failed status check and retries when asked', async () => {
    mocks.fetchSessionStatus
      .mockRejectedValueOnce(new Error('status unavailable'))
      .mockResolvedValueOnce({ status: 'normal' });

    render(guardElement());

    expect(await screen.findByText('出错了')).toBeDefined();
    expect(screen.queryByText('protected page')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: /重\s*试/ }));

    expect(await screen.findByText('protected page')).toBeDefined();
    expect(mocks.fetchSessionStatus).toHaveBeenCalledTimes(2);
  });

  it('treats a missing status result as a failed status check', async () => {
    mocks.fetchSessionStatus.mockResolvedValue(undefined);

    render(guardElement());

    expect(await screen.findByText('出错了')).toBeDefined();
    expect(screen.queryByText('protected page')).toBeNull();
  });

  it('renders the forbidden page for a direct route without permission', async () => {
    mocks.pathname = '/account/user';
    mocks.hasPermission.mockImplementation((code: string) => code !== 'account:user:view');

    render(guardElement());

    expect(await screen.findByText('无权限访问')).toBeDefined();
    expect(mocks.hasPermission).toHaveBeenCalledWith('account:user:view');
    expect(screen.queryByText('protected page')).toBeNull();
  });

  it('waits for administrator permissions before rendering a guarded route', async () => {
    mocks.pathname = '/dashboard';
    mocks.permissionLoading = true;

    const { rerender } = render(guardElement());
    await waitFor(() => expect(mocks.fetchSessionStatus).toHaveBeenCalledTimes(1));
    expect(screen.queryByText('protected page')).toBeNull();

    mocks.permissionLoading = false;
    rerender(guardElement());

    expect(await screen.findByText('protected page')).toBeDefined();
  });
});
