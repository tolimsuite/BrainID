import { describe, expect, it } from 'vitest';

import { describeError, errorStatus } from '../src/utils/errors';

describe('describeError', () => {
  it('prefers the envelope message', () => {
    expect(
      describeError({ response: { data: { message: 'Invalid credentials' } } }, 'fallback')
    ).toBe('Invalid credentials');
  });

  it('reads RFC 7807 problem details', () => {
    expect(describeError({ response: { data: { detail: 'Session expired' } } }, 'fallback')).toBe(
      'Session expired'
    );
  });

  it('falls back to the error message and then the default', () => {
    expect(describeError(new Error('Network down'), 'fallback')).toBe('Network down');
    expect(describeError({}, 'fallback')).toBe('fallback');
  });

  it('uses the friendly fallback for HTTP errors without a problem body', () => {
    expect(
      describeError(
        {
          isAxiosError: true,
          message: 'Request failed with status code 502',
          response: { data: '' }
        },
        'fallback'
      )
    ).toBe('fallback');
  });
});

describe('errorStatus', () => {
  it('reads the HTTP status from an error response', () => {
    expect(errorStatus({ response: { status: 403 } })).toBe(403);
  });

  it('returns undefined when there is no numeric status', () => {
    expect(errorStatus({ response: { status: '403' } })).toBeUndefined();
    expect(errorStatus(new Error('network'))).toBeUndefined();
    expect(errorStatus(null)).toBeUndefined();
  });
});
