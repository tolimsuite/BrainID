import type {
  ApiRequestCountryCount,
  ApiRequestDurationBucket,
  ApiRequestPathCount,
  ApiRequestProvinceCount,
  ApiRequestTrendPoint
} from "@brainid/api-client";

import type { BarListEntry } from "../../../components/charts/bar-list";
import { i18n } from "../../../i18n";
import { countryLabel, findCountry } from "./geo/map-data";

export type RequestRange = "today" | "7d" | "30d" | "1y" | "all";
export type MapScope = "china" | "world";

export const REQUEST_RANGES: readonly RequestRange[] = ["today", "7d", "30d", "1y", "all"];
export const MAP_SCOPES: readonly MapScope[] = ["world", "china"];

export interface RankedEntry {
  key: string;
  label: string;
  value: number;
}

const PROVINCE_SUFFIXES = [
  "维吾尔自治区",
  "壮族自治区",
  "回族自治区",
  "特别行政区",
  "自治区",
  "省",
  "市"
];

export function shortProvinceName(name: string): string {
  for (const suffix of PROVINCE_SUFFIXES) {
    if (name.endsWith(suffix)) {
      return name.slice(0, -suffix.length);
    }
  }
  return name;
}

export function provinceEntries(provinces: ApiRequestProvinceCount[]): RankedEntry[] {
  return provinces.map((entry) => ({
    key: entry.province,
    label: shortProvinceName(entry.province),
    value: Number(entry.requests)
  }));
}

export function countryEntries(
  countries: ApiRequestCountryCount[],
  locale: string
): RankedEntry[] {
  return countries.map((entry) => ({
    key: entry.country,
    label: countryLabel(entry.country, locale),
    value: Number(entry.requests)
  }));
}

export function mapValues(entries: RankedEntry[]): Map<string, number> {
  return new Map(entries.map((entry) => [entry.label, entry.value]));
}

export function worldCountryValues(countries: ApiRequestCountryCount[]): Map<string, number> {
  const values = new Map<string, number>();
  for (const entry of countries) {
    const key = findCountry(entry.country)?.name ?? entry.country;
    values.set(key, (values.get(key) ?? 0) + Number(entry.requests));
  }
  return values;
}

export interface MapBucket {
  color: string;
  label: string;
}

const BUCKET_COLORS = ["var(--chart-2)", "var(--chart-3)", "var(--chart-4)", "var(--chart-5)"];
const ZERO_COLOR = "var(--muted)";

export function mapBuckets(max: number): MapBucket[] {
  const safeMax = Math.max(Math.floor(max), 0);
  if (safeMax <= 0) {
    return [{ color: ZERO_COLOR, label: "0" }];
  }
  const step = Math.max(Math.ceil(safeMax / BUCKET_COLORS.length), 1);
  const buckets: MapBucket[] = [{ color: ZERO_COLOR, label: "0" }];
  for (let index = 0; index < BUCKET_COLORS.length; index += 1) {
    const from = index * step + 1;
    const to = Math.min((index + 1) * step, safeMax);
    if (from > safeMax) {
      break;
    }
    buckets.push({
      color: BUCKET_COLORS[index],
      label: `${from}-${to}`
    });
  }
  return buckets;
}

export function bucketColor(value: number, max: number, buckets: MapBucket[]): string {
  if (value <= 0) {
    return buckets[0]?.color ?? ZERO_COLOR;
  }
  const step = Math.max(Math.ceil(Math.max(max, 1) / BUCKET_COLORS.length), 1);
  const index = Math.min(Math.floor((value - 1) / step) + 1, BUCKET_COLORS.length);
  return buckets[index]?.color ?? buckets[buckets.length - 1]?.color ?? ZERO_COLOR;
}

const DURATION_COLORS = [
  "var(--success)",
  "var(--chart-2)",
  "var(--warning)",
  "var(--destructive)"
];

export interface DurationSlice {
  color: string;
  label: string;
  value: number;
}

export function durationSlices(buckets: ApiRequestDurationBucket[]): DurationSlice[] {
  return buckets.map((bucket, index) => ({
    color: DURATION_COLORS[index % DURATION_COLORS.length],
    label: i18n.t(`console.apiRequests.duration.buckets.${bucket.bucket}`),
    value: Number(bucket.requests)
  }));
}

const API_PATH_PREFIX = /^\/apis\/brainid\.tolim\.cn\/[^/]+/;

export function shortPath(path: string): string {
  return path.replace(API_PATH_PREFIX, "") || "/";
}

export function pathEntries(paths: ApiRequestPathCount[]): BarListEntry[] {
  return paths.map((entry) => ({
    key: entry.path,
    label: shortPath(entry.path),
    value: Number(entry.requests)
  }));
}

export function trendSeries(trend: ApiRequestTrendPoint[]): number[] {
  return trend.map((point) => Number(point.requests));
}

export function trendLabels(
  trend: ApiRequestTrendPoint[],
  granularity: string,
  count = 6
): string[] {
  if (trend.length === 0) {
    return [];
  }
  const limit = Math.min(count, trend.length);
  const indices = Array.from({ length: limit }, (_, index) =>
    Math.round((index * (trend.length - 1)) / Math.max(limit - 1, 1))
  );
  return [...new Set(indices)].map((index) =>
    trendLabel(trend[index].time, granularity)
  );
}

export function trendLabel(time: string, granularity: string): string {
  if (granularity === "hour") {
    return time.slice(11, 16) || time;
  }
  if (granularity === "month") {
    return `${time.slice(2, 4)}-${time.slice(5, 7)}`;
  }
  return time.slice(5, 10) || time;
}