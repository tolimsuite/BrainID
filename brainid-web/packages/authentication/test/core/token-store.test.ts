import { describe, expect, it } from 'vitest';

import { TokenStore } from '../../src/core/token-store';
import type { BrainIdSession, SessionStorageAdapter } from '../../src/core/types';

function createSession(expiresAt = Date.now() + 60_000): BrainIdSession {
  return {
    accessToken: 'token',
    type: 'Bearer',
    expiresAt,
    authorities: [],
    user: {}
  };
}

describe('TokenStore', () => {
  it('keeps sessions in memory', () => {
    const store = new TokenStore();
    const session = createSession();

    store.set(session);

    expect(store.current).toBe(session);
    expect(store.accessToken).toBe('token');
    store.clear();
    expect(store.current).toBeNull();
  });

  it('persists through a storage adapter', () => {
    let persisted: BrainIdSession | null = null;
    const storage: SessionStorageAdapter = {
      read: () => persisted,
      write: (session) => {
        persisted = session;
      },
      clear: () => {
        persisted = null;
      }
    };
    const store = new TokenStore(storage);
    const session = createSession();

    store.set(session);

    expect(persisted).toBe(session);
    expect(new TokenStore(storage).current).toBe(session);
    store.clear();
    expect(persisted).toBeNull();
  });

  it('reports expiry', () => {
    const store = new TokenStore();
    expect(store.isExpired()).toBe(true);

    store.set(createSession(Date.now() - 1));
    expect(store.isExpired()).toBe(true);

    store.set(createSession());
    expect(store.isExpired()).toBe(false);
  });
});
