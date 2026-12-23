import { afterEach, describe, expect, it } from 'vitest';

import { getCookie } from '../src/cookie';

function clearCookies(): void {
  for (const cookie of document.cookie.split(';')) {
    const name = cookie.split('=')[0]?.trim();
    if (name) {
      document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`;
    }
  }
}

afterEach(clearCookies);

describe('getCookie', () => {
  it('reads a cookie value', () => {
    document.cookie = 'brainid-csrf-cookie=token-1; path=/';
    expect(getCookie('brainid-csrf-cookie')).toBe('token-1');
  });

  it('decodes the cookie value', () => {
    document.cookie = `brainid.locale=${encodeURIComponent('zh CN')}; path=/`;
    expect(getCookie('brainid.locale')).toBe('zh CN');
  });

  it('returns null for a missing cookie', () => {
    expect(getCookie('missing')).toBeNull();
  });

  it('does not match cookie names by suffix', () => {
    document.cookie = 'csrf=token-1; path=/';
    expect(getCookie('srf')).toBeNull();
  });
});
