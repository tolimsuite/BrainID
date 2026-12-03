import { toEChartsColor } from '@brainid/share-ui/lib/css-color';

export type ChartPalette = {
  foreground: string;
  mutedForeground: string;
  border: string;
  card: string;
  fontFamily: string;
  chart: [string, string, string, string, string];
};

type StyleReader = Pick<CSSStyleDeclaration, 'getPropertyValue'>;

function readToken(style: StyleReader, name: string) {
  const value = style.getPropertyValue(name).trim();
  if (!value) {
    throw new Error(`Missing CSS variable ${name}`);
  }
  return toEChartsColor(value);
}

export function readChartPalette(style: StyleReader): ChartPalette {
  return {
    foreground: readToken(style, '--foreground'),
    mutedForeground: readToken(style, '--muted-foreground'),
    border: readToken(style, '--border'),
    card: readToken(style, '--card'),
    fontFamily: style.getPropertyValue('--font-sans').trim() || 'system-ui, sans-serif',
    chart: [
      readToken(style, '--chart-1'),
      readToken(style, '--chart-2'),
      readToken(style, '--chart-3'),
      readToken(style, '--chart-4'),
      readToken(style, '--chart-5')
    ]
  };
}

function axisTheme(palette: ChartPalette) {
  return {
    axisLine: { lineStyle: { color: palette.border } },
    axisTick: { lineStyle: { color: palette.border } },
    axisLabel: { color: palette.mutedForeground },
    splitLine: { lineStyle: { color: palette.border, type: 'dashed' } }
  };
}

export function createEChartsTheme(palette: ChartPalette) {
  return {
    color: palette.chart,
    backgroundColor: 'transparent',
    textStyle: { color: palette.foreground, fontFamily: palette.fontFamily },
    title: { textStyle: { color: palette.foreground, fontFamily: palette.fontFamily } },
    legend: { textStyle: { color: palette.mutedForeground } },
    tooltip: {
      backgroundColor: palette.card,
      borderColor: palette.border,
      textStyle: { color: palette.foreground }
    },
    categoryAxis: axisTheme(palette),
    valueAxis: axisTheme(palette),
    logAxis: axisTheme(palette),
    timeAxis: axisTheme(palette),
    grid: { borderColor: palette.border },
    line: {
      symbolSize: 6,
      lineStyle: { width: 2 },
      emphasis: { lineStyle: { width: 3 } }
    },
    bar: { itemStyle: { borderRadius: [4, 4, 0, 0] } },
    pie: { itemStyle: { borderColor: palette.card, borderWidth: 2 } }
  };
}
