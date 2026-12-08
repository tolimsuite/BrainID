import { describe, expect, it, vi } from "vitest";

import {
  createMemorySessionStorage,
  createWebSessionStorage,
  SessionStore
} from "../../src/core/session-store";
import type { BrainIdSession } from "../../src/core/types";

function createSession(expiresAt = Date.now() + 60_000): BrainIdSession {
  return {
    loginId: "42",
    loginType: "login",
    loginName: "admin",
    tokenName: "brainid-sso",
    tokenValue: "session-token",
    tokenTimeout: "60",
    sessionTimeout: "60",
    tokenActiveTimeout: "30",
    expiresAt
  };
}

function createStorage() {
  const values = new Map<string, string>();
  return {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
    removeItem: (key: string) => values.delete(key),
    clear: () => values.clear(),
    key: (index: number) => [...values.keys()][index] ?? null,
    get length() {
      return values.size;
    }
  } as Storage;
}

describe("SessionStore", () => {
  it("keeps sessions in memory by default", () => {
    const store = new SessionStore();
    const session = createSession();

    store.set(session);

    expect(store.current).toBe(session);
    expect(store.tokenValue).toBe("session-token");
    store.clear();
    expect(store.current).toBeNull();
    expect(store.tokenValue).toBeNull();
  });

  it("loads and persists sessions through a web storage adapter", () => {
    const storage = createStorage();
    const first = new SessionStore(createWebSessionStorage(storage));

    first.set(createSession());

    const restored = new SessionStore(createWebSessionStorage(storage));
    expect(restored.current?.tokenValue).toBe("session-token");
  });

  it("ignores malformed persisted sessions", () => {
    const storage = createStorage();
    storage.setItem("brainid.session", "{not-json");

    expect(new SessionStore(createWebSessionStorage(storage)).current).toBeNull();
  });

  it("reports expiry and notifies subscribers", () => {
    const store = new SessionStore();
    const listener = vi.fn();
    const unsubscribe = store.subscribe(listener);

    expect(store.isExpired()).toBe(true);
    store.set(createSession(Date.now() - 1));
    expect(store.isExpired()).toBe(true);
    store.set(createSession());
    expect(store.isExpired()).toBe(false);
    store.clear();

    expect(listener).toHaveBeenCalledTimes(3);
    unsubscribe();
    store.set(createSession());
    expect(listener).toHaveBeenCalledTimes(3);
  });

  it("supports an explicit memory storage instance", () => {
    const storage = createMemorySessionStorage();
    const store = new SessionStore(storage);

    store.set(createSession());

    expect(storage.get()?.tokenValue).toBe("session-token");
  });
});