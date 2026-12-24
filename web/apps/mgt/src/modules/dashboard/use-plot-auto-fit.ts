import { useCallback, useEffect, useRef, useState } from 'react';

interface AutoFitPlot {
  changeSize: (width: number, height: number) => void;
}

export function usePlotAutoFit(): {
  containerRef: (node: HTMLDivElement | null) => void;
  onReady: (plot: AutoFitPlot) => void;
} {
  const [container, setContainer] = useState<HTMLDivElement | null>(null);
  const plotRef = useRef<AutoFitPlot | null>(null);
  const sizeRef = useRef('');

  const fit = useCallback((): void => {
    const plot = plotRef.current;
    if (!plot || !container) {
      return;
    }
    const { clientWidth, clientHeight } = container;
    if (clientWidth <= 0 || clientHeight <= 0) {
      return;
    }
    const size = `${clientWidth}x${clientHeight}`;
    if (sizeRef.current === size) {
      return;
    }
    sizeRef.current = size;
    plot.changeSize(clientWidth, clientHeight);
  }, [container]);

  useEffect(() => {
    if (!container) {
      return undefined;
    }
    const observer = new ResizeObserver(fit);
    observer.observe(container);
    fit();
    return () => {
      observer.disconnect();
    };
  }, [container, fit]);

  const onReady = useCallback(
    (plot: AutoFitPlot) => {
      plotRef.current = plot;
      sizeRef.current = '';
      fit();
    },
    [fit]
  );

  return { containerRef: setContainer, onReady };
}
