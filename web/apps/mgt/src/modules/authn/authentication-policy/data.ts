import type { AuthenticationPolicyResult, AuthenticationPolicySaveParam } from '@brainid/api-client';
import dayjs from 'dayjs';
import type { Dayjs } from 'dayjs';

export type PolicyEffect = NonNullable<AuthenticationPolicyResult['effect']>;
export type PolicyUserScope = NonNullable<AuthenticationPolicyResult['userScope']>;
export type PolicyTimeScope = NonNullable<AuthenticationPolicyResult['timeScope']>;
export type PolicyRegionScope = NonNullable<AuthenticationPolicyResult['regionScope']>;
export type PolicySubjectType = 'USER' | 'USER_GROUP' | 'ORGANIZATION' | 'POSITION';
export type PolicyMfaMethod = 'SMS' | 'EMAIL' | 'OTP';

export const POLICY_MFA_METHODS: PolicyMfaMethod[] = ['SMS', 'EMAIL', 'OTP'];

export interface PolicySubjectRow {
  subjectType?: PolicySubjectType;
  subjectIds?: string[];
}

export interface AuthenticationPolicyFormValues {
  name?: string;
  description?: string;
  priority?: number;
  effect?: PolicyEffect;
  userScope?: PolicyUserScope;
  subjects?: PolicySubjectRow[];
  excludedUserIds?: string[];
  timeScope?: PolicyTimeScope;
  timeRange?: [Dayjs, Dayjs];
  regionScope?: PolicyRegionScope;
  regionCodes?: string[];
  requireMfa?: boolean;
  mfaMethods?: PolicyMfaMethod[];
}

export const INITIAL_POLICY_FORM_VALUES: Partial<AuthenticationPolicyFormValues> = {
  priority: 100,
  effect: 'ALLOW',
  userScope: 'ALL_USERS',
  subjects: [{ subjectType: 'USER', subjectIds: [] }],
  excludedUserIds: [],
  timeScope: 'UNLIMITED',
  regionScope: 'UNLIMITED',
  regionCodes: [],
  requireMfa: false,
  mfaMethods: []
};

export function toPolicyFormValues(
  result: AuthenticationPolicyResult
): AuthenticationPolicyFormValues {
  const grouped = new Map<PolicySubjectType, string[]>();
  for (const subject of result.subjects ?? []) {
    const subjectType = subject.subjectType as PolicySubjectType | undefined;
    if (!subjectType || !subject.subjectId) {
      continue;
    }
    const ids = grouped.get(subjectType) ?? [];
    ids.push(subject.subjectId);
    grouped.set(subjectType, ids);
  }
  const subjects = [...grouped.entries()].map(([subjectType, subjectIds]) => ({
    subjectType,
    subjectIds
  }));
  if (subjects.length === 0) {
    subjects.push({ subjectType: 'USER', subjectIds: [] });
  }
  return {
    name: result.name,
    description: result.description,
    priority: result.priority,
    effect: result.effect,
    userScope: result.userScope,
    subjects,
    excludedUserIds: result.excludedUserIds ?? [],
    timeScope: result.timeScope,
    timeRange:
      result.startTime && result.endTime
        ? [dayjs(result.startTime), dayjs(result.endTime)]
        : undefined,
    regionScope: result.regionScope,
    regionCodes: result.regionCodes ?? [],
    requireMfa: result.requireMfa ?? false,
    mfaMethods: (result.mfaMethods ?? []).filter((method): method is PolicyMfaMethod =>
      POLICY_MFA_METHODS.includes(method as PolicyMfaMethod)
    )
  };
}

export function toPolicySaveParam(
  values: AuthenticationPolicyFormValues
): AuthenticationPolicySaveParam {
  const subjects =
    values.userScope === 'CUSTOM'
      ? (values.subjects ?? []).flatMap((subject) =>
          (subject.subjectIds ?? []).map((subjectId) => ({
            subjectType: subject.subjectType as PolicySubjectType,
            subjectId
          }))
        )
      : [];
  const requireMfa = values.effect === 'DENY' ? false : Boolean(values.requireMfa);
  const mfaMethods = requireMfa
    ? (values.mfaMethods ?? []).filter((method): method is PolicyMfaMethod =>
        POLICY_MFA_METHODS.includes(method)
      )
    : [];
  return {
    name: (values.name ?? '').trim(),
    description: values.description?.trim() || undefined,
    priority: values.priority ?? 100,
    effect: values.effect as PolicyEffect,
    userScope: values.userScope as PolicyUserScope,
    subjects,
    excludedUserIds: values.excludedUserIds ?? [],
    timeScope: values.timeScope as PolicyTimeScope,
    startTime:
      values.timeScope === 'CUSTOM' && values.timeRange
        ? values.timeRange[0].toISOString()
        : undefined,
    endTime:
      values.timeScope === 'CUSTOM' && values.timeRange
        ? values.timeRange[1].toISOString()
        : undefined,
    regionScope: values.regionScope as PolicyRegionScope,
    regionCodes: values.regionScope === 'UNLIMITED' ? [] : values.regionCodes ?? [],
    requireMfa,
    mfaMethods
  };
}
