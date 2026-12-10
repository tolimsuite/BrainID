import { describe, expect, it } from 'vitest';

import {
  DEFAULT_CURRENT_USER_URL,
  DEFAULT_LOGIN_URL,
  DEFAULT_LOGOUT_URL,
  DEFAULT_PUBLIC_SECRET_URL,
  isLoginPath,
  isResetPasswordPath,
  isSessionExpiredPath
} from '../src/constants';

describe('route predicates', () => {
  it('matches the login path exactly', () => {
    expect(isLoginPath('/login')).toBe(true);
    expect(isLoginPath('/login/reset')).toBe(false);
  });

  it('matches the session expired path exactly', () => {
    expect(isSessionExpiredPath('/session-expired')).toBe(true);
    expect(isSessionExpiredPath('/session')).toBe(false);
  });

  it('matches the reset password path exactly', () => {
    expect(isResetPasswordPath('/user/reset-password')).toBe(true);
    expect(isResetPasswordPath('/user/reset-password/done')).toBe(false);
  });
});

describe('default endpoint URLs', () => {
  it('derives the auth endpoints from the versioned api path', () => {
    expect(DEFAULT_LOGIN_URL).toBe('/apis/brainid.tolim.cn/0.1.0-alpha.1/login');
    expect(DEFAULT_LOGOUT_URL).toBe('/apis/brainid.tolim.cn/0.1.0-alpha.1/logout');
    expect(DEFAULT_PUBLIC_SECRET_URL).toBe('/apis/brainid.tolim.cn/0.1.0-alpha.1/public_secret');
    expect(DEFAULT_CURRENT_USER_URL).toBe(
      '/apis/brainid.tolim.cn/0.1.0-alpha.1/session/current_user'
    );
  });
});
