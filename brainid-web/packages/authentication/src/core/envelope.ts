import { AuthenticationError } from './errors';
import type { BrainIdSession, BrainIdToken } from './types';

export interface Envelope<T> {
  code?: number;
  message?: string;
  data?: T;
}

export function unwrap<T>(envelope: Envelope<T> | undefined): T {
  if (!envelope || envelope.code !== 0) {
    throw new AuthenticationError(
      envelope?.message || 'Authentication request failed',
      envelope?.code
    );
  }
  return envelope.data as T;
}

export function toSession(token: BrainIdToken | undefined): BrainIdSession {
  if (!token?.token) {
    throw new AuthenticationError('Authentication response did not include an access token');
  }
  const expiresIn = token.expired ?? 0;
  return {
    accessToken: token.token,
    refreshToken: token.refresh_token,
    ticket: token.ticket,
    type: token.type ?? 'Bearer',
    expiresAt: Date.now() + Math.max(expiresIn, 0) * 1000,
    twoFactor: token.twoFactor,
    rememberMe: token.remeberMe,
    passwordSetType: token.passwordSetType,
    authorities: token.authorities ?? [],
    user: {
      id: token.id,
      username: token.username,
      displayName: token.displayName,
      email: token.email,
      instId: token.instId,
      instName: token.instName
    }
  };
}
