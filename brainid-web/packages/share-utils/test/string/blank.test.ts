import { describe, expect, it } from 'vitest';

import { isBlank } from '../../src/string/blank';

describe('isBlank', () => {
  it('detects null, undefined and whitespace', () => {
    expect(isBlank(null)).toBe(true);
    expect(isBlank(undefined)).toBe(true);
    expect(isBlank('')).toBe(true);
    expect(isBlank('   ')).toBe(true);
  });

  it('accepts non-blank strings', () => {
    expect(isBlank('value')).toBe(false);
    expect(isBlank('  value  ')).toBe(false);
  });
});
