import { describe, expect, it } from 'vitest';

import { isAuthEndpoint } from '../src/utils/auth-endpoint';

describe('isAuthEndpoint', () => {
  it('matches the authentication endpoints used by the management client', () => {
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/sign/login/signin')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/sign/login/mfa')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/sign/logout')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/sign/auth/token/refresh')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/auth/token/refresh')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/login')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/login/signin')).toBe(true);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/logout')).toBe(true);
    expect(isAuthEndpoint('/login')).toBe(true);
    expect(isAuthEndpoint('/logout')).toBe(true);
    expect(isAuthEndpoint('https://oauth.example.com/login?redirect_uri=%2Fapps')).toBe(true);
  });

  it('keeps business paths that merely contain an auth word eligible for replay', () => {
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/apps/login-url')).toBe(false);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/apps/signature')).toBe(false);
    expect(isAuthEndpoint('/apis/brainid.tolim.cn/v1alpha1/historys/loginHistory/fetch')).toBe(
      false
    );
    expect(isAuthEndpoint('/apps/42/logout-settings')).toBe(false);
  });

  it('ignores empty and malformed URLs', () => {
    expect(isAuthEndpoint(undefined)).toBe(false);
    expect(isAuthEndpoint('')).toBe(false);
    expect(isAuthEndpoint('http://[invalid')).toBe(false);
  });
});
