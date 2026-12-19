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
      '2026-12-13 00:00:00',
      '2026-12-19 23:59:59'
    ]);
  });
});
