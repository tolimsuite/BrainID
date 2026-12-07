import type { ReportPoint } from '@brainid/api-client';
import type { EChartProps } from '@brainid/share-ui';

export type ChartOption = EChartProps['option'];

export function reportData(points: ReportPoint[] | undefined) {
  return (points ?? []).map((point) => ({
    name: point.appname ?? point.reportstring ?? '',
    value: point.reportcount ?? 0
  }));
}
