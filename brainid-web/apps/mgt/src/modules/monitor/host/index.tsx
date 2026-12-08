import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { RefreshInterval } from "../../../components/refresh-interval";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { GaugeCard } from "../../../components/charts/gauge-card";
import { HostError } from "./components/host-error";
import { HostInfoCard } from "./components/host-info-card";
import { HostSkeleton } from "./components/host-skeleton";
import { MetricTile } from "../../../components/charts/metric-tile";
import { TrendCard } from "../../../components/charts/trend-card";
import { useHostMonitor } from "./hooks/use-host-monitor";
import {
  formatBytes,
  formatPercent,
  formatRate,
  formatRatePair,
  formatUptime,
  toNumber,
  trendTimeLabels
} from "../../../lib/format";
import { heapPercent } from "./model";

export function HostBoardPage() {
  useLocale();
  const [refreshMillis, setRefreshMillis] = useState(30_000);
  const { data, error, loading, reload } = useHostMonitor(refreshMillis);

  const labels = data ? trendTimeLabels(data.trend.map((point) => point.time)) : [];

  return (
    <MgtPage
      actions={<RefreshInterval onChange={setRefreshMillis} value={refreshMillis} />}
      title={i18n.t("console.host.title")}
    >
      {error ? (
        <HostError onRetry={reload} />
      ) : loading && data === null ? (
        <HostSkeleton />
      ) : data ? (
        <div className="flex flex-col gap-4">
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-6">
            <MetricTile
              label={i18n.t("console.host.metrics.processUptime")}
              value={formatUptime(toNumber(data.processUptimeSeconds))}
            />
            <MetricTile
              label={i18n.t("console.host.metrics.systemProcesses")}
              value={i18n.formatNumber(toNumber(data.systemProcesses))}
            />
            <MetricTile
              label={i18n.t("console.host.metrics.availableMemory")}
              value={formatBytes(toNumber(data.availableMemory))}
            />
            <MetricTile
              label={i18n.t("console.host.metrics.availableDisk")}
              value={formatBytes(toNumber(data.availableDisk))}
            />
            <MetricTile
              label={i18n.t("console.host.metrics.diskReadWrite")}
              value={formatRatePair(
                toNumber(data.diskReadBytesPerSecond),
                toNumber(data.diskWriteBytesPerSecond)
              )}
            />
            <MetricTile
              label={i18n.t("console.host.metrics.networkTraffic")}
              value={formatRatePair(
                toNumber(data.networkInBytesPerSecond),
                toNumber(data.networkOutBytesPerSecond)
              )}
            />
          </div>

          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
            <GaugeCard
              caption={i18n.t("console.host.cpu.summary", {
                user: formatPercent(data.cpu.userPercent),
                system: formatPercent(data.cpu.systemPercent),
                wait: formatPercent(data.cpu.waitPercent),
                process: formatPercent(data.cpu.processPercent)
              })}
              displayValue={formatPercent(data.cpu.totalPercent)}
              percent={data.cpu.totalPercent}
              title={i18n.t("console.host.cpu.title")}
            />
            <GaugeCard
              caption={i18n.t("console.host.memory.used", {
                used: formatBytes(toNumber(data.memory.total) - toNumber(data.memory.available)),
                total: formatBytes(toNumber(data.memory.total))
              })}
              displayValue={formatPercent(data.memory.usedPercent)}
              percent={data.memory.usedPercent}
              title={i18n.t("console.host.memory.title")}
            />
            <HostInfoCard
              className="md:col-span-2 lg:row-span-2"
              host={data.host}
              jvm={data.jvm}
            />
            <GaugeCard
              caption={i18n.t("console.host.disk.used", {
                used: formatBytes(toNumber(data.disk.total) - toNumber(data.disk.usable)),
                total: formatBytes(toNumber(data.disk.total))
              })}
              displayValue={formatPercent(data.disk.usedPercent)}
              percent={data.disk.usedPercent}
              title={i18n.t("console.host.disk.title")}
            />
            <GaugeCard
              caption={i18n.t("console.host.jvmHeap.used", {
                used: formatBytes(toNumber(data.jvm.heapUsed)),
                max: formatBytes(toNumber(data.jvm.heapMax))
              })}
              displayValue={formatPercent(heapPercent(toNumber(data.jvm.heapUsed), toNumber(data.jvm.heapMax)))}
              percent={heapPercent(toNumber(data.jvm.heapUsed), toNumber(data.jvm.heapMax))}
              title={i18n.t("console.host.jvmHeap.title")}
            />
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <TrendCard
              description={i18n.t("console.host.trends.minutes")}
              emptyMessage={i18n.t("console.host.trends.empty")}
              labels={labels}
              max={100}
              series={[
                { color: "var(--chart-2)", values: data.trend.map((point) => point.cpuPercent) }
              ]}
              title={i18n.t("console.host.trends.cpu")}
            />
            <TrendCard
              description={i18n.t("console.host.trends.minutes")}
              emptyMessage={i18n.t("console.host.trends.empty")}
              labels={labels}
              max={100}
              series={[
                {
                  color: "var(--chart-2)",
                  values: data.trend.map((point) => point.memoryPercent)
                }
              ]}
              title={i18n.t("console.host.trends.memory")}
            />
            <TrendCard
              action={
                <div className="flex items-center gap-3 text-xs text-muted-foreground">
                  <span className="flex items-center gap-1.5">
                    <span aria-hidden="true" className="size-2 rounded-full bg-chart-2" />
                    {i18n.t("console.host.trends.inbound")}
                  </span>
                  <span className="flex items-center gap-1.5">
                    <span aria-hidden="true" className="size-2 rounded-full bg-chart-3" />
                    {i18n.t("console.host.trends.outbound")}
                  </span>
                </div>
              }
              description={i18n.t("console.host.trends.minutes")}
              emptyMessage={i18n.t("console.host.trends.empty")}
              formatY={(value) => formatRate(value)}
              labels={labels}
              max={Math.max(...data.trend.map((point) => point.networkInBytesPerSecond), ...data.trend.map((point) => point.networkOutBytesPerSecond), 1)}
              series={[
                {
                  color: "var(--chart-2)",
                  values: data.trend.map((point) => point.networkInBytesPerSecond)
                },
                {
                  color: "var(--chart-3)",
                  values: data.trend.map((point) => point.networkOutBytesPerSecond)
                }
              ]}
              title={i18n.t("console.host.trends.network")}
            />
          </div>
        </div>
      ) : null}
    </MgtPage>
  );
}