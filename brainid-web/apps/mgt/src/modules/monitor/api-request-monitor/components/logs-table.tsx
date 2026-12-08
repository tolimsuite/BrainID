import type { ApiRequestLogItem } from "@brainid/api-client";
import { cn } from "@brainid/share-ui";

import { i18n } from "../../../../i18n";
import { shortPath } from "../../../../lib/format";
import {
  account,
  endTime,
  methodClass,
  regionText,
  startTime,
  statusCellClass,
  statusLabel
} from "../model";

interface LogsTableProps {
  items: ApiRequestLogItem[];
  onCopy: (item: ApiRequestLogItem) => void;
  onDelete: (item: ApiRequestLogItem) => void;
  onDetail: (item: ApiRequestLogItem) => void;
  onToggle: (id: string) => void;
  onToggleAll: () => void;
  selected: Set<string>;
}

export function LogsTable({
  items,
  onCopy,
  onDelete,
  onDetail,
  onToggle,
  onToggleAll,
  selected
}: Readonly<LogsTableProps>) {
  const allSelected = items.length > 0 && items.every((item) => selected.has(item.id));

  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[1180px] border-collapse text-sm">
        <caption className="sr-only">{i18n.t("console.apiRequestMonitor.table.caption")}</caption>
        <thead className="bg-muted/50 text-left text-xs text-muted-foreground">
          <tr>
            <th className="w-10 px-3 py-3">
              <input
                aria-label={i18n.t("console.apiRequestMonitor.table.selectAll")}
                checked={allSelected}
                name="selectAll"
                className="size-4 accent-primary"
                type="checkbox"
                onChange={onToggleAll}
              />
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.requestId")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.request")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.response")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.account")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.address")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.time")}
            </th>
            <th className="px-3 py-3 font-medium">
              {i18n.t("console.apiRequestMonitor.table.actions")}
            </th>
          </tr>
        </thead>
        <tbody>
          {items.length === 0 ? (
            <tr>
              <td className="px-3 py-10 text-center text-sm text-muted-foreground" colSpan={8}>
                {i18n.t("console.apiRequestMonitor.table.empty")}
              </td>
            </tr>
          ) : (
            items.map((item) => (
              <tr className="border-b border-border/60 align-top last:border-0" key={item.id}>
                <td className="px-3 py-3">
                  <input
                    aria-label={`${i18n.t("console.apiRequestMonitor.table.select")} ${item.id}`}
                    checked={selected.has(item.id)}
                    name="request"
                    className="size-4 accent-primary"
                    type="checkbox"
                    onChange={() => onToggle(item.id)}
                  />
                </td>
                <td className="px-3 py-3 font-mono text-xs whitespace-nowrap tabular-nums">
                  {item.id}
                </td>
                <td className="max-w-80 px-3 py-3">
                  <p className="text-xs font-medium">
                    <span className={methodClass(item.method)}>{item.method}</span>
                    {": "}
                    <span title={item.path}>{shortPath(item.path)}</span>
                  </p>
                  <p className="mt-1 line-clamp-2 text-[11px] break-all whitespace-pre-wrap text-muted-foreground">
                    {item.requestBody ?? "{}"}
                  </p>
                </td>
                <td className={cn("max-w-72 px-3 py-3", statusCellClass(item.status))}>
                  <p className="text-xs font-medium">
                    {item.status} - {statusLabel(item)}
                  </p>
                  <p className="mt-1 line-clamp-2 text-[11px] break-all whitespace-pre-wrap text-muted-foreground">
                    {item.responseBody ?? ""}
                  </p>
                </td>
                <td className="px-3 py-3 text-xs whitespace-nowrap">
                  <p>
                    userId: <span className="font-medium">{account(item.userId)}</span>
                  </p>
                  <p className="mt-1">
                    adminId: <span className="font-medium">{account(item.adminId)}</span>
                  </p>
                </td>
                <td className="px-3 py-3 text-xs whitespace-nowrap">
                  <p>
                    {i18n.t("console.apiRequestMonitor.table.ip")}
                    {": "}
                    {item.clientIp ?? "—"}
                  </p>
                  <p className="mt-1">
                    {i18n.t("console.apiRequestMonitor.table.region")}
                    {": "}
                    <span className="text-chart-4">{regionText(item)}</span>
                  </p>
                </td>
                <td className="px-3 py-3 text-xs whitespace-nowrap">
                  <p>
                    {i18n.t("console.apiRequestMonitor.table.start")}
                    {": "}
                    {startTime(item)}
                  </p>
                  <p className="mt-1">
                    {i18n.t("console.apiRequestMonitor.table.end")}
                    {": "}
                    {endTime(item)}
                  </p>
                </td>
                <td className="px-3 py-3 text-xs whitespace-nowrap">
                  <div className="flex items-center gap-2">
                    <button
                      className="font-medium text-success transition-colors outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => onDetail(item)}
                    >
                      {i18n.t("console.apiRequestMonitor.actions.detail")}
                    </button>
                    <button
                      className="font-medium text-chart-2 transition-colors outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => onCopy(item)}
                    >
                      {i18n.t("console.apiRequestMonitor.actions.copy")}
                    </button>
                    <button
                      className="font-medium text-destructive transition-colors outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50"
                      type="button"
                      onClick={() => onDelete(item)}
                    >
                      {i18n.t("console.apiRequestMonitor.actions.delete")}
                    </button>
                  </div>
                </td>
              </tr>
            ))
          )}
        </tbody>
      </table>
    </div>
  );
}