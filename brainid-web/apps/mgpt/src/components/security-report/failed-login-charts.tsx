import { useMemo } from 'react';

import { Card, EChart, type EChartProps } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { SecurityReport } from '../../services/security-dashboard';

type ChartOption = EChartProps['option'];

export function FailedLoginCharts({ report }: { report: SecurityReport | null }) {
  const { t } = useI18n();

  const failedLoginsOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'axis' },
      grid: { left: 8, right: 16, top: 20, bottom: 8, containLabel: true },
      xAxis: {
        type: 'category',
        data: (report?.failedLoginsByDay ?? []).map((point) => point.date)
      },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          type: 'line',
          smooth: true,
          showSymbol: false,
          areaStyle: { opacity: 0.14 },
          data: (report?.failedLoginsByDay ?? []).map((point) => point.count)
        }
      ]
    }),
    [report]
  );

  const reasonsOption = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'axis' },
      grid: { left: 8, right: 16, top: 16, bottom: 8, containLabel: true },
      xAxis: { type: 'value', minInterval: 1 },
      yAxis: {
        type: 'category',
        data: (report?.failedLoginsByReason ?? []).map((point) => point.reason)
      },
      series: [
        {
          type: 'bar',
          barMaxWidth: 18,
          data: (report?.failedLoginsByReason ?? []).map((point) => point.count)
        }
      ]
    }),
    [report]
  );

  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Card className="p-4">
        <p className="mb-2 text-sm font-medium">{t('securityDashboard.failedLoginsByDay')}</p>
        <EChart
          option={failedLoginsOption}
          ariaLabel={t('securityDashboard.failedLoginsByDay')}
          className="h-64"
        />
      </Card>
      <Card className="p-4">
        <p className="mb-2 text-sm font-medium">{t('securityDashboard.failedLoginsByReason')}</p>
        <EChart
          option={reasonsOption}
          ariaLabel={t('securityDashboard.failedLoginsByReason')}
          className="h-64"
        />
      </Card>
    </div>
  );
}
