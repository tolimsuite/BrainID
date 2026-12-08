import type { ApiRequestLogItem } from "@brainid/api-client";

import { i18n } from "../../../i18n";
import { shortPath } from "../../../lib/format";

export type LogSort = "default" | "time" | "duration";

export const LOG_SORTS: readonly LogSort[] = ["default", "time", "duration"];
export const PAGE_SIZES = [20, 50, 100] as const;

export interface LogForm {
  adminId: string;
  from: string;
  ip: string;
  path: string;
  requestId: string;
  status: string;
  to: string;
  token: string;
  userId: string;
}

export const EMPTY_FORM: LogForm = {
  requestId: "",
  ip: "",
  path: "",
  token: "",
  userId: "",
  adminId: "",
  from: "",
  to: "",
  status: ""
};

export function hasFormFilter(form: LogForm): boolean {
  return Object.values(form).some((value) => value.trim() !== "");
}

export function optional(value: string): string | undefined {
  const trimmed = value.trim();
  return trimmed === "" ? undefined : trimmed;
}

export function statusValue(value: string): number | undefined {
  const trimmed = value.trim();
  return trimmed === "" ? undefined : Number(trimmed);
}

const STATUS_LABELS: Record<number, string> = {
  200: "ok",
  201: "created",
  204: "no content",
  400: "bad request",
  401: "unauthorized",
  403: "forbidden",
  404: "not found",
  409: "conflict",
  422: "unprocessable entity",
  500: "internal server error",
  502: "bad gateway",
  503: "service unavailable",
  504: "gateway timeout"
};

export function statusLabel(item: ApiRequestLogItem): string {
  if (item.method.toUpperCase() === "OPTIONS") {
    return i18n.t("console.apiRequestMonitor.status.preflight");
  }
  if (STATUS_LABELS[item.status] !== undefined) {
    return STATUS_LABELS[item.status];
  }
  return item.status >= 200 && item.status < 300 ? "ok" : "error";
}

const METHOD_CLASSES: Record<string, string> = {
  GET: "text-success",
  POST: "text-chart-2",
  PUT: "text-chart-4",
  PATCH: "text-warning",
  DELETE: "text-destructive",
  OPTIONS: "text-warning"
};

export function methodClass(method: string): string {
  return METHOD_CLASSES[method.toUpperCase()] ?? "text-foreground";
}

export function statusCellClass(status: number): string {
  if (status >= 200 && status < 300) {
    return "bg-success/10";
  }
  if (status >= 400) {
    return "bg-destructive/10";
  }
  return "bg-muted/40";
}

export function account(value: string | null | undefined): string {
  return value ?? "0";
}

export function regionText(item: ApiRequestLogItem): string {
  const parts = [
    item.country === "中国" ? null : item.country,
    item.province,
    item.city,
    item.isp
  ].filter((value): value is string => value !== null && value !== undefined && value.trim() !== "");
  return parts.length === 0 ? "—" : parts.join(" ");
}

function formatTime(value: string | number): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return "—";
  }
  return i18n.formatDate(date, {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit"
  });
}

export function startTime(item: ApiRequestLogItem): string {
  return formatTime(item.occurredAt);
}

export function endTime(item: ApiRequestLogItem): string {
  const started = new Date(item.occurredAt).getTime();
  if (Number.isNaN(started)) {
    return "—";
  }
  return formatTime(started + Number(item.durationMs));
}

export function copyText(item: ApiRequestLogItem): string {
  return [
    `${i18n.t("console.apiRequestMonitor.table.requestId")}: ${item.id}`,
    `${i18n.t("console.apiRequestMonitor.table.request")}: ${item.method} ${shortPath(item.path)}`,
    `${i18n.t("console.apiRequestMonitor.table.response")}: ${item.status} - ${statusLabel(item)}`,
    `${i18n.t("console.apiRequestMonitor.table.account")}: userId: ${account(item.userId)}, adminId: ${account(item.adminId)}`,
    `${i18n.t("console.apiRequestMonitor.table.address")}: ${item.clientIp ?? "—"} / ${regionText(item)}`,
    `${i18n.t("console.apiRequestMonitor.table.start")}: ${startTime(item)}`,
    `${i18n.t("console.apiRequestMonitor.table.end")}: ${endTime(item)}`,
    `${i18n.t("console.apiRequestMonitor.detail.requestBody")}: ${item.requestBody ?? "{}"}`,
    `${i18n.t("console.apiRequestMonitor.detail.responseBody")}: ${item.responseBody ?? ""}`
  ].join("\n");
}

export function copyAllText(items: ApiRequestLogItem[]): string {
  return items.map(copyText).join("\n\n");
}

export function filterBody(form: LogForm) {
  return {
    requestId: optional(form.requestId),
    ip: optional(form.ip),
    path: optional(form.path),
    token: optional(form.token),
    userId: optional(form.userId),
    adminId: optional(form.adminId),
    from: optional(form.from),
    to: optional(form.to),
    status: statusValue(form.status)
  };
}

export function queryParams(form: LogForm, sort: LogSort, page: number, size: number) {
  return {
    ...filterBody(form),
    sort,
    page,
    size
  };
}