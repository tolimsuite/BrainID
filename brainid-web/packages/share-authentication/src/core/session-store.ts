import type { BrainIdSession, SessionStorage } from "./types";

export function createMemorySessionStorage(): SessionStorage {
  let session: BrainIdSession | null = null;
  return {
    get() {
      return session;
    },
    set(value) {
      session = value;
    },
    clear() {
      session = null;
    }
  };
}

export function createWebSessionStorage(
  storage: Storage,
  key = "brainid.session"
): SessionStorage {
  return {
    get() {
      const raw = storage.getItem(key);
      if (raw === null) {
        return null;
      }
      try {
        const parsed = JSON.parse(raw) as BrainIdSession;
        return parsed &&
          typeof parsed.tokenValue === "string" &&
          typeof parsed.expiresAt === "number"
          ? parsed
          : null;
      } catch {
        return null;
      }
    },
    set(session) {
      storage.setItem(key, JSON.stringify(session));
    },
    clear() {
      storage.removeItem(key);
    }
  };
}

export class SessionStore {
  private currentSession: BrainIdSession | null;
  private readonly listeners = new Set<(session: BrainIdSession | null) => void>();
  private readonly storage: SessionStorage;
  private readonly onChange?: (session: BrainIdSession | null) => void;

  constructor(
    storage: SessionStorage = createMemorySessionStorage(),
    onChange?: (session: BrainIdSession | null) => void
  ) {
    this.storage = storage;
    this.onChange = onChange;
    this.currentSession = storage.get();
  }

  get current(): BrainIdSession | null {
    return this.currentSession;
  }

  get tokenValue(): string | null {
    return this.currentSession?.tokenValue ?? null;
  }

  set(session: BrainIdSession): void {
    this.currentSession = session;
    this.storage.set(session);
    this.notify();
  }

  clear(): void {
    this.currentSession = null;
    this.storage.clear();
    this.notify();
  }

  isExpired(now = Date.now()): boolean {
    return this.currentSession === null || this.currentSession.expiresAt <= now;
  }

  subscribe(listener: (session: BrainIdSession | null) => void): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private notify(): void {
    this.onChange?.(this.currentSession);
    for (const listener of this.listeners) {
      listener(this.currentSession);
    }
  }
}