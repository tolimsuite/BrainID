import type { BrainIdSession } from './types';

export class TokenStore {
  private session: BrainIdSession | null = null;

  get current(): BrainIdSession | null {
    return this.session;
  }

  get accessToken(): string | null {
    return this.session?.accessToken ?? null;
  }

  set(session: BrainIdSession): void {
    this.session = session;
  }

  clear(): void {
    this.session = null;
  }

  isExpired(now = Date.now()): boolean {
    return this.session === null || this.session.expiresAt <= now;
  }
}
