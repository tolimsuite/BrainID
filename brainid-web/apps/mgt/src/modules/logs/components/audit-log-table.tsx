import type { ReactElement } from "react";
import type { AuditLogItem } from "@brainid/api-client";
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
import {
  channelLabel,
  detailValue,
  detailsSummary,
  eventLabel,
  formatLogTime,
  methodLabel,
  reasonLabel,
  targetTypeLabel
} from "../model";
import type { AuditCategory } from "../model";

const COLUMN_COUNT: Record<AuditCategory, number> = {
  login: 7,
  application: 6,
  security: 6,
  system: 7,
  protocol: 6
};

function OutcomeBadge({ outcome }: Readonly<{ outcome: "SUCCESS" | "FAILURE" }>) {
  return outcome === "SUCCESS" ? (
    <Badge variant="success">{i18n.t("console.logs.common.success")}</Badge>
  ) : (
    <Badge variant="destructive">{i18n.t("console.logs.common.failure")}</Badge>
  );
}

function IpCell({ item }: Readonly<{ item: AuditLogItem }>) {
  return <span className="tabular-nums">{detailValue(item.details, "ip") ?? "—"}</span>;
}

function LoginRow({ item }: Readonly<{ item: AuditLogItem }>) {
  const channel = detailValue(item.details, "channel") ?? detailValue(item.details, "provider");
  return (
    <TableRow>
      <TableCell className="whitespace-nowrap text-muted-foreground">
        {formatLogTime(item.occurredAt)}
      </TableCell>
      <TableCell className="font-medium">{item.targetName ?? item.targetId ?? "—"}</TableCell>
      <TableCell>{methodLabel(detailValue(item.details, "method"))}</TableCell>
      <TableCell>{channelLabel(channel)}</TableCell>
      <TableCell><IpCell item={item} /></TableCell>
      <TableCell><OutcomeBadge outcome={item.outcome} /></TableCell>
      <TableCell className="max-w-64 truncate text-muted-foreground" title={
        detailValue(item.details, "reason") ?? undefined
      }>
        {reasonLabel(detailValue(item.details, "reason"))}
      </TableCell>
    </TableRow>
  );
}

function ApplicationRow({ item }: Readonly<{ item: AuditLogItem }>) {
  return (
    <TableRow>
      <TableCell className="whitespace-nowrap text-muted-foreground">
        {formatLogTime(item.occurredAt)}
      </TableCell>
      <TableCell className="font-medium">{eventLabel(item.eventCode)}</TableCell>
      <TableCell>{item.targetName ?? item.targetId ?? "—"}</TableCell>
      <TableCell><OutcomeBadge outcome={item.outcome} /></TableCell>
      <TableCell><IpCell item={item} /></TableCell>
      <TableCell className="max-w-80 truncate text-muted-foreground" title={detailsSummary(item.details)}>
        {detailsSummary(item.details)}
      </TableCell>
    </TableRow>
  );
}

function SecurityRow({ item }: Readonly<{ item: AuditLogItem }>) {
  const reason = detailValue(item.details, "reason");
  return (
    <TableRow>
      <TableCell className="whitespace-nowrap text-muted-foreground">
        {formatLogTime(item.occurredAt)}
      </TableCell>
      <TableCell className="font-medium">{eventLabel(item.eventCode)}</TableCell>
      <TableCell>
        {item.targetName ?? item.targetId ?? item.actorName ?? item.actorId ?? "—"}
      </TableCell>
      <TableCell><OutcomeBadge outcome={item.outcome} /></TableCell>
      <TableCell className="max-w-72 truncate text-muted-foreground" title={reason ?? detailsSummary(item.details)}>
        {reason === null ? detailsSummary(item.details) : reasonLabel(reason)}
      </TableCell>
      <TableCell><IpCell item={item} /></TableCell>
    </TableRow>
  );
}

function ProtocolRow({ item }: Readonly<{ item: AuditLogItem }>) {
  return (
    <TableRow>
      <TableCell className="whitespace-nowrap text-muted-foreground">
        {formatLogTime(item.occurredAt)}
      </TableCell>
      <TableCell className="font-medium">{item.targetId ?? "—"}</TableCell>
      <TableCell>{eventLabel(item.eventCode)}</TableCell>
      <TableCell><OutcomeBadge outcome={item.outcome} /></TableCell>
      <TableCell className="max-w-80 truncate text-muted-foreground" title={detailsSummary(item.details)}>
        {detailsSummary(item.details)}
      </TableCell>
      <TableCell><IpCell item={item} /></TableCell>
    </TableRow>
  );
}

function SystemRow({ item }: Readonly<{ item: AuditLogItem }>) {
  return (
    <TableRow>
      <TableCell className="whitespace-nowrap text-muted-foreground">
        {formatLogTime(item.occurredAt)}
      </TableCell>
      <TableCell className="font-medium">{eventLabel(item.eventCode)}</TableCell>
      <TableCell>{targetTypeLabel(item.targetType)}</TableCell>
      <TableCell>{item.targetName ?? item.targetId ?? "—"}</TableCell>
      <TableCell><OutcomeBadge outcome={item.outcome} /></TableCell>
      <TableCell className="max-w-80 truncate text-muted-foreground" title={detailsSummary(item.details)}>
        {detailsSummary(item.details)}
      </TableCell>
      <TableCell><IpCell item={item} /></TableCell>
    </TableRow>
  );
}

const ROWS: Record<AuditCategory, (props: { item: AuditLogItem }) => ReactElement> = {
  login: LoginRow,
  application: ApplicationRow,
  security: SecurityRow,
  system: SystemRow,
  protocol: ProtocolRow
};

const HEADERS: Record<AuditCategory, string[]> = {
  login: [
    "console.logs.common.time",
    "console.logs.login.account",
    "console.logs.login.method",
    "console.logs.login.channel",
    "console.logs.common.ip",
    "console.logs.common.result",
    "console.logs.login.reason"
  ],
  application: [
    "console.logs.common.time",
    "console.logs.application.action",
    "console.logs.application.target",
    "console.logs.common.result",
    "console.logs.common.ip",
    "console.logs.common.details"
  ],
  security: [
    "console.logs.common.time",
    "console.logs.security.event",
    "console.logs.common.account",
    "console.logs.common.result",
    "console.logs.security.reason",
    "console.logs.common.ip"
  ],
  system: [
    "console.logs.common.time",
    "console.logs.system.action",
    "console.logs.system.targetType",
    "console.logs.system.target",
    "console.logs.common.result",
    "console.logs.common.details",
    "console.logs.common.ip"
  ],
  protocol: [
    "console.logs.common.time",
    "console.logs.protocol.application",
    "console.logs.protocol.event",
    "console.logs.common.result",
    "console.logs.common.details",
    "console.logs.common.ip"
  ]
};

export function AuditLogTable({
  category,
  items
}: Readonly<{ category: AuditCategory; items: AuditLogItem[] }>) {
  const Row = ROWS[category];
  return (
    <div className="overflow-x-auto">
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            {HEADERS[category].map((header) => (
              <TableHead key={header}>{i18n.t(header)}</TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell className="py-10 text-center text-muted-foreground" colSpan={COLUMN_COUNT[category]}>
                {i18n.t("console.logs.common.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((item) => <Row item={item} key={item.id} />)
          )}
        </TableBody>
      </Table>
    </div>
  );
}