import type { BrainIdSession, SessionStorageAdapter } from './types';

export class TokenStore {
  private session: BrainIdSession | null;

  constructor(private readonly storage?: SessionStorageAdapter) {
    this.session = storage?.read() ?? null;
  }

  get current(): BrainIdSession | null {
    return this.session;
  }

  get accessToken(): string | null {
    return this.session?.accessToken ?? null;
  }

  get refreshToken(): string | null {
    return this.session?.refreshToken ?? null;
  }

  set(session: BrainIdSession): void {
    this.session = session;
    this.storage?.write(session);
  }

  clear(): void {
    this.session = null;
    this.storage?.clear();
  }

  isExpired(now = Date.now()): boolean {
    return this.session === null || this.session.expiresAt <= now;
  }
}
