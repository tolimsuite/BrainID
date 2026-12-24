import { Column } from '@ant-design/charts';
import type { AuthnQuantityResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard } from '@ant-design/pro-components';
import { Empty, Skeleton } from 'antd';
import type { ReactElement } from 'react';

import { fetchAuthnQuantity } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { TimeRange } from './time-range';

export const AuthnQuantity = (): ReactElement => {
  const t = useTranslation();
  const { loading, data, load } = useAnalysisData(fetchAuthnQuantity);

  return (
    <ProCard
      title={t('pages.dashboard.analysis.authn_quantity.title')}
      headerBordered
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <Column
          height={290}
          data={data}
          xField="name"
          yField="count"
          colorField="status"
          group
          color={({ status }: AuthnQuantityResult) =>
            status === 'success' ? '#5B8FF9' : '#F4664A'
          }
        />
      )}
    </ProCard>
  );
};

export default AuthnQuantity;
