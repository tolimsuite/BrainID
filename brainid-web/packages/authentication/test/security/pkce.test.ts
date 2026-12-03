import { describe, expect, it } from 'vitest';

import { createPkcePair, randomUrlSafeString } from '../../src/security/pkce';

describe('pkce', () => {
  it('creates S256 pairs', async () => {
    const pair = await createPkcePair();

    expect(pair.method).toBe('S256');
    expect(pair.verifier).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(pair.challenge).toMatch(/^[A-Za-z0-9_-]{43}$/);
  });

  it('creates url safe random strings', () => {
    const value = randomUrlSafeString(16);

    expect(value).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(value).not.toBe(randomUrlSafeString(16));
  });
});
