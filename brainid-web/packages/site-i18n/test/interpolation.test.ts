import { describe, expect, it } from 'vitest';

import { interpolate } from '../src/interpolation';

describe('interpolate', () => {
  it('replaces named placeholders', () => {
    expect(interpolate('Hello, {name}!', { name: 'Ada' })).toBe('Hello, Ada!');
  });

  it('returns the template unchanged without params', () => {
    expect(interpolate('Hello, {name}!')).toBe('Hello, {name}!');
  });

  it('keeps placeholders for missing or nullish params', () => {
    expect(interpolate('{a}-{b}-{c}', { a: 1, b: null, c: undefined })).toBe('1-{b}-{c}');
  });

  it('stringifies numbers and booleans', () => {
    expect(interpolate('{n} {b}', { n: 3, b: false })).toBe('3 false');
  });

  it('replaces every occurrence of a placeholder', () => {
    expect(interpolate('{x}{x}', { x: 'a' })).toBe('aa');
  });
});
