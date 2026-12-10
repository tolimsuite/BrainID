import { describe, expect, it } from 'vitest';

import { buildLoginPath, isPublicPath, resolveLoginTarget } from '../src/utils/redirect';

describe('redirect helpers', () => {
  it('treats login and session-expired as public paths', () => {
    expect(isPublicPath('/login')).toBe(true);
    expect(isPublicPath('/session-expired')).toBe(true);
    expect(isPublicPath('/account')).toBe(false);
  });

  it('does not build a login path for public pages', () => {
    expect(buildLoginPath('/login', '?redirect=%2Faccount')).toBeNull();
    expect(buildLoginPath('/session-expired', '')).toBeNull();
  });

  it('builds the login path carrying the original target', () => {
    expect(buildLoginPath('/account', '?type=security')).toBe(
      '/login?redirect=%2Faccount%3Ftype%3Dsecurity'
    );
  });

  it('prefers the redirect_uri over the internal redirect', () => {
    expect(resolveLoginTarget('https://app.example.com/callback', '/account')).toBe(
      'https://app.example.com/callback'
    );
  });

  it('accepts internal redirect paths', () => {
    expect(resolveLoginTarget(undefined, '/account?type=bind')).toBe('/account?type=bind');
  });

  it('rejects external and protocol-relative redirects', () => {
    expect(resolveLoginTarget(undefined, '//evil.example.com')).toBe('/');
    expect(resolveLoginTarget(undefined, 'https://evil.example.com')).toBe('/');
    expect(resolveLoginTarget()).toBe('/');
  });
});
