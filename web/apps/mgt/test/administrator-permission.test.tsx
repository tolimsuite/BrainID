import { act, cleanup, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.unmock('../src/components/administrator-permission');

const mocks = vi.hoisted(() => ({
  mgtAdministratorGetCurrentPermissions: vi.fn(),
  useAuth: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    systemAdministrator: {
      mgtAdministratorGetCurrentPermissions: mocks.mgtAdministratorGetCurrentPermissions
    }
  }
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

import {
  ADMIN_PERMISSION_REFRESH_INTERVAL_MS,
  AdministratorPermissionProvider,
  useAdministratorPermission
} from '../src/components/administrator-permission';

function Probe() {
  const { roles, permissions, status, loading, hasPermission } = useAdministratorPermission();
  return (
    <div>
      <span data-testid="status">{status}</span>
      <span data-testid="loading">{String(loading)}</span>
      <span data-testid="roles">{roles.map((role) => role.code).join(',')}</span>
      <span data-testid="permissions">{permissions.join(',')}</span>
      <span data-testid="wildcard">{String(hasPermission('any:permission'))}</span>
      <span data-testid="app">{String(hasPermission('app:view'))}</span>
      <span data-testid="audit">{String(hasPermission('audit:view'))}</span>
    </div>
  );
}

function renderProbe() {
  return render(
    <AdministratorPermissionProvider>
      <Probe />
    </AdministratorPermissionProvider>
  );
}

beforeEach(() => {
  mocks.useAuth.mockReturnValue({
    currentUser: { username: 'admin' },
    loading: false,
    sessionError: undefined
  });
  mocks.mgtAdministratorGetCurrentPermissions.mockReset();
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('AdministratorPermissionProvider', () => {
  it('grants every permission when the wildcard permission is returned', async () => {
    mocks.mgtAdministratorGetCurrentPermissions.mockResolvedValue({
      data: {
        success: true,
        result: {
          roles: [{ id: 'builtin-super-admin', name: 'Super', code: 'super_admin' }],
          permissions: ['*']
        }
      }
    });
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('ready'));
    expect(screen.getByTestId('wildcard').textContent).toBe('true');
    expect(screen.getByTestId('app').textContent).toBe('true');
    expect(screen.getByTestId('roles').textContent).toBe('super_admin');
  });

  it('checks explicit permission codes', async () => {
    mocks.mgtAdministratorGetCurrentPermissions.mockResolvedValue({
      data: {
        success: true,
        result: {
          roles: [{ id: 'role-viewer', name: 'Viewer', code: 'viewer' }],
          permissions: ['app:view']
        }
      }
    });
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('ready'));
    expect(screen.getByTestId('app').textContent).toBe('true');
    expect(screen.getByTestId('audit').textContent).toBe('false');
    expect(screen.getByTestId('wildcard').textContent).toBe('false');
  });

  it('fails closed when loading permissions is forbidden', async () => {
    mocks.mgtAdministratorGetCurrentPermissions.mockRejectedValue({
      response: { status: 403 }
    });
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('error'));
    expect(screen.getByTestId('loading').textContent).toBe('false');
    expect(screen.getByTestId('app').textContent).toBe('false');
    expect(screen.getByTestId('wildcard').textContent).toBe('false');
  });

  it('refreshes permissions when the window regains focus', async () => {
    mocks.mgtAdministratorGetCurrentPermissions
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: {
            roles: [{ id: 'role-viewer', name: 'Viewer', code: 'viewer' }],
            permissions: ['app:view']
          }
        }
      })
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: {
            roles: [{ id: 'role-auditor', name: 'Auditor', code: 'auditor' }],
            permissions: ['app:view', 'audit:view']
          }
        }
      });
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('ready'));
    expect(screen.getByTestId('audit').textContent).toBe('false');

    await act(async () => {
      window.dispatchEvent(new Event('focus'));
    });

    await waitFor(() => expect(screen.getByTestId('audit').textContent).toBe('true'));
    expect(screen.getByTestId('roles').textContent).toBe('auditor');
  });

  it('refreshes permissions when the page becomes visible again', async () => {
    mocks.mgtAdministratorGetCurrentPermissions
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: { roles: [], permissions: ['app:view'] }
        }
      })
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: { roles: [], permissions: ['app:view', 'audit:view'] }
        }
      });
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('ready'));
    expect(screen.getByTestId('audit').textContent).toBe('false');

    await act(async () => {
      document.dispatchEvent(new Event('visibilitychange'));
    });

    await waitFor(() => expect(screen.getByTestId('audit').textContent).toBe('true'));
  });

  it('polls permissions periodically while the page is visible', async () => {
    vi.useFakeTimers();
    try {
      mocks.mgtAdministratorGetCurrentPermissions
        .mockResolvedValueOnce({
          data: {
            success: true,
            result: { roles: [], permissions: ['app:view'] }
          }
        })
        .mockResolvedValueOnce({
          data: {
            success: true,
            result: { roles: [], permissions: ['app:view', 'audit:view'] }
          }
        });
      renderProbe();

      await act(async () => {
        await Promise.resolve();
      });
      expect(screen.getByTestId('status').textContent).toBe('ready');
      expect(screen.getByTestId('audit').textContent).toBe('false');

      await act(async () => {
        await vi.advanceTimersByTimeAsync(ADMIN_PERMISSION_REFRESH_INTERVAL_MS);
      });

      expect(mocks.mgtAdministratorGetCurrentPermissions).toHaveBeenCalledTimes(2);
      expect(screen.getByTestId('audit').textContent).toBe('true');
    } finally {
      vi.useRealTimers();
    }
  });

  it('keeps the last known permissions when a background refresh fails', async () => {
    mocks.mgtAdministratorGetCurrentPermissions
      .mockResolvedValueOnce({
        data: {
          success: true,
          result: { roles: [], permissions: ['app:view'] }
        }
      })
      .mockRejectedValueOnce(new Error('temporary network failure'));
    renderProbe();

    await waitFor(() => expect(screen.getByTestId('status').textContent).toBe('ready'));

    await act(async () => {
      window.dispatchEvent(new Event('focus'));
      await Promise.resolve();
    });

    expect(mocks.mgtAdministratorGetCurrentPermissions).toHaveBeenCalledTimes(2);
    expect(screen.getByTestId('status').textContent).toBe('ready');
    expect(screen.getByTestId('app').textContent).toBe('true');
  });
});
