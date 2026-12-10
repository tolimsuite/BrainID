import { describe, expect, it } from 'vitest';

import { formatDate, formatNumber } from '../src/format';

describe('formatNumber', () => {
  it('formats with the locale rules', () => {
    expect(formatNumber('en-US', 1234.5)).toBe('1,234.5');
    expect(formatNumber('de-DE', 1234.5)).toBe('1.234,5');
  });

  it('passes Intl options through', () => {
    expect(formatNumber('en-US', 1234.5, { maximumFractionDigits: 0 })).toBe('1,235');
  });
});

const DATE_OPTIONS: Intl.DateTimeFormatOptions = {
  timeZone: 'UTC',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit'
};

describe('formatDate', () => {
  it('formats ISO timestamps', () => {
    expect(formatDate('en-US', '2024-01-02T00:00:00Z', DATE_OPTIONS)).toBe('01/02/2024');
  });

  it('accepts date-time strings with a space separator', () => {
    const value = new Date(2024, 0, 2, 12, 0, 0);
    const spaced = `${value.getFullYear()}-01-02 12:00:00`;
    expect(formatDate('en-US', spaced, { year: 'numeric', month: '2-digit', day: '2-digit' })).toBe(
      '01/02/2024'
    );
  });

  it('returns a dash for empty values', () => {
    expect(formatDate('en-US', null)).toBe('—');
    expect(formatDate('en-US', undefined)).toBe('—');
    expect(formatDate('en-US', '')).toBe('—');
  });

  it('returns the raw string for unparseable dates', () => {
    expect(formatDate('en-US', 'not-a-date')).toBe('not-a-date');
  });
});
