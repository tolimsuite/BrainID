import type { RedisOverviewResponse } from "@brainid/api-client";
import { Button } from "@brainid/share-ui";

import { Panel } from "../../../../components/charts/panel";
import { i18n } from "../../../../i18n";
import { formatBytes, formatUptime, toNumber } from "../../../../lib/format";

interface RedisPropertiesProps {
  data: RedisOverviewResponse | null;
  onRefresh: () => void;
  refreshing: boolean;
}

export function RedisProperties({ data, onRefresh, refreshing }: Readonly<RedisPropertiesProps>) {
  const label = (key: string) => i18n.t(`console.redisKeys.properties.${key}`);
  const rows = data
    ? [
        { label: label("version"), value: data.version ?? "-" },
        { label: label("role"), value: data.role ?? "-" },
        { label: label("mode"), value: data.mode ?? "-" },
        { label: label("uptime"), value: formatUptime(toNumber(data.uptimeSeconds)) },
        { label: label("keys"), value: i18n.formatNumber(toNumber(data.keys)) },
        { label: label("hits"), value: i18n.formatNumber(toNumber(data.hits)) },
        { label: label("misses"), value: i18n.formatNumber(toNumber(data.misses)) },
        { label: label("expired"), value: i18n.formatNumber(toNumber(data.expiredKeys)) },
        { label: label("usedMemory"), value: formatBytes(toNumber(data.usedMemory)) },
        { label: label("peakMemory"), value: formatBytes(toNumber(data.peakMemory)) },
        {
          label: label("maxMemory"),
          value:
            toNumber(data.maxMemory) > 0
              ? formatBytes(toNumber(data.maxMemory))
              : label("unlimited")
        },
        { label: label("fragmentation"), value: data.fragmentationRatio.toFixed(2) },
        { label: label("policy"), value: data.maxMemoryPolicy ?? "-" },
        { label: label("clients"), value: i18n.formatNumber(data.connectedClients) },
        { label: label("rdb"), value: data.rdbLastSaveStatus ?? "-" },
        {
          label: label("aof"),
          value: i18n.t("console.redisKeys.properties.aofStatus", {
            state: data.aofEnabled
              ? label("aofOn")
              : label("aofOff"),
            status: data.aofLastWriteStatus ?? "ok"
          })
        }
      ]
    : [];

  return (
    <Panel
      action={
        <Button
          disabled={refreshing}
          size="sm"
          type="button"
          variant="outline"
          onClick={onRefresh}
        >
          {label("refresh")}
        </Button>
      }
      title={label("title")}
    >
      {data === null ? (
        <div className="h-24 animate-pulse rounded-lg bg-muted" />
      ) : (
        <dl className="grid grid-cols-1 gap-x-8 gap-y-0 md:grid-cols-2 xl:grid-cols-3">
          {rows.map((row) => (
            <div
              className="flex items-center justify-between gap-3 border-b border-border/60 py-2"
              key={row.label}
            >
              <dt className="shrink-0 text-xs text-muted-foreground">{row.label}</dt>
              <dd className="min-w-0 truncate text-right text-xs font-medium" title={row.value}>
                {row.value}
              </dd>
            </div>
          ))}
        </dl>
      )}
    </Panel>
  );
}