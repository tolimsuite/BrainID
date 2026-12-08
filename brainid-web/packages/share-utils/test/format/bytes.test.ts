import { describe, expect, it } from 'vitest';

import { formatBytes } from '../../src/format/bytes';

describe('formatBytes', () => {
  it('formats byte values with binary units', () => {
    expect(formatBytes(0)).toBe('0 B');
    expect(formatBytes(1023)).toBe('1023 B');
    expect(formatBytes(1024)).toBe('1.0 KB');
    expect(formatBytes(1536)).toBe('1.5 KB');
    expect(formatBytes(1024 * 1024)).toBe('1.0 MB');
  });

  it('rejects invalid input', () => {
    expect(() => formatBytes(-1)).toThrowError(RangeError);
    expect(() => formatBytes(Number.NaN)).toThrowError(RangeError);
  });
});
