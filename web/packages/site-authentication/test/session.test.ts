import { describe, expect, it } from 'vitest';

import { isAuthenticationFailure, toSessionError } from '../src/session';

describe('isAuthenticationFailure', () => {
  it.each([
    ['a 401 response', { response: { status: 401 } }, true],
    ['a 403 response', { response: { status: 403 } }, false],
    ['a 500 response', { response: { status: 500 } }, false],
    ['a response without a status', { response: {} }, false],
    ['a response that is not an object', { response: '401' }, false],
    ['an error without a response', new Error('timeout'), false],
    ['a string', 'unauthorized', false],
    ['undefined', undefined, false]
  ])('returns the expected result for %s', (_label, reason, expected) => {
    expect(isAuthenticationFailure(reason)).toBe(expected);
  });
});

describe('toSessionError', () => {
  it('preserves an existing error', () => {
    const reason = new Error('timeout');

    expect(toSessionError(reason)).toBe(reason);
  });

  it('wraps a non-error rejection and keeps it as the cause', () => {
    const reason = { response: { status: 500 } };

    expect(toSessionError(reason)).toMatchObject({
      message: 'Unable to load the current session',
      cause: reason
    });
  });
});
