import { Pie } from '@ant-design/plots';
import { useTranslation } from '@brainid/site-i18n/react';
import { SITE_CHART_PALETTE, useResolvedTheme } from '@brainid/site-ui';
import { Empty, Skeleton, theme } from 'antd';
import type { ReactElement } from 'react';

import { fetchAuthnHotProvider } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { usePlotAutoFit } from '../use-plot-auto-fit';
import { AnalysisCard } from './analysis-card';
import { TimeRange } from './time-range';

export const HotAuthnProvider = (): ReactElement => {
  const t = useTranslation();
  const { token } = theme.useToken();
  const resolvedTheme = useResolvedTheme();
  const { containerRef, onReady } = usePlotAutoFit();
  const { loading, data, load } = useAnalysisData(fetchAuthnHotProvider);

  return (
    <AnalysisCard
      title={t('pages.dashboard.analysis.hot_authn_provider.title')}
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <div ref={containerRef} role="img" aria-label={t('pages.dashboard.analysis.hot_authn_provider.title')}>
          <Pie
            animate={false}
            height={290}
            data={data}
            angleField="count"
            colorField="name"
            radius={1}
            innerRadius={0.62}
            scale={{ color: { range: SITE_CHART_PALETTE[resolvedTheme] } }}
            legend={{
              color: {
                itemLabelFill: token.colorTextSecondary
              }
            }}
            theme={{ type: resolvedTheme === 'dark' ? 'classicDark' : 'classic' }}
              onReady={onReady}
          />
        </div>
      )}
    </AnalysisCard>
  );
};

export default HotAuthnProvider;
