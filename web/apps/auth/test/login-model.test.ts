import { describe, expect, it } from 'vitest';

import {
  buildResetPasswordRedirect,
  resolvePostLoginRedirect,
  resolveSafeRedirect
} from '../src/modules/login/model';

describe('resolveSafeRedirect', () => {
  it('keeps a same-origin path with query and hash', () => {
    expect(resolveSafeRedirect('/authorize?token=abc&next=1#section')).toBe(
      '/authorize?token=abc&next=1#section'
    );
    expect(resolveSafeRedirect('/authorize?token=abc%2F1#frag')).toBe(
      '/authorize?token=abc%2F1#frag'
    );
    expect(resolveSafeRedirect('/apps')).toBe('/apps');
    expect(resolveSafeRedirect('/')).toBe('/');
  });

  it.each([
    'https://evil.example/path',
    'https://evil.com',
    '//evil.example/path',
    '//evil.com',
    '\\\\evil.com',
    '/\\evil.example',
    '/..//evil.com',
    '/a/..//evil.com',
    '/a/b/../../..//evil.com',
    '/%2e%2e//evil.com',
    '/./..//evil.com',
    '/.././..//evil.com',
    '/\t/evil.com',
    '/..\t//evil.com',
    'javascript:alert(1)',
    'authorize',
    '',
    null,
    undefined
  ])('rejects %s and never produces a cross-origin target', (value) => {
    const resolved = resolveSafeRedirect(value);

    expect(resolved).toBeUndefined();
    expect(new URL(resolved ?? '/', 'https://auth.example.com').origin).toBe(
      'https://auth.example.com'
    );
  });

  it('always resolves to a same-origin URL when accepted', () => {
    for (const candidate of [
      '/apps',
      '/',
      '/authorize?token=abc%2F1#frag',
      '/../..//evil.com',
      '/x/../y',
      '/%2E%2E//evil.com'
    ]) {
      const resolved = resolveSafeRedirect(candidate);
      const url = new URL(resolved ?? '/', 'https://auth.example.com');
      expect(url.origin).toBe('https://auth.example.com');
    }
  });
});

describe('resolvePostLoginRedirect', () => {
  it('reads and decodes the redirect query on the login page', () => {
    expect(resolvePostLoginRedirect('?redirect=%2Fauthorize%3Ftoken%3Dabc', '/login')).toBe(
      '/authorize?token=abc'
    );
  });

  it.each([
    '?redirect=https%3A%2F%2Fevil.example',
    '?redirect=%2F%2Fevil.example',
    '?redirect=%2F%5Cevil.example',
    '?redirect=authorize',
    '?other=%2Fauthorize',
    ''
  ])('rejects %s', (search) => {
    expect(resolvePostLoginRedirect(search, '/login')).toBeUndefined();
  });

  it('ignores redirect queries outside the login page', () => {
    expect(resolvePostLoginRedirect('?redirect=%2Fauthorize', '/reset-password')).toBeUndefined();
  });

  it.each([
    '?redirect=%2F..%2F%2Fevil.com',
    '?redirect=%2Fa%2F..%2F%2Fevil.com',
    '?redirect=%2F%2e%2e%2F%2Fevil.com',
    '?redirect=%2F.%2F..%2F%2Fevil.com'
  ])('rejects dot-segment normalization bypass in %s', (search) => {
    const resolved = resolvePostLoginRedirect(search, '/login');

    expect(resolved).toBeUndefined();
    expect(new URL(resolved ?? '/', 'https://auth.example.com').origin).toBe(
      'https://auth.example.com'
    );
  });
});

describe('buildResetPasswordRedirect', () => {
  it('keeps the encoded safe redirect from the login page', () => {
    expect(buildResetPasswordRedirect('?redirect=%2Fauthorize%3Ftoken%3Dabc', '/login')).toBe(
      '/reset-password?redirect=%2Fauthorize%3Ftoken%3Dabc'
    );
    expect(buildResetPasswordRedirect('?redirect=%2Fapps', '/login')).toBe(
      `/reset-password?redirect=${encodeURIComponent('/apps')}`
    );
  });

  it('omits redirect when it is missing or unsafe', () => {
    expect(buildResetPasswordRedirect('', '/login')).toBe('/reset-password');
    expect(buildResetPasswordRedirect('?redirect=https%3A%2F%2Fevil.com', '/login')).toBe(
      '/reset-password'
    );
    expect(buildResetPasswordRedirect('?redirect=%2F%2Fevil.com', '/login')).toBe(
      '/reset-password'
    );
    expect(buildResetPasswordRedirect('?redirect=%2F..%2F%2Fevil.com', '/login')).toBe(
      '/reset-password'
    );
    expect(buildResetPasswordRedirect('?redirect=%2F%5C%5Cevil.com', '/login')).toBe(
      '/reset-password'
    );
  });

  it('still validates the redirect query outside the login path', () => {
    expect(buildResetPasswordRedirect('?redirect=%2Fapps', '/other')).toBe(
      `/reset-password?redirect=${encodeURIComponent('/apps')}`
    );
    expect(buildResetPasswordRedirect('?redirect=%2F..%2F%2Fevil.com', '/other')).toBe(
      '/reset-password'
    );
  });
});
