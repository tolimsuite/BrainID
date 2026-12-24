import { Bar } from '@ant-design/plots';
import { useTranslation } from '@brainid/site-i18n/react';
import { SITE_CHART_PALETTE, useResolvedTheme } from '@brainid/site-ui';
import { Empty, Skeleton, theme } from 'antd';
import type { ReactElement } from 'react';

import { fetchAppVisitRank } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { usePlotAutoFit } from '../use-plot-auto-fit';
import { AnalysisCard } from './analysis-card';
import { TimeRange } from './time-range';

export const AppVisitRank = (): ReactElement => {
  const t = useTranslation();
  const { token } = theme.useToken();
  const resolvedTheme = useResolvedTheme();
  const { containerRef, onReady } = usePlotAutoFit();
  const { loading, data, load } = useAnalysisData(fetchAppVisitRank);

  return (
    <AnalysisCard
      title={t('pages.dashboard.analysis.app_visit_rank.title')}
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <div ref={containerRef} role="img" aria-label={t('pages.dashboard.analysis.app_visit_rank.title')}>
          <Bar
            animate={false}
            height={290}
            data={data}
            xField="count"
            yField="name"
            colorField="name"
            scale={{ color: { range: SITE_CHART_PALETTE[resolvedTheme] } }}
            axis={{
              x: { labelFill: token.colorTextSecondary, gridStroke: token.colorBorderSecondary },
              y: { labelFill: token.colorTextSecondary }
            }}
            theme={{ type: resolvedTheme === 'dark' ? 'classicDark' : 'classic' }}
              onReady={onReady}
          />
        </div>
      )}
    </AnalysisCard>
  );
};

export default AppVisitRank;
