import { describe, expect, it } from 'vitest';

import { uniqueBy } from '../../src/collection/unique-by';

describe('uniqueBy', () => {
  it('keeps the first item for each key', () => {
    const first = { id: 1, name: 'first' };
    const duplicate = { id: 1, name: 'duplicate' };
    const second = { id: 2, name: 'second' };

    expect(uniqueBy([first, duplicate, second], (item) => item.id)).toEqual([first, second]);
  });

  it('returns an empty array for empty input', () => {
    expect(uniqueBy([], (item: string) => item)).toEqual([]);
  });
});
