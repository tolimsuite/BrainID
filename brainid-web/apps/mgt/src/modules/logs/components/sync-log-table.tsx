import type { SyncLogItem } from "@brainid/api-client";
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
import { formatLogTime, providerLabel, syncStatusVariant, triggerLabel } from "../model";

export function SyncLogTable({ items }: Readonly<{ items: SyncLogItem[] }>) {
  return (
    <div className="overflow-x-auto">
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            <TableHead>{i18n.t("console.logs.common.time")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.provider")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.trigger")}</TableHead>
            <TableHead>{i18n.t("console.logs.common.status")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.scanned")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.provisioned")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.skipped")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.failed")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.duration")}</TableHead>
            <TableHead>{i18n.t("console.logs.sync.message")}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell className="py-10 text-center text-muted-foreground" colSpan={10}>
                {i18n.t("console.logs.common.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((item) => (
              <TableRow key={item.id}>
                <TableCell className="whitespace-nowrap text-muted-foreground">
                  {formatLogTime(item.occurredAt)}
                </TableCell>
                <TableCell className="font-medium">{providerLabel(item.provider)}</TableCell>
                <TableCell>{triggerLabel(item.triggerType)}</TableCell>
                <TableCell>
                  <Badge variant={syncStatusVariant(item.status)}>
                    {item.status === "success"
                      ? i18n.t("console.logs.common.success")
                      : i18n.t("console.logs.common.failure")}
                  </Badge>
                </TableCell>
                <TableCell className="tabular-nums">{item.scanned}</TableCell>
                <TableCell className="tabular-nums">{item.provisioned}</TableCell>
                <TableCell className="tabular-nums">{item.skipped}</TableCell>
                <TableCell className="tabular-nums">{item.failed}</TableCell>
                <TableCell className="tabular-nums text-muted-foreground">
                  {i18n.formatNumber(Number(item.durationMs))} ms
                </TableCell>
                <TableCell
                  className="max-w-80 truncate text-muted-foreground"
                  title={item.message ?? undefined}
                >
                  {item.message ?? "—"}
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </div>
  );
}