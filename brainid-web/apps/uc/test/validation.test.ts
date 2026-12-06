import { describe, expect, it } from 'vitest';

import {
  parseExpiresInDays,
  parseProtectedApps,
  parseTokenScopes,
  validateAppPasswordForm
} from '../src/utils/validation';

describe('parseTokenScopes', () => {
  it('splits scopes on spaces and commas and removes duplicates', () => {
    expect(parseTokenScopes('openid, profile  openid')).toEqual({
      ok: true,
      value: ['openid', 'profile']
    });
  });

  it('treats a blank value as no scopes', () => {
    expect(parseTokenScopes('  ')).toEqual({ ok: true, value: [] });
  });

  it('rejects scopes with unsupported characters', () => {
    expect(parseTokenScopes('openid profile!')).toEqual({
      ok: false,
      error: 'invalidScope'
    });
  });

  it('rejects more than twenty scopes', () => {
    const scopes = Array.from({ length: 21 }, (_, index) => `scope${index}`).join(' ');
    expect(parseTokenScopes(scopes)).toEqual({ ok: false, error: 'tooManyScopes' });
  });
});

describe('parseExpiresInDays', () => {
  it('returns undefined when the value is blank', () => {
    expect(parseExpiresInDays(' ')).toEqual({ ok: true, value: undefined });
  });

  it('accepts a positive whole number', () => {
    expect(parseExpiresInDays('30')).toEqual({ ok: true, value: 30 });
  });

  it('rejects zero, fractions, and non-numbers', () => {
    expect(parseExpiresInDays('0')).toEqual({ ok: false });
    expect(parseExpiresInDays('1.5')).toEqual({ ok: false });
    expect(parseExpiresInDays('soon')).toEqual({ ok: false });
  });
});

describe('parseProtectedApps', () => {
  it('splits application ids on new lines and commas', () => {
    expect(parseProtectedApps('app-1\napp-2, app-1')).toEqual({
      ok: true,
      value: ['app-1', 'app-2']
    });
  });

  it('rejects application ids longer than forty-five characters', () => {
    expect(parseProtectedApps('a'.repeat(46))).toEqual({ ok: false, error: 'invalidApp' });
  });

  it('rejects more than one hundred applications', () => {
    const apps = Array.from({ length: 101 }, (_, index) => `app-${index}`).join('\n');
    expect(parseProtectedApps(apps)).toEqual({ ok: false, error: 'tooManyApps' });
  });
});

describe('validateAppPasswordForm', () => {
  it('accepts a matching password within bounds', () => {
    expect(validateAppPasswordForm('account', 'secret1', 'secret1')).toBeNull();
  });

  it('requires every field', () => {
    expect(validateAppPasswordForm('', 'secret1', 'secret1')).toBe('required');
    expect(validateAppPasswordForm('account', ' ', ' ')).toBe('required');
  });

  it('rejects passwords shorter than six characters', () => {
    expect(validateAppPasswordForm('account', 'short', 'short')).toBe('tooShort');
  });

  it('rejects passwords longer than one hundred twenty-eight characters', () => {
    const long = 'a'.repeat(129);
    expect(validateAppPasswordForm('account', long, long)).toBe('tooLong');
  });

  it('rejects mismatched confirmation', () => {
    expect(validateAppPasswordForm('account', 'secret1', 'secret2')).toBe('mismatch');
  });
});
