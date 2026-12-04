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

  it('normalizes space-separated date strings', () => {
    const options: Intl.DateTimeFormatOptions = { dateStyle: 'medium', timeStyle: 'short' };

    expect(formatDate('en-US', '2026-01-02 03:04:05', options)).toBe(
      formatDate('en-US', new Date('2026-01-02T03:04:05'), options)
    );
  });

  it('returns the raw value for unparseable strings', () => {
    expect(formatDate('en-US', 'not-a-date')).toBe('not-a-date');
  });

  it('returns a placeholder for empty values', () => {
    expect(formatDate('en-US', '')).toBe('—');
    expect(formatDate('en-US', undefined)).toBe('—');
    expect(formatDate('en-US', null)).toBe('—');
  });
});
