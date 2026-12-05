import { describe, expect, it } from 'vitest';

import { hasLoginRedirect, resolveCongressAudience, resolveLoginRedirect } from './redirect';

const origin = 'https://sso.example.com';

describe('login redirect', () => {
  it('reports whether a redirect candidate is present', () => {
    expect(hasLoginRedirect('?redirect_uri=https%3A%2F%2Fapp.example.com%2Fcallback')).toBe(true);
    expect(hasLoginRedirect('redirect=/dashboard')).toBe(true);
    expect(hasLoginRedirect('?redirect_uri=%20')).toBe(false);
    expect(hasLoginRedirect('')).toBe(false);
  });

  it('resolves a trusted redirect', () => {
    expect(
      resolveLoginRedirect('?redirect_uri=https%3A%2F%2Fapp.example.com%2Fcallback', origin, [
        'https://app.example.com'
      ])
    ).toEqual({ status: 'ok', target: 'https://app.example.com/callback' });
  });

  it('rejects its own routes', () => {
    expect(resolveLoginRedirect('?redirect_uri=%2Flogin', origin, [])).toEqual({
      status: 'untrusted',
      candidate: '/login'
    });
    expect(resolveLoginRedirect('?redirect_uri=%2Flogout', origin, [])).toEqual({
      status: 'untrusted',
      candidate: '/logout'
    });
    expect(resolveLoginRedirect('?redirect_uri=%2Ferror%3Fcode%3D400', origin, [])).toEqual({
      status: 'untrusted',
      candidate: '/error?code=400'
    });
    expect(
      resolveLoginRedirect('?redirect_uri=%2Fpassport%2Fcallback%2Fwechat', origin, [])
    ).toEqual({ status: 'untrusted', candidate: '/passport/callback/wechat' });
  });

  it('rejects nested self-route redirects', () => {
    expect(
      resolveLoginRedirect('?redirect_uri=%2Flogin%3Fredirect_uri%3D%2Flogin', origin, [])
    ).toEqual({ status: 'untrusted', candidate: '/login?redirect_uri=/login' });
  });

  it('returns missing when no candidate is supplied', () => {
    expect(resolveLoginRedirect('', origin, [])).toEqual({ status: 'missing' });
  });
});

describe('congress audience', () => {
  it('defaults sign-ins without a redirect target to the portal audience', () => {
    expect(resolveCongressAudience('', false)).toBe('PORTAL');
  });

  it('defaults redirect handoffs without an explicit audience to management', () => {
    expect(resolveCongressAudience('?redirect_uri=https%3A%2F%2Fapp.example.com', true)).toBe(
      'MANAGEMENT'
    );
  });

  it('honors an explicit audience', () => {
    expect(resolveCongressAudience('?audience=PORTAL', true)).toBe('PORTAL');
    expect(resolveCongressAudience('?audience=MANAGEMENT', true)).toBe('MANAGEMENT');
  });
});
