import { describe, expect, it } from 'vitest';

import { toSession, unwrap } from '../../src/core/envelope';
import { AuthenticationError } from '../../src/core/errors';

describe('envelope', () => {
  it('unwraps successful envelopes', () => {
    expect(unwrap({ code: 0, data: 'value' })).toBe('value');
  });

  it('throws for failed envelopes', () => {
    expect(() => unwrap({ code: 2, message: 'Invalid credentials' })).toThrowError(
      AuthenticationError
    );
    expect(() => unwrap({ code: 2, message: 'Invalid credentials' })).toThrowError(
      'Invalid credentials'
    );
  });

  it('normalizes tokens into sessions', () => {
    const session = toSession({
      token: 'access-token',
      refresh_token: 'refresh-token',
      ticket: 'ticket',
      type: 'Bearer',
      expired: 60,
      authorities: ['ROLE_ADMIN'],
      id: 'user-1',
      username: 'admin',
      displayName: 'Administrator',
      email: 'admin@example.com',
      instId: 'inst-1',
      instName: 'Example'
    });

    expect(session.accessToken).toBe('access-token');
    expect(session.refreshToken).toBe('refresh-token');
    expect(session.user.username).toBe('admin');
    expect(session.authorities).toEqual(['ROLE_ADMIN']);
    expect(session.expiresAt).toBeGreaterThan(Date.now());
  });
});
