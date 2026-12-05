import { useEffect, useRef } from 'react';
import type { ECharts, EChartsOption } from 'echarts';

import { createEChartsTheme, readChartPalette } from '@brainid/share-ui/lib/chart-theme';
import { cn } from '@brainid/share-ui/lib/utils';

const THEME_NAME = 'brainid';
const REDUCED_MOTION = '(prefers-reduced-motion: reduce)';

export type EChartProps = {
  option: EChartsOption;
  ariaLabel?: string;
  className?: string;
};

export function EChart({ option, ariaLabel, className }: EChartProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<ECharts | null>(null);
  const optionRef = useRef(option);

  optionRef.current = option;

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    let disposed = false;
    let echarts: typeof import('../../lib/echarts').echarts | null = null;
    let resizeObserver: ResizeObserver | null = null;
    let themeObserver: MutationObserver | null = null;
    let dark = document.documentElement.classList.contains('dark');
    const motionQuery = window.matchMedia(REDUCED_MOTION);

    const applyOption = (instance: ECharts) => {
      const current = optionRef.current;
      instance.setOption(motionQuery.matches ? { ...current, animation: false } : current, true);
    };

    const mount = () => {
      if (!echarts || disposed) return;
      resizeObserver?.disconnect();
      chartRef.current?.dispose();
      echarts.registerTheme(
        THEME_NAME,
        createEChartsTheme(readChartPalette(getComputedStyle(document.documentElement)))
      );
      const instance = echarts.init(container, THEME_NAME, { renderer: 'canvas' });
      chartRef.current = instance;
      applyOption(instance);
      resizeObserver = new ResizeObserver(() => instance.resize());
      resizeObserver.observe(container);
    };

    const handleMotionChange = () => {
      if (chartRef.current) applyOption(chartRef.current);
    };

    const handleThemeChange = () => {
      const nextDark = document.documentElement.classList.contains('dark');
      if (nextDark === dark) return;
      dark = nextDark;
      mount();
    };

    motionQuery.addEventListener('change', handleMotionChange);

    void import('../../lib/echarts').then((module) => {
      if (disposed) return;
      echarts = module.echarts;
      mount();
      themeObserver = new MutationObserver(handleThemeChange);
      themeObserver.observe(document.documentElement, {
        attributes: true,
        attributeFilter: ['class']
      });
    });

    return () => {
      disposed = true;
      motionQuery.removeEventListener('change', handleMotionChange);
      resizeObserver?.disconnect();
      themeObserver?.disconnect();
      chartRef.current?.dispose();
      chartRef.current = null;
    };
  }, []);

  useEffect(() => {
    if (!chartRef.current) return;
    const reduced = window.matchMedia(REDUCED_MOTION).matches;
    chartRef.current.setOption(reduced ? { ...option, animation: false } : option, true);
  }, [option]);

  return (
    <div
      ref={containerRef}
      role={ariaLabel ? 'img' : undefined}
      aria-label={ariaLabel}
      className={cn('h-64 w-full', className)}
    />
  );
}
