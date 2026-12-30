import { describe, expect, it } from 'vitest';

import { resolvePostLoginRedirect, resolveSafeRedirect } from '../src/modules/login/model';

describe('resolveSafeRedirect', () => {
  it('keeps a same-origin path with query and hash', () => {
    expect(resolveSafeRedirect('/authorize?token=abc&next=1#section')).toBe(
      '/authorize?token=abc&next=1#section'
    );
  });

  it.each([
    'https://evil.example/path',
    '//evil.example/path',
    '/\\evil.example',
    'javascript:alert(1)',
    'authorize',
    '',
    null,
    undefined
  ])('rejects %s', (value) => {
    expect(resolveSafeRedirect(value)).toBeUndefined();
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
});
