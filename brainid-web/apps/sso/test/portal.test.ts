import { afterEach, describe, expect, it, vi } from 'vitest';

import { buildPortalCallbackUrl, portalOrigin } from '../src/utils/portal';

afterEach(() => {
  vi.unstubAllEnvs();
});

describe('buildPortalCallbackUrl', () => {
  it('builds the callback on the configured portal origin', () => {
    vi.stubEnv('VITE_PORTAL_URL', 'https://portal.example.com/');

    expect(buildPortalCallbackUrl()).toBe('https://portal.example.com/login/callback');
  });

  it('falls back to the local portal during development', () => {
    vi.stubEnv('VITE_PORTAL_URL', '');

    expect(buildPortalCallbackUrl()).toBe('http://localhost:4202/login/callback');
  });

  it('rejects a configured URL without an http origin', () => {
    vi.stubEnv('VITE_PORTAL_URL', 'not-a-url');

    expect(() => buildPortalCallbackUrl()).toThrow('VITE_PORTAL_URL is not configured');
  });
});

describe('portalOrigin', () => {
  it('normalizes a configured portal URL to its origin', () => {
    vi.stubEnv('VITE_PORTAL_URL', 'https://portal.example.com/handoff');

    expect(portalOrigin()).toBe('https://portal.example.com');
  });
});
