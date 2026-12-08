import { afterEach, describe, expect, it, vi } from 'vitest';

import { debounce } from '../../src/async/debounce';

describe('debounce', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('invokes only the latest call', () => {
    vi.useFakeTimers();
    const calls: number[] = [];
    const fn = debounce((value: number) => calls.push(value), 100);

    fn(1);
    fn(2);
    fn(3);
    vi.advanceTimersByTime(99);
    expect(calls).toEqual([]);

    vi.advanceTimersByTime(1);
    expect(calls).toEqual([3]);
  });

  it('flushes pending calls', () => {
    vi.useFakeTimers();
    const calls: number[] = [];
    const fn = debounce((value: number) => calls.push(value), 100);

    fn(1);
    fn.flush();

    expect(calls).toEqual([1]);
  });

  it('cancels pending calls', () => {
    vi.useFakeTimers();
    const calls: number[] = [];
    const fn = debounce((value: number) => calls.push(value), 100);

    fn(1);
    fn.cancel();
    vi.advanceTimersByTime(100);

    expect(calls).toEqual([]);
  });
});
