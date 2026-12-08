import type { HostHardwareInfo, HostJvmMetrics } from "@brainid/api-client";

import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { formatBytes, formatDateTime, formatPercent, toNumber } from "../../../../lib/format";

interface HostInfoCardProps {
  className?: string;
  host: HostHardwareInfo;
  jvm: HostJvmMetrics;
}

export function HostInfoCard({ className, host, jvm }: Readonly<HostInfoCardProps>) {
  const label = (key: string) => i18n.t(`console.host.info.${key}`);
  const rows = [
    { label: label("hostname"), value: host.hostname },
    { label: label("os"), value: host.os },
    { label: label("kernel"), value: host.kernel },
    { label: label("arch"), value: host.arch },
    { label: label("cpuModel"), value: host.cpuModel },
    { label: label("logicalCores"), value: String(host.logicalCores) },
    { label: label("physicalCores"), value: String(host.physicalCores) },
    { label: label("physicalMemory"), value: formatBytes(toNumber(host.physicalMemory)) },
    { label: label("usedMemory"), value: formatBytes(toNumber(host.usedMemory)) },
    { label: label("swapTotal"), value: formatBytes(toNumber(host.swapTotal)) },
    { label: label("swapUsed"), value: formatBytes(toNumber(host.swapUsed)) },
    {
      label: label("diskUsed"),
      value: `${formatBytes(toNumber(host.diskUsed))} / ${formatBytes(toNumber(host.diskTotal))}`
    },
    {
      label: label("database"),
      value: i18n.t("console.host.info.databaseValue", {
        active: host.databaseActive,
        idle: host.databaseIdle,
        max: host.databaseMax
      })
    },
    { label: label("javaVersion"), value: jvm.javaVersion },
    { label: label("vmName"), value: jvm.vmName },
    { label: label("jvmStartTime"), value: formatDateTime(jvm.startedAt) },
    { label: label("heapUsed"), value: formatBytes(toNumber(jvm.heapUsed)) },
    { label: label("heapMax"), value: formatBytes(toNumber(jvm.heapMax)) },
    { label: label("nonHeapUsed"), value: formatBytes(toNumber(jvm.nonHeapUsed)) },
    { label: label("metaspace"), value: formatBytes(toNumber(jvm.metaspaceUsed)) },
    { label: label("threads"), value: String(jvm.threads) },
    { label: label("daemonThreads"), value: String(jvm.daemonThreads) },
    { label: label("gcCount"), value: i18n.formatNumber(toNumber(jvm.gcCount)) },
    { label: label("gcTime"), value: `${(toNumber(jvm.gcTimeMillis) / 1000).toFixed(1)} s` },
    { label: label("loadedClasses"), value: i18n.formatNumber(jvm.loadedClasses) },
    {
      label: label("redisMemory"),
      value:
        host.redisMemory == null
          ? label("unknown")
          : formatBytes(toNumber(host.redisMemory))
    },
    {
      label: label("redisHitRate"),
      value: host.redisHitRate == null ? label("unknown") : formatPercent(host.redisHitRate)
    }
  ];

  return (
    <Panel className={className} title={i18n.t("console.host.info.title")}>
      <dl className="grid grid-cols-1 gap-x-8 gap-y-1 md:grid-cols-2">
        {rows.map((row) => (
          <div
            className="flex items-center justify-between gap-3 border-b border-border/60 py-1.5 last:border-0"
            key={row.label}
          >
            <dt className="shrink-0 text-xs text-muted-foreground">{row.label}</dt>
            <dd className="min-w-0 truncate text-right text-xs font-medium" title={row.value}>
              {row.value}
            </dd>
          </div>
        ))}
      </dl>
    </Panel>
  );
}