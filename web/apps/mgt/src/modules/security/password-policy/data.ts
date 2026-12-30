import type { PasswordPolicyResult, PasswordPolicyUpsertParam } from '@brainid/api-client';

export interface WeakPasswordLib {
  value: string;
}

export interface PasswordPolicyConfig {
  passwordLeastLength?: number;
  passwordBiggestLength?: number;
  passwordComplexity?: string;
  passwordValidDays?: number;
  passwordValidWarnBeforeDays?: number;
  notSameChars?: number;
  includeAccountCheck?: boolean;
  historyPasswordCheck?: boolean;
  historyPasswordCheckCount?: number;
  illegalSequenceCheck?: boolean;
  weakPasswordCheck?: boolean;
  customWeakPassword?: string;
}

export type PasswordPolicyUserScope = 'ALL_USERS' | 'CUSTOM';
export type PasswordPolicySubjectType = 'USER' | 'USER_GROUP' | 'ORGANIZATION' | 'POSITION';
export type PasswordPolicyComplexity = '0' | '1' | '2' | '3' | '4' | '5';

export interface PasswordPolicySubjectRow {
  subjectType?: PasswordPolicySubjectType;
  subjectIds?: string[];
}

export interface PasswordPolicyFieldsValues {
  passwordLeastLength?: number;
  passwordBiggestLength?: number;
  passwordComplexity?: PasswordPolicyComplexity;
  passwordValidDays?: number;
  passwordValidWarnBeforeDays?: number;
  notSameChars?: number;
  includeAccountCheck?: boolean;
  historyPasswordCheck?: boolean;
  historyPasswordCheckCount?: number;
  illegalSequenceCheck?: boolean;
  weakPasswordCheck?: boolean;
  customWeakPassword?: string;
}

export interface PasswordPolicyFormValues extends PasswordPolicyFieldsValues {
  name?: string;
  description?: string;
  priority?: number;
  userScope?: PasswordPolicyUserScope;
  subjects?: PasswordPolicySubjectRow[];
  excludedUserIds?: string[];
}

export const INITIAL_PASSWORD_POLICY_FIELDS_VALUES: Partial<PasswordPolicyFieldsValues> = {
  passwordLeastLength: 6,
  passwordBiggestLength: 20,
  passwordComplexity: '0',
  passwordValidDays: 120,
  passwordValidWarnBeforeDays: 7,
  notSameChars: 3,
  includeAccountCheck: false,
  historyPasswordCheck: true,
  historyPasswordCheckCount: 5,
  illegalSequenceCheck: false,
  weakPasswordCheck: false,
  customWeakPassword: ''
};

export const INITIAL_PASSWORD_POLICY_FORM_VALUES: Partial<PasswordPolicyFormValues> = {
  priority: 100,
  userScope: 'ALL_USERS',
  subjects: [{ subjectType: 'USER', subjectIds: [] }],
  excludedUserIds: [],
  ...INITIAL_PASSWORD_POLICY_FIELDS_VALUES
};

export function toPasswordPolicyFormValues(
  result: PasswordPolicyResult
): PasswordPolicyFormValues {
  const grouped = new Map<PasswordPolicySubjectType, string[]>();
  for (const subject of result.subjects ?? []) {
    const subjectType = subject.subjectType as PasswordPolicySubjectType | undefined;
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
    priority: result.priority ?? INITIAL_PASSWORD_POLICY_FORM_VALUES.priority,
    userScope: result.userScope ?? 'ALL_USERS',
    subjects,
    excludedUserIds: result.excludedUserIds ?? [],
    passwordLeastLength:
      result.passwordLeastLength ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.passwordLeastLength,
    passwordBiggestLength:
      result.passwordBiggestLength ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.passwordBiggestLength,
    passwordComplexity:
      result.passwordComplexity ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.passwordComplexity,
    passwordValidDays:
      result.passwordValidDays ?? INITIAL_PASSWORD_POLICY_FIELDS_VALUES.passwordValidDays,
    passwordValidWarnBeforeDays:
      result.passwordValidWarnBeforeDays ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.passwordValidWarnBeforeDays,
    notSameChars:
      result.notSameChars ?? INITIAL_PASSWORD_POLICY_FIELDS_VALUES.notSameChars,
    includeAccountCheck:
      result.includeAccountCheck ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.includeAccountCheck,
    historyPasswordCheck:
      result.historyPasswordCheck ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.historyPasswordCheck,
    historyPasswordCheckCount:
      result.historyPasswordCheckCount ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.historyPasswordCheckCount,
    illegalSequenceCheck:
      result.illegalSequenceCheck ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.illegalSequenceCheck,
    weakPasswordCheck:
      result.weakPasswordCheck ?? INITIAL_PASSWORD_POLICY_FIELDS_VALUES.weakPasswordCheck,
    customWeakPassword:
      result.customWeakPassword ??
      INITIAL_PASSWORD_POLICY_FIELDS_VALUES.customWeakPassword
  };
}

export function toPasswordPolicyUpsertParam(
  values: PasswordPolicyFormValues
): PasswordPolicyUpsertParam {
  const subjects =
    values.userScope === 'CUSTOM'
      ? (values.subjects ?? []).flatMap((subject) =>
          (subject.subjectIds ?? []).map((subjectId) => ({
            subjectType: subject.subjectType as PasswordPolicySubjectType,
            subjectId
          }))
        )
      : [];
  return {
    name: (values.name ?? '').trim(),
    description: values.description?.trim() || undefined,
    priority: values.priority ?? INITIAL_PASSWORD_POLICY_FORM_VALUES.priority,
    userScope: values.userScope ?? 'ALL_USERS',
    subjects,
    excludedUserIds: values.excludedUserIds ?? [],
    passwordLeastLength: values.passwordLeastLength,
    passwordBiggestLength: values.passwordBiggestLength,
    passwordComplexity: values.passwordComplexity,
    passwordValidDays: values.passwordValidDays,
    passwordValidWarnBeforeDays: values.passwordValidWarnBeforeDays,
    notSameChars: values.notSameChars,
    includeAccountCheck: Boolean(values.includeAccountCheck),
    historyPasswordCheck: Boolean(values.historyPasswordCheck),
    historyPasswordCheckCount: values.historyPasswordCheckCount,
    illegalSequenceCheck: Boolean(values.illegalSequenceCheck),
    weakPasswordCheck: Boolean(values.weakPasswordCheck),
    customWeakPassword: values.customWeakPassword ?? ''
  };
}
