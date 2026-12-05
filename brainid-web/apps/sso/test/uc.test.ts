import { afterEach, describe, expect, it, vi } from 'vitest';

import { buildUcCallbackUrl, ucOrigin } from '../src/utils/uc';

afterEach(() => {
  vi.unstubAllEnvs();
});

describe('buildUcCallbackUrl', () => {
  it('builds the callback on the configured user center origin', () => {
    vi.stubEnv('VITE_UC_URL', 'https://uc.example.com/');

    expect(buildUcCallbackUrl()).toBe('https://uc.example.com/login/callback');
  });

  it('falls back to the local user center during development', () => {
    vi.stubEnv('VITE_UC_URL', '');

    expect(buildUcCallbackUrl()).toBe('http://localhost:4202/login/callback');
  });

  it('rejects a configured URL without an http origin', () => {
    vi.stubEnv('VITE_UC_URL', 'not-a-url');

    expect(() => buildUcCallbackUrl()).toThrow('VITE_UC_URL is not configured');
  });
});

describe('ucOrigin', () => {
  it('normalizes a configured user center URL to its origin', () => {
    vi.stubEnv('VITE_UC_URL', 'https://uc.example.com/handoff');

    expect(ucOrigin()).toBe('https://uc.example.com');
  });
});
