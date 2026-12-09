import { i18n } from "../../i18n";

export type AuditCategory = "login" | "application" | "security" | "system" | "protocol";

export interface AuditLogFilters {
  keyword: string;
  outcome: "" | "success" | "failure";
  from: string;
  to: string;
}

export const EMPTY_AUDIT_FILTERS: AuditLogFilters = {
  keyword: "",
  outcome: "",
  from: "",
  to: ""
};

export interface RequestLogFilters {
  path: string;
  ip: string;
  status: string;
  from: string;
  to: string;
}

export const EMPTY_REQUEST_FILTERS: RequestLogFilters = {
  path: "",
  ip: "",
  status: "",
  from: "",
  to: ""
};

export interface SyncLogFilters {
  provider: "" | "feishu" | "dingtalk";
  status: "" | "success" | "failure";
  from: string;
  to: string;
}

export const EMPTY_SYNC_FILTERS: SyncLogFilters = {
  provider: "",
  status: "",
  from: "",
  to: ""
};

export const ACCESS_STATUSES = [
  "200", "201", "204", "301", "302", "400", "401", "403", "404", "409", "429", "500", "502", "503"
];

export const EXCEPTION_STATUSES = ["400", "401", "403", "404", "409", "429", "500", "502", "503"];

export function optional(value: string): string | undefined {
  const text = value.trim();
  return text === "" ? undefined : text;
}

export function rangeInvalid(from: string, to: string): boolean {
  return from !== "" && to !== "" && from > to;
}

export function saveCsv(payload: unknown, filename: string) {
  const blob = payload instanceof Blob
    ? payload
    : new Blob([String(payload)], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function formatLogTime(value: string): string {
  return i18n.formatDate(value, {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit"
  });
}

export function detailsSummary(details: Record<string, unknown> | undefined): string {
  if (details === undefined) {
    return "—";
  }
  const parts = Object.entries(details)
    .filter(([key]) => key !== "ip")
    .map(([key, value]) => `${key}=${scalar(value)}`);
  return parts.length === 0 ? "—" : parts.join(" · ");
}

export function detailValue(
  details: Record<string, unknown> | undefined,
  key: string
): string | null {
  const value = details?.[key];
  if (value === undefined || value === null || value === "") {
    return null;
  }
  return scalar(value);
}

function scalar(value: unknown): string {
  if (value === null || value === undefined) {
    return "—";
  }
  if (typeof value === "object") {
    return JSON.stringify(value);
  }
  return String(value);
}

function translated(prefix: string, value: string): string {
  const key = `${prefix}.${value}`;
  return i18n.has(key) ? i18n.t(key) : value;
}

export function eventLabel(eventCode: string): string {
  return translated("console.logs.events", eventCode);
}

export function methodLabel(value: string | null): string {
  return value === null ? "—" : translated("console.logs.methods", value);
}

export function channelLabel(value: string | null): string {
  return value === null ? "—" : translated("console.logs.channels", value);
}

export function reasonLabel(value: string | null): string {
  return value === null ? "—" : translated("console.logs.reasons", value);
}

export function targetTypeLabel(value: string | null | undefined): string {
  return value === null || value === undefined ? "—" : translated("console.logs.targetTypes", value);
}

export function providerLabel(value: string): string {
  return translated("console.logs.channels", value);
}

export function triggerLabel(value: string): string {
  return translated("console.logs.triggers", value);
}

export function statusVariant(status: number): "success" | "secondary" | "destructive" {
  if (status < 400) {
    return "success";
  }
  return status < 500 ? "secondary" : "destructive";
}

export function syncStatusVariant(status: string): "success" | "destructive" {
  return status === "success" ? "success" : "destructive";
}