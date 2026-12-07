import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { Provider, useAtomValue } from 'jotai';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import type { BrainIdSession } from '@brainid/authentication';

const mocks = vi.hoisted(() => ({
  clear: vi.fn(),
  logout: vi.fn(),
  restore: vi.fn(),
  session: vi.fn((): BrainIdSession | null => null),
  t: vi.fn((key: string) => key)
}));

vi.mock('../i18n', () => ({
  useI18n: () => ({ locale: 'en', setLocale: vi.fn(), t: mocks.t })
}));

vi.mock('../utils/client', () => ({
  authClient: {
    clear: mocks.clear,
    logout: mocks.logout,
    restore: mocks.restore,
    session: mocks.session
  }
}));

import { SessionBootstrap, sessionAtom } from './session';

const restoredSession = {
  accessToken: 'token',
  type: 'Bearer',
  expiresAt: Date.now() + 3600,
  authorities: [],
  user: { username: 'restored' }
} as BrainIdSession;

function SessionProbe() {
  const session = useAtomValue(sessionAtom);
  return <span data-testid="session">{session?.user?.username ?? 'none'}</span>;
}

function renderBootstrap() {
  return render(
    <Provider>
      <SessionBootstrap>
        <SessionProbe />
      </SessionBootstrap>
    </Provider>
  );
}

describe('SessionBootstrap', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.session.mockReturnValue(null);
    mocks.restore.mockReset();
  });

  afterEach(() => {
    cleanup();
  });

  it('restores the session before rendering children', async () => {
    mocks.restore.mockResolvedValue(restoredSession);

    renderBootstrap();

    expect(document.querySelector('[aria-label="common.loading"]')).not.toBeNull();

    await waitFor(() => expect(screen.getByTestId('session').textContent).toBe('restored'));
    expect(mocks.restore).toHaveBeenCalledTimes(1);
    expect(document.querySelector('[aria-label="common.loading"]')).toBeNull();
  });

  it('renders children without a session when restore fails', async () => {
    mocks.restore.mockRejectedValue(new Error('restore failed'));

    renderBootstrap();

    await waitFor(() => expect(screen.getByTestId('session').textContent).toBe('none'));
    expect(mocks.restore).toHaveBeenCalledTimes(1);
  });

  it('reuses an existing session without calling restore', async () => {
    mocks.session.mockReturnValue(restoredSession);

    renderBootstrap();

    await waitFor(() => expect(screen.getByTestId('session').textContent).toBe('restored'));
    expect(mocks.restore).not.toHaveBeenCalled();
  });
});
