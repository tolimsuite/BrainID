import { describe, expect, it } from 'vitest';

import { randomString } from '../src/random';

describe('randomString', () => {
  it('returns the requested length', () => {
    expect(randomString(0)).toBe('');
    expect(randomString(1)).toHaveLength(1);
    expect(randomString(32)).toHaveLength(32);
  });

  it('uses lowercase alphanumeric characters', () => {
    expect(randomString(64)).toMatch(/^[0-9a-z]+$/);
  });

  it('produces different values across calls', () => {
    expect(randomString(32)).not.toBe(randomString(32));
  });
});
