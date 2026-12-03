import { afterEach, describe, expect, it, vi } from 'vitest';

import { throttle } from '../../src/async/throttle';

describe('throttle', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('invokes immediately and then on the trailing edge', () => {
    vi.useFakeTimers();
    const calls: number[] = [];
    const fn = throttle((value: number) => calls.push(value), 100);

    fn(1);
    expect(calls).toEqual([1]);

    fn(2);
    expect(calls).toEqual([1]);

    vi.advanceTimersByTime(100);
    expect(calls).toEqual([1, 2]);
  });

  it('cancels a pending trailing call', () => {
    vi.useFakeTimers();
    const calls: number[] = [];
    const fn = throttle((value: number) => calls.push(value), 100);

    fn(1);
    fn(2);
    fn.cancel();
    vi.advanceTimersByTime(100);

    expect(calls).toEqual([1]);
  });
});
