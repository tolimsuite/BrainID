import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { buildSsoLoginUrl, buildSsoLogoutUrl } from '../src/utils/sso';

beforeEach(() => {
  vi.stubGlobal('window', { location: { origin: 'https://portal.example.com' } });
  vi.stubEnv('VITE_SSO_LOGIN_URL', 'https://sso.example.com/login');
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

describe('portal SSO URLs', () => {
  it('requests a portal congress for the portal callback', () => {
    const loginUrl = new URL(buildSsoLoginUrl()!);

    expect(loginUrl.pathname).toBe('/login');
    expect(loginUrl.searchParams.get('redirect_uri')).toBe(
      'https://portal.example.com/login/callback'
    );
    expect(loginUrl.searchParams.get('handoff')).toBe('congress');
    expect(loginUrl.searchParams.get('audience')).toBe('PORTAL');
  });

  it('builds the SSO logout route from the configured login URL', () => {
    expect(buildSsoLogoutUrl()).toBe('https://sso.example.com/logout');
  });
});
