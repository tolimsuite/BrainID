import type { ApiRequestLogItem } from "@brainid/api-client";
import { Button } from "@brainid/share-ui";

import { Modal } from "../../../../components/modal";
import { i18n } from "../../../../i18n";
import { shortPath } from "../../../../lib/format";
import {
  account,
  endTime,
  methodClass,
  regionText,
  startTime,
  statusLabel
} from "../model";

interface LogDetailDialogProps {
  item: ApiRequestLogItem;
  onClose: () => void;
  onCopy: (item: ApiRequestLogItem) => void;
}

function Detail({ label, value }: Readonly<{ label: string; value: string }>) {
  return (
    <div>
      <dt className="text-xs text-muted-foreground">{label}</dt>
      <dd className="mt-0.5 text-sm break-all">{value}</dd>
    </div>
  );
}

export function LogDetailDialog({ item, onClose, onCopy }: Readonly<LogDetailDialogProps>) {
  return (
    <Modal className="max-w-3xl" title={i18n.t("console.apiRequestMonitor.detail.title")} onClose={onClose}>
      <dl className="grid gap-3 sm:grid-cols-2">
        <Detail label={i18n.t("console.apiRequestMonitor.table.requestId")} value={item.id} />
        <Detail
          label={i18n.t("console.apiRequestMonitor.table.response")}
          value={`${item.status} - ${statusLabel(item)}`}
        />
        <div>
          <dt className="text-xs text-muted-foreground">
            {i18n.t("console.apiRequestMonitor.table.request")}
          </dt>
          <dd className="mt-0.5 text-sm">
            <span className={methodClass(item.method)}>{item.method}</span>
            {": "}
            {shortPath(item.path)}
          </dd>
        </div>
        <Detail
          label={i18n.t("console.apiRequestMonitor.table.account")}
          value={`userId: ${account(item.userId)} / adminId: ${account(item.adminId)}`}
        />
        <Detail
          label={i18n.t("console.apiRequestMonitor.detail.durationLabel")}
          value={i18n.t("console.apiRequestMonitor.detail.duration", {
            value: i18n.formatNumber(Number(item.durationMs))
          })}
        />
        <Detail
          label={i18n.t("console.apiRequestMonitor.table.address")}
          value={`${item.clientIp ?? "—"} / ${regionText(item)}`}
        />
        <Detail
          label={i18n.t("console.apiRequestMonitor.table.time")}
          value={`${startTime(item)} → ${endTime(item)}`}
        />
      </dl>
      <div className="mt-4 flex flex-col gap-1.5">
        <p className="text-xs font-medium text-muted-foreground">
          {i18n.t("console.apiRequestMonitor.detail.requestBody")}
        </p>
        <pre className="max-h-48 overflow-auto rounded-md border border-border bg-muted/50 p-3 text-xs break-all whitespace-pre-wrap">
          {item.requestBody ?? "{}"}
        </pre>
      </div>
      <div className="mt-4 flex flex-col gap-1.5">
        <p className="text-xs font-medium text-muted-foreground">
          {i18n.t("console.apiRequestMonitor.detail.responseBody")}
        </p>
        <pre className="max-h-48 overflow-auto rounded-md border border-border bg-muted/50 p-3 text-xs break-all whitespace-pre-wrap">
          {item.responseBody ?? ""}
        </pre>
      </div>
      <div className="mt-5 flex items-center justify-end gap-2">
        <Button size="sm" type="button" variant="outline" onClick={() => onCopy(item)}>
          {i18n.t("console.apiRequestMonitor.detail.copy")}
        </Button>
        <Button size="sm" type="button" onClick={onClose}>
          {i18n.t("console.common.close")}
        </Button>
      </div>
    </Modal>
  );
}