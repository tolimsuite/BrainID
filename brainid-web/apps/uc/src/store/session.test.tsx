import type { ReactNode } from 'react';

import { act, renderHook } from '@testing-library/react';
import { createStore, Provider } from 'jotai';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import type { BrainIdSession } from '@brainid/authentication';

const mocks = vi.hoisted(() => ({
  clear: vi.fn(),
  restore: vi.fn(),
  session: vi.fn(() => null),
  logout: vi.fn()
}));

vi.mock('../utils/client', () => ({
  authClient: {
    clear: mocks.clear,
    restore: mocks.restore,
    session: mocks.session,
    logout: mocks.logout
  }
}));

import { sessionAtom, useSession } from './session';

const session = {
  accessToken: 'token',
  type: 'Bearer',
  expiresAt: Date.now() + 3600,
  authorities: [],
  user: { username: 'demo' }
} as BrainIdSession;

function wrapper({ children }: { children: ReactNode }) {
  return <Provider>{children}</Provider>;
}

describe('UC session store', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('keeps sessions in the atom store', () => {
    const store = createStore();

    store.set(sessionAtom, session);

    expect(store.get(sessionAtom)).toEqual(session);
  });

  it('exposes session updates and clears the auth client', () => {
    const { result } = renderHook(() => useSession(), { wrapper });

    act(() => {
      result.current.setSession(session);
    });

    expect(result.current.session).toEqual(session);

    act(() => {
      result.current.clear();
    });

    expect(result.current.session).toBeNull();
    expect(mocks.clear).toHaveBeenCalledTimes(1);
  });
});
