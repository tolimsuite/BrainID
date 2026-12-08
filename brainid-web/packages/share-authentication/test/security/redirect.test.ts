import { describe, expect, it } from 'vitest';

import {
  isAllowedRedirectUri,
  isOAuthSelfRoutePath,
  resolveRedirectUri
} from '../../src/security/redirect';

const baseUrl = 'https://app.example.com';

describe('redirect', () => {
  it('allows the base origin', () => {
    expect(isAllowedRedirectUri('/callback', [], baseUrl)).toBe(true);
  });

  it('allows explicitly configured origins', () => {
    expect(
      isAllowedRedirectUri('https://oauth.example.com/callback', ['https://oauth.example.com'], baseUrl)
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

  it('recognises oauth self routes and their nested paths', () => {
    expect(isOAuthSelfRoutePath('/login')).toBe(true);
    expect(isOAuthSelfRoutePath('/login/step')).toBe(true);
    expect(isOAuthSelfRoutePath('/logout')).toBe(true);
    expect(isOAuthSelfRoutePath('/error')).toBe(true);
    expect(isOAuthSelfRoutePath('/passport/callback/wechat')).toBe(true);
    expect(isOAuthSelfRoutePath('/loginx')).toBe(false);
    expect(isOAuthSelfRoutePath('/dashboard')).toBe(false);
  });

  it('rejects the oauth origin self routes as redirect targets', () => {
    expect(isAllowedRedirectUri('/login', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('/login?redirect_uri=/login', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('/logout', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('/error?code=400', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('/passport/callback/wechat', [], baseUrl)).toBe(false);
    expect(isAllowedRedirectUri('/dashboard', [], baseUrl)).toBe(true);
  });

  it('rejects nested self-route redirects', () => {
    expect(
      isAllowedRedirectUri('/login?redirect_uri=/login?redirect_uri=/login', [], baseUrl)
    ).toBe(false);
    expect(resolveRedirectUri('/login?redirect_uri=/login', [], '/login', baseUrl)).toBe('/login');
  });
});
