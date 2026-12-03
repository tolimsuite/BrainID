import { describe, expect, it } from 'vitest';

import { toEChartsColor } from '../src/lib/css-color';

describe('toEChartsColor', () => {
  it('converts oklch white and black', () => {
    expect(toEChartsColor('oklch(1 0 0)')).toBe('rgb(255, 255, 255)');
    expect(toEChartsColor('oklch(0 0 0)')).toBe('rgb(0, 0, 0)');
  });

  it('converts oklch alpha to rgba', () => {
    expect(toEChartsColor('oklch(1 0 0 / 10%)')).toBe('rgba(255, 255, 255, 0.1)');
  });

  it('passes through formats ECharts already supports', () => {
    expect(toEChartsColor('#123456')).toBe('#123456');
    expect(toEChartsColor('rgb(1, 2, 3)')).toBe('rgb(1, 2, 3)');
  });

  it('rejects malformed oklch values', () => {
    expect(() => toEChartsColor('oklch(abc)')).toThrow('Unsupported oklch color');
  });
});
