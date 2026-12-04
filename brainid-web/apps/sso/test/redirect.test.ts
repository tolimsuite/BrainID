import { describe, expect, it } from 'vitest';

import { hasLoginRedirect, loginRedirectTarget } from '../src/utils/redirect';

const origin = 'https://sso.example.com';

describe('login redirect', () => {
  it('detects configured redirect parameters', () => {
    expect(hasLoginRedirect('?redirect_uri=/console')).toBe(true);
    expect(hasLoginRedirect('?redirect=/console')).toBe(true);
    expect(hasLoginRedirect('?state=abc')).toBe(false);
  });

  it('resolves same-origin redirects', () => {
    expect(loginRedirectTarget('?redirect_uri=/console', '/login', origin, [])).toBe(
      'https://sso.example.com/console'
    );
  });

  it('allows configured origins and rejects unknown ones', () => {
    expect(
      loginRedirectTarget('?redirect_uri=https://app.example.com/callback', '/login', origin, [
        'https://app.example.com'
      ])
    ).toBe('https://app.example.com/callback');
    expect(
      loginRedirectTarget('?redirect_uri=https://evil.example.com/callback', '/login', origin, [])
    ).toBe('/login');
  });
});
