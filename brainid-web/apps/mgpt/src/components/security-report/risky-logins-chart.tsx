import { useMemo } from 'react';

import { Card, EChart, type EChartProps } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { SecurityReport } from '../../services/security-dashboard';

type ChartOption = EChartProps['option'];

export function RiskyLoginsChart({ report }: { report: SecurityReport | null }) {
  const { t } = useI18n();

  const option = useMemo<ChartOption>(
    () => ({
      tooltip: { trigger: 'item' },
      legend: { type: 'scroll', bottom: 0 },
      series: [
        {
          type: 'pie',
          radius: ['45%', '70%'],
          center: ['50%', '44%'],
          label: { show: false },
          data: [
            { name: t('securityPanel.riskLow'), value: report?.riskyLogins?.low ?? 0 },
            { name: t('securityPanel.riskMedium'), value: report?.riskyLogins?.medium ?? 0 },
            { name: t('securityPanel.riskHigh'), value: report?.riskyLogins?.high ?? 0 }
          ]
        }
      ]
    }),
    [report, t]
  );

  return (
    <Card className="p-4">
      <p className="mb-2 text-sm font-medium">{t('securityPanel.riskyLoginsTitle')}</p>
      <EChart option={option} ariaLabel={t('securityPanel.riskyLoginsTitle')} className="h-64" />
    </Card>
  );
}
