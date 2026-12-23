import { Pie } from '@ant-design/charts';
import type { AuthnHotProviderResult } from '@brainid/api-client';
import { useTranslation } from '@brainid/site-i18n/react';
import { ProCard } from '@ant-design/pro-components';
import { Empty, Skeleton } from 'antd';
import { useCallback, useState } from 'react';
import type { ReactElement } from 'react';

import { fetchAuthnHotProvider } from '../requests';
import { TimeRange } from './time-range';

export const HotAuthnProvider = (): ReactElement => {
  const t = useTranslation();
  const [loading, setLoading] = useState(true);
  const [data, setData] = useState<AuthnHotProviderResult[]>([]);

  const load = useCallback(async (startTime: string, endTime: string): Promise<void> => {
    setLoading(true);
    try {
      setData(await fetchAuthnHotProvider({ startTime, endTime }));
    } catch {
      setData([]);
    } finally {
      setLoading(false);
    }
  }, []);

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
