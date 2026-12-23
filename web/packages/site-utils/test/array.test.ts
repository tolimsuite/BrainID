import { describe, expect, it } from 'vitest';

import { removeDuplicate } from '../src/array';

describe('removeDuplicate', () => {
  it('removes duplicates while preserving order', () => {
    expect(removeDuplicate(['b', 'a', 'b', 'c', 'a'])).toEqual(['b', 'a', 'c']);
  });

  it('returns an empty array for empty input', () => {
    expect(removeDuplicate([])).toEqual([]);
  });
});
