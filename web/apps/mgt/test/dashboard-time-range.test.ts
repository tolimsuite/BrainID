import { afterEach, describe, expect, it, vi } from 'vitest';

import { getTimeDistance } from '../src/modules/dashboard/time-range';

afterEach(() => {
  vi.useRealTimers();
});

describe('getTimeDistance', () => {
  it('returns the trailing seven days for the week range', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 19, 12, 0, 0));

    expect(getTimeDistance('week')).toEqual([
      new Date(2026, 11, 13, 0, 0, 0).toISOString(),
      new Date(2026, 11, 19, 23, 59, 59).toISOString()
    ]);
  });

  it('formats the range as UTC RFC3339 instants', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 19, 12, 0, 0));

    const range = getTimeDistance('today');

    expect(range[0]).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/);
    expect(new Date(range[0]).getHours()).toBe(0);
    expect(new Date(range[1]).getHours()).toBe(23);
    expect(new Date(range[1]).getMinutes()).toBe(59);
  });
});
