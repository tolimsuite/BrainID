import { i18n } from "../../../i18n";

export function toNumber(value?: string | null): number {
  return value ? Number(value) : 0;
}

export function formatBytes(bytes: number, digits = 1): string {
  const units = ["B", "KB", "MB", "GB", "TB"];
  let value = Math.max(bytes, 0);
  let index = 0;
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024;
    index += 1;
  }
  return `${value.toFixed(index === 0 ? 0 : digits)} ${units[index]}`;
}

export function formatRate(bytesPerSecond: number): string {
  return `${formatBytes(bytesPerSecond)}/s`;
}

export function formatRatePair(read: number, write: number): string {
  return `${formatRate(read)} / ${formatRate(write)}`;
}

export function formatPercent(value: number): string {
  return `${value.toFixed(1)}%`;
}

export function formatUptime(seconds: number): string {
  const days = Math.floor(seconds / 86_400);
  const hours = Math.floor((seconds % 86_400) / 3_600);
  const minutes = Math.floor((seconds % 3_600) / 60);
  if (days > 0) {
    return `${days}${i18n.t("console.host.units.days")} ${hours}${i18n.t("console.host.units.hours")}`;
  }
  return `${hours}${i18n.t("console.host.units.hours")} ${minutes}${i18n.t("console.host.units.minutes")}`;
}

export function heapPercent(heapUsed: number, heapMax: number): number {
  return heapMax <= 0 ? 0 : Math.min((heapUsed / heapMax) * 100, 100);
}

export function trendTimeLabels(times: string[], count = 6): string[] {
  if (times.length === 0) {
    return [];
  }
  const limit = Math.min(count, times.length);
  const indices = Array.from({ length: limit }, (_, index) =>
    Math.round((index * (times.length - 1)) / Math.max(limit - 1, 1))
  );
  return [...new Set(indices)].map((index) =>
    i18n.formatDate(times[index], { hour: "2-digit", minute: "2-digit" })
  );
}

export function formatDateTime(value: string): string {
  return i18n.formatDate(value, {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit"
  });
}