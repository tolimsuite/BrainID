import { describe, expect, it } from 'vitest';

import { resolveLoginRedirect } from '../src/utils/redirect';

const origin = 'https://oauth.example.com';

describe('resolveLoginRedirect', () => {
  it('reports a missing redirect instead of inventing one', () => {
    expect(resolveLoginRedirect('?state=abc', origin, [])).toEqual({ status: 'missing' });
  });

  it('resolves same-origin redirects', () => {
    expect(resolveLoginRedirect('?redirect_uri=/console', origin, [])).toEqual({
      status: 'ok',
      target: 'https://oauth.example.com/console'
    });
  });

  it('resolves redirects on configured origins', () => {
    expect(
      resolveLoginRedirect('?redirect_uri=https://app.example.com/callback', origin, [
        'https://app.example.com'
      ])
    ).toEqual({ status: 'ok', target: 'https://app.example.com/callback' });
  });

  it('reports untrusted origins instead of falling back', () => {
    expect(
      resolveLoginRedirect('?redirect_uri=https://evil.example.com/callback', origin, [])
    ).toEqual({ status: 'untrusted', candidate: 'https://evil.example.com/callback' });
  });

  it('rejects non-http redirect schemes', () => {
    expect(resolveLoginRedirect('?redirect=javascript:alert(1)', origin, [])).toEqual({
      status: 'untrusted',
      candidate: 'javascript:alert(1)'
    });
  });
});
