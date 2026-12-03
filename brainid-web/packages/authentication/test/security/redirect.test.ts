import { describe, expect, it } from 'vitest';

import { isAllowedRedirectUri, resolveRedirectUri } from '../../src/security/redirect';

const baseUrl = 'https://app.example.com';

describe('redirect', () => {
  it('allows the base origin', () => {
    expect(isAllowedRedirectUri('/callback', [], baseUrl)).toBe(true);
  });

  it('allows explicitly configured origins', () => {
    expect(
      isAllowedRedirectUri('https://sso.example.com/callback', ['https://sso.example.com'], baseUrl)
    ).toBe(true);
  });

  it('rejects unknown origins and schemes', () => {
    expect(isAllowedRedirectUri('https://evil.example.com/callback', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('javascript:alert(1)', [], baseUrl)).toBe(false);
  });

  it('falls back for rejected candidates', () => {
    expect(resolveRedirectUri('https://evil.example.com/callback', [], '/login', baseUrl)).toBe(
      '/login'
    );
    expect(resolveRedirectUri('/callback', [], '/login', baseUrl)).toBe(
      'https://app.example.com/callback'
    );
  });
});
