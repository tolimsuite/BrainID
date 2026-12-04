import { afterEach, describe, expect, it, vi } from 'vitest';

import { managementConsoleUrl } from '../src/utils/apps';

afterEach(() => {
  vi.unstubAllEnvs();
});

describe('managementConsoleUrl', () => {
  it('uses the configured management console URL', () => {
    vi.stubEnv('VITE_MGPT_URL', 'https://mgpt.example.com');

    expect(managementConsoleUrl()).toBe('https://mgpt.example.com');
  });

  it('falls back to the local console during development', () => {
    vi.stubEnv('VITE_MGPT_URL', '');

    expect(managementConsoleUrl()).toBe('http://localhost:4201');
  });

  it('rejects a missing URL outside development', () => {
    vi.stubEnv('VITE_MGPT_URL', '');
    vi.stubEnv('DEV', false);

    expect(() => managementConsoleUrl()).toThrow('VITE_MGPT_URL is not configured');
  });
});
