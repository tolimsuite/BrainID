import { describe, expect, it } from 'vitest';

import { formatDate, formatNumber } from '../src/format';

describe('format', () => {
  it('formats numbers for a locale', () => {
    expect(formatNumber('en-US', 1234.5, { maximumFractionDigits: 1 })).toBe('1,234.5');
  });

  it('formats dates for a locale', () => {
    const date = new Date('2026-01-02T00:00:00Z');

    expect(formatDate('en-US', date, { timeZone: 'UTC', year: 'numeric' })).toBe('2026');
  });
});
