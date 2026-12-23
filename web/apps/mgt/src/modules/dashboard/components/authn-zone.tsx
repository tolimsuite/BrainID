import { useTranslation } from '@brainid/site-i18n/react';
import type { AuthnZoneResult } from '@brainid/api-client';
import { ProCard } from '@ant-design/pro-components';
import { Empty, Skeleton } from 'antd';
import * as echarts from 'echarts';
import { useCallback, useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { fetchAuthnZone } from '../requests';
import { TimeRange } from './time-range';
import chinaMap from './authn-zone/china.json';

interface ChinaFeature {
  properties: { code: string; name: string };
}

const nameByCode = Object.fromEntries(
  (chinaMap as unknown as { features: ChinaFeature[] }).features.map((feature) => [
    feature.properties.code,
    feature.properties.name
  ])
) as Record<string, string>;

echarts.registerMap('china', chinaMap as unknown as Parameters<typeof echarts.registerMap>[1]);

export const AuthnZone = (): ReactElement => {
  const t = useTranslation();
  const [loading, setLoading] = useState(true);
  const [data, setData] = useState<AuthnZoneResult[]>([]);
  const containerRef = useRef<HTMLDivElement | null>(null);

  const load = useCallback(async (startTime: string, endTime: string): Promise<void> => {
    setLoading(true);
    try {
      setData(await fetchAuthnZone({ startTime, endTime }));
    } catch {
      setData([]);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const container = containerRef.current;
    if (!container || loading || data.length === 0) {
      return;
    }
    const chart = echarts.getInstanceByDom(container) ?? echarts.init(container);
    const max = Math.max(...data.map((item) => item.count ?? 0), 1);
    chart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c}' },
      visualMap: {
        min: 0,
        max,
        left: 'left',
        bottom: 0,
        calculable: true,
        inRange: { color: ['#e8f3ff', '#5B8FF9', '#1d39c4'] }
      },
      series: [
        {
          type: 'map',
          map: 'china',
          roam: false,
          label: { show: false },
          data: data.map((item) => ({
            name: nameByCode[item.name ?? ''] ?? item.name,
            value: item.count ?? 0
          }))
        }
      ]
    });
    const resize = (): void => {
      chart.resize();
    };
    window.addEventListener('resize', resize);
    return () => {
      window.removeEventListener('resize', resize);
    };
  }, [loading, data]);

  useEffect(
    () => () => {
      const container = containerRef.current;
      if (container) {
        echarts.getInstanceByDom(container)?.dispose();
      }
    },
    []
  );

  return (
    <ProCard
      title={t('pages.dashboard.analysis.authn_zone.title')}
      headerBordered
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <div ref={containerRef} style={{ height: 290 }} />
      )}
    </ProCard>
  );
};

export default AuthnZone;
