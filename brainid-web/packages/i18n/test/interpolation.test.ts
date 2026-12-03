import { describe, expect, it } from 'vitest';

import { interpolate } from '../src/interpolation';

describe('interpolate', () => {
  it('replaces placeholders', () => {
    expect(interpolate('Hello {name}', { name: 'A' })).toBe('Hello A');
    expect(interpolate('{count} items', { count: 0 })).toBe('0 items');
  });

  it('leaves missing or null placeholders', () => {
    expect(interpolate('Hello {name}')).toBe('Hello {name}');
    expect(interpolate('Hello {name}', { name: null })).toBe('Hello {name}');
  });
});
