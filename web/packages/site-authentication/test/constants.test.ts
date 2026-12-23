import { describe, expect, it } from 'vitest';

import { apiBasePath } from '@brainid/api-client';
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
    expect(DEFAULT_LOGIN_URL).toBe(`${apiBasePath}/login`);
    expect(DEFAULT_LOGOUT_URL).toBe(`${apiBasePath}/logout`);
    expect(DEFAULT_PUBLIC_SECRET_URL).toBe(`${apiBasePath}/public_secret`);
    expect(DEFAULT_CURRENT_USER_URL).toBe(`${apiBasePath}/session/current_user`);
  });
});
