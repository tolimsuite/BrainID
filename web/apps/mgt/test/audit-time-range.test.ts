import dayjs from 'dayjs';
import { describe, expect, it } from 'vitest';

import { toEventTimeRange } from '../src/modules/audit/time-range';

describe('toEventTimeRange', () => {
  it('converts the selected instants to UTC RFC3339', () => {
    const start = dayjs(new Date(2026, 11, 9, 0, 0, 0));
    const end = dayjs(new Date(2026, 11, 9, 23, 59, 59));

    expect(toEventTimeRange([start, end])).toEqual([
      start.toISOString(),
      end.toISOString()
    ]);
    expect(toEventTimeRange([start, end])?.[0]).toMatch(
      /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/
    );
  });

  it('ignores an incomplete range', () => {
    expect(toEventTimeRange(undefined)).toBeUndefined();
    expect(toEventTimeRange([dayjs()])).toBeUndefined();
  });
});
