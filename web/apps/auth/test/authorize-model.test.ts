import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  authorizeDisplayName,
  buildAuthorizeLoginRedirect,
  readAuthorizeFailure,
  resolveAuthorizeToken,
  scopeTranslationKey,
  submitProtocolForm,
  uniqueScopes
} from '../src/modules/authorize/model';

afterEach(() => {
  vi.restoreAllMocks();
});

describe('resolveAuthorizeToken', () => {
  it('reads the decoded token from the query string', () => {
    expect(resolveAuthorizeToken('?token=abc%2F123')).toBe('abc/123');
  });

  it.each(['', '?other=abc', '?token=', '?token=%20%20'])(
    'returns undefined for %s',
    (search) => {
      expect(resolveAuthorizeToken(search)).toBeUndefined();
    }
  );
});

describe('authorizeDisplayName', () => {
  const baseUser = { id: '1', username: 'alice' };

  it('prefers the full name, then nickname, then username', () => {
    expect(
      authorizeDisplayName({ ...baseUser, fullName: 'Alice Zhang', nickName: 'Ali' })
    ).toBe('Alice Zhang');
    expect(authorizeDisplayName({ ...baseUser, fullName: ' ', nickName: 'Ali' })).toBe('Ali');
    expect(authorizeDisplayName({ ...baseUser, fullName: '', nickName: '' })).toBe('alice');
  });
});

describe('uniqueScopes', () => {
  it('trims, drops empty entries and keeps the first occurrence order', () => {
    expect(uniqueScopes([' profile ', 'openid', '', 'profile', 'email'])).toEqual([
      'profile',
      'openid',
      'email'
    ]);
  });

  it('returns an empty list when no scopes are provided', () => {
    expect(uniqueScopes(undefined)).toEqual([]);
    expect(uniqueScopes(null)).toEqual([]);
  });
});

describe('scopeTranslationKey', () => {
  it('maps standard OIDC scopes to translation keys', () => {
    expect(scopeTranslationKey('openid')).toBe('pages.authorize.scope.openid');
    expect(scopeTranslationKey('profile')).toBe('pages.authorize.scope.profile');
    expect(scopeTranslationKey('email')).toBe('pages.authorize.scope.email');
    expect(scopeTranslationKey('phone')).toBe('pages.authorize.scope.phone');
    expect(scopeTranslationKey('address')).toBe('pages.authorize.scope.address');
    expect(scopeTranslationKey('offline_access')).toBe('pages.authorize.scope.offline_access');
  });

  it('returns undefined for custom scopes', () => {
    expect(scopeTranslationKey('custom_scope')).toBeUndefined();
  });
});

describe('buildAuthorizeLoginRedirect', () => {
  it('encodes the authorize path in the login redirect query', () => {
    expect(buildAuthorizeLoginRedirect('abc')).toBe(
      '/login?redirect=%2Fauthorize%3Ftoken%3Dabc'
    );
  });
});

describe('readAuthorizeFailure', () => {
  it('extracts the status and envelope message from an axios failure', () => {
    expect(
      readAuthorizeFailure({
        response: { status: 400, data: { success: false, message: '链接已过期' } }
      })
    ).toEqual({ status: 400, message: '链接已过期' });
  });

  it('returns an empty failure for unknown errors', () => {
    expect(readAuthorizeFailure(new Error('network'))).toEqual({});
    expect(readAuthorizeFailure({ response: { status: 401, data: null } })).toEqual({
      status: 401,
      message: undefined
    });
  });
});

describe('submitProtocolForm', () => {
  it('submits a hidden form with literal input values and removes it afterwards', () => {
    let captured:
      | {
          method: string;
          action: string | null;
          enctype: string | null;
          fields: Array<{ name: string; value: string }>;
        }
      | undefined;
    const submitSpy = vi
      .spyOn(HTMLFormElement.prototype, 'submit')
      .mockImplementation(function capture(this: HTMLFormElement) {
        captured = {
          method: this.method,
          action: this.getAttribute('action'),
          enctype: this.getAttribute('enctype'),
          fields: Array.from(this.querySelectorAll('input')).map((input) => ({
            name: input.name,
            value: input.value
          }))
        };
      });

    submitProtocolForm({
      action: 'https://app.example/callback',
      method: 'POST',
      fields: [
        { name: '_csrf', value: 'token&value' },
        { name: 'code', value: '<script>' }
      ]
    });

    expect(submitSpy).toHaveBeenCalledTimes(1);
    expect(captured?.method.toLowerCase()).toBe('post');
    expect(captured?.action).toBe('https://app.example/callback');
    expect(captured?.enctype).toBe('application/x-www-form-urlencoded');
    expect(captured?.fields).toEqual([
      { name: '_csrf', value: 'token&value' },
      { name: 'code', value: '<script>' }
    ]);
    expect(document.querySelector('form')).toBeNull();
  });
});
