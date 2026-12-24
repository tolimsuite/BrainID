import { useTranslation } from '@brainid/site-i18n/react';
import { SITE_CHART_PALETTE, SITE_CHART_RAMP, useResolvedTheme } from '@brainid/site-ui';
import { Empty, Skeleton, theme } from 'antd';
import * as echarts from 'echarts';
import { useEffect, useRef } from 'react';
import type { ReactElement } from 'react';

import { fetchAuthnZone } from '../requests';
import { useAnalysisData } from '../use-analysis-data';
import { AnalysisCard } from './analysis-card';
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
  const { token } = theme.useToken();
  const resolvedTheme = useResolvedTheme();
  const { loading, data, load } = useAnalysisData(fetchAuthnZone);
  const containerRef = useRef<HTMLDivElement | null>(null);
  const chartLabel = t('pages.dashboard.analysis.authn_zone.title');

  useEffect(() => {
    const container = containerRef.current;
    if (!container || loading || data.length === 0) {
      return;
    }
    const chart = echarts.getInstanceByDom(container) ?? echarts.init(container);
    const max = Math.max(...data.map((item) => item.count ?? 0), 1);
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'item',
        formatter: '{b}: {c}',
        backgroundColor: token.colorBgElevated,
        borderColor: token.colorBorder,
        textStyle: { color: token.colorText }
      },
      visualMap: {
        min: 0,
        max,
        left: 'left',
        bottom: 0,
        calculable: true,
        inRange: { color: SITE_CHART_RAMP[resolvedTheme] },
        textStyle: { color: token.colorTextSecondary }
      },
      series: [
        {
          type: 'map',
          map: 'china',
          roam: false,
          label: { show: false },
          itemStyle: {
            areaColor: token.colorFillQuaternary,
            borderColor: token.colorBorder
          },
          emphasis: {
            label: { show: true, color: token.colorText },
            itemStyle: { areaColor: SITE_CHART_PALETTE[resolvedTheme][1] }
          },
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
    const observer = new ResizeObserver(resize);
    observer.observe(container);
    return () => {
      observer.disconnect();
      chart.dispose();
    };
  }, [loading, data, token, resolvedTheme]);

  return (
    <AnalysisCard
      title={chartLabel}
      extra={<TimeRange onChange={(startTime, endTime) => void load(startTime, endTime)} />}
    >
      {loading ? (
        <Skeleton active paragraph={{ rows: 6 }} />
      ) : data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('pages.dashboard.analysis.empty')} />
      ) : (
        <div ref={containerRef} role="img" aria-label={chartLabel} style={{ height: 290 }} />
      )}
    </AnalysisCard>
  );
};

export default AuthnZone;
