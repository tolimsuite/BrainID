import { describe, expect, it } from 'vitest';

import { groupBy } from '../../src/collection/group-by';

describe('groupBy', () => {
  it('groups items by the selected key', () => {
    const first = { type: 'a', id: 1 };
    const second = { type: 'b', id: 2 };
    const third = { type: 'a', id: 3 };

    const result = groupBy([first, second, third], (item) => item.type);

    expect(result).toEqual({ a: [first, third], b: [second] });
  });

  it('returns an empty record for empty input', () => {
    expect(groupBy([], (item: string) => item)).toEqual({});
  });
});
