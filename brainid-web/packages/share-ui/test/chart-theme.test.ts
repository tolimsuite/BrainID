import { describe, expect, it } from 'vitest';

import { createEChartsTheme, readChartPalette } from '../src/lib/chart-theme';

function styleReader(
  values: Record<string, string>
): Pick<CSSStyleDeclaration, 'getPropertyValue'> {
  return {
    getPropertyValue: (name) => values[name] ?? ''
  };
}

const values = {
  '--foreground': 'oklch(0 0 0)',
  '--muted-foreground': '#666666',
  '--border': 'oklch(1 0 0 / 10%)',
  '--card': '#ffffff',
  '--font-sans': 'Inter, sans-serif',
  '--chart-1': 'oklch(1 0 0)',
  '--chart-2': 'rgb(1, 2, 3)',
  '--chart-3': '#123456',
  '--chart-4': 'oklch(0 0 0)',
  '--chart-5': 'oklch(1 0 0 / 50%)'
};

describe('readChartPalette', () => {
  it('reads and converts theme tokens for ECharts', () => {
    const palette = readChartPalette(styleReader(values));

    expect(palette.foreground).toBe('rgb(0, 0, 0)');
    expect(palette.mutedForeground).toBe('#666666');
    expect(palette.border).toBe('rgba(255, 255, 255, 0.1)');
    expect(palette.card).toBe('#ffffff');
    expect(palette.fontFamily).toBe('Inter, sans-serif');
    expect(palette.chart).toEqual([
      'rgb(255, 255, 255)',
      'rgb(1, 2, 3)',
      '#123456',
      'rgb(0, 0, 0)',
      'rgba(255, 255, 255, 0.5)'
    ]);
  });

  it('fails when a required token is missing', () => {
    const reader = styleReader({ ...values, '--card': '' });

    expect(() => readChartPalette(reader)).toThrow('Missing CSS variable --card');
  });
});

describe('createEChartsTheme', () => {
  it('maps palette tokens onto the ECharts theme', () => {
    const palette = readChartPalette(styleReader(values));
    const theme = createEChartsTheme(palette);

    expect(theme.color).toEqual(palette.chart);
    expect(theme.backgroundColor).toBe('transparent');
    expect(theme.tooltip.backgroundColor).toBe('#ffffff');
    expect(theme.tooltip.borderColor).toBe('rgba(255, 255, 255, 0.1)');
    expect(theme.categoryAxis.axisLabel.color).toBe('#666666');
    expect(theme.textStyle.fontFamily).toBe('Inter, sans-serif');
  });
});
