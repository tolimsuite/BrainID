import { describe, expect, it } from 'vitest';

import { resolvePasswordResetContinuation } from '../src/modules/reset-password/model';

describe('resolvePasswordResetContinuation', () => {
  it('returns a safe internal redirect from the reset-password query', () => {
    expect(
      resolvePasswordResetContinuation('?redirect=%2Fauthorize%3Ftoken%3Dabc')
    ).toEqual({ kind: 'redirect', url: '/authorize?token=abc' });
    expect(resolvePasswordResetContinuation('?redirect=%2Fapps')).toEqual({
      kind: 'redirect',
      url: '/apps'
    });
  });

  it.each([
    '',
    '?other=%2Fapps',
    '?redirect=',
    '?redirect=https%3A%2F%2Fevil.com',
    '?redirect=%2F%2Fevil.com',
    '?redirect=%2F..%2F%2Fevil.com',
    '?redirect=%2F%2e%2e%2F%2Fevil.com',
    '?redirect=%2F%5Cevil.com'
  ])('falls back to continueLogin for search %s', (search) => {
    expect(resolvePasswordResetContinuation(search)).toEqual({ kind: 'continue' });
  });
});
