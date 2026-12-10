import { describe, expect, it } from 'vitest';

import { getTimeFromDateTime } from '../src/datetime';

describe('getTimeFromDateTime', () => {
  it('extracts the time from a date-time string', () => {
    expect(getTimeFromDateTime('2023-06-05 00:03:00')).toBe('00:03:00');
  });

  it('normalizes single-digit components', () => {
    expect(getTimeFromDateTime('2023-06-05 8:4:5')).toBe('08:04:05');
  });

  it('returns pure time strings unchanged', () => {
    expect(getTimeFromDateTime('02:04:00')).toBe('02:04:00');
  });

  it('returns null when no time is present', () => {
    expect(getTimeFromDateTime('2023-06-05')).toBeNull();
  });
});
