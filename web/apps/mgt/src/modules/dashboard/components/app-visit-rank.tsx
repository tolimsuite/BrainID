import { Bar } from '@ant-design/charts';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard } from '@ant-design/pro-components';
import { Empty, Skeleton } from 'antd';
import type { ReactElement } from 'react';

import { fetchAppVisitRank } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { TimeRange } from './time-range';

export const AppVisitRank = (): ReactElement => {
  const t = useTranslation();
  const { loading, data, load } = useAnalysisData(fetchAppVisitRank);

  return (
    <ProCard
      title={t('pages.dashboard.analysis.app_visit_rank.title')}
      headerBordered
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <Bar height={290} data={data} xField="count" yField="name" />
      )}
    </ProCard>
  );
};

export default AppVisitRank;
