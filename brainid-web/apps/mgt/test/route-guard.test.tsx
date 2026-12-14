import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  fetchSessionStatus: vi.fn(),
  useAuth: vi.fn()
}));

vi.mock('@brainid/site-authentication/react', () => ({
  useAuth: mocks.useAuth
}));

vi.mock('../src/requests', () => ({
  authService: {},
  fetchSessionStatus: mocks.fetchSessionStatus
}));

vi.mock('@@/core/history', () => ({
  history: {
    location: { pathname: '/' },
    replace: vi.fn()
  }
}));

import { RouteGuard } from '../src/components/route-guard';
import { i18n } from '../src/locales';

beforeEach(() => {
  mocks.fetchSessionStatus.mockResolvedValue({ status: 'normal' });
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

    render(
      <I18nProvider i18n={i18n}>
        <RouteGuard>
          <span>protected page</span>
        </RouteGuard>
      </I18nProvider>
    );

    expect(screen.getByText('出错了')).toBeDefined();
    expect(screen.getByText('页面暂时无法访问，请稍后重试。')).toBeDefined();
    expect(screen.queryByText('protected page')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: /重\s*试/ }));
    expect(refresh).toHaveBeenCalledTimes(1);
  });
});
