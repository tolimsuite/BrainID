import { Pie } from '@ant-design/charts';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard } from '@ant-design/pro-components';
import { Empty, Skeleton } from 'antd';
import type { ReactElement } from 'react';

import { fetchAuthnHotProvider } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { TimeRange } from './time-range';

export const HotAuthnProvider = (): ReactElement => {
  const t = useTranslation();
  const { loading, data, load } = useAnalysisData(fetchAuthnHotProvider);

  return (
    <ProCard
      title={t('pages.dashboard.analysis.hot_authn_provider.title')}
      headerBordered
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <Pie
          height={290}
          data={data}
          angleField="count"
          colorField="name"
          radius={1}
          innerRadius={0.6}
        />
      )}
    </ProCard>
  );
};

export default HotAuthnProvider;
