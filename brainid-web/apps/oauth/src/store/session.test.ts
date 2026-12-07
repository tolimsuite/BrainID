import { createStore } from 'jotai';
import { beforeEach, describe, expect, it } from 'vitest';

import type { BrainIdSession } from '@brainid/authentication';

import { pendingMfaAtom, sessionAtom } from './session';

const PENDING_MFA_KEY = 'brainid.oauth.pending-mfa';

describe('session store', () => {
  beforeEach(() => {
    sessionStorage.clear();
  });

  it('persists a pending MFA challenge and removes it when cleared', () => {
    const store = createStore();
    const pending = { token: 'token', twoFactor: 2, rememberMe: true };

    store.set(pendingMfaAtom, pending);

    expect(JSON.parse(sessionStorage.getItem(PENDING_MFA_KEY) ?? 'null')).toEqual(pending);

    store.set(pendingMfaAtom, null);

    expect(sessionStorage.getItem(PENDING_MFA_KEY)).toBeNull();
  });

  it('ignores malformed pending MFA challenges from storage', () => {
    sessionStorage.setItem(PENDING_MFA_KEY, JSON.stringify({ token: 1, twoFactor: 'two' }));

    const store = createStore();

    expect(store.get(pendingMfaAtom)).toBeNull();
  });

  it('keeps the session in the atom store', () => {
    const store = createStore();
    const session = {
      accessToken: 'token',
      type: 'Bearer',
      expiresAt: Date.now() + 3600,
      authorities: [],
      user: {}
    } as BrainIdSession;

    store.set(sessionAtom, session);

    expect(store.get(sessionAtom)).toEqual(session);
  });
});
