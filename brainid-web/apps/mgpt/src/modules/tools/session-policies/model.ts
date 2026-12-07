import type { SessionPolicyView } from '../../../services/session-policies';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 0;
export const MAX_CONCURRENT_LIMIT = 1000;
export const IDLE_TIMEOUT_LIMIT = 86400;
export const ABSOLUTE_TIMEOUT_LIMIT = 2592000;

export interface SessionPolicyFormState {
  id?: string;
  maxConcurrent: string;
  idleTimeoutSeconds: string;
  absoluteTimeoutSeconds: string;
  status: string;
}

export function emptySessionPolicyForm(): SessionPolicyFormState {
  return {
    maxConcurrent: '5',
    idleTimeoutSeconds: '1800',
    absoluteTimeoutSeconds: '28800',
    status: String(STATUS_ACTIVE)
  };
}

export function toSessionPolicyForm(policy: SessionPolicyView): SessionPolicyFormState {
  return {
    id: policy.id,
    maxConcurrent: String(policy.maxConcurrent),
    idleTimeoutSeconds: String(policy.idleTimeoutSeconds),
    absoluteTimeoutSeconds: String(policy.absoluteTimeoutSeconds),
    status: String(policy.status)
  };
}

export function sessionPolicyFormError(form: SessionPolicyFormState): string | null {
  const maxConcurrent = Number(form.maxConcurrent);
  const idle = Number(form.idleTimeoutSeconds);
  const absolute = Number(form.absoluteTimeoutSeconds);
  if (
    !Number.isInteger(maxConcurrent) ||
    maxConcurrent < 1 ||
    maxConcurrent > MAX_CONCURRENT_LIMIT
  ) {
    return 'sessionPolicies.form.maxConcurrentInvalid';
  }
  if (!Number.isInteger(idle) || idle < 60 || idle > IDLE_TIMEOUT_LIMIT) {
    return 'sessionPolicies.form.idleTimeoutInvalid';
  }
  if (!Number.isInteger(absolute) || absolute < 60 || absolute > ABSOLUTE_TIMEOUT_LIMIT) {
    return 'sessionPolicies.form.absoluteTimeoutInvalid';
  }
  if (idle > absolute) {
    return 'sessionPolicies.form.timeoutOrder';
  }
  return null;
}

export function durationLabel(seconds: number, translate: (key: string) => string): string {
  if (seconds > 0 && seconds % 86400 === 0) {
    return `${seconds / 86400} ${translate('sessionPolicies.units.days')}`;
  }
  if (seconds > 0 && seconds % 3600 === 0) {
    return `${seconds / 3600} ${translate('sessionPolicies.units.hours')}`;
  }
  if (seconds > 0 && seconds % 60 === 0) {
    return `${seconds / 60} ${translate('sessionPolicies.units.minutes')}`;
  }
  return `${seconds} ${translate('sessionPolicies.units.seconds')}`;
}
