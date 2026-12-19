import { describe, expect, it, vi } from 'vitest';

import { randomPassword, randomString } from '../src/random';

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

  it('draws random values from crypto.getRandomValues instead of Math.random', () => {
    const mathRandom = vi.spyOn(Math, 'random');
    const getRandomValues = vi.spyOn(crypto, 'getRandomValues');

    randomString(16);

    expect(getRandomValues).toHaveBeenCalled();
    expect(mathRandom).not.toHaveBeenCalled();
    mathRandom.mockRestore();
    getRandomValues.mockRestore();
  });
});

describe('randomPassword', () => {
  it('creates a 12 character password with lowercase, uppercase, digit and symbol characters', () => {
    const password = randomPassword(12);

    expect(password).toHaveLength(12);
    expect(password).toMatch(/[a-z]/);
    expect(password).toMatch(/[A-Z]/);
    expect(password).toMatch(/[0-9]/);
    expect(password).toMatch(/[^a-zA-Z0-9]/);
  });

  it('produces different passwords across calls', () => {
    expect(randomPassword(12)).not.toBe(randomPassword(12));
  });

  it('draws random values from crypto.getRandomValues instead of Math.random', () => {
    const mathRandom = vi.spyOn(Math, 'random');
    const getRandomValues = vi.spyOn(crypto, 'getRandomValues');

    randomPassword(12);

    expect(getRandomValues).toHaveBeenCalled();
    expect(mathRandom).not.toHaveBeenCalled();
    mathRandom.mockRestore();
    getRandomValues.mockRestore();
  });

  it('rejects lengths that cannot contain every character class', () => {
    expect(() => randomPassword(3)).toThrow(RangeError);
  });
});
