import type { TrendPoint } from "@brainid/api-client";

const METHOD_LABEL_KEYS: Record<string, string> = {
  PASSWORD: "console.overview.methods.password",
  EMAIL_CODE: "console.overview.methods.emailCode",
  SMS_CODE: "console.overview.methods.smsCode",
  FEISHU: "console.overview.methods.feishu",
  DINGTALK: "console.overview.methods.dingtalk",
  VERIFICATION_CODE: "console.overview.methods.verificationCode",
  EXTERNAL: "console.overview.methods.external",
  OTHER: "console.overview.methods.other"
};

export function methodLabelKey(method: string): string {
  return METHOD_LABEL_KEYS[method] ?? METHOD_LABEL_KEYS.OTHER;
}

export function trendSuccessValues(trend: TrendPoint[]): number[] {
  return trend.map((point) => Number(point.success));
}

export function trendFailureValues(trend: TrendPoint[]): number[] {
  return trend.map((point) => Number(point.failure));
}

export function trendTotal(trend: TrendPoint[]): number {
  return trendSuccessValues(trend).reduce((sum, value) => sum + value, 0);
}

export function lastValues(values: number[], count: number): number[] {
  return values.slice(-count);
}

export function trendLabels(trend: TrendPoint[]): string[] {
  const labels = trend.map((point) => point.date.slice(5));
  if (labels.length === 0) {
    return [];
  }
  const count = Math.min(6, labels.length);
  const indices = Array.from({ length: count }, (_, index) =>
    Math.round((index * (labels.length - 1)) / Math.max(count - 1, 1))
  );
  return [...new Set(indices)].map((index) => labels[index]);
}