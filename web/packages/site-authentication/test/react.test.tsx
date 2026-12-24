import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { AuthProvider, useAuth } from '../src/react';
import type { AuthServiceLike } from '../src/types';

function createService(overrides: Partial<AuthServiceLike> = {}): AuthServiceLike {
  return {
    getCurrentUser: vi.fn(async () => undefined),
    login: vi.fn(async () => ({ success: true })),
    logout: vi.fn(async () => '/oauth2/logout'),
    ...overrides
  };
}

function AuthProbe() {
  const { currentUser, isAuthenticated, loading, login, logout, refresh, sessionError } = useAuth();
  return (
    <div>
      <span data-testid="user">{currentUser?.username ?? 'anonymous'}</span>
      <span data-testid="auth">{String(isAuthenticated)}</span>
      <span data-testid="loading">{String(loading)}</span>
      <span data-testid="session-error">{sessionError?.message ?? 'none'}</span>
      <button data-testid="login" type="button" onClick={() => void login({ username: 'admin', password: 'x' })} />
      <button data-testid="logout" type="button" onClick={() => void logout()} />
      <button data-testid="retry" type="button" onClick={() => void refresh()} />
    </div>
  );
}

function LogoutProbe() {
  const { currentUser, isAuthenticated, logout } = useAuth();
  const [outcome, setOutcome] = useState('pending');
  return (
    <div>
      <span data-testid="user">{currentUser?.username ?? 'anonymous'}</span>
      <span data-testid="auth">{String(isAuthenticated)}</span>
      <span data-testid="outcome">{outcome}</span>
      <button
        data-testid="logout"
        type="button"
        onClick={() => {
          void logout()
            .then((url) => setOutcome(`url:${url}`))
            .catch((reason: unknown) =>
              setOutcome(`error:${reason instanceof Error ? reason.message : 'unknown'}`)
            );
        }}
      />
    </div>
  );
}

afterEach(cleanup);

describe('useAuth', () => {
  it('requires a provider', () => {
    expect(() => render(<AuthProbe />)).toThrow('useAuth requires an AuthProvider');
  });
});

describe('AuthProvider', () => {
  it('uses the initial current user without fetching', () => {
    const service = createService();
    render(
      <AuthProvider service={service} initialCurrentUser={{ username: 'admin' }}>
        <AuthProbe />
      </AuthProvider>
    );

    expect(screen.getByTestId('user').textContent).toBe('admin');
    expect(screen.getByTestId('auth').textContent).toBe('true');
    expect(screen.getByTestId('loading').textContent).toBe('false');
    expect(service.getCurrentUser).not.toHaveBeenCalled();
  });

  it('fetches the current user on mount when none is provided', async () => {
    const service = createService({
      getCurrentUser: vi.fn(async () => ({ username: 'bob' }))
    });
    render(
      <AuthProvider service={service}>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('user').textContent).toBe('bob');
    });
    expect(screen.getByTestId('auth').textContent).toBe('true');
  });

  it('refreshes the user and calls onLogin after a successful login', async () => {
    const service = createService({
      getCurrentUser: vi.fn(async () => ({ username: 'admin' }))
    });
    const onLogin = vi.fn();
    render(
      <AuthProvider service={service} initialCurrentUser={{ username: 'admin' }} onLogin={onLogin}>
        <AuthProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('login'));

    await waitFor(() => {
      expect(onLogin).toHaveBeenCalledTimes(1);
    });
    expect(service.login).toHaveBeenCalledWith({ username: 'admin', password: 'x' });
    expect(service.getCurrentUser).toHaveBeenCalledTimes(1);
  });

  it('does not refresh or notify when login fails', async () => {
    const service = createService({
      login: vi.fn(async () => ({ success: false, message: 'bad credentials' }))
    });
    const onLogin = vi.fn();
    render(
      <AuthProvider service={service} initialCurrentUser={{ username: 'admin' }} onLogin={onLogin}>
        <AuthProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('login'));

    await waitFor(() => {
      expect(service.login).toHaveBeenCalledTimes(1);
    });
    expect(service.getCurrentUser).not.toHaveBeenCalled();
    expect(onLogin).not.toHaveBeenCalled();
  });

  it('keeps the user state for the logout navigation and calls onLogout', async () => {
    const service = createService({ logout: vi.fn(async () => '/oauth2/logout') });
    const onLogout = vi.fn();
    render(
      <AuthProvider service={service} initialCurrentUser={{ username: 'admin' }} onLogout={onLogout}>
        <AuthProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(onLogout).toHaveBeenCalledTimes(1);
    });
    expect(service.logout).toHaveBeenCalledTimes(1);
    // Route guards watch this state: clearing it before window.location.replace lets them
    // start a new OIDC authorization request instead of following the logout URL.
    expect(screen.getByTestId('user').textContent).toBe('admin');
    expect(screen.getByTestId('auth').textContent).toBe('true');
  });

  it('returns the logout redirect url after a successful server logout', async () => {
    const service = createService({ logout: vi.fn(async () => '/oauth2/end-session') });
    render(
      <AuthProvider service={service} initialCurrentUser={{ username: 'admin' }}>
        <LogoutProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(screen.getByTestId('outcome').textContent).toBe('url:/oauth2/end-session');
    });
  });

  it('keeps the session and skips onLogout when the server logout fails', async () => {
    const service = createService({
      logout: vi.fn().mockRejectedValue(new Error('network down'))
    });
    const onLogout = vi.fn();
    render(
      <AuthProvider
        service={service}
        initialCurrentUser={{ username: 'admin' }}
        onLogout={onLogout}
      >
        <LogoutProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(screen.getByTestId('outcome').textContent).toBe('error:network down');
    });
    expect(onLogout).not.toHaveBeenCalled();
    expect(screen.getByTestId('user').textContent).toBe('admin');
    expect(screen.getByTestId('auth').textContent).toBe('true');
  });

  it('rejects a logout response without a redirect url', async () => {
    const service = createService({ logout: vi.fn(async () => undefined) });
    const onLogout = vi.fn();
    render(
      <AuthProvider
        service={service}
        initialCurrentUser={{ username: 'admin' }}
        onLogout={onLogout}
      >
        <LogoutProbe />
      </AuthProvider>
    );

    fireEvent.click(screen.getByTestId('logout'));

    await waitFor(() => {
      expect(screen.getByTestId('outcome').textContent).toBe(
        'error:Logout did not return a redirect URL'
      );
    });
    expect(onLogout).not.toHaveBeenCalled();
    expect(screen.getByTestId('user').textContent).toBe('admin');
  });

  it('reports an expired session when the periodic check is rejected as unauthorized', async () => {
    vi.useFakeTimers();
    try {
      const service = createService({
        getCurrentUser: vi.fn().mockRejectedValue({ response: { status: 401 } })
      });
      const onSessionExpired = vi.fn();
      render(
        <AuthProvider
          service={service}
          initialCurrentUser={{ username: 'admin' }}
          sessionCheckInterval={1000}
          onSessionExpired={onSessionExpired}
        >
          <AuthProbe />
        </AuthProvider>
      );

      await act(async () => {
        await vi.advanceTimersByTimeAsync(1000);
      });

      expect(service.getCurrentUser).toHaveBeenCalledTimes(1);
      expect(onSessionExpired).toHaveBeenCalledTimes(1);
      expect(screen.getByTestId('user').textContent).toBe('anonymous');
      expect(screen.getByTestId('session-error').textContent).toBe('none');
    } finally {
      vi.useRealTimers();
    }
  });

  it('keeps the current user when the periodic check fails with a server error', async () => {
    vi.useFakeTimers();
    try {
      const service = createService({
        getCurrentUser: vi.fn().mockRejectedValue({ response: { status: 500 } })
      });
      const onSessionExpired = vi.fn();
      render(
        <AuthProvider
          service={service}
          initialCurrentUser={{ username: 'admin' }}
          sessionCheckInterval={1000}
          onSessionExpired={onSessionExpired}
        >
          <AuthProbe />
        </AuthProvider>
      );

      await act(async () => {
        await vi.advanceTimersByTimeAsync(1000);
      });

      expect(onSessionExpired).not.toHaveBeenCalled();
      expect(screen.getByTestId('user').textContent).toBe('admin');
      expect(screen.getByTestId('session-error').textContent).toBe(
        'Unable to load the current session'
      );
    } finally {
      vi.useRealTimers();
    }
  });

  it('keeps the current user when the periodic check times out', async () => {
    vi.useFakeTimers();
    try {
      const service = createService({
        getCurrentUser: vi.fn().mockRejectedValue(new Error('timeout'))
      });
      const onSessionExpired = vi.fn();
      render(
        <AuthProvider
          service={service}
          initialCurrentUser={{ username: 'admin' }}
          sessionCheckInterval={1000}
          onSessionExpired={onSessionExpired}
        >
          <AuthProbe />
        </AuthProvider>
      );

      await act(async () => {
        await vi.advanceTimersByTimeAsync(1000);
      });

      expect(onSessionExpired).not.toHaveBeenCalled();
      expect(screen.getByTestId('user').textContent).toBe('admin');
      expect(screen.getByTestId('session-error').textContent).toBe('timeout');
    } finally {
      vi.useRealTimers();
    }
  });

  it('clears the current user when the periodic check reports an anonymous session', async () => {
    vi.useFakeTimers();
    try {
      const service = createService({
        getCurrentUser: vi.fn(async () => undefined)
      });
      const onSessionExpired = vi.fn();
      render(
        <AuthProvider
          service={service}
          initialCurrentUser={{ username: 'admin' }}
          sessionCheckInterval={1000}
          onSessionExpired={onSessionExpired}
        >
          <AuthProbe />
        </AuthProvider>
      );

      await act(async () => {
        await vi.advanceTimersByTimeAsync(1000);
      });

      expect(onSessionExpired).not.toHaveBeenCalled();
      expect(screen.getByTestId('user').textContent).toBe('anonymous');
      expect(screen.getByTestId('session-error').textContent).toBe('none');
    } finally {
      vi.useRealTimers();
    }
  });

  it('exposes an unavailable session after a failed bootstrap', async () => {
    const service = createService({
      getCurrentUser: vi.fn().mockRejectedValue({ response: { status: 503 } })
    });
    const onSessionExpired = vi.fn();
    render(
      <AuthProvider service={service} onSessionExpired={onSessionExpired}>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('loading').textContent).toBe('false');
    });
    expect(onSessionExpired).not.toHaveBeenCalled();
    expect(screen.getByTestId('user').textContent).toBe('anonymous');
    expect(screen.getByTestId('session-error').textContent).toBe(
      'Unable to load the current session'
    );
  });

  it('keeps bootstrap redirects with the caller when the request is unauthorized', async () => {
    const service = createService({
      getCurrentUser: vi.fn().mockRejectedValue({ response: { status: 401 } })
    });
    const onSessionExpired = vi.fn();
    render(
      <AuthProvider service={service} onSessionExpired={onSessionExpired}>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('loading').textContent).toBe('false');
    });
    expect(onSessionExpired).not.toHaveBeenCalled();
    expect(screen.getByTestId('session-error').textContent).toBe('none');
  });

  it('recovers from an unavailable session when a retry succeeds', async () => {
    const service = createService({
      getCurrentUser: vi
        .fn()
        .mockRejectedValueOnce({ response: { status: 500 } })
        .mockResolvedValueOnce({ username: 'alice' })
    });
    render(
      <AuthProvider service={service}>
        <AuthProbe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('session-error').textContent).toBe(
        'Unable to load the current session'
      );
    });
    fireEvent.click(screen.getByTestId('retry'));

    await waitFor(() => {
      expect(screen.getByTestId('user').textContent).toBe('alice');
    });
    expect(screen.getByTestId('session-error').textContent).toBe('none');
  });

  it('keeps the session while the periodic check succeeds', async () => {
    vi.useFakeTimers();
    try {
      const service = createService({
        getCurrentUser: vi.fn(async () => ({ username: 'admin' }))
      });
      const onSessionExpired = vi.fn();
      render(
        <AuthProvider
          service={service}
          initialCurrentUser={{ username: 'admin' }}
          sessionCheckInterval={1000}
          onSessionExpired={onSessionExpired}
        >
          <AuthProbe />
        </AuthProvider>
      );

      await vi.advanceTimersByTimeAsync(3000);

      expect(onSessionExpired).not.toHaveBeenCalled();
    } finally {
      vi.useRealTimers();
    }
  });
});
