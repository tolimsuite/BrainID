import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { buildUserCenterCallbackUrl } from '../src/utils/uc';

beforeEach(() => {
  vi.stubEnv('VITE_UC_URL', 'https://uc.example.com');
});

afterEach(() => {
  vi.unstubAllEnvs();
});

describe('user center handoff', () => {
  it('builds the user center callback with a congress ticket', () => {
    const callback = new URL(buildUserCenterCallbackUrl('uc-ticket'));

    expect(callback.origin).toBe('https://uc.example.com');
    expect(callback.pathname).toBe('/login/callback');
    expect(callback.searchParams.get('congress')).toBe('uc-ticket');
  });
});
