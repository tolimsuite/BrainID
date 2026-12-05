import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { buildPortalCallbackUrl } from '../src/utils/portal';
import { buildSsoLoginUrl, buildSsoLogoutUrl } from '../src/utils/sso';

beforeEach(() => {
  vi.stubGlobal('window', { location: { origin: 'https://mgpt.example.com' } });
  vi.stubEnv('VITE_SSO_LOGIN_URL', 'https://sso.example.com/login');
  vi.stubEnv('VITE_PORTAL_URL', 'https://portal.example.com');
});

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
});

describe('management console handoffs', () => {
  it('requests a management congress for the console callback', () => {
    const loginUrl = new URL(buildSsoLoginUrl()!);

    expect(loginUrl.searchParams.get('redirect_uri')).toBe(
      'https://mgpt.example.com/login/callback'
    );
    expect(loginUrl.searchParams.get('handoff')).toBe('congress');
    expect(loginUrl.searchParams.get('audience')).toBe('MANAGEMENT');
  });

  it('builds the SSO logout route from the configured login URL', () => {
    expect(buildSsoLogoutUrl()).toBe('https://sso.example.com/logout');
  });

  it('builds the portal callback with a portal congress', () => {
    const callback = new URL(buildPortalCallbackUrl('portal-ticket'));

    expect(callback.origin).toBe('https://portal.example.com');
    expect(callback.pathname).toBe('/login/callback');
    expect(callback.searchParams.get('congress')).toBe('portal-ticket');
  });
});
