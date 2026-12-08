import { useState } from "react";

import { GaugeCard } from "../../../components/charts/gauge-card";
import { MetricTile } from "../../../components/charts/metric-tile";
import { TrendCard } from "../../../components/charts/trend-card";
import { MgtPage } from "../../../components/mgt-page";
import { RefreshInterval } from "../../../components/refresh-interval";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import {
  formatBytes,
  formatPercent,
  formatRate,
  formatUptime,
  toNumber,
  trendTimeLabels
} from "../../../lib/format";
import { CommandsPanel } from "./components/commands-panel";
import { RedisError } from "./components/redis-error";
import { RedisSkeleton } from "./components/redis-skeleton";
import { useRedisMonitor } from "./hooks/use-redis-monitor";

export function RedisBoardPage() {
  useLocale();
  const [refreshMillis, setRefreshMillis] = useState(30_000);
  const { data, error, loading, reload } = useRedisMonitor(refreshMillis);

  const labels = data ? trendTimeLabels(data.trend.map((point) => point.time)) : [];
  const qpsValues = data?.trend.map((point) => point.qps) ?? [];
  const lookupValues = data?.trend.map((point) => Number(point.lookups)) ?? [];
  const netInValues = data?.trend.map((point) => point.netInBytesPerSecond) ?? [];
  const netOutValues = data?.trend.map((point) => point.netOutBytesPerSecond) ?? [];

  const maxMemory = data ? Number(data.maxMemory) : 0;
  const systemTotalMemory = data ? Number(data.systemTotalMemory) : 0;
  const usedMemory = data ? Number(data.usedMemory) : 0;
  const memoryPercent =
    maxMemory > 0
      ? (usedMemory / maxMemory) * 100
      : systemTotalMemory > 0
        ? (usedMemory / systemTotalMemory) * 100
        : 0;
  const fragmentation = data?.fragmentationRatio ?? 0;
  const connectedClients = data?.connectedClients ?? 0;
  const maxClients = data?.maxClients ?? 0;
  const hitRate = data?.hitRate ?? 0;
  const lookups = data ? Number(data.hits) + Number(data.misses) : 0;

  return (
    <MgtPage
      actions={<RefreshInterval onChange={setRefreshMillis} value={refreshMillis} />}
      title={i18n.t("console.redis.title")}
    >
      {error ? (
        <RedisError onRetry={reload} />
      ) : loading && data === null ? (
        <RedisSkeleton />
      ) : data ? (
        <div className="flex flex-col gap-4">
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
            <MetricTile
              label={i18n.t("console.redis.metrics.uptime")}
              value={formatUptime(toNumber(data.uptimeSeconds))}
            />
            <MetricTile
              label={i18n.t("console.redis.metrics.keys")}
              value={i18n.formatNumber(toNumber(data.keys))}
            />
            <MetricTile
              label={i18n.t("console.redis.metrics.hits")}
              value={i18n.formatNumber(toNumber(data.hits))}
            />
            <MetricTile
              label={i18n.t("console.redis.metrics.peakMemory")}
              value={formatBytes(toNumber(data.peakMemory))}
            />
            <MetricTile
              label={i18n.t("console.redis.metrics.datasetPercent")}
              value={formatPercent(data.datasetPercent)}
            />
            <MetricTile
              label={i18n.t("console.redis.metrics.totalConnections")}
              value={i18n.formatNumber(toNumber(data.totalConnections))}
            />
          </div>

          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            <GaugeCard
              caption={
                maxMemory > 0
                  ? i18n.t("console.redis.memory.captionLimited", {
                      used: formatBytes(usedMemory),
                      max: formatBytes(maxMemory)
                    })
                  : i18n.t("console.redis.memory.caption", {
                      total: formatBytes(systemTotalMemory)
                    })
              }
              displayValue={formatBytes(usedMemory)}
              percent={memoryPercent}
              title={
                maxMemory > 0
                  ? i18n.t("console.redis.memory.title")
                  : i18n.t("console.redis.memory.unlimited")
              }
            />
            <GaugeCard
              caption={i18n.t("console.redis.frag.caption", {
                used: formatBytes(usedMemory),
                peak: formatBytes(toNumber(data.peakMemory)),
                rss: formatBytes(toNumber(data.rssMemory))
              })}
              displayValue={fragmentation.toFixed(2)}
              percent={Math.min((fragmentation / 10) * 100, 100)}
              title={i18n.t("console.redis.frag.title")}
            />
            <CommandsPanel
              className="md:col-span-2 lg:row-span-2"
              commands={data.commands}
              totalCommands={toNumber(data.totalCommands)}
            />
            <GaugeCard
              caption={i18n.t("console.redis.hitRate.caption", {
                lookups: i18n.formatNumber(lookups),
                hits: i18n.formatNumber(toNumber(data.hits))
              })}
              displayValue={formatPercent(hitRate)}
              percent={hitRate}
              title={i18n.t("console.redis.hitRate.title")}
            />
            <GaugeCard
              caption={i18n.t("console.redis.connections.caption", {
                max: i18n.formatNumber(maxClients)
              })}
              displayValue={String(connectedClients)}
              percent={maxClients > 0 ? Math.min((connectedClients / maxClients) * 100, 100) : 0}
              title={i18n.t("console.redis.connections.title")}
            />
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <TrendCard
              description={i18n.t("console.redis.trends.hours")}
              emptyMessage={i18n.t("console.redis.trends.empty")}
              labels={labels}
              max={Math.max(...qpsValues, 1)}
              series={[{ color: "var(--chart-2)", values: qpsValues }]}
              title={i18n.t("console.redis.trends.qps")}
            />
            <TrendCard
              description={i18n.t("console.redis.trends.hours")}
              emptyMessage={i18n.t("console.redis.trends.empty")}
              labels={labels}
              max={Math.max(...lookupValues, 1)}
              series={[{ color: "var(--chart-3)", values: lookupValues }]}
              title={i18n.t("console.redis.trends.lookups")}
            />
            <TrendCard
              action={
                <div className="flex items-center gap-3 text-xs text-muted-foreground">
                  <span className="flex items-center gap-1.5">
                    <span aria-hidden="true" className="size-2 rounded-full bg-chart-2" />
                    {i18n.t("console.redis.trends.inbound")}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <span aria-hidden="true" className="size-2 rounded-full bg-chart-3" />
                    {i18n.t("console.redis.trends.outbound")}
                  </span>
                </div>
              }
              description={i18n.t("console.redis.trends.hours")}
              emptyMessage={i18n.t("console.redis.trends.empty")}
              formatY={(value) => formatRate(value)}
              labels={labels}
              max={Math.max(...netInValues, ...netOutValues, 1)}
              series={[
                { color: "var(--chart-2)", values: netInValues },
                { color: "var(--chart-3)", values: netOutValues }
              ]}
              title={i18n.t("console.redis.trends.network")}
            />
          </div>
        </div>
      ) : null}
    </MgtPage>
  );
}