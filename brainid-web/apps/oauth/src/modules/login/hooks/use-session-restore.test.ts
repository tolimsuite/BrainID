import { renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import type { BrainIdSession } from '@brainid/authentication';

import { useSessionRestore } from './use-session-restore';

const mocks = vi.hoisted(() => ({
  navigate: vi.fn(),
  currentSession: vi.fn(),
  rememberMe: vi.fn(),
  setPendingMfa: vi.fn(),
  toastError: vi.fn(),
  toastDismiss: vi.fn(),
  session: null as BrainIdSession | null,
  pendingMfa: null as { token: string; twoFactor: number; rememberMe: boolean } | null
}));

vi.mock('@tanstack/react-router', () => ({
  useNavigate: () => mocks.navigate
}));

vi.mock('../../../context/session', () => ({
  useSession: () => ({
    session: mocks.session,
    pendingMfa: mocks.pendingMfa,
    setPendingMfa: mocks.setPendingMfa
  })
}));

vi.mock('../../../utils/client', () => ({
  authClient: {
    currentSession: mocks.currentSession,
    rememberMe: mocks.rememberMe
  }
}));

vi.mock('@brainid/share-ui', () => ({
  toast: { error: mocks.toastError, dismiss: mocks.toastDismiss }
}));

const session = {
  accessToken: 'token',
  type: 'Bearer',
  expiresAt: Date.now() + 3600,
  authorities: [],
  user: {}
} as BrainIdSession;

const redirectSearch = `?redirect_uri=${encodeURIComponent('http://localhost:4201/login/callback')}`;

function renderRestoreHook(overrides: Partial<Parameters<typeof useSessionRestore>[0]> = {}) {
  return renderHook(() =>
    useSessionRestore({
      searchStr: redirectSearch,
      blocked: false,
      stepUpToken: undefined,
      stepUpTwoFactor: undefined,
      onSession: vi.fn(),
      ...overrides
    })
  );
}

describe('useSessionRestore', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.session = null;
    mocks.pendingMfa = null;
    mocks.currentSession.mockResolvedValue(null);
    mocks.rememberMe.mockResolvedValue(null);
  });

  it('hands an existing session to the login callback', async () => {
    const onSession = vi.fn();
    mocks.currentSession.mockResolvedValueOnce(session);
    renderRestoreHook({ onSession });

    await waitFor(() => {
      expect(onSession).toHaveBeenCalledWith(session);
    });
  });

  it('stops checking when there is no session and no redirect to restore', async () => {
    mocks.currentSession.mockResolvedValueOnce(null);
    const { result } = renderRestoreHook({ searchStr: '' });

    await waitFor(() => {
      expect(result.current.checking).toBe(false);
    });
    expect(mocks.rememberMe).not.toHaveBeenCalled();
  });

  it('restores a remembered session when a redirect target is present', async () => {
    const onSession = vi.fn();
    mocks.currentSession.mockResolvedValueOnce(null);
    mocks.rememberMe.mockResolvedValueOnce(session);
    renderRestoreHook({ onSession });

    await waitFor(() => {
      expect(onSession).toHaveBeenCalledWith(session);
    });
  });

  it('moves a step-up token to the MFA page', async () => {
    renderRestoreHook({ stepUpToken: 'step-up', stepUpTwoFactor: '2' });

    await waitFor(() => {
      expect(mocks.setPendingMfa).toHaveBeenCalledWith({
        token: 'step-up',
        twoFactor: 2,
        rememberMe: false
      });
    });
    expect(mocks.navigate).toHaveBeenCalledWith({
      to: '/login/mfa',
      search: true,
      replace: true
    });
  });
});
