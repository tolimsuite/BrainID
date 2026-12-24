import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { usePlotAutoFit } from '../src/modules/dashboard/use-plot-auto-fit';

interface ObservedResize {
  callback: ResizeObserverCallback;
}

let observers: ObservedResize[] = [];
const OriginalResizeObserver = globalThis.ResizeObserver;

beforeEach(() => {
  observers = [];
  globalThis.ResizeObserver = class {
    readonly callback: ResizeObserverCallback;

    constructor(callback: ResizeObserverCallback) {
      this.callback = callback;
      observers.push(this);
    }

    observe(): void {}

    unobserve(): void {}

    disconnect(): void {}
  } as unknown as typeof ResizeObserver;
});

afterEach(() => {
  cleanup();
  globalThis.ResizeObserver = OriginalResizeObserver;
});

function PlotHarness({ plot }: { plot: { changeSize: (width: number, height: number) => void } }) {
  const { containerRef, onReady } = usePlotAutoFit();
  return (
    <div data-testid="chart" ref={containerRef}>
      <button type="button" onClick={() => onReady(plot)}>
        ready
      </button>
    </div>
  );
}

describe('usePlotAutoFit', () => {
  it('keeps the chart canvas at the measured container size after layout changes', () => {
    const plot = { changeSize: vi.fn() };
    render(<PlotHarness plot={plot} />);

    const container = screen.getByTestId('chart');
    Object.defineProperty(container, 'clientWidth', { configurable: true, value: 500 });
    Object.defineProperty(container, 'clientHeight', { configurable: true, value: 290 });
    fireEvent.click(screen.getByRole('button', { name: 'ready' }));
    expect(plot.changeSize).toHaveBeenCalledWith(500, 290);

    Object.defineProperty(container, 'clientWidth', { configurable: true, value: 600 });
    act(() => {
      for (const observer of observers) {
        observer.callback([], observer as unknown as ResizeObserver);
      }
    });

    expect(plot.changeSize).toHaveBeenLastCalledWith(600, 290);
    expect(plot.changeSize).toHaveBeenCalledTimes(2);
  });
});
