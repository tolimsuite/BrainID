import { describe, expect, it } from 'vitest';

import {
  buildImpersonationSession,
  IMPERSONATION_CONSUME_PATH,
  type ImpersonationConsumption
} from '../src/utils/impersonation';

const CONSUMPTION: ImpersonationConsumption = {
  token: 'impersonation-token',
  type: 'Bearer',
  expiresIn: 60,
  targetUserId: 'user-2',
  username: 'target',
  displayName: 'Target User',
  actorId: 'admin-1',
  reason: 'support ticket 42'
};

describe('buildImpersonationSession', () => {
  it('maps the consumed ticket onto a bearer session for the target user', () => {
    const session = buildImpersonationSession(CONSUMPTION, 1_000);

    expect(session.accessToken).toBe('impersonation-token');
    expect(session.type).toBe('Bearer');
    expect(session.expiresAt).toBe(61_000);
    expect(session.authorities).toEqual([]);
    expect(session.user).toEqual({
      id: 'user-2',
      username: 'target',
      displayName: 'Target User'
    });
  });

  it('falls back to the bearer type when the response omits it', () => {
    const session = buildImpersonationSession({ ...CONSUMPTION, type: '' }, 5_000);

    expect(session.type).toBe('Bearer');
    expect(session.expiresAt).toBe(65_000);
  });
});

describe('IMPERSONATION_CONSUME_PATH', () => {
  it('points at the OAuth impersonation consumer endpoint', () => {
    expect(IMPERSONATION_CONSUME_PATH).toBe(
      '/apis/brainid.tolim.cn/v1alpha1/impersonation/consume'
    );
  });
});
