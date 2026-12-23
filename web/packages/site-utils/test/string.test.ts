import { describe, expect, it } from 'vitest';

import { isEmptyOrSpaces } from '../src/string';

describe('isEmptyOrSpaces', () => {
  it('treats empty and whitespace-only values as empty', () => {
    expect(isEmptyOrSpaces('')).toBe(true);
    expect(isEmptyOrSpaces('   ')).toBe(true);
    expect(isEmptyOrSpaces('\t\n')).toBe(true);
    expect(isEmptyOrSpaces('')).toBe(true);
  });

  it('treats nullish values as empty', () => {
    expect(isEmptyOrSpaces(null)).toBe(true);
    expect(isEmptyOrSpaces(undefined)).toBe(true);
  });

  it('treats text as not empty', () => {
    expect(isEmptyOrSpaces(' text ')).toBe(false);
  });
});
