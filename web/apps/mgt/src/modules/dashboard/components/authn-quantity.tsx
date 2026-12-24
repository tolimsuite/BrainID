import { Column } from '@ant-design/plots';
import { useTranslation } from '@brainid/site-i18n/react';
import { useResolvedTheme } from '@brainid/site-ui';
import { Empty, Skeleton, theme } from 'antd';
import type { ReactElement } from 'react';

import { fetchAuthnQuantity } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { usePlotAutoFit } from '../use-plot-auto-fit';
import { AnalysisCard } from './analysis-card';
import { TimeRange } from './time-range';

export const AuthnQuantity = (): ReactElement => {
  const t = useTranslation();
  const { token } = theme.useToken();
  const resolvedTheme = useResolvedTheme();
  const { containerRef, onReady } = usePlotAutoFit();
  const { loading, data, load } = useAnalysisData(fetchAuthnQuantity);
  const statusLabels = [t('app.success'), t('app.fail')];
  const chartData = data.map((item) => ({
    ...item,
    status: item.status === 'success' ? statusLabels[0] : item.status === 'fail' ? statusLabels[1] : item.status
  }));

  return (
    <AnalysisCard
      title={t('pages.dashboard.analysis.authn_quantity.title')}
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <div ref={containerRef} role="img" aria-label={t('pages.dashboard.analysis.authn_quantity.title')}>
          <Column
            animate={false}
            height={290}
            data={chartData}
            xField="name"
            yField="count"
            colorField="status"
            group
            scale={{
              color: { domain: statusLabels, range: [token.colorSuccess, token.colorError] }
            }}
            axis={{
              x: { labelFill: token.colorTextSecondary },
              y: { labelFill: token.colorTextSecondary, gridStroke: token.colorBorderSecondary }
            }}
            theme={{ type: resolvedTheme === 'dark' ? 'classicDark' : 'classic' }}
              onReady={onReady}
          />
        </div>
      )}
    </AnalysisCard>
  );
};

export default AuthnQuantity;
