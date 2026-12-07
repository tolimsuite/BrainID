import { describe, expect, it } from 'vitest';

import { totalPagesFor } from './pagination';

describe('totalPagesFor', () => {
  it('keeps a single page when there are no rows', () => {
    expect(totalPagesFor(0, 20)).toBe(1);
    expect(totalPagesFor(0, 10)).toBe(1);
  });

  it('returns one page when the total matches the page size exactly', () => {
    expect(totalPagesFor(20, 20)).toBe(1);
    expect(totalPagesFor(50, 50)).toBe(1);
  });

  it('returns one page per full chunk when the total is a multiple of the page size', () => {
    expect(totalPagesFor(40, 20)).toBe(2);
    expect(totalPagesFor(100, 50)).toBe(2);
  });

  it('rounds a partial trailing page up', () => {
    expect(totalPagesFor(21, 20)).toBe(2);
    expect(totalPagesFor(41, 20)).toBe(3);
    expect(totalPagesFor(1, 50)).toBe(1);
  });

  it('never returns fewer than one page', () => {
    expect(totalPagesFor(-5, 20)).toBe(1);
    expect(totalPagesFor(3, 100)).toBe(1);
  });
});
