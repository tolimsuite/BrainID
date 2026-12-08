import { useState } from "react";

import { MetricTile } from "../../../components/charts/metric-tile";
import { TrendCard } from "../../../components/charts/trend-card";
import { MgtPage } from "../../../components/mgt-page";
import { RefreshInterval } from "../../../components/refresh-interval";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { ApiRequestsError } from "./components/api-requests-error";
import { ApiRequestsSkeleton } from "./components/api-requests-skeleton";
import { DurationPanel } from "./components/duration-panel";
import { RegionRankingPanel } from "./components/region-ranking-panel";
import { RequestMapPanel } from "./components/request-map-panel";
import { TopPathsPanel } from "./components/top-paths-panel";
import { useApiRequests } from "./hooks/use-api-requests";
import {
  countryEntries,
  durationSlices,
  mapBuckets,
  mapValues,
  pathEntries,
  provinceEntries,
  trendLabels,
  trendSeries,
  worldCountryValues
} from "./model";
import type { MapScope, RequestRange } from "./model";

export function ApiRequestsBoardPage() {
  useLocale();
  const [range, setRange] = useState<RequestRange>("all");
  const [scope, setScope] = useState<MapScope>("china");
  const [refreshMillis, setRefreshMillis] = useState(30_000);
  const { data, error, loading, reload } = useApiRequests(range, refreshMillis);

  const provinces = data ? provinceEntries(data.provinces) : [];
  const countries = data ? countryEntries(data.countries, i18n.locale) : [];
  const chinaValues = mapValues(provinces);
  const worldValues = data ? worldCountryValues(data.countries) : new Map<string, number>();
  const scopeValues = scope === "china" ? chinaValues : worldValues;
  const max = Math.max(...Array.from(scopeValues.values()), 0);
  const buckets = mapBuckets(max);
  const slices = data ? durationSlices(data.durationBuckets) : [];
  const paths = data ? pathEntries(data.topPaths) : [];
  const trend = data?.trend ?? [];
  const trendValues = trendSeries(trend);
  const formatCount = (value: string | undefined) => i18n.formatNumber(Number(value ?? 0));

  return (
    <MgtPage
      actions={<RefreshInterval onChange={setRefreshMillis} value={refreshMillis} />}
      title={i18n.t("console.apiRequests.title")}
    >
      {error ? (
        <ApiRequestsError onRetry={reload} />
      ) : loading && data === null ? (
        <ApiRequestsSkeleton />
      ) : data ? (
        <div className="flex flex-col gap-4">
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.today")}
              tone="blue"
              unit={i18n.t("console.apiRequests.units.requests")}
              value={formatCount(data.todayRequests)}
            />
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.month")}
              tone="amber"
              unit={i18n.t("console.apiRequests.units.requests")}
              value={formatCount(data.monthRequests)}
            />
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.total")}
              tone="violet"
              unit={i18n.t("console.apiRequests.units.requests")}
              value={formatCount(data.totalRequests)}
            />
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.totalDuration")}
              tone="cyan"
              unit={i18n.t("console.apiRequests.units.seconds")}
              value={formatCount(data.totalDurationSeconds)}
            />
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.averageDuration")}
              tone="green"
              unit={i18n.t("console.apiRequests.units.millis")}
              value={formatCount(data.averageDurationMillis)}
            />
            <MetricTile
              label={i18n.t("console.apiRequests.metrics.slow")}
              tone="red"
              unit={i18n.t("console.apiRequests.units.count")}
              value={formatCount(data.slowRequests)}
            />
          </div>

          <div className="grid gap-4 xl:grid-cols-12">
            <RegionRankingPanel
              className="xl:col-span-3"
              entries={scope === "china" ? provinces : countries}
              overseas={Number(data.overseas)}
              scope={scope}
              unlocated={Number(data.unlocated)}
            />
            <div className="flex flex-col gap-4 xl:col-span-6">
              <RequestMapPanel
                buckets={buckets}
                chinaValues={chinaValues}
                max={max}
                onRangeChange={setRange}
                onScopeChange={setScope}
                range={range}
                scope={scope}
                worldValues={worldValues}
              />
              <TrendCard
                description={i18n.t(`console.apiRequests.trend.descriptions.${data.granularity}`)}
                emptyMessage={i18n.t("console.apiRequests.trend.empty")}
                labels={trendLabels(trend, data.granularity)}
                max={Math.max(...trendValues, 1)}
                series={[{ color: "var(--chart-4)", values: trendValues }]}
                title={i18n.t("console.apiRequests.trend.title")}
              />
            </div>
            <div className="flex flex-col gap-4 xl:col-span-3">
              <TopPathsPanel entries={paths} />
              <DurationPanel className="flex-1" slices={slices} />
            </div>
          </div>
        </div>
      ) : null}
    </MgtPage>
  );
}