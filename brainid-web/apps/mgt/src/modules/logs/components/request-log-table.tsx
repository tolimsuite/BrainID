import type { ApiRequestLogItem } from "@brainid/api-client";
import {
  Badge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from "@brainid/share-ui";

import { i18n } from "../../../i18n";
import { shortPath } from "../../../lib/format";
import { formatLogTime, statusVariant } from "../model";
import type { RequestLogMode } from "../hooks/use-request-logs";

function region(item: ApiRequestLogItem): string {
  const parts = [item.country, item.province, item.city].filter(
    (part) => part !== null && part !== undefined && part !== ""
  );
  return parts.length === 0 ? "—" : parts.join(" ");
}

function account(item: ApiRequestLogItem): string {
  return item.adminId ?? item.userId ?? "—";
}

export function RequestLogTable({
  items,
  mode
}: Readonly<{ items: ApiRequestLogItem[]; mode: RequestLogMode }>) {
  return (
    <div className="overflow-x-auto">
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            <TableHead>{i18n.t("console.logs.common.time")}</TableHead>
            <TableHead>{i18n.t("console.logs.access.method")}</TableHead>
            <TableHead>{i18n.t("console.logs.access.path")}</TableHead>
            <TableHead>{i18n.t("console.logs.common.status")}</TableHead>
            <TableHead>{i18n.t("console.logs.access.duration")}</TableHead>
            <TableHead>{i18n.t("console.logs.common.ip")}</TableHead>
            {mode === "access" ? (
              <>
                <TableHead>{i18n.t("console.logs.access.region")}</TableHead>
                <TableHead>{i18n.t("console.logs.access.user")}</TableHead>
              </>
            ) : (
              <TableHead>{i18n.t("console.logs.exception.response")}</TableHead>
            )}
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell
                className="py-10 text-center text-muted-foreground"
                colSpan={mode === "access" ? 8 : 7}
              >
                {i18n.t("console.logs.common.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((item) => (
              <TableRow key={item.id}>
                <TableCell className="whitespace-nowrap text-muted-foreground">
                  {formatLogTime(item.occurredAt)}
                </TableCell>
                <TableCell>
                  <Badge variant="secondary">{item.method}</Badge>
                </TableCell>
                <TableCell className="max-w-80 truncate font-mono text-xs" title={item.path}>
                  {shortPath(item.path)}
                </TableCell>
                <TableCell>
                  <Badge variant={statusVariant(item.status)}>{item.status}</Badge>
                </TableCell>
                <TableCell className="tabular-nums text-muted-foreground">
                  {i18n.formatNumber(Number(item.durationMs))} ms
                </TableCell>
                <TableCell className="tabular-nums">{item.clientIp ?? "—"}</TableCell>
                {mode === "access" ? (
                  <>
                    <TableCell className="max-w-48 truncate text-muted-foreground" title={region(item)}>
                      {region(item)}
                    </TableCell>
                    <TableCell>{account(item)}</TableCell>
                  </>
                ) : (
                  <TableCell
                    className="max-w-96 truncate font-mono text-xs text-muted-foreground"
                    title={item.responseBody ?? undefined}
                  >
                    {item.responseBody ?? "—"}
                  </TableCell>
                )}
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </div>
  );
}