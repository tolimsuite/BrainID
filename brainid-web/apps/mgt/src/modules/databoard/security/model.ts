import type { FailureTrendPoint } from "@brainid/api-client";

const REASON_LABEL_KEYS: Record<string, string> = {
  INVALID_CREDENTIALS: "console.security.reasonLabels.invalidCredentials",
  ACCOUNT_DISABLED: "console.security.reasonLabels.accountDisabled",
  UNLINKED: "console.security.reasonLabels.unlinked",
  CODE_SUBJECT_NOT_BOUND: "console.security.reasonLabels.codeSubjectNotBound",
  ABSENT: "console.security.reasonLabels.absent",
  EXPIRED: "console.security.reasonLabels.expired",
  MISMATCH: "console.security.reasonLabels.mismatch",
  ATTEMPTS_EXHAUSTED: "console.security.reasonLabels.attemptsExhausted",
  SUBJECT_NOT_BOUND: "console.security.reasonLabels.subjectNotBound"
};

const OTHER_REASON = "console.security.reasonLabels.other";

export function reasonLabelKey(reason?: string | null): string {
  return (reason && REASON_LABEL_KEYS[reason]) || OTHER_REASON;
}

const EVENT_LABEL_KEYS: Record<string, string> = {
  PASSWORD_RESET_SUCCEEDED: "console.security.eventLabels.passwordResetSucceeded",
  PASSWORD_RESET_FAILED: "console.security.eventLabels.passwordResetFailed",
  ACCOUNT_DISABLED: "console.security.eventLabels.accountDisabled",
  PERMISSION_CHANGED: "console.security.eventLabels.permissionChanged",
  IDENTITY_LINKED: "console.security.eventLabels.identityLinked",
  TOKEN_REVOKED: "console.security.eventLabels.tokenRevoked"
};

export function eventLabelKey(eventCode: string): string {
  return EVENT_LABEL_KEYS[eventCode] ?? eventCode;
}

export function failureValues(points: FailureTrendPoint[]): number[] {
  return points.map((point) => Number(point.count));
}

export function failureTotal(points: FailureTrendPoint[]): number {
  return failureValues(points).reduce((sum, value) => sum + value, 0);
}

export function failureLabels(points: FailureTrendPoint[]): string[] {
  const labels = points.map((point) => point.date.slice(5));
  if (labels.length === 0) {
    return [];
  }
  const count = Math.min(6, labels.length);
  const indices = Array.from({ length: count }, (_, index) =>
    Math.round((index * (labels.length - 1)) / Math.max(count - 1, 1))
  );
  return [...new Set(indices)].map((index) => labels[index]);
}