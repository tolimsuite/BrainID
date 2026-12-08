import { describe, expect, it } from 'vitest';

import { formatDuration } from '../../src/format/duration';

describe('formatDuration', () => {
  it('formats seconds, minutes and hours', () => {
    expect(formatDuration(0)).toBe('0s');
    expect(formatDuration(1_000)).toBe('1s');
    expect(formatDuration(61_000)).toBe('1m 1s');
    expect(formatDuration(3_661_000)).toBe('1h 1m 1s');
  });

  it('rejects invalid input', () => {
    expect(() => formatDuration(-1)).toThrowError(RangeError);
    expect(() => formatDuration(Number.POSITIVE_INFINITY)).toThrowError(RangeError);
  });
});
